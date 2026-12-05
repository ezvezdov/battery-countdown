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
 * Foreground service that watches the battery and, when the phone is about to die,
 * shows a full-screen countdown "phone will turn off in N seconds" (silent: no sound, no vibration).
 *
 * Time estimate: remaining charge (BatteryManager CHARGE_COUNTER, µAh) above the point
 * where Android shuts down, divided by the smoothed discharge current (CURRENT_NOW, µA).
 * The shutdown point is learned: after the phone dies once at 1%, the last charge counter
 * value we saw is stored as "zeroCc" and used from then on.
 */
public class WatchService extends Service {
    static final String TAG = "BattCountdown";
    static final String PREFS = "prefs";
    // The foreground service needs a notification, but it is useless to look at, so it lives in a
    // channel with IMPORTANCE_NONE: the service keeps running, nothing shows in the shade/status bar.
    // (A channel's importance can't be changed after creation, hence a new id; the old one is deleted.)
    static final String CH_STATUS = "service_hidden";
    static final String CH_STATUS_OLD = "status";
    static final String CH_ALERT = "alert2";
    static final int NOTIF_STATUS = 1;
    static final int NOTIF_ALERT = 2;
    static final String ACTION_TEST = "dev.lowbattery.countdown.TEST";
    static final String ACTION_TEST_DELAYED = "dev.lowbattery.countdown.TEST_DELAYED";
    static final String ACTION_HIDE = "dev.lowbattery.countdown.HIDE";

    // Alert modes, read by AlertActivity.
    static final int MODE_NONE = 0, MODE_WARN = 1, MODE_COUNTDOWN = 2;

    static volatile WatchService instance;

    // ---- public state (read by UI) ----
    volatile int level = -1;
    volatile boolean plugged = true;
    volatile long ccNow = 0;          // µAh
    volatile long currentNow = 0;     // µA (positive = discharging)
    volatile double emaCurrent = 0;   // µA, smoothed
    volatile double estimateSec = -1; // seconds until shutdown, -1 = unknown
    volatile int mode = MODE_NONE;
    volatile double displaySec = 0;   // countdown value shown
    volatile double countdownTotal = 30; // value the countdown started from (for the progress bar)
    volatile boolean testMode = false;
    volatile boolean hidden = false;  // user closed the alert screen

    private final Handler h = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private BatteryManager bm;
    private PowerManager.WakeLock wl;

    // per-discharge bookkeeping
    private final long[] ccEntry = new long[102];
    private final long[] timeEntry = new long[102];
    private int lastLevel = -1;
    private int warnedLevel = 999;
    private int tick = 0;
    private boolean ticking = false;
    private boolean delayedTestPending = false;
    // False until the first start command is handled: a test/hide command must not be lost because
    // onCreate's first battery reading already decided the service isn't needed (Android <= 12).
    private boolean commandHandled = false;

    /**
     * Android 12 and older can't hide a foreground service's notification, so there the service
     * runs only while the battery is low ("on demand"); a periodic job starts it when needed.
     */
    static boolean onDemand() { return Build.VERSION.SDK_INT < 33; }

    /** Battery level at or below which the service runs on Android <= 12 (with margin to react). */
    static int activeLevel(Context ctx) {
        int warn = ctx.getSharedPreferences(PREFS, MODE_PRIVATE).getInt("warnLevel", 3);
        return Math.max(15, warn + 10);
    }

    /** Starts the service if it should run now: always on Android 13+, only at low battery before. */
    static void ensure(Context ctx) {
        BatteryCheckJob.schedule(ctx);
        if (onDemand()) {
            Intent b = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (b == null) return;
            int lvl = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (lvl >= 0 && scale > 0) lvl = Math.round(lvl * 100f / scale);
            boolean plugged = b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
            if (plugged || lvl < 0 || lvl > activeLevel(ctx)) return; // not needed: no service, no notification
        }
        start(ctx);
    }

    static void start(Context ctx) {
        try {
            ctx.startForegroundService(new Intent(ctx, WatchService.class));
        } catch (RuntimeException e) {
            // e.g. ForegroundServiceStartNotAllowedException without the overlay permission
            Log.w(TAG, "could not start service", e);
        }
    }

