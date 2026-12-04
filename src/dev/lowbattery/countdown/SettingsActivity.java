package dev.lowbattery.countdown;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import static dev.lowbattery.countdown.M3.MATCH;
import static dev.lowbattery.countdown.M3.WRAP;
import static dev.lowbattery.countdown.M3.lp;

/** Settings screen: alert thresholds and app language. */
public class SettingsActivity extends Activity {
    private SharedPreferences prefs;
    private M3 m;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        prefs = getSharedPreferences(WatchService.PREFS, MODE_PRIVATE);
        m = new M3(this);
        LinearLayout root = m.setupScreen(this);

        // M3 top app bar: navigation icon + title
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setMinimumHeight(m.dp(64));
        ImageButton back = m.iconButton(R.drawable.ic_arrow_back, getString(R.string.back));
        back.setImageTintList(android.content.res.ColorStateList.valueOf(m.onSurface));
        back.setOnClickListener(v -> finish());
        bar.addView(back);
        TextView title = m.titleLarge(getString(R.string.settings_title), m.onSurface);
        title.setPadding(m.dp(8), 0, 0, 0);
        bar.addView(title, new LinearLayout.LayoutParams(0, WRAP, 1));
        LinearLayout.LayoutParams bp = lp(MATCH, WRAP, 0);
        bp.leftMargin = -m.dp(8);
        bp.bottomMargin = m.dp(8);
        root.addView(bar, bp);

        root.addView(alertsCard(), lp(MATCH, WRAP, 0));
        root.addView(languageCard(), lp(MATCH, WRAP, m.dp(12)));
    }

    private View alertsCard() {
        LinearLayout c = m.sectionCard(getString(R.string.alerts_title), null);
        setting(c, getString(R.string.warn_title), "warnLevel", 3, new int[]{2, 3, 5, 10},
                v -> v + "%", v -> getString(R.string.warn_desc, v), m.dp(12));
        LinearLayout.LayoutParams dp = lp(MATCH, Math.max(1, m.dp(1)), m.dp(16));
        c.addView(m.divider(), dp);
        setting(c, getString(R.string.countdown_title), "countdownStart", 120, new int[]{30, 60, 120, 300},
                this::duration, v -> getString(R.string.countdown_desc, duration(v)), m.dp(16));
        return c;
    }

    private String duration(int sec) {
        return sec < 60 ? getString(R.string.seconds_fmt, sec) : getString(R.string.minutes_fmt, sec / 60);
    }

    interface Label { String of(int v); }

    /**
     * One setting: headline, a sentence explaining the current choice, and a row of preset
     * chips. Picking a chip saves immediately and updates the explanation.
     */
    private void setting(LinearLayout parent, String title, String key, int def, int[] presets,
                         Label chipLabel, Label explain, int top) {
        parent.addView(m.titleMedium(title, m.onSurface), lp(MATCH, WRAP, top));
        TextView desc = m.bodyMedium("", m.onSurfaceVariant);
        parent.addView(desc, lp(MATCH, WRAP, m.dp(4)));
        LinearLayout chips = new LinearLayout(this);
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(chips);
        parent.addView(hs, lp(MATCH, WRAP, m.dp(12)));

        Runnable[] render = new Runnable[1];
        render[0] = () -> {
            int cur = prefs.getInt(key, def);
            desc.setText(explain.of(cur));
            chips.removeAllViews();
            java.util.TreeSet<Integer> values = new java.util.TreeSet<>();
            for (int v : presets) values.add(v);
            values.add(cur); // keep a custom older value visible
            boolean first = true;
            for (int v : values) {
                TextView chip = m.filterChip(chipLabel.of(v), v == cur);
                chip.setOnClickListener(x -> { prefs.edit().putInt(key, v).apply(); render[0].run(); });
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(WRAP, m.dp(32));
                if (!first) cp.leftMargin = m.dp(8);
                chips.addView(chip, cp);
                first = false;
            }
        };
        render[0].run();
    }

    private View languageCard() {
        LinearLayout c = m.sectionCard(getString(R.string.language_title), null);
        String cur = Lang.current(this);
        // "System default" on its own row, then the languages in two columns.
        c.addView(langOption(Lang.TAGS[0], getString(R.string.language_system), cur), langLp(m.dp(8)));
        LinearLayout grid = null;
        for (int i = 1; i < Lang.TAGS.length; i++) {
            if ((i - 1) % 2 == 0) {
                grid = new LinearLayout(this);
                LinearLayout.LayoutParams gp = lp(MATCH, WRAP, 0);
                gp.leftMargin = -m.dp(12);
                gp.rightMargin = -m.dp(12);
                c.addView(grid, gp);
            }
            grid.addView(langOption(Lang.TAGS[i], Lang.NATIVE_NAMES[i], cur), new LinearLayout.LayoutParams(0, WRAP, 1));
        }
        if ((Lang.TAGS.length - 1) % 2 == 1) grid.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        return c;
    }

    private LinearLayout.LayoutParams langLp(int top) {
        LinearLayout.LayoutParams p = lp(MATCH, WRAP, top);
        p.leftMargin = -m.dp(12);
        p.rightMargin = -m.dp(12);
        return p;
    }

    /** M3 radio option: 48dp row, ripple, ring + dot. */
    private View langOption(String tag, String name, String cur) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(m.dp(48));
        row.setPadding(m.dp(12), 0, m.dp(8), 0);
        row.setBackground(m.ripple(m.shape(Color.TRANSPARENT, 100), m.onSurface, 100));
        M3.Radio radio = new M3.Radio(this, m.primary, m.onSurfaceVariant, tag.equals(cur));
        row.addView(radio, new LinearLayout.LayoutParams(m.dp(20), m.dp(20)));
        TextView t = m.bodyLarge(name, m.onSurface);
        t.setPadding(m.dp(12), 0, 0, 0);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(t, new LinearLayout.LayoutParams(0, WRAP, 1));
        row.setOnClickListener(v -> { if (!tag.equals(Lang.current(this))) Lang.set(this, tag); });
        return row;
    }
}
