package dev.lowbattery.countdown;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import static dev.lowbattery.countdown.M3.MATCH;
import static dev.lowbattery.countdown.M3.WRAP;
import static dev.lowbattery.countdown.M3.lp;

public class MainActivity extends Activity {
    private final Handler h = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private M3 m;

    private TextView heroLevel, heroState, heroEstimate, diag;
    private Button resumeBtn;
    private M3.Progress heroBar;
    private final TextView[] permIcon = new TextView[4];
    private Button permBtn;
    private View permCard, testCard, diagCard;
    private TextView testDesc;
    private final View[] permRow = new View[4];

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        prefs = getSharedPreferences(WatchService.PREFS, MODE_PRIVATE);
        m = new M3(this);

        LinearLayout root = m.setupScreen(this);

        // Top app bar: headline on the left, settings in the top-right corner (one row saves height)
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setMinimumHeight(m.dp(64));
        TextView title = m.headlineMedium(getString(R.string.app_name), m.onSurface);
        title.setPadding(m.dp(8), 0, 0, 0);
        bar.addView(title, new LinearLayout.LayoutParams(0, WRAP, 1));
        android.widget.ImageButton gear = m.iconButton(R.drawable.ic_settings, getString(R.string.settings_title));
        gear.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        bar.addView(gear);
        LinearLayout.LayoutParams bp = lp(MATCH, WRAP, 0);
        bp.rightMargin = -m.dp(4);
        bp.bottomMargin = m.dp(8);
        root.addView(bar, bp);

        root.addView(hero(), lp(MATCH, WRAP, 0));
        testCard = testCard();
        root.addView(testCard, lp(MATCH, WRAP, m.dp(12)));
        permCard = permCard();
        root.addView(permCard, lp(MATCH, WRAP, m.dp(12)));
        diagCard = diagCard();
        root.addView(diagCard, lp(MATCH, WRAP, m.dp(12)));

