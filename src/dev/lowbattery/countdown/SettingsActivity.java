package dev.lowbattery.countdown;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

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
}
