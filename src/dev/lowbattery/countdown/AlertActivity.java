package dev.lowbattery.countdown;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import static dev.lowbattery.countdown.M3.MATCH;
import static dev.lowbattery.countdown.M3.WRAP;
import static dev.lowbattery.countdown.M3.lp;

/**
 * Full-screen red countdown screen in Material 3 style.
 * Shows over the lock screen and turns the screen on.
 */
public class AlertActivity extends Activity {
    static volatile AlertActivity current;

    // Red "error" scheme built around the background the user liked.
    static final int BG = Color.rgb(150, 0, 0);
    static final int ON_BG = Color.WHITE;
    static final int ON_BG_VARIANT = 0xD9FFFFFF;     // 85% white
    static final int CONTAINER = 0xFFFFDAD6;         // M3 error container (tone 90)
    static final int ON_CONTAINER = 0xFF410002;      // M3 on-error-container (tone 10)
    static final int TRACK = 0x40FFFFFF;             // 25% white

    private final Handler h = new Handler(Looper.getMainLooper());
    private M3 m;
    private TextView chip, title, big, sub;
    private M3.Progress bar;
    private M3.BatteryIcon icon;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setBackgroundColor(BG);
        getWindow().setDecorFitsSystemWindows(false); // edge-to-edge on Android < 15 too (insets padding)
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarContrastEnforced(false); // no dark band behind 3-button nav
        m = new M3(this);

        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(BG);
        int side = m.dp(32);
        frame.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets i = insets.getInsets(WindowInsets.Type.systemBars());
            v.setPadding(side, i.top + m.dp(24), side, i.bottom + m.dp(24));
            return WindowInsets.CONSUMED;
        });

        // --- centered content
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);

        // icon inside a tonal circle
        FrameLayout iconBox = new FrameLayout(this);
        iconBox.setBackground(m.shape(0x26FFFFFF, 100));
        icon = new M3.BatteryIcon(this, ON_BG);
        iconBox.addView(icon, new FrameLayout.LayoutParams(m.dp(56), m.dp(56), Gravity.CENTER));
        col.addView(iconBox, new LinearLayout.LayoutParams(m.dp(96), m.dp(96)));

        chip = m.labelLarge(getString(R.string.alert_test), ON_BG);
        GradientDrawable chipBg = new GradientDrawable();
        chipBg.setCornerRadius(m.dp(8));
        chipBg.setStroke(m.dp(1), 0x99FFFFFF);
        chip.setBackground(chipBg);
        chip.setPadding(m.dp(16), m.dp(8), m.dp(16), m.dp(8));
        col.addView(chip, lp(WRAP, WRAP, m.dp(20)));

        title = m.text("", 28, "google-sans", 400, ON_BG);
        M3.center(title);
        title.setLineSpacing(0, 1.15f);
        col.addView(title, lp(MATCH, WRAP, m.dp(24)));

        big = m.text("", 112, "google-sans", 500, ON_BG);
        big.setFontFeatureSettings("tnum");
        M3.center(big);
        col.addView(big, lp(MATCH, WRAP, m.dp(12)));

        bar = new M3.Progress(this, ON_BG, TRACK, m.dp(8));
        col.addView(bar, lp(MATCH, WRAP, m.dp(24)));

        sub = m.bodyLarge("", ON_BG_VARIANT);
        sub.setTextSize(18);
        M3.center(sub);
        col.addView(sub, lp(MATCH, WRAP, m.dp(28)));

        frame.addView(col, new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER));

        // --- bottom button (M3 filled, large)
        Button close = new Button(this);
        close.setText(R.string.alert_close);
        close.setAllCaps(false);
        close.setTextSize(16);
        close.setTypeface(M3.font("google-sans-text", 500));
        close.setTextColor(ON_CONTAINER);
        close.setStateListAnimator(null);
        close.setMinHeight(m.dp(56));
        close.setMinimumHeight(m.dp(56));
        close.setBackground(m.ripple(m.shape(CONTAINER, 100), ON_CONTAINER, 100));
        close.setOnClickListener(v -> {
            WatchService s = WatchService.instance;
            if (s != null) s.hide(); else finish();
        });
        frame.addView(close, new FrameLayout.LayoutParams(MATCH, m.dp(56), Gravity.BOTTOM));

        setContentView(frame);
    }

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    @Override
    protected void onResume() {
        super.onResume();
        current = this;
        h.post(refresh);
    }

    @Override
    protected void onPause() {
        super.onPause();
        h.removeCallbacks(refresh);
    }

    @Override
    protected void onDestroy() {
        if (current == this) current = null;
        super.onDestroy();
    }

    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            WatchService s = WatchService.instance;
            if (s == null || s.mode == WatchService.MODE_NONE) {
                finish();
                return;
            }
            chip.setVisibility(s.testMode ? View.VISIBLE : View.GONE);
            icon.setLevel(s.level >= 0 ? s.level / 100f : 0.05f);
            if (s.mode == WatchService.MODE_COUNTDOWN) {
                title.setText(R.string.alert_countdown_title);
                big.setText(s.displaySec <= 0 ? getString(R.string.alert_now) : WatchService.fmt(s.displaySec));
                bar.set((float) (s.displaySec / Math.max(1, s.countdownTotal)));
                sub.setText(R.string.alert_charge);
            } else {
                title.setText(R.string.alert_low_title);
                big.setText(s.level + "%");
                bar.set(s.level / 100f);
                // An estimate of many hours (e.g. screen off, tiny current) is not useful here.
                boolean useful = s.estimateSec >= 0 && s.estimateSec <= 12 * 3600;
                sub.setText(useful
                        ? getString(R.string.alert_charge) + "\n"
                          + getString(R.string.alert_time_left, WatchService.humanDuration(AlertActivity.this, s.estimateSec))
                        : getString(R.string.alert_charge));
            }
            h.postDelayed(this, 250);
        }
    };
}
