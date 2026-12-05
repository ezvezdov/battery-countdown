package dev.lowbattery.countdown

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.widget.RemoteViews
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Runs only while an alert is on screen: the low-battery warning, the shutdown countdown, or a
 * test. Its foreground notification IS the alert (there is no separate "watching the battery"
 * notification); [Monitor] starts it when the battery reaches the warning level.
 *
 * Time estimate: remaining charge (BatteryManager CHARGE_COUNTER, µAh) above the point
 * where Android shuts down, divided by the smoothed discharge current (CURRENT_NOW, µA).
 * The shutdown point is learned: after the phone dies once at 1%, the last charge counter
 * value we saw is stored as "zeroCc" and used from then on.
 *
 * The countdown runs to a fixed deadline, so the status bar timer (Android 16+ Live Update)
 * ticks on its own; the deadline only moves when the estimate changes noticeably.
 */
class WatchService : Service() {
    // ---- state read by the UI ----
    @Volatile var level = -1
        private set
    @Volatile var plugged = false
        private set
    @Volatile var estimateSec = -1.0   // seconds until shutdown, -1 = unknown
        private set
    @Volatile var mode = MODE_NONE
        private set
    /** Countdown value shown: computed from the fixed deadline, so nothing has to tick for it. */
    val displaySec: Double
        get() = if (mode == MODE_COUNTDOWN) remaining() else 0.0
    @Volatile var countdownTotal = 30.0 // value the countdown started from (progress bar)
        private set
    @Volatile var testMode = false
        private set
    @Volatile var hidden = false       // user closed the alert screen
        private set

    private var ccNow = 0L          // µAh
    private var currentNow = 0L     // µA (positive = discharging)
    private var emaCurrent = 0.0    // µA, smoothed

    private val h = Handler(Looper.getMainLooper())
    private lateinit var prefs: SharedPreferences
    private lateinit var bm: BatteryManager
    private var wl: PowerManager.WakeLock? = null

    private var deadlineWall = 0L   // System.currentTimeMillis() when the countdown hits 0
    private val ccEntry = LongArray(102)
    private val timeEntry = LongArray(102)
    private var lastLevel = -1
    private var warnedLevel = 999
    private var tick = 0
    private var stopping = false
    private var ticking = false
    private var lastTickSecond = -1
    private var lastSampleAt = 0L   // elapsedRealtime of the last charge/current reading
    private lateinit var pm: PowerManager

    private fun warnLevel() = prefs.getInt("warnLevel", 3)
    private fun countdownStart() = prefs.getInt("countdownStart", 120)

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        bm = getSystemService(BatteryManager::class.java)
        pm = getSystemService(PowerManager::class.java)
        resetDischarge()
        createChannels(this)
        val b = Monitor.read(this)
        level = b.level
        plugged = b.plugged
        lastLevel = b.level
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        registerReceiver(screenReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        stopping = false // a new command revives a service that was about to stop
        when (intent?.action ?: ACTION_ALERT) {
            ACTION_TEST -> startTest()
            ACTION_HIDE -> hide()
            else -> if (mode == MODE_NONE && !testMode && !plugged && level >= 0 && !BatteryTile.paused(this)) {
                // real alert: only if it is still due (the battery may have changed meanwhile)
                if (AlertModes.warn(this) && level <= warnLevel()) {
                    warnedLevel = level
                    mode = MODE_WARN
                    hidden = false
                    AlertFeedback.alertStarted(this)
                } else if (AlertModes.countdown(this)) {
                    // warning switched off: start straight with the countdown if it is due
                    // (startCountdown plays the optional start cue itself)
                    readSample()
                    estimateSec = computeEstimate()
                    val due = if (estimateSec >= 0) estimateSec <= countdownStart() + Monitor.COUNTDOWN_SLACK_S
                              else level <= 1
                    if (due) startCountdown(if (estimateSec >= 0) estimateSec else 30.0)
                }
            }
        }
        // A service started with startForegroundService() must call startForeground() even if it
        // is about to stop again, otherwise Android crashes the app.
        goForeground()
        if (mode == MODE_NONE) {
            stopNow()
        } else {
            if (!hidden) showAlertScreen()
            // Second-by-second updates only while someone can see them; with the screen off the
            // service sleeps between battery broadcasts and a few exact alarms (see scheduleWake).
            if (pm.isInteractive) startTicking() else scheduleWake()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        instance = null
        try {
            unregisterReceiver(batteryReceiver)
            unregisterReceiver(screenReceiver)
        } catch (_: Exception) {
        }
        Monitor.cancelWake(this)
        h.removeCallbacksAndMessages(null)
        releaseWakeLock()
        super.onDestroy()
    }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(Lang.wrap(base))
    }