    static void send(Context ctx, String action) {
        Intent i = new Intent(ctx, WatchService.class).setAction(action);
        ctx.startForegroundService(i);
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
        createChannels();
        startForegroundCompat(getString(R.string.notif_watching));
        calibrateAfterBoot();

        IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        Intent sticky = registerReceiver(batteryReceiver, f);
        if (sticky != null) onBattery(sticky);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForegroundCompat(getString(R.string.notif_watching));
        String a = intent != null ? intent.getAction() : null;
        if (ACTION_TEST.equals(a)) startTest();
        else if (ACTION_TEST_DELAYED.equals(a)) {
            acquireWakeLock(); // keep the CPU awake while the screen is locked
            delayedTestPending = true;
            h.postDelayed(this::startTest, 15_000);
        }
        else if (ACTION_HIDE.equals(a)) hide();
        commandHandled = true;
        maybeStop();
        return START_STICKY;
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

    /** Language changed (per-app locale or system): rename channels and refresh texts. */
    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        createChannels();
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
        boolean pl = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;

        boolean wasPlugged = plugged;
        level = lvl;
        plugged = pl;

        if (pl) {
            if (!wasPlugged || mode != MODE_NONE) onPluggedIn();
        } else if (lvl >= 0 && lvl != lastLevel) {
            // record where (charge counter / time) each new percent started
            if (lvl <= 100 && lastLevel > lvl) {
                readSample();
                ccEntry[lvl] = ccNow;
                timeEntry[lvl] = SystemClock.elapsedRealtime();
            }
        }
        lastLevel = lvl;
        updateTicking();
        maybeStop();
    }

    /** Android <= 12: stop (and drop the notification) once nothing needs the service. */
    private void maybeStop() {
        if (!onDemand() || !commandHandled || testMode || delayedTestPending || mode != MODE_NONE) return;
        boolean armed = !plugged && level >= 0 && level <= activeLevel(this);
        if (armed) return;
        stopForeground(true);
        stopSelf();
    }

    private void onPluggedIn() {
        if (testMode) return;
        resetDischarge();
        clearAlert();
    }

    private void resetDischarge() {
        Arrays.fill(ccEntry, Long.MIN_VALUE);
        Arrays.fill(timeEntry, Long.MIN_VALUE);
        warnedLevel = 999;
        emaCurrent = 0;
        estimateSec = -1;
    }

    private boolean isLow() {
        return !plugged && level >= 0 && level <= Math.max(warnLevel(), 5);
    }

