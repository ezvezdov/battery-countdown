package dev.lowbattery.countdown;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

import java.util.Arrays;

/**
 * Runs only while an alert is on screen: the low-battery warning, the shutdown countdown, or a
 * test. Its foreground notification IS the alert (there is no separate "watching the battery"
 * notification); {@link Monitor} starts it when the battery reaches the warning level.
 *
 * Time estimate: remaining charge (BatteryManager CHARGE_COUNTER, µAh) above the point
 * where Android shuts down, divided by the smoothed discharge current (CURRENT_NOW, µA).
 * The shutdown point is learned: after the phone dies once at 1%, the last charge counter
 * value we saw is stored as "zeroCc" and used from then on.
 *
 * The countdown runs to a fixed deadline, so the status bar timer (Android 16+ Live Update)
 * ticks on its own; the deadline only moves when the estimate changes noticeably.
 */
public class WatchService extends Service {
    static final String TAG = "BattCountdown";
    static final String PREFS = "prefs";
    static final String CH_ALERT = "alert2";
    /** "Full screen only": the service still needs a notification, so it is minimized. */
    static final String CH_ALERT_QUIET = "alert_quiet";
    /** Channels of the old always-on service; deleted so they vanish from the app's settings. */
    private static final String[] OLD_CHANNELS = {"status", "service_hidden", "charge_limit"};
    static final int NOTIF_ALERT = 2;
    static final String ACTION_ALERT = "dev.lowbattery.countdown.ALERT";
    static final String ACTION_TEST = "dev.lowbattery.countdown.TEST";
    static final String ACTION_HIDE = "dev.lowbattery.countdown.HIDE";

    // Alert modes, read by AlertActivity.
    static final int MODE_NONE = 0, MODE_WARN = 1, MODE_COUNTDOWN = 2;

    static volatile WatchService instance;

    // ---- public state (read by UI) ----
    volatile int level = -1;
    volatile boolean plugged = false;
    volatile long ccNow = 0;          // µAh
    volatile long currentNow = 0;     // µA (positive = discharging)
    volatile double emaCurrent = 0;   // µA, smoothed
    volatile double estimateSec = -1; // seconds until shutdown, -1 = unknown
    volatile int mode = MODE_NONE;
    volatile double displaySec = 0;   // countdown value shown (= deadline - now)
    volatile double countdownTotal = 30; // value the countdown started from (for the progress bar)
    volatile boolean testMode = false;
    volatile boolean hidden = false;  // user closed the alert screen

    private final Handler h = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private BatteryManager bm;
    private PowerManager.WakeLock wl;

    private long deadlineWall = 0;    // System.currentTimeMillis() when the countdown hits 0
    private final long[] ccEntry = new long[102];
    private final long[] timeEntry = new long[102];
    private int lastLevel = -1;
    private int warnedLevel = 999;
    private int tick = 0;
    private boolean stopping = false;

    // ------------------------------------------------------------------ starting

    /** Starts the service for a real low-battery alert. Returns false if Android refused. */
    static boolean startAlert(Context ctx) {
        return startWith(ctx, ACTION_ALERT);
    }

    static void send(Context ctx, String action) {
        startWith(ctx, action);
    }

    private static boolean startWith(Context ctx, String action) {
        try {
            ctx.startForegroundService(new Intent(ctx, WatchService.class).setAction(action));
            return true;
        } catch (RuntimeException e) {
            // e.g. ForegroundServiceStartNotAllowedException when started from the background
            Log.w(TAG, "could not start service for " + action, e);
            return false;
        }
    }