    /** Language changed (per-app locale or system): rename the channel and refresh texts. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        createChannels(this)
        postAlertNotification()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // ------------------------------------------------------------------ battery

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = onBattery(i)
    }

    private fun onBattery(i: Intent) {
        var lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (lvl >= 0 && scale > 0) lvl = (lvl * 100f / scale).roundToInt()
        val wasPlugged = plugged
        level = lvl
        plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0

        if (plugged) {
            // The user did exactly what the alert asked: end everything. A test started while
            // already charging keeps running; plugging in during the test ends it.
            if (!testMode || !wasPlugged) onPluggedIn()
            return
        }
        val newPercent = lvl in 0 until lastLevel && lvl <= 100
        if (newPercent) {
            // record where (charge counter / time) each new percent started
            readSample()
            ccEntry[lvl] = ccNow
            timeEntry[lvl] = SystemClock.elapsedRealtime()
        }
        lastLevel = lvl
        if (!ticking && mode != MODE_NONE) {
            // Screen off: these broadcasts arrive anyway (the system sends them on every change),
            // so use them instead of waking the phone up. Fresh readings also keep the last
            // sample before a shutdown accurate for the calibration.
            if (newPercent || SystemClock.elapsedRealtime() - lastSampleAt > 30_000) sample()
            if (testMode) testTick() else if (evaluate()) scheduleWake()
        }
    }

    private fun onPluggedIn() {
        testMode = false
        resetDischarge()
        clearAlert()
        stopNow()
        Monitor.cancelCheck(this)
    }

    private fun resetDischarge() {
        ccEntry.fill(Long.MIN_VALUE)
        timeEntry.fill(Long.MIN_VALUE)
        warnedLevel = 999
        emaCurrent = 0.0
        estimateSec = -1.0
    }

    // ------------------------------------------------------------------ ticking

    /** Every second, only while the screen is on (or in the last seconds with vibration/sound). */
    private fun startTicking() {
        if (ticking) return
        ticking = true
        tick = 0 // the first tick takes a fresh reading
        Monitor.cancelWake(this)
        h.post(tickRunnable)
    }

