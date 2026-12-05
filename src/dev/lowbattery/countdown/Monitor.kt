package dev.lowbattery.countdown

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Decides when the alert service must run, without any notification of its own.
 *
 *  - above [activeLevel]: nothing runs; [BatteryCheckJob] looks every ~15 min;
 *  - at or below it, not charging: an exact alarm re-checks every 1-3 minutes;
 *  - at or below the warning level: [WatchService] starts, and its foreground notification
 *    is the alert itself (there is no "watching the battery" notification anymore).
 */
object Monitor {
    private const val TAG = WatchService.TAG
    const val ACTION_CHECK = "dev.lowbattery.countdown.CHECK"
    const val ACTION_DELAYED_TEST = "dev.lowbattery.countdown.DELAYED_TEST"
    const val ACTION_WAKE = "dev.lowbattery.countdown.WAKE"

    /** Fastest plausible drain on battery (heavy gaming, 5G, max brightness), µA. */
    private const val WORST_CURRENT_UA = 3_000_000.0

    /** Started this much early at most, since the next check could come too late otherwise. */
    const val COUNTDOWN_SLACK_S = 20

    class Battery(val level: Int, val plugged: Boolean)

    fun read(ctx: Context): Battery {
        val b = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return Battery(-1, true)
        var lvl = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (lvl >= 0 && scale > 0) lvl = (lvl * 100f / scale).roundToInt()
        return Battery(lvl, b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0)
    }

    fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(WatchService.PREFS, Context.MODE_PRIVATE)

    fun warnLevel(ctx: Context) = prefs(ctx).getInt("warnLevel", 3)

    /** Below this level (and not charging) the battery is checked every few minutes. */
    fun activeLevel(ctx: Context) = if (AlertModes.warn(ctx)) max(15, warnLevel(ctx) + 10) else 15

    /** The level the checks home in on: the warning level, or ~2% when only the countdown is on. */
    private fun focusLevel(ctx: Context) = if (AlertModes.warn(ctx)) warnLevel(ctx) else 2

    /** True when an alert is due right now, i.e. the service has to run. */
    fun alertDue(ctx: Context, b: Battery): Boolean {
        if (b.plugged || b.level < 0) return false
        if (AlertModes.warn(ctx) && b.level <= warnLevel(ctx)) return true
        return countdownDue(ctx, b)
    }

    /**
     * With the warning off nothing runs before the countdown, so the check itself estimates the
     * time left; the margin covers the time until the next check.
     */
    fun countdownDue(ctx: Context, b: Battery): Boolean {
        if (!AlertModes.countdown(ctx) || b.plugged || b.level < 0 || b.level > 5) return false
        val est = quickEstimate(ctx, b.level)
        if (est < 0) return b.level <= 1 // no estimate possible: start at 1%
        return est <= countdownStart(ctx) + COUNTDOWN_SLACK_S
    }

    fun countdownStart(ctx: Context) = prefs(ctx).getInt("countdownStart", 120)

    /**
     * Countdown only: check again shortly before the countdown is due (15 s - 3 min), so it starts
     * close to the configured "N min before shutdown" rather than up to an interval too early.
     */
    private fun countdownCheckDelay(ctx: Context, b: Battery, fallback: Long): Long {
        if (AlertModes.warn(ctx) || b.level > 5) return fallback
        val est = quickEstimate(ctx, b.level)
        if (est < 0) return fallback
        val until = est - countdownStart(ctx) - COUNTDOWN_SLACK_S
        return max(15_000.0, min(fallback.toDouble(), until * 0.8 * 1000)).toLong()
    }