        WatchService.createChannels(this); // also removes the old "Battery monitoring" channel
    }

    // ---------------------------------------------------------------- sections

    private View hero() {
        LinearLayout c = m.card(m.primaryContainer);
        c.setPadding(m.dp(20), m.dp(20), m.dp(20), m.dp(20));
        heroState = m.labelLarge("", m.onPrimaryContainer);
        c.addView(heroState);
        heroLevel = m.text("—", 64, "google-sans", 400, m.onPrimaryContainer);
        heroLevel.setFontFeatureSettings("tnum");
        c.addView(heroLevel, lp(WRAP, WRAP, m.dp(6)));
        heroBar = new M3.Progress(this, m.onPrimaryContainer,
                (m.onPrimaryContainer & 0x00FFFFFF) | 0x33000000, m.dp(8));
        c.addView(heroBar, lp(MATCH, WRAP, m.dp(14)));
        heroEstimate = m.bodyMedium("", m.onPrimaryContainer);
        c.addView(heroEstimate, lp(MATCH, WRAP, m.dp(10)));
        // shown only while alerts are paused from the Quick Settings tile
        resumeBtn = m.filledButton(getString(R.string.resume_alerts));
        resumeBtn.setOnClickListener(v -> BatteryTile.setPaused(this, false));
        resumeBtn.setVisibility(View.GONE);
        LinearLayout.LayoutParams rp = lp(WRAP, WRAP, m.dp(12));
        c.addView(resumeBtn, rp);
        return c;
    }

    private View testCard() {
        LinearLayout c = m.sectionCard(getString(R.string.test_title), "");
        testDesc = (TextView) c.getChildAt(1); // filled in refresh(), follows the countdown setting
        // Two buttons side by side keep the card short.
        LinearLayout row = new LinearLayout(this);
        Button t1 = m.filledButton(getString(R.string.test_now_short));
        t1.setPadding(m.dp(16), 0, m.dp(16), 0);
        t1.setOnClickListener(v -> WatchService.send(this, WatchService.ACTION_TEST));
        row.addView(t1, new LinearLayout.LayoutParams(0, WRAP, 1));
        Button t2 = m.tonalButton(getString(R.string.test_delayed_short));
        t2.setPadding(m.dp(16), 0, m.dp(16), 0);
        t2.setOnClickListener(v -> {
            Monitor.scheduleDelayedTest(this, 15_000);
            Toast.makeText(this, R.string.test_delayed_toast, Toast.LENGTH_LONG).show();
        });
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, WRAP, 1);
        p2.leftMargin = m.dp(8);
        row.addView(t2, p2);
        c.addView(row, lp(MATCH, WRAP, m.dp(16)));
        return c;
    }

    private View permCard() {
        LinearLayout c = m.sectionCard(getString(R.string.perms_title), null);
        String[] names = {getString(R.string.perm_notifications), getString(R.string.perm_overlay),
                getString(R.string.perm_battery), getString(R.string.perm_fullscreen)};
        for (int i = 0; i < names.length; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(m.dp(48));
            TextView name = m.bodyLarge(names[i], m.onSurface);
            row.addView(name, new LinearLayout.LayoutParams(0, WRAP, 1));
            TextView icon = m.text("", 16, "google-sans-text", 700, m.onPrimary);
            icon.setGravity(Gravity.CENTER);
            row.addView(icon, new LinearLayout.LayoutParams(m.dp(28), m.dp(28)));
            permIcon[i] = icon;
            permRow[i] = row;
            c.addView(row, lp(MATCH, WRAP, i == 0 ? m.dp(8) : 0));
        }
        permBtn = m.filledButton(getString(R.string.perms_grant));
        permBtn.setOnClickListener(v -> requestPerms());
        c.addView(permBtn, lp(MATCH, WRAP, m.dp(12)));
        return c;
    }

    private View diagCard() {
        LinearLayout c = m.sectionCard(getString(R.string.diag_title), null);
        diag = m.bodyMedium("", m.onSurfaceVariant);
        c.addView(diag, lp(MATCH, WRAP, m.dp(8)));
        return c;
    }

    // ---------------------------------------------------------------- actions

    private boolean[] permState() {
        PowerManager pm = getSystemService(PowerManager.class);
        boolean notif = Build.VERSION.SDK_INT < 33 || checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        boolean fsi = Build.VERSION.SDK_INT < 34
                || getSystemService(NotificationManager.class).canUseFullScreenIntent();
        return new boolean[]{notif, Settings.canDrawOverlays(this),
                pm.isIgnoringBatteryOptimizations(getPackageName()), fsi};
    }

    private void requestPerms() {
        boolean[] s = permState();
        Uri pkg = Uri.parse("package:" + getPackageName());
        if (!s[0]) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        else if (!s[1]) startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg));
        else if (!s[2]) startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg));
        else if (!s[3] && Build.VERSION.SDK_INT >= 34)
            startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg));
    }

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    @Override
    protected void onResume() {
        super.onResume();
        Monitor.check(this, true); // e.g. the user opens the app at 3%: alert right away
        h.post(refresh);
    }

    @Override
    protected void onPause() {
        super.onPause();
        h.removeCallbacks(refresh);
    }

    private String minutes(double sec) {
        return WatchService.humanDuration(this, sec);
    }

    private int lastSeenLevel = -2;
    private boolean lastSeenPlugged;

    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            WatchService s = WatchService.instance;
            // On Android <= 12 the service runs only at low battery, so read the level directly.
            int level = -1; boolean plugged = false; double est = -1;
            if (s != null && s.level >= 0) {
                level = s.level; plugged = s.plugged; est = s.estimateSec;
            } else {
                android.content.Intent b = registerReceiver(null,
                        new android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED));
                if (b != null) {
                    int l = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), sc = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                    level = l >= 0 && sc > 0 ? Math.round(l * 100f / sc) : -1;
                    plugged = b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
                }
            }
            // React at once when the battery changes while this screen is open (e.g. 3% reached):
            // the alarms would also catch it, but only within a few minutes.
            if (level != lastSeenLevel || plugged != lastSeenPlugged) {
                lastSeenLevel = level;
                lastSeenPlugged = plugged;
                Monitor.check(MainActivity.this, true);
            }
            if (level >= 0) {
                heroLevel.setText(level + "%");
                heroBar.set(level / 100f);
                heroState.setText(plugged ? R.string.state_charging : R.string.state_battery);
                String watching = AlertModes.warn(MainActivity.this)
                        ? getString(R.string.hero_watching, prefs.getInt("warnLevel", 3))
                        : AlertModes.countdown(MainActivity.this)
                        ? getString(R.string.hero_countdown_only, WatchService.countdownLabel(
                                MainActivity.this, prefs.getInt("countdownStart", 120)))
                        : getString(R.string.hero_all_off);
                boolean paused = BatteryTile.paused(MainActivity.this);
                heroEstimate.setText(paused ? getString(R.string.hero_paused)
                        : !plugged && est >= 0 ? getString(R.string.hero_estimate, minutes(est))
                        : watching);
                resumeBtn.setVisibility(paused ? View.VISIBLE : View.GONE);
            } else {
                heroState.setText(R.string.state_starting);
            }

            testDesc.setText(getString(R.string.test_desc,
                    WatchService.countdownLabel(MainActivity.this, prefs.getInt("countdownStart", 120))));

            boolean[] st = permState();
            boolean all = true;
            for (int i = 0; i < st.length; i++) {
                permIcon[i].setText(st[i] ? "✓" : "✕");
                permIcon[i].setTextColor(st[i] ? m.onPrimary : m.surface);
                permIcon[i].setBackground(m.shape(st[i] ? m.primary : m.error, 100));
                all &= st[i];
            }
            // Only bother the user with permissions when something is missing, and then list
            // just the missing ones. Test/diagnostics are useless until everything is granted,
            // so they make room for the permissions card (everything fits without scrolling).
            for (int i = 0; i < st.length; i++) permRow[i].setVisibility(st[i] ? View.GONE : View.VISIBLE);
            permCard.setVisibility(all ? View.GONE : View.VISIBLE);
            testCard.setVisibility(all ? View.VISIBLE : View.GONE);
            diagCard.setVisibility(all ? View.VISIBLE : View.GONE);

            BatteryManager bm = getSystemService(BatteryManager.class);
            long cc = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
            long cur = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            long z = prefs.getLong("zeroCc", Long.MIN_VALUE);
            diag.setText(getString(R.string.diag_charge, cc / 1000)
                    + "\n" + (cur > 0 ? getString(R.string.diag_current_charging, cur / 1000)
                                     : getString(R.string.diag_current_discharging, cur / 1000))
                    + "\n" + (z == Long.MIN_VALUE ? getString(R.string.diag_calib_none)
                    : getString(R.string.diag_calib, z / 1000, prefs.getInt("calibrations", 0))));
            h.postDelayed(this, 1000);
        }
    };
}