    private fun stopTicking() {
        ticking = false
        h.removeCallbacks(tickRunnable)
        releaseWakeLock()
    }

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!ticking) return
            try {
                onTick()
            } catch (e: Exception) {
                Log.e(TAG, "tick", e)
            }
            if (ticking) h.postDelayed(this, 1000)
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (mode == MODE_NONE || stopping) return
            if (i.action == Intent.ACTION_SCREEN_ON) {
                startTicking()
            } else if (feedbackWindow()) {
                acquireWakeLock((remaining() * 1000).toLong() + 5_000) // finish the last ticks
            } else {
                stopTicking()
                scheduleWake()
            }
        }
    }

    /** Vibration/sound ticks in the last seconds need the CPU awake even with the screen off. */
    private fun feedbackWindow() = mode == MODE_COUNTDOWN && !hidden && feedbackOn() &&
        remaining().let { it > 0 && it <= AlertFeedback.LAST_SECONDS + 2 }

    private fun feedbackOn() = AlertFeedback.vibrate(this) || AlertFeedback.sound(this)

    /**
     * Screen off: the next moment something has to happen, as one exact alarm. Between alarms
     * nothing runs and the phone can sleep; battery broadcasts cover new percents in between.
     *  - warning shown, countdown on: shortly before the estimate says the countdown is due;
     *  - countdown or test: its end (and a few seconds earlier if vibration/sound ticks are on),
     *    plus an occasional estimate refresh for a real countdown;
     *  - warning only: nothing at all.
     */
    private fun scheduleWake() {
        if (ticking || stopping || mode == MODE_NONE) return Monitor.cancelWake(this)
        var next = Long.MAX_VALUE
        if (mode == MODE_COUNTDOWN) {
            val rem = (remaining() * 1000).toLong()
            next = when {
                testMode -> rem                      // the test ends: remove its notification
                rem > 0 -> minOf(rem, 5 * 60_000L)   // refresh the estimate now and then
                else -> 60_000L                      // past the deadline and still alive
            }
            val window = (AlertFeedback.LAST_SECONDS + 2) * 1000L
            if (!hidden && feedbackOn() && rem > window) next = minOf(next, rem - window)
        } else if (AlertModes.countdown(this)) {
            next = if (estimateSec >= 0) {
                val until = (estimateSec - countdownStart() - Monitor.COUNTDOWN_SLACK_S) * 1000
                (until * 0.5).toLong().coerceIn(30_000L, 10 * 60_000L)
            } else {
                10 * 60_000L // no estimate: the countdown starts at 1%, seen by the battery broadcast
            }
        }
        if (next == Long.MAX_VALUE) Monitor.cancelWake(this) else Monitor.scheduleWake(this, max(next, 1_000L))
    }

    /** The exact alarm from [scheduleWake] fired (screen off). */
    fun onWake() {
        if (mode == MODE_NONE || stopping || ticking) return
        sample()
        if (testMode) testTick() else if (!evaluate()) return
        if (stopping) return
        if (feedbackWindow()) {
            // last seconds with vibration/sound: tick every second, CPU kept awake just for that
            acquireWakeLock((AlertFeedback.LAST_SECONDS + 5) * 1000L)
            startTicking()
        } else {
            scheduleWake()
        }
    }

    /** One charge/current reading and a new estimate (also saved for the shutdown calibration). */
    private fun sample() {
        readSample()
        lastSampleAt = SystemClock.elapsedRealtime()
        estimateSec = computeEstimate()
        saveLastSample()
        if (mode == MODE_COUNTDOWN && !testMode && estimateSec >= 0) maybeMoveDeadline(estimateSec)
    }

    private fun readSample() {
        try {
            var cc = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
            if (cc == Long.MIN_VALUE || cc == Int.MIN_VALUE.toLong()) cc = 0
            ccNow = cc
            var cur = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            if (cur == Long.MIN_VALUE || cur == Int.MIN_VALUE.toLong()) cur = 0
            // The alert runs only off the charger, where the battery can only discharge. Devices
            // disagree on the sign (Pixel: negative while discharging, Poco F1: positive).
            currentNow = abs(cur)
            if (currentNow > 0) {
                emaCurrent = if (emaCurrent <= 0) currentNow.toDouble() else emaCurrent * 0.75 + currentNow * 0.25
            }
        } catch (e: Exception) {
            Log.w(TAG, "readSample", e)
        }
    }

    /** Estimated seconds until the phone shuts down (reported level reaches 0). */
    private fun computeEstimate(): Double {
        val l = level
        if (l <= 0) return 5.0
        val cur = max(emaCurrent, 20_000.0) // at least 20 mA so we never divide by ~0
        val zeroCc = prefs.getLong("zeroCc", Long.MIN_VALUE)

        if (ccNow > 0) {
            // Sanity check: a phone battery holds ~30-60 mAh per percent. If the reported level
            // and the charge counter disagree wildly (e.g. a faked level via adb, or a glitchy
            // fuel gauge), any estimate would be nonsense, so report "unknown" instead.
            if (ccNow / l.toDouble() > 200_000) return -1.0
            val remUah = if (zeroCc != Long.MIN_VALUE && zeroCc >= 0 && zeroCc < ccNow + 500_000) {
                (ccNow - zeroCc).toDouble()
            } else {
                val known = l + 1 <= 100 && ccEntry[l] != Long.MIN_VALUE && ccEntry[l + 1] != Long.MIN_VALUE
                val perPct = if (known && ccEntry[l + 1] > ccEntry[l]) {
                    (ccEntry[l + 1] - ccEntry[l]).toDouble()
                } else {
                    ccNow.toDouble() / l
                }
                val zero = if (ccEntry[l] != Long.MIN_VALUE) ccEntry[l] - perPct * l else ccNow - perPct * (l - 0.5)
                ccNow - zero
            }
            return max(0.0, remUah / cur * 3600.0)
        }

        // No charge counter: use how long the previous percent lasted.
        if (l + 1 <= 100 && timeEntry[l] != Long.MIN_VALUE && timeEntry[l + 1] != Long.MIN_VALUE) {
            val perPctSec = (timeEntry[l] - timeEntry[l + 1]) / 1000.0
            val elapsed = (SystemClock.elapsedRealtime() - timeEntry[l]) / 1000.0
            return max(0.0, perPctSec * l - elapsed)
        }
        return -1.0
    }

    private fun remaining() = max(0.0, (deadlineWall - System.currentTimeMillis()) / 1000.0)

    private fun startCountdown(seconds: Double) {
        mode = MODE_COUNTDOWN
        deadlineWall = System.currentTimeMillis() + Math.round(seconds * 1000)
        countdownTotal = max(seconds, 1.0)
        hidden = false
        postAlertNotification()
        showAlertScreen()
        AlertFeedback.alertStarted(this)
        lastTickSecond = -1
    }

    /** Optional vibration/sound tick once per second in the last seconds (not after "Close"). */
    private fun feedbackTick() {
        val s = ceil(displaySec).toInt()
        if (hidden || s == lastTickSecond) return
        lastTickSecond = s
        AlertFeedback.tick(this, s)
    }

    private fun onTick() {
        tick++
        if (testMode) return testTick()
        if (plugged) return
        if (tick % 5 == 1) sample()
        if (!evaluate()) return
        if (mode == MODE_COUNTDOWN) feedbackTick()
        // the feedback window was the only reason to tick with the screen off
        if (!pm.isInteractive && !feedbackWindow()) {
            stopTicking()
            scheduleWake()
        }
    }

    /** Decisions after a reading. Returns false if the alert was ended. */
    private fun evaluate(): Boolean {
        if (plugged) return false
        // The user may switch an alert off while it is showing.
        if ((mode == MODE_WARN && !AlertModes.warn(this)) || (mode == MODE_COUNTDOWN && !AlertModes.countdown(this))) {
            clearAlert()
            stopNow()
            return false
        }

        // 1) Warning at the threshold, and again at every percent below it.
        if (AlertModes.warn(this) && level <= warnLevel() && level < warnedLevel) {
            warnedLevel = level
            if (mode == MODE_NONE) mode = MODE_WARN
            hidden = false
            postAlertNotification()
            showAlertScreen()
            AlertFeedback.alertStarted(this)
        }

        // 2) Countdown when the estimate falls below the threshold (or at 1% with no estimate).
        val shouldCount = AlertModes.countdown(this) &&
            ((estimateSec >= 0 && estimateSec <= countdownStart()) || (estimateSec < 0 && level <= 1))
        if (mode != MODE_COUNTDOWN && shouldCount) startCountdown(if (estimateSec >= 0) estimateSec else 30.0)
        return true
    }

    /**
     * Move the deadline only when the new estimate differs noticeably (10 s or 15%), and then only
     * halfway: frequent small re-posts would reset the status bar timer and make it look frozen.
     */
    private fun maybeMoveDeadline(estimate: Double) {
        val rem = remaining()
        val diff = estimate - rem
        if (abs(diff) < max(10.0, rem * 0.15)) return
        deadlineWall += Math.round(diff * 0.5 * 1000)
        postAlertNotification()
    }

    // ------------------------------------------------------------------ test

    private fun startTest() {
        testMode = true
        // Same length as the real countdown, so the test shows what you will actually see.
        startCountdown(countdownStart().toDouble())
    }

    private fun testTick() {
        feedbackTick()
        if (displaySec <= 0) {
            testMode = false
            clearAlert()
            stopNow()
            Monitor.check(this, true) // the battery may really be low by now
        }
    }

    // ------------------------------------------------------------------ calibration

    private fun saveLastSample() {
        prefs.edit()
            .putInt("lastLevel", level)
            .putBoolean("lastPlugged", plugged)
            .putLong("lastCc", ccNow)
            .putLong("lastTime", System.currentTimeMillis())
            .apply()
    }

    // ------------------------------------------------------------------ alert UI

    private fun showAlertScreen() {
        if (hidden || !AlertModes.screen(this)) return // "notification only"
        try {
            startActivity(
                Intent(this, AlertActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        } catch (ex: Exception) {
            Log.w(TAG, "startActivity failed, relying on full-screen notification", ex)
        }
    }

    private fun clearAlert() {
        AlertFeedback.stop(this)
        mode = MODE_NONE
        hidden = false
        getSystemService(NotificationManager::class.java).cancel(NOTIF_ALERT)
        AlertActivity.current?.finish()
    }

    /** Ends the service and removes its (alert) notification. */
    private fun stopNow() {
        if (stopping) return
        stopping = true
        stopTicking()
        Monitor.cancelWake(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** Alerts paused from the Quick Settings tile: end a real alert (a running test continues). */
    fun stopForPause() {
        if (testMode) return
        clearAlert()
        stopNow()
    }

    /** The alert screen is open: re-post the notification without its full-screen intent. */
    fun onAlertScreenShown() = postAlertNotification()

    /** "Close" on the alert screen: the alert stays in the notification, the screen goes away. */
    fun hide() {
        hidden = true
        AlertFeedback.stop(this)
        AlertActivity.current?.finish()
        postAlertNotification()
    }

    private fun buildAlertNotification(): Notification {
        val open = Intent(this, AlertActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pi = PendingIntent.getActivity(
            this, 1, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val countdown = mode == MODE_COUNTDOWN
        val title = if (countdown) getString(R.string.alert_countdown_title)
                    else getString(R.string.notif_low, max(level, 0))
        val popup = AlertModes.notification(this)
        val b = Notification.Builder(this, if (popup) CH_ALERT else CH_ALERT_QUIET)
            .setSmallIcon(R.drawable.ic_stat_countdown)
            .setContentTitle(title)
            .setCategory(Notification.CATEGORY_ALARM)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pi)
        if (countdown) {
            // A countdown the system ticks by itself, to the fixed deadline (Chronometer and
            // MetricStyle count against elapsedRealtime: the same deadline on that clock).
            // System timers show whole seconds rounded down, the alert screen rounds up (it reads
            // 0:01 until the very end). Shifting the system's zero by just under a second makes
            // both show the same number at every moment, and both reach 0:00 at the deadline.
            val shownDeadline = deadlineWall + ROUND_UP_MS
            val zero = SystemClock.elapsedRealtime() + (shownDeadline - System.currentTimeMillis())
            val hint = getString(R.string.notif_plug_hint)
            if (Build.VERSION.SDK_INT >= 37) {
                // Android 17+: a big timer in the notification, like the Clock app's stopwatch,
                // in a system template, so it stays a Live Update (status bar chip) too.
                b.setStyle(
                    Notification.MetricStyle()
                        .addMetric(Notification.Metric(
                            Notification.Metric.TimeDifference.forTimer(
                                zero, Notification.Metric.TimeDifference.FORMAT_CHRONOMETER
                            ), hint
                        ))
                        .setCriticalMetric(0)
                )
            } else {
                // The usual small timer in the header; on Android 16 it is also the status bar chip.
                b.setUsesChronometer(true)
                    .setChronometerCountDown(true)
                    .setShowWhen(true)
                    .setWhen(shownDeadline)
                    .setContentText(hint)
                if (Build.VERSION.SDK_INT < 36) {
                    // No status bar chip before Android 16, so nothing is lost with own layouts:
                    // a big timer like the Clock app's. (On 16 they would cost the chip.)
                    b.setStyle(Notification.DecoratedCustomViewStyle())
                        .setCustomContentView(countdownView(R.layout.notif_countdown, title, zero))
                        .setCustomBigContentView(countdownView(R.layout.notif_countdown_big, title, zero))
                        // the heads-up card is height-limited: the compact row fits, the tall one is cut
                        .setCustomHeadsUpContentView(countdownView(R.layout.notif_countdown, title, zero))
                }
            }
        }
        // The full-screen intent is only the fallback for when the alert screen could not be opened
        // directly. Once it is open, leave it out: SystemUI would otherwise launch it again (and
        // turn the display back on) when the user switches the screen off within a few seconds.
        if (!hidden && AlertModes.screen(this) && AlertActivity.current == null) b.setFullScreenIntent(pi, true)
        if (Build.VERSION.SDK_INT >= 36 && popup) {
            // Android 16+ Live Update (status bar chip): the timer above, or the battery level.
            b.setRequestPromotedOngoing(true)
            if (!countdown) b.setShortCriticalText("${max(level, 0)}%")
        }
        val n = b.build()
        if (Build.VERSION.SDK_INT >= 36 && popup && !n.hasPromotableCharacteristics()) {
            Log.w(TAG, "alert notification is not promotable to a Live Update")
        }
        return n
    }

    /** Notification layout with a countdown the system ticks by itself (no updates from us). */
    private fun countdownView(layout: Int, title: String, zero: Long) = RemoteViews(packageName, layout).apply {
        setTextViewText(R.id.n_title, title)
        setTextViewText(R.id.n_text, getString(R.string.notif_plug_hint))
        setChronometer(R.id.n_chrono, zero, null, true)
        setChronometerCountDown(R.id.n_chrono, true)
    }

    private fun postAlertNotification() {
        if (mode == MODE_NONE || stopping) return
        getSystemService(NotificationManager::class.java).notify(NOTIF_ALERT, buildAlertNotification())
    }

    private fun goForeground() {
        val n = buildAlertNotification()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ALERT, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ALERT, n)
        }
    }

    // ------------------------------------------------------------------ plumbing

    /** Only for the last seconds with vibration/sound and the screen off; always with a timeout. */
    private fun acquireWakeLock(timeoutMs: Long) {
        val lock = wl ?: pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "BattCountdown:feedback")
            .apply { setReferenceCounted(false) }
            .also { wl = it }
        lock.acquire(timeoutMs)
    }

    private fun releaseWakeLock() {
        wl?.let { if (it.isHeld) it.release() }
    }

    companion object {
        const val TAG = "BattCountdown"
        const val PREFS = "prefs"
        const val CH_ALERT = "alert2"
        /** "Full screen only": the service still needs a notification, so it is minimized. */
        const val CH_ALERT_QUIET = "alert_quiet"
        /** Channels of the old always-on service; deleted so they vanish from the app's settings. */
        private val OLD_CHANNELS = arrayOf("status", "service_hidden", "charge_limit")
        const val NOTIF_ALERT = 2
        /** See buildAlertNotification: aligns the system's rounded-down timers with the screen. */
        private const val ROUND_UP_MS = 999L
        const val ACTION_ALERT = "dev.lowbattery.countdown.ALERT"
        const val ACTION_TEST = "dev.lowbattery.countdown.TEST"
        const val ACTION_HIDE = "dev.lowbattery.countdown.HIDE"

        // Alert modes, read by AlertActivity.
        const val MODE_NONE = 0
        const val MODE_WARN = 1
        const val MODE_COUNTDOWN = 2

        @Volatile var instance: WatchService? = null
            private set

        /** Starts the service for a real low-battery alert. Returns false if Android refused. */
        fun startAlert(ctx: Context) = startWith(ctx, ACTION_ALERT)

        fun send(ctx: Context, action: String) {
            startWith(ctx, action)
        }

        private fun startWith(ctx: Context, action: String): Boolean = try {
            ctx.startForegroundService(Intent(ctx, WatchService::class.java).setAction(action))
            true
        } catch (e: RuntimeException) {
            // e.g. ForegroundServiceStartNotAllowedException when started from the background
            Log.w(TAG, "could not start service for $action", e)
            false
        }

        /** Called once after boot: if the last sample was ~1% on battery, the phone most likely died. */
        fun calibrateAfterBoot(ctx: Context) {
            val prefs = ctx.getSharedPreferences(PREFS, MODE_PRIVATE)
            val e = prefs.edit()
            val lastLevel = prefs.getInt("lastLevel", 100)
            val lastPlugged = prefs.getBoolean("lastPlugged", true)
            val lastCc = prefs.getLong("lastCc", 0)
            if (!lastPlugged && lastLevel <= 1 && lastCc > 0) {
                val old = prefs.getLong("zeroCc", Long.MIN_VALUE)
                val z = if (old == Long.MIN_VALUE) lastCc else (old + lastCc) / 2
                e.putLong("zeroCc", z).putInt("calibrations", prefs.getInt("calibrations", 0) + 1)
                Log.i(TAG, "calibrated zeroCc=$z from lastCc=$lastCc")
            }
            e.putInt("lastLevel", 100).putBoolean("lastPlugged", true).apply()
        }

        /** Countdown length for labels: "30 s", "2 min", "1 min 30 s" (localized). */
        fun countdownLabel(c: Context, sec: Int): String {
            if (sec < 60) return c.getString(R.string.seconds_fmt, sec)
            val min = c.getString(R.string.minutes_fmt, sec / 60)
            return if (sec % 60 == 0) min else min + " " + c.getString(R.string.seconds_fmt, sec % 60)
        }

        /** "1:07" */
        fun fmt(sec: Double): String {
            val s = ceil(max(0.0, sec)).toInt()
            return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
        }

        /** Alert channels (normal and minimized). Also deletes the channels of the old always-on service. */
        fun createChannels(ctx: Context) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            OLD_CHANNELS.forEach { nm.deleteNotificationChannel(it) }
            nm.createNotificationChannel(
                NotificationChannel(CH_ALERT, ctx.getString(R.string.channel_alert), NotificationManager.IMPORTANCE_HIGH)
                    .apply {
                        setBypassDnd(true)
                        setSound(null, null) // silent on purpose
                        enableVibration(false)
                    }
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    CH_ALERT_QUIET, ctx.getString(R.string.channel_alert_quiet), NotificationManager.IMPORTANCE_MIN
                ).apply {
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(false)
                }
            )
        }
    }
}