    /** Seconds until shutdown from one instant reading (the service refines it while running). */
    fun quickEstimate(ctx: Context, level: Int): Double {
        if (level <= 0) return 5.0
        val bm = ctx.getSystemService(BatteryManager::class.java)
        val cc = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        // Off the charger the battery can only discharge; the sign of CURRENT_NOW differs between
        // devices (Pixel: negative while discharging, Poco F1: positive), so use its size only.
        val cur = abs(bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW))
        if (cc <= 0 || cc == Long.MIN_VALUE || cc / level.toDouble() > 200_000) return -1.0
        val zeroCc = prefs(ctx).getLong("zeroCc", Long.MIN_VALUE)
        val rem = if (zeroCc != Long.MIN_VALUE && zeroCc >= 0 && zeroCc < cc + 500_000) {
            (cc - zeroCc).toDouble()
        } else {
            cc.toDouble() / level * (level - 0.5)
        }
        return max(0.0, rem / max(cur, 20_000L) * 3600.0)
    }

    /**
     * Re-evaluates the battery and arranges the next step.
     * @param mayStartService false from a JobService: Android 12+ forbids starting a foreground
     *        service from a regular job, so an immediate exact alarm does it instead.
     */
    fun check(ctx: Context, mayStartService: Boolean) {
        BatteryCheckJob.schedule(ctx)
        if (!AlertModes.anyEnabled(ctx)) return cancelCheck(ctx) // all alerts switched off
        if (BatteryTile.paused(ctx)) return cancelCheck(ctx) // paused from the Quick Settings tile
        val b = read(ctx)
        if (b.plugged || b.level < 0 || b.level > activeLevel(ctx)) return cancelCheck(ctx)
        if (alertDue(ctx, b)) {
            if (WatchService.instance != null) return // already alerting
            if (mayStartService && WatchService.startAlert(ctx)) return
            scheduleCheck(ctx, 1_000) // retry from an exact-alarm context
            return
        }
        // low but not yet at the warning level: look again before it can possibly be reached
        val gap = b.level - focusLevel(ctx)
        scheduleCheck(ctx, countdownCheckDelay(ctx, b, safeDelay(ctx, b.level, gap)))
    }

    /**
     * How long the battery surely needs to lose [gap] - 1 percent even at the fastest plausible
     * drain, so the warning is never missed by more than a percent. At 15% on a 4000 mAh phone
     * that is ~9 min, near the warning level 1 min (instead of a fixed check every 1-3 min).
     */
    private fun safeDelay(ctx: Context, level: Int, gap: Int): Long {
        val cc = ctx.getSystemService(BatteryManager::class.java)
            .getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        if (cc <= 0 || cc == Long.MIN_VALUE || level <= 0) return if (gap <= 2) 60_000 else 180_000
        val perPercent = (cc.toDouble() / level).coerceAtMost(200_000.0) // µAh, sane range
        val seconds = (gap - 1) * perPercent / WORST_CURRENT_UA * 3600
        return (seconds * 1000).toLong().coerceIn(60_000L, 30 * 60_000L)
    }

    fun scheduleCheck(ctx: Context, delayMs: Long) = setAlarm(ctx, ACTION_CHECK, 1, delayMs)

    fun cancelCheck(ctx: Context) {
        ctx.getSystemService(AlarmManager::class.java).cancel(pending(ctx, ACTION_CHECK, 1))
    }

    /** Next wake-up of the running alert service while the screen is off (see WatchService). */
    fun scheduleWake(ctx: Context, delayMs: Long) = setAlarm(ctx, ACTION_WAKE, 3, delayMs)

    fun cancelWake(ctx: Context) {
        ctx.getSystemService(AlarmManager::class.java).cancel(pending(ctx, ACTION_WAKE, 3))
    }

    /** "Test in 15 s": an exact alarm starts the test, so nothing has to run (or notify) meanwhile. */
    fun scheduleDelayedTest(ctx: Context, delayMs: Long) = setAlarm(ctx, ACTION_DELAYED_TEST, 2, delayMs)

    private fun pending(ctx: Context, action: String, code: Int): PendingIntent {
        val i = Intent(ctx, AlarmReceiver::class.java).setAction(action)
        return PendingIntent.getBroadcast(
            ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun setAlarm(ctx: Context, action: String, code: Int, delayMs: Long) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val at = SystemClock.elapsedRealtime() + delayMs
        val pi = pending(ctx, action, code)
        // Exact alarms also exempt the receiver from the background foreground-service-start ban.
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        try {
            if (exact) {
                am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "exact alarm not allowed, using inexact", e)
            am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi)
        }
    }
}