    /** 1-second ticks only while battery is low (or a test runs); otherwise just broadcasts. */
    private void updateTicking() {
        boolean need = isLow() || testMode;
        if (need && !ticking) {
            ticking = true;
            acquireWakeLock();
            h.post(tickRunnable);
        } else if (!need && ticking) {
            ticking = false;
            h.removeCallbacks(tickRunnable);
            releaseWakeLock();
        }
    }

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!ticking) return;
            try { onTick(); } catch (Exception e) { Log.e(TAG, "tick", e); }
            h.postDelayed(this, 1000);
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

    private void onTick() {
        tick++;
        if (testMode) { testTick(); return; }
        if (plugged) return;

        if (tick % 5 == 1) {
            readSample();
            estimateSec = computeEstimate();
            saveLastSample();
            if (mode == MODE_COUNTDOWN && estimateSec >= 0) {
                displaySec = displaySec * 0.6 + estimateSec * 0.4;
            }
        }

        // 1) Warning when the level first drops to the threshold (and every percent below it).
        if (level <= warnLevel() && level < warnedLevel) {
            warnedLevel = level;
            if (mode == MODE_NONE) mode = MODE_WARN;
            hidden = false;
            showAlert();
        }

        // 2) Countdown when the estimate falls below the threshold (or at 1% with no estimate).
        boolean shouldCount = (estimateSec >= 0 && estimateSec <= countdownStart())
                || (estimateSec < 0 && level <= 1);
        if (mode != MODE_COUNTDOWN && shouldCount) {
            mode = MODE_COUNTDOWN;
            displaySec = estimateSec >= 0 ? estimateSec : 30;
            countdownTotal = Math.max(displaySec, 1);
            hidden = false;
            showAlert();
        }

        if (mode == MODE_COUNTDOWN) {
            displaySec = Math.max(0, displaySec - 1);
            if (tick % 5 == 0) postAlertNotification();
        }
    }

    // ------------------------------------------------------------------ test

    private void startTest() {
        delayedTestPending = false;
        testMode = true;
        mode = MODE_COUNTDOWN;
        // Same length as the real countdown, so the test shows what you will actually see.
        displaySec = countdownStart();
        countdownTotal = displaySec;
        hidden = false;
        showAlert();
        updateTicking();
    }

    private void testTick() {
        if (displaySec <= 0) {
            testMode = false;
            clearAlert();
            updateTicking();
            maybeStop();
            return;
        }
        displaySec -= 1;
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

    private void calibrateAfterBoot() {
        if (!prefs.getBoolean("justBooted", false)) return;
        SharedPreferences.Editor e = prefs.edit().putBoolean("justBooted", false);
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

    private void showAlert() {
        postAlertNotification();
        if (hidden) return;
        try {
            Intent i = new Intent(this, AlertActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
        } catch (Exception ex) {
            Log.w(TAG, "startActivity failed, relying on full-screen notification", ex);
        }
    }

    private void clearAlert() {
        mode = MODE_NONE;
        hidden = false;
        getSystemService(NotificationManager.class).cancel(NOTIF_ALERT);
        AlertActivity a = AlertActivity.current;
        if (a != null) a.finish();
    }

    void hide() {
        hidden = true;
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

    /**
     * Android 16+: ask for a Live Update (status bar chip). Countdown: a system-ticking timer in the
     * chip, so no per-second updates are needed. Warning: the battery level. Older Android versions
     * never call this.
     */
    private void promote(Notification.Builder b) {
        b.setRequestPromotedOngoing(true);
        if (mode == MODE_COUNTDOWN) {
            b.setUsesChronometer(true)
                    .setChronometerCountDown(true)
                    .setShowWhen(true)
                    .setWhen(System.currentTimeMillis() + Math.round(Math.max(0, displaySec)) * 1000L);
        } else {
            b.setShortCriticalText(level + "%");
        }
    }

    private void postAlertNotification() {
        if (mode == MODE_NONE) return;
        Intent open = new Intent(this, AlertActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(this, 1, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String title = mode == MODE_COUNTDOWN
                ? getString(R.string.notif_off_in, fmt(displaySec))
                : getString(R.string.notif_low, level);
        Notification.Builder b = new Notification.Builder(this, CH_ALERT)
                .setSmallIcon(R.drawable.ic_stat_countdown)
                .setContentTitle(title)
                .setContentText(getString(R.string.notif_plug_hint))
                .setCategory(Notification.CATEGORY_ALARM)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(pi);
        if (!hidden) b.setFullScreenIntent(pi, true);
        if (Build.VERSION.SDK_INT >= 36) promote(b);
        Notification n = b.build();
        if (Build.VERSION.SDK_INT >= 36 && !n.hasPromotableCharacteristics()) {
            Log.w(TAG, "alert notification is not promotable to a Live Update");
        }
        getSystemService(NotificationManager.class).notify(NOTIF_ALERT, n);
    }

    // ------------------------------------------------------------------ plumbing

    private void acquireWakeLock() {
        if (wl == null) {
            PowerManager pm = getSystemService(PowerManager.class);
            wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "BattCountdown:low");
            wl.setReferenceCounted(false);
        }
        wl.acquire(60 * 60 * 1000L);
    }

    private void releaseWakeLock() {
        if (wl != null && wl.isHeld()) wl.release();
    }

    private void createChannels() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.deleteNotificationChannel(CH_STATUS_OLD);
        NotificationChannel s = new NotificationChannel(CH_STATUS, getString(R.string.channel_status),
                NotificationManager.IMPORTANCE_NONE);
        s.setShowBadge(false);
        nm.createNotificationChannel(s);
        NotificationChannel a = new NotificationChannel(CH_ALERT, getString(R.string.channel_alert),
                NotificationManager.IMPORTANCE_HIGH);
        a.setBypassDnd(true);
        a.setSound(null, null); // silent on purpose
        a.enableVibration(false);
        nm.createNotificationChannel(a);
    }

    private Notification statusNotification(String text) {
        PendingIntent pi = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CH_STATUS)
                .setSmallIcon(R.drawable.ic_stat_countdown)
                .setContentTitle("Battery Countdown")
                .setContentText(text)
                .setOngoing(true)
                .setContentIntent(pi)
                .build();
    }

    private void startForegroundCompat(String text) {
        Notification n = statusNotification(text);
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_STATUS, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_STATUS, n);
        }
    }
}