    int warnLevel() { return prefs.getInt("warnLevel", 3); }
    int countdownStart() { return prefs.getInt("countdownStart", 120); }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
        resetDischarge();
        createChannels(this);
        Monitor.Battery b = Monitor.read(this);
        level = b.level;
        plugged = b.plugged;
        lastLevel = b.level;
        registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        stopping = false; // a new command revives a service that was about to stop
        String a = intent != null ? intent.getAction() : ACTION_ALERT;
        if (ACTION_TEST.equals(a)) {
            startTest();
        } else if (ACTION_HIDE.equals(a)) {
            hide();
        } else if (mode == MODE_NONE && !testMode && !plugged && level >= 0 && !BatteryTile.paused(this)) {
            // real alert: only if it is still due (the battery may have changed meanwhile)
            if (AlertModes.warn(this) && level <= warnLevel()) {
                warnedLevel = level;
                mode = MODE_WARN;
                hidden = false;
                AlertFeedback.alertStarted(this);
            } else if (AlertModes.countdown(this)) {
                // warning switched off: start straight with the countdown if it is due
                // (startCountdown plays the optional start cue itself)
                readSample();
                estimateSec = computeEstimate();
                if (estimateSec >= 0 ? estimateSec <= countdownStart() + Monitor.COUNTDOWN_SLACK_S : level <= 1) {
                    startCountdown(estimateSec >= 0 ? estimateSec : 30);
                }
            }
        }
        // A service started with startForegroundService() must call startForeground() even if it
        // is about to stop again, otherwise Android crashes the app.
        goForeground();
        if (mode == MODE_NONE) {
            stopNow();
        } else {
            startTicking();
            if (!hidden) showAlertScreen();
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        instance = null;
        try { unregisterReceiver(batteryReceiver); } catch (Exception ignored) {}
        h.removeCallbacksAndMessages(null);
        releaseWakeLock();
        super.onDestroy();
    }

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    /** Language changed (per-app locale or system): rename the channel and refresh texts. */
    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        createChannels(this);
        postAlertNotification();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    // ------------------------------------------------------------------ battery

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) { onBattery(i); }
    };

    private void onBattery(Intent i) {
        int lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        if (lvl >= 0 && scale > 0) lvl = Math.round(lvl * 100f / scale);
        boolean wasPlugged = plugged;
        level = lvl;
        plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;

        if (plugged) {
            // The user did exactly what the alert asked: end everything. A test started while
            // already charging keeps running; plugging in during the test ends it.
            if (!testMode || !wasPlugged) onPluggedIn();
            return;
        }
        if (lvl >= 0 && lvl < lastLevel && lvl <= 100) {
            // record where (charge counter / time) each new percent started
            readSample();
            ccEntry[lvl] = ccNow;
            timeEntry[lvl] = SystemClock.elapsedRealtime();
        }
        lastLevel = lvl;
    }

    private void onPluggedIn() {
        testMode = false;
        resetDischarge();
        clearAlert();
        stopNow();
        Monitor.cancelCheck(this);
    }

    private void resetDischarge() {
        Arrays.fill(ccEntry, Long.MIN_VALUE);
        Arrays.fill(timeEntry, Long.MIN_VALUE);
        warnedLevel = 999;
        emaCurrent = 0;
        estimateSec = -1;
    }

    // ------------------------------------------------------------------ ticking

    private boolean ticking = false;

    private void startTicking() {
        if (ticking) return;
        ticking = true;
        acquireWakeLock();
        h.post(tickRunnable);
    }

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!ticking) return;
            try { onTick(); } catch (Exception e) { Log.e(TAG, "tick", e); }
            if (ticking) h.postDelayed(this, 1000);
        }
    };

    private void readSample() {
        try {
            long cc = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
            if (cc == Long.MIN_VALUE || cc == Integer.MIN_VALUE) cc = 0;
            ccNow = cc;
            long cur = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            if (cur == Long.MIN_VALUE || cur == Integer.MIN_VALUE) cur = 0;
            // Pixel reports negative current while discharging.
            currentNow = -cur;
            if (currentNow > 0) {
                emaCurrent = emaCurrent <= 0 ? currentNow : emaCurrent * 0.75 + currentNow * 0.25;
            }
        } catch (Exception e) {
            Log.w(TAG, "readSample", e);
        }
    }

    /** Estimated seconds until the phone shuts down (reported level reaches 0). */
    private double computeEstimate() {
        int L = level;
        if (L <= 0) return 5;
        double cur = Math.max(emaCurrent, 20_000); // at least 20 mA so we never divide by ~0
        long zeroCc = prefs.getLong("zeroCc", Long.MIN_VALUE);

        if (ccNow > 0) {
            // Sanity check: a phone battery holds ~30-60 mAh per percent. If the reported level
            // and the charge counter disagree wildly (e.g. a faked level via adb, or a glitchy
            // fuel gauge), any estimate would be nonsense, so report "unknown" instead.
            if (ccNow / (double) L > 200_000) return -1;
            double remUah;
            if (zeroCc != Long.MIN_VALUE && zeroCc >= 0 && zeroCc < ccNow + 500_000) {
                remUah = ccNow - zeroCc;
            } else {
                double perPct;
                if (L + 1 <= 100 && ccEntry[L] != Long.MIN_VALUE && ccEntry[L + 1] != Long.MIN_VALUE
                        && ccEntry[L + 1] > ccEntry[L]) {
                    perPct = ccEntry[L + 1] - ccEntry[L];
                } else {
                    perPct = (double) ccNow / L;
                }
                double zero = ccEntry[L] != Long.MIN_VALUE
                        ? ccEntry[L] - perPct * L
                        : ccNow - perPct * (L - 0.5);
                remUah = ccNow - zero;
            }
            return Math.max(0, remUah / cur * 3600.0);
        }

        // No charge counter: use how long the previous percent lasted.
        if (L + 1 <= 100 && timeEntry[L] != Long.MIN_VALUE && timeEntry[L + 1] != Long.MIN_VALUE) {
            double perPctSec = (timeEntry[L] - timeEntry[L + 1]) / 1000.0;
            double elapsed = (SystemClock.elapsedRealtime() - timeEntry[L]) / 1000.0;
            return Math.max(0, perPctSec * L - elapsed);
        }
        return -1;
    }

    private double remaining() {
        return Math.max(0, (deadlineWall - System.currentTimeMillis()) / 1000.0);
    }

    private void startCountdown(double seconds) {
        mode = MODE_COUNTDOWN;
        deadlineWall = System.currentTimeMillis() + Math.round(seconds * 1000);
        displaySec = seconds;
        countdownTotal = Math.max(seconds, 1);
        hidden = false;
        postAlertNotification();
        showAlertScreen();
        AlertFeedback.alertStarted(this);
        lastTickSecond = -1;
    }

    private int lastTickSecond = -1;

    /** Optional vibration/sound tick once per second in the last seconds (not after "Close"). */
    private void feedbackTick() {
        int s = (int) Math.ceil(displaySec);
        if (hidden || s == lastTickSecond) return;
        lastTickSecond = s;
        AlertFeedback.tick(this, s);
    }

    private void onTick() {
        tick++;
        if (testMode) { testTick(); return; }
        if (plugged) return;

        // The user may switch an alert off while it is showing.
        if ((mode == MODE_WARN && !AlertModes.warn(this))
                || (mode == MODE_COUNTDOWN && !AlertModes.countdown(this))) {
            clearAlert();
            stopNow();
            return;
        }

        if (tick % 5 == 1) {
            readSample();
            estimateSec = computeEstimate();
            saveLastSample();
            if (mode == MODE_COUNTDOWN && estimateSec >= 0) maybeMoveDeadline(estimateSec);
        }

        // 1) Warning at the threshold, and again at every percent below it.
        if (AlertModes.warn(this) && level <= warnLevel() && level < warnedLevel) {
            warnedLevel = level;
            if (mode == MODE_NONE) mode = MODE_WARN;
            hidden = false;
            postAlertNotification();
            showAlertScreen();
            AlertFeedback.alertStarted(this);
        }

        // 2) Countdown when the estimate falls below the threshold (or at 1% with no estimate).
        boolean shouldCount = AlertModes.countdown(this)
                && ((estimateSec >= 0 && estimateSec <= countdownStart()) || (estimateSec < 0 && level <= 1));
        if (mode != MODE_COUNTDOWN && shouldCount) startCountdown(estimateSec >= 0 ? estimateSec : 30);

        if (mode == MODE_COUNTDOWN) {
            displaySec = remaining();
            feedbackTick();
        }
    }

    /**
     * Move the deadline only when the new estimate differs noticeably (10 s or 15%), and then only
     * halfway: frequent small re-posts would reset the status bar timer and make it look frozen.
     */
    private void maybeMoveDeadline(double estimate) {
        double rem = remaining();
        double diff = estimate - rem;
        if (Math.abs(diff) < Math.max(10, rem * 0.15)) return;
        deadlineWall += Math.round(diff * 0.5 * 1000);
        postAlertNotification();
    }

    // ------------------------------------------------------------------ test

    private void startTest() {
        testMode = true;
        // Same length as the real countdown, so the test shows what you will actually see.
        startCountdown(countdownStart());
    }

    private void testTick() {
        displaySec = remaining();
        feedbackTick();
        if (displaySec <= 0) {
            testMode = false;
            clearAlert();
            stopNow();
            Monitor.check(this, true); // the battery may really be low by now
        }
    }

    // ------------------------------------------------------------------ calibration

    private void saveLastSample() {
        prefs.edit()
                .putInt("lastLevel", level)
                .putBoolean("lastPlugged", plugged)
                .putLong("lastCc", ccNow)
                .putLong("lastTime", System.currentTimeMillis())
                .apply();
    }

    /** Called once after boot: if the last sample was ~1% on battery, the phone most likely died. */
    static void calibrateAfterBoot(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, MODE_PRIVATE);
        SharedPreferences.Editor e = prefs.edit();
        int lastLevel = prefs.getInt("lastLevel", 100);
        boolean lastPlugged = prefs.getBoolean("lastPlugged", true);
        long lastCc = prefs.getLong("lastCc", 0);
        if (!lastPlugged && lastLevel <= 1 && lastCc > 0) {
            long old = prefs.getLong("zeroCc", Long.MIN_VALUE);
            long z = old == Long.MIN_VALUE ? lastCc : (old + lastCc) / 2;
            e.putLong("zeroCc", z).putInt("calibrations", prefs.getInt("calibrations", 0) + 1);
            Log.i(TAG, "calibrated zeroCc=" + z + " from lastCc=" + lastCc);
        }
        e.putInt("lastLevel", 100).putBoolean("lastPlugged", true).apply();
    }

    // ------------------------------------------------------------------ alert UI

    private void showAlertScreen() {
        if (hidden || !AlertModes.screen(this)) return; // "notification only"
        try {
            Intent i = new Intent(this, AlertActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
        } catch (Exception ex) {
            Log.w(TAG, "startActivity failed, relying on full-screen notification", ex);
        }
    }

    private void clearAlert() {
        AlertFeedback.stop(this);
        mode = MODE_NONE;
        hidden = false;
        getSystemService(NotificationManager.class).cancel(NOTIF_ALERT);
        AlertActivity a = AlertActivity.current;
        if (a != null) a.finish();
    }

    /** Ends the service and removes its (alert) notification. */
    private void stopNow() {
        if (stopping) return;
        stopping = true;
        ticking = false;
        h.removeCallbacks(tickRunnable);
        releaseWakeLock();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    /** Alerts paused from the Quick Settings tile: end a real alert (a running test continues). */
    void stopForPause() {
        if (testMode) return;
        clearAlert();
        stopNow();
    }

    void hide() {
        hidden = true;
        AlertFeedback.stop(this);
        AlertActivity a = AlertActivity.current;
        if (a != null) a.finish();
        postAlertNotification();
    }

    /** "less than a minute" / "25 min" / "1 h 40 min", localized. */
    static String humanDuration(Context c, double sec) {
        long min = Math.round(sec / 60);
        if (min < 1) return c.getString(R.string.less_than_minute);
        if (min < 60) return c.getString(R.string.minutes_fmt, min);
        return c.getString(R.string.hours_fmt, min / 60, min % 60);
    }

    /** Countdown length for labels: "30 s", "2 min", "1 min 30 s" (localized). */
    static String countdownLabel(Context c, int sec) {
        if (sec < 60) return c.getString(R.string.seconds_fmt, sec);
        String min = c.getString(R.string.minutes_fmt, sec / 60);
        return sec % 60 == 0 ? min : min + " " + c.getString(R.string.seconds_fmt, sec % 60);
    }

    static String fmt(double sec) {
        int s = (int) Math.ceil(Math.max(0, sec));
        return (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
    }

    private Notification buildAlertNotification() {
        Intent open = new Intent(this, AlertActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(this, 1, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        boolean countdown = mode == MODE_COUNTDOWN;
        String title = countdown
                ? getString(R.string.alert_countdown_title)
                : getString(R.string.notif_low, Math.max(level, 0));
        boolean popup = AlertModes.notification(this);
        Notification.Builder b = new Notification.Builder(this, popup ? CH_ALERT : CH_ALERT_QUIET)
                .setSmallIcon(R.drawable.ic_stat_countdown)
                .setContentTitle(title)
                .setContentText(getString(R.string.notif_plug_hint))
                .setCategory(Notification.CATEGORY_ALARM)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(pi);
        if (countdown) {
            // A system-ticking countdown to the fixed deadline: in the notification on every
            // Android version, and in the status bar chip on Android 16+.
            b.setUsesChronometer(true)
                    .setChronometerCountDown(true)
                    .setShowWhen(true)
                    .setWhen(deadlineWall);
        }
        if (!hidden && AlertModes.screen(this)) b.setFullScreenIntent(pi, true);
        if (Build.VERSION.SDK_INT >= 36 && popup) {
            // Android 16+ Live Update (status bar chip): the timer above, or the battery level.
            b.setRequestPromotedOngoing(true);
            if (!countdown) b.setShortCriticalText(Math.max(level, 0) + "%");
        }
        Notification n = b.build();
        if (Build.VERSION.SDK_INT >= 36 && popup && !n.hasPromotableCharacteristics()) {
            Log.w(TAG, "alert notification is not promotable to a Live Update");
        }
        return n;
    }

    private void postAlertNotification() {
        if (mode == MODE_NONE || stopping) return;
        getSystemService(NotificationManager.class).notify(NOTIF_ALERT, buildAlertNotification());
    }

    private void goForeground() {
        Notification n = buildAlertNotification();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ALERT, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ALERT, n);
        }
    }

    // ------------------------------------------------------------------ plumbing

    private void acquireWakeLock() {
        if (wl == null) {
            PowerManager pm = getSystemService(PowerManager.class);
            wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "BattCountdown:alert");
            wl.setReferenceCounted(false);
        }
        wl.acquire(60 * 60 * 1000L);
    }

    private void releaseWakeLock() {
        if (wl != null && wl.isHeld()) wl.release();
    }

    /** Alert channels (normal and minimized). Also deletes the channels of the old always-on service. */
    static void createChannels(Context ctx) {
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        for (String id : OLD_CHANNELS) nm.deleteNotificationChannel(id);
        NotificationChannel a = new NotificationChannel(CH_ALERT, ctx.getString(R.string.channel_alert),
                NotificationManager.IMPORTANCE_HIGH);
        a.setBypassDnd(true);
        a.setSound(null, null); // silent on purpose
        a.enableVibration(false);
        nm.createNotificationChannel(a);
        NotificationChannel q = new NotificationChannel(CH_ALERT_QUIET,
                ctx.getString(R.string.channel_alert_quiet), NotificationManager.IMPORTANCE_MIN);
        q.setSound(null, null);
        q.enableVibration(false);
        q.setShowBadge(false);
        nm.createNotificationChannel(q);
    }
}
