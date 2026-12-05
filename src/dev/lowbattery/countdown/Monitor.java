package dev.lowbattery.countdown;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.BatteryManager;
import android.os.Build;
import android.os.SystemClock;
import android.util.Log;

/**
 * Decides when the alert service must run, without any notification of its own.
 *
 *  - above {@link #activeLevel}: nothing runs; {@link BatteryCheckJob} looks every ~15 min;
 *  - at or below it, not charging: an exact alarm re-checks every 1-3 minutes;
 *  - at or below the warning level: {@link WatchService} starts, and its foreground notification
 *    is the alert itself (there is no "watching the battery" notification anymore).
 */
final class Monitor {
    private static final String TAG = WatchService.TAG;
    static final String ACTION_CHECK = "dev.lowbattery.countdown.CHECK";
    static final String ACTION_DELAYED_TEST = "dev.lowbattery.countdown.DELAYED_TEST";

    private Monitor() {}

    static final class Battery {
        final int level; final boolean plugged;
        Battery(int level, boolean plugged) { this.level = level; this.plugged = plugged; }
    }

    static Battery read(Context ctx) {
        Intent b = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b == null) return new Battery(-1, true);
        int lvl = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        if (lvl >= 0 && scale > 0) lvl = Math.round(lvl * 100f / scale);
        return new Battery(lvl, b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0);
    }

    static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(WatchService.PREFS, Context.MODE_PRIVATE);
    }

    static int warnLevel(Context ctx) { return prefs(ctx).getInt("warnLevel", 3); }

    /** Below this level (and not charging) the battery is checked every few minutes. */
    static int activeLevel(Context ctx) { return Math.max(15, warnLevel(ctx) + 10); }

    /** True when an alert is due right now, i.e. the service has to run. */
    static boolean alertDue(Context ctx, Battery b) {
        return !b.plugged && b.level >= 0 && b.level <= warnLevel(ctx);
    }

    /**
     * Re-evaluates the battery and arranges the next step.
     * @param mayStartService false from a JobService: Android 12+ forbids starting a foreground
     *        service from a regular job, so an immediate exact alarm does it instead.
     */
    static void check(Context ctx, boolean mayStartService) {
        BatteryCheckJob.schedule(ctx);
        if (BatteryTile.paused(ctx)) { cancelCheck(ctx); return; } // paused from the Quick Settings tile
        Battery b = read(ctx);
        if (b.plugged || b.level < 0 || b.level > activeLevel(ctx)) {
            cancelCheck(ctx);
            return;
        }
        if (alertDue(ctx, b)) {
            if (WatchService.instance != null) return; // already alerting
            if (mayStartService && WatchService.startAlert(ctx)) return;
            scheduleCheck(ctx, 1_000); // retry from an exact-alarm context
            return;
        }
        // low but not yet at the warning level: look again soon, sooner when close to it
        int gap = b.level - warnLevel(ctx);
        scheduleCheck(ctx, gap <= 2 ? 60_000 : 180_000);
    }

    static void scheduleCheck(Context ctx, long delayMs) {
        setAlarm(ctx, ACTION_CHECK, 1, delayMs);
    }

    static void cancelCheck(Context ctx) {
        ctx.getSystemService(AlarmManager.class).cancel(pending(ctx, ACTION_CHECK, 1));
    }

    /** "Test in 15 s": an exact alarm starts the test, so nothing has to run (or notify) meanwhile. */
    static void scheduleDelayedTest(Context ctx, long delayMs) {
        setAlarm(ctx, ACTION_DELAYED_TEST, 2, delayMs);
    }

    private static PendingIntent pending(Context ctx, String action, int code) {
        Intent i = new Intent(ctx, AlarmReceiver.class).setAction(action);
        return PendingIntent.getBroadcast(ctx, code, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void setAlarm(Context ctx, String action, int code, long delayMs) {
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        long at = SystemClock.elapsedRealtime() + delayMs;
        PendingIntent pi = pending(ctx, action, code);
        // Exact alarms also exempt the receiver from the background foreground-service-start ban.
        boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
        try {
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi);
            else am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi);
        } catch (SecurityException e) {
            Log.w(TAG, "exact alarm not allowed, using inexact", e);
            am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi);
        }
    }
}
