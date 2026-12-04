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
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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
    private M3.Progress heroBar;
    private final TextView[] permIcon = new TextView[4];
    private Button permBtn;
    private EditText warnEdit, cdEdit;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        prefs = getSharedPreferences(WatchService.PREFS, MODE_PRIVATE);
        m = new M3(this);

        getWindow().getDecorView().setBackgroundColor(m.surface);
        if (Build.VERSION.SDK_INT >= 30) {
            int light = m.dark ? 0 : WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            getWindow().getInsetsController().setSystemBarsAppearance(light,
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        }

        // Edge-to-edge: content scrolls behind the transparent gesture bar (no band at the bottom),
        // while a surface-colored scrim keeps it from showing under the status bar.
        getWindow().setNavigationBarContrastEnforced(false);
        android.widget.FrameLayout frame = new android.widget.FrameLayout(this);
        frame.setBackgroundColor(m.surface);
        ScrollView sv = new ScrollView(this);
        sv.setClipToPadding(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        sv.addView(root);
        View statusScrim = new View(this);
        statusScrim.setBackgroundColor(m.surface);
        frame.addView(sv, new android.widget.FrameLayout.LayoutParams(MATCH, MATCH));
        frame.addView(statusScrim, new android.widget.FrameLayout.LayoutParams(MATCH, 0));
        int side = m.dp(16);
        frame.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets i = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
            sv.setPadding(side, i.top, side, i.bottom + side);
            statusScrim.getLayoutParams().height = i.top;
            statusScrim.requestLayout();
            return WindowInsets.CONSUMED;
        });

        // Large top app bar
        TextView title = m.headlineMedium(getString(R.string.app_name), m.onSurface);
        title.setPadding(m.dp(8), m.dp(40), 0, m.dp(20));
        root.addView(title);

        root.addView(hero(), lp(MATCH, WRAP, 0));
        root.addView(testCard(), lp(MATCH, WRAP, m.dp(12)));
        root.addView(permCard(), lp(MATCH, WRAP, m.dp(12)));
        root.addView(settingsCard(), lp(MATCH, WRAP, m.dp(12)));
        root.addView(languageCard(), lp(MATCH, WRAP, m.dp(12)));
        root.addView(diagCard(), lp(MATCH, WRAP, m.dp(12)));

        setContentView(frame);
        WatchService.start(this);
    }

    // ---------------------------------------------------------------- sections

    private View hero() {
        LinearLayout c = m.card(m.primaryContainer);
        c.setPadding(m.dp(24), m.dp(24), m.dp(24), m.dp(24));
        heroState = m.labelLarge("", m.onPrimaryContainer);
        c.addView(heroState);
        heroLevel = m.text("—", 72, "google-sans", 400, m.onPrimaryContainer);
        heroLevel.setFontFeatureSettings("tnum");
        c.addView(heroLevel, lp(WRAP, WRAP, m.dp(8)));
        heroBar = new M3.Progress(this, m.onPrimaryContainer,
                (m.onPrimaryContainer & 0x00FFFFFF) | 0x33000000, m.dp(8));
        c.addView(heroBar, lp(MATCH, WRAP, m.dp(16)));
        heroEstimate = m.bodyMedium("", m.onPrimaryContainer);
        c.addView(heroEstimate, lp(MATCH, WRAP, m.dp(12)));
        return c;
    }

    private LinearLayout sectionCard(String title, String subtitle) {
        LinearLayout c = m.card(m.surfaceContainer);
        c.addView(m.titleMedium(title, m.onSurface));
        if (subtitle != null) c.addView(m.bodyMedium(subtitle, m.onSurfaceVariant), lp(MATCH, WRAP, m.dp(4)));
        return c;
    }

    private View testCard() {
        LinearLayout c = sectionCard(getString(R.string.test_title), getString(R.string.test_desc));
        Button t1 = m.filledButton(getString(R.string.test_now));
        t1.setOnClickListener(v -> WatchService.send(this, WatchService.ACTION_TEST));
        c.addView(t1, lp(MATCH, WRAP, m.dp(16)));
        Button t2 = m.tonalButton(getString(R.string.test_delayed));
        t2.setOnClickListener(v -> {
            WatchService.send(this, WatchService.ACTION_TEST_DELAYED);
            Toast.makeText(this, R.string.test_delayed_toast, Toast.LENGTH_LONG).show();
        });
        c.addView(t2, lp(MATCH, WRAP, m.dp(8)));
        return c;
    }

    private View permCard() {
        LinearLayout c = sectionCard(getString(R.string.perms_title), null);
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
            c.addView(row, lp(MATCH, WRAP, i == 0 ? m.dp(8) : 0));
        }
        permBtn = m.filledButton(getString(R.string.perms_grant));
        permBtn.setOnClickListener(v -> requestPerms());
        c.addView(permBtn, lp(MATCH, WRAP, m.dp(12)));
        return c;
    }

    private View settingsCard() {
        LinearLayout c = sectionCard(getString(R.string.settings_title), null);
        c.addView(m.bodyMedium(getString(R.string.settings_warn), m.onSurfaceVariant), lp(MATCH, WRAP, m.dp(16)));
        warnEdit = m.outlinedField(prefs.getInt("warnLevel", 3));
        c.addView(warnEdit, lp(MATCH, WRAP, m.dp(8)));
        c.addView(m.bodyMedium(getString(R.string.settings_countdown), m.onSurfaceVariant),
                lp(MATCH, WRAP, m.dp(16)));
        cdEdit = m.outlinedField(prefs.getInt("countdownStart", 120));
        c.addView(cdEdit, lp(MATCH, WRAP, m.dp(8)));
        Button save = m.tonalButton(getString(R.string.save));
        save.setOnClickListener(v -> save());
        LinearLayout.LayoutParams p = lp(WRAP, WRAP, m.dp(16));
        p.gravity = Gravity.END;
        c.addView(save, p);
        return c;
    }

    private View languageCard() {
        LinearLayout c = sectionCard(getString(R.string.language_title), null);
        String cur = Lang.current(this);
        for (int i = 0; i < Lang.TAGS.length; i++) {
            final String tag = Lang.TAGS[i];
            String name = i == 0 ? getString(R.string.language_system) : Lang.NATIVE_NAMES[i];
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(m.dp(52));
            row.setPadding(m.dp(12), 0, m.dp(12), 0);
            row.setBackground(m.ripple(m.shape(android.graphics.Color.TRANSPARENT, 100), m.onSurface, 100));
            M3.Radio radio = new M3.Radio(this, m.primary, m.onSurfaceVariant, tag.equals(cur));
            row.addView(radio, new LinearLayout.LayoutParams(m.dp(20), m.dp(20)));
            TextView t = m.bodyLarge(name, m.onSurface);
            t.setPadding(m.dp(16), 0, 0, 0);
            row.addView(t, new LinearLayout.LayoutParams(0, WRAP, 1));
            row.setOnClickListener(v -> { if (!tag.equals(Lang.current(this))) Lang.set(this, tag); });
            LinearLayout.LayoutParams p = lp(MATCH, WRAP, i == 0 ? m.dp(8) : 0);
            p.leftMargin = -m.dp(12);
            p.rightMargin = -m.dp(12);
            c.addView(row, p);
        }
        return c;
    }

    private View diagCard() {
        LinearLayout c = sectionCard(getString(R.string.diag_title), null);
        diag = m.bodyMedium("", m.onSurfaceVariant);
        c.addView(diag, lp(MATCH, WRAP, m.dp(8)));
        return c;
    }

    // ---------------------------------------------------------------- actions

    private void save() {
        try {
            int w = Integer.parseInt(warnEdit.getText().toString().trim());
            int c = Integer.parseInt(cdEdit.getText().toString().trim());
            prefs.edit().putInt("warnLevel", Math.max(1, Math.min(50, w)))
                    .putInt("countdownStart", Math.max(10, Math.min(3600, c))).apply();
            warnEdit.clearFocus();
            cdEdit.clearFocus();
            Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show();
        } catch (NumberFormatException e) {
            Toast.makeText(this, R.string.enter_numbers, Toast.LENGTH_SHORT).show();
        }
    }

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
        h.post(refresh);
    }

    @Override
    protected void onPause() {
        super.onPause();
        h.removeCallbacks(refresh);
    }

    private String minutes(double sec) {
        long min = Math.round(sec / 60);
        if (min < 1) return getString(R.string.less_than_minute);
        if (min < 60) return getString(R.string.minutes_fmt, min);
        return getString(R.string.hours_fmt, min / 60, min % 60);
    }

    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            WatchService s = WatchService.instance;
            if (s != null && s.level >= 0) {
                heroLevel.setText(s.level + "%");
                heroBar.set(s.level / 100f);
                heroState.setText(s.plugged ? R.string.state_charging : R.string.state_battery);
                String watching = getString(R.string.hero_watching, prefs.getInt("warnLevel", 3));
                heroEstimate.setText(!s.plugged && s.estimateSec >= 0
                        ? getString(R.string.hero_estimate, minutes(s.estimateSec))
                        : watching);
            } else {
                heroState.setText(R.string.state_starting);
            }

            boolean[] st = permState();
            boolean all = true;
            for (int i = 0; i < st.length; i++) {
                permIcon[i].setText(st[i] ? "✓" : "✕");
                permIcon[i].setTextColor(st[i] ? m.onPrimary : m.surface);
                permIcon[i].setBackground(m.shape(st[i] ? m.primary : m.error, 100));
                all &= st[i];
            }
            permBtn.setVisibility(all ? View.GONE : View.VISIBLE);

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
