package dev.lowbattery.countdown;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.EditText;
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
    private EditText warnEdit, cdEdit;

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
        warnEdit = numberRow(c, getString(R.string.settings_warn), "warnLevel", 3, 1, 50, m.dp(12));
        cdEdit = numberRow(c, getString(R.string.settings_countdown), "countdownStart", 120, 10, 3600, m.dp(8));
        return c;
    }

    /**
     * Label on the left, compact outlined field on the right. Saves as soon as the value is
     * valid (no Save button); on leaving the field an out-of-range value is clamped.
     */
    private EditText numberRow(LinearLayout parent, String label, String key, int def, int min, int max, int top) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = m.bodyLarge(label, m.onSurface);
        t.setPadding(0, 0, m.dp(16), 0);
        row.addView(t, new LinearLayout.LayoutParams(0, WRAP, 1));
        EditText e = m.outlinedField(prefs.getInt(key, def));
        e.setGravity(Gravity.CENTER);
        e.setPadding(m.dp(8), m.dp(12), m.dp(8), m.dp(12));
        e.setSelectAllOnFocus(true);
        row.addView(e, new LinearLayout.LayoutParams(m.dp(88), WRAP));
        e.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable s) {
                try {
                    int v = Integer.parseInt(s.toString().trim());
                    if (v >= min && v <= max) prefs.edit().putInt(key, v).apply();
                } catch (NumberFormatException ignored) {}
            }
        });
        e.setOnFocusChangeListener((v, has) -> {
            if (has) return;
            int val;
            try { val = Integer.parseInt(e.getText().toString().trim()); }
            catch (NumberFormatException ex) { val = prefs.getInt(key, def); }
            val = Math.max(min, Math.min(max, val));
            prefs.edit().putInt(key, val).apply();
            e.setText(String.valueOf(val));
        });
        parent.addView(row, lp(MATCH, WRAP, top));
        return e;
    }

    private View languageCard() {
        LinearLayout c = m.sectionCard(getString(R.string.language_title), null);
        String cur = Lang.current(this);
        for (int i = 0; i < Lang.TAGS.length; i++) {
            final String tag = Lang.TAGS[i];
            String name = i == 0 ? getString(R.string.language_system) : Lang.NATIVE_NAMES[i];
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(m.dp(52));
            row.setPadding(m.dp(12), 0, m.dp(12), 0);
            row.setBackground(m.ripple(m.shape(Color.TRANSPARENT, 100), m.onSurface, 100));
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
}
