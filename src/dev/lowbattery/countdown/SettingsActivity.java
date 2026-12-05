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

        root.addView(sectionHeader(getString(R.string.alerts_title), 0));
        root.addView(alertsCard(), lp(MATCH, WRAP, m.dp(8)));
        root.addView(sectionHeader(getString(R.string.feedback_title), m.dp(24)));
        root.addView(feedbackCard(), lp(MATCH, WRAP, m.dp(8)));
        root.addView(sectionHeader(getString(R.string.language_title), m.dp(24)));
        root.addView(languageCard(), lp(MATCH, WRAP, m.dp(8)));
    }

    /** Optional vibration and sound (off by default). */
    private View feedbackCard() {
        LinearLayout c = m.card(m.surfaceContainer);
        switchRow(c, getString(R.string.vibrate_title), getString(R.string.vibrate_desc), AlertFeedback.PREF_VIBRATE, 0);
        c.addView(m.divider(), lp(MATCH, Math.max(1, m.dp(1)), m.dp(16)));
        switchRow(c, getString(R.string.sound_title), getString(R.string.sound_desc), AlertFeedback.PREF_SOUND, m.dp(16));
        return c;
    }

    /** Title + switch on one line, with an explanation below that follows the switch. */
    private void switchRow(LinearLayout parent, String title, String onText, String key, int top) {
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(m.titleMedium(title, m.onSurface), new LinearLayout.LayoutParams(0, WRAP, 1));
        M3.Toggle sw = new M3.Toggle(this, m);
        sw.setContentDescription(title);
        sw.setChecked(prefs.getBoolean(key, false));
        head.addView(sw);
        parent.addView(head, lp(MATCH, WRAP, top));
        TextView desc = m.bodyMedium(sw.isChecked() ? onText : getString(R.string.feedback_off), m.onSurfaceVariant);
        parent.addView(desc, lp(MATCH, WRAP, m.dp(4)));
        sw.setOnCheckedChangeListener((b, checked) -> {
            prefs.edit().putBoolean(key, checked).apply();
            desc.setText(checked ? onText : getString(R.string.feedback_off));
        });
    }

    private View alertsCard() {
        LinearLayout c = m.card(m.surfaceContainer);
        setting(c, getString(R.string.warn_title), "warnLevel", 3, new int[]{2, 3, 5, 10}, 1, 50,
                getString(R.string.unit_percent), v -> v + "%", v -> getString(R.string.warn_desc, v), 0,
                AlertModes.PREF_WARN, getString(R.string.warn_off_desc));
        LinearLayout.LayoutParams dp = lp(MATCH, Math.max(1, m.dp(1)), m.dp(16));
        c.addView(m.divider(), dp);
        setting(c, getString(R.string.countdown_title), "countdownStart", 120, new int[]{30, 60, 120, 300}, 10, 3600,
                getString(R.string.unit_seconds), this::duration, v -> getString(R.string.countdown_desc, duration(v)), m.dp(16),
                AlertModes.PREF_COUNTDOWN, getString(R.string.countdown_off_desc));
        c.addView(m.divider(), lp(MATCH, Math.max(1, m.dp(1)), m.dp(16)));
        deliverySetting(c);
        c.addView(m.divider(), lp(MATCH, Math.max(1, m.dp(1)), m.dp(16)));
        colorSetting(c);
        updateColorEnabled();
        return c;
    }

    private static final int[] COLOR_NAMES = {R.string.color_red, R.string.color_orange,
            R.string.color_yellow, R.string.color_accent};

    /** Alert screen color: four swatches, the color's name, and a small live preview. */
    private void colorSetting(LinearLayout card) {
        LinearLayout parent = new LinearLayout(this);
        parent.setOrientation(LinearLayout.VERTICAL);
        card.addView(parent, lp(MATCH, WRAP, 0));
        colorBox = parent;
        parent.addView(m.titleMedium(getString(R.string.alert_color_title), m.onSurface), lp(MATCH, WRAP, m.dp(16)));
        TextView name = m.bodyMedium("", m.onSurfaceVariant);
        parent.addView(name, lp(MATCH, WRAP, m.dp(4)));

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(row, lp(MATCH, WRAP, m.dp(12)));

        // preview: a miniature of the alert screen in the chosen colors
        LinearLayout preview = new LinearLayout(this);
        preview.setGravity(Gravity.CENTER_VERTICAL);
        preview.setPadding(m.dp(20), m.dp(16), m.dp(16), m.dp(16));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView pTitle = m.text(getString(R.string.alert_countdown_title), 14, "google-sans", 400, 0);
        TextView pBig = m.text("1:47", 40, "google-sans", 500, 0);
        pBig.setFontFeatureSettings("tnum");
        texts.addView(pTitle);
        texts.addView(pBig, lp(WRAP, WRAP, m.dp(4)));
        preview.addView(texts, new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView pBtn = m.labelLarge(getString(R.string.alert_close), 0);
        pBtn.setGravity(Gravity.CENTER);
        pBtn.setPadding(m.dp(16), m.dp(8), m.dp(16), m.dp(8));
        preview.addView(pBtn);
        parent.addView(preview, lp(MATCH, WRAP, m.dp(16)));

        Runnable[] render = new Runnable[1];
        render[0] = () -> {
            String cur = AlertColors.key(this);
            row.removeAllViews();
            for (int i = 0; i < AlertColors.KEYS.length; i++) {
                String key = AlertColors.KEYS[i];
                AlertColors ac = AlertColors.of(key, m);
                if (key.equals(cur)) name.setText(COLOR_NAMES[i]);
                Swatch sw = new Swatch(this, ac.bg, ac.onBg, m.onSurface, key.equals(cur));
                sw.setContentDescription(getString(COLOR_NAMES[i]));
                sw.setOnClickListener(v -> {
                    prefs.edit().putString(AlertColors.PREF, key).apply();
                    render[0].run();
                    updateColorEnabled();
                });
                LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(m.dp(48), m.dp(48));
                if (i > 0) sp.leftMargin = m.dp(12);
                row.addView(sw, sp);
            }
            AlertColors ac = AlertColors.current(this, m);
            preview.setBackground(m.shape(ac.bg, 16));
            pTitle.setTextColor(ac.onBg);
            pBig.setTextColor(ac.onBg);
            pBtn.setTextColor(ac.onContainer);
            pBtn.setBackground(m.shape(ac.container, 100));
        };
        render[0].run();
    }

    /** Round color swatch; the selected one gets an outer ring and a check mark. */
    static class Swatch extends View {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final int fill, mark, ring;
        private final boolean selected;

        Swatch(android.content.Context c, int fill, int mark, int ring, boolean selected) {
            super(c);
            this.fill = fill; this.mark = mark; this.ring = ring; this.selected = selected;
            setClickable(true);
            setFocusable(true);
            setForeground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(0x33000000 | (ring & 0xFFFFFF)), null,
                    new android.graphics.drawable.ShapeDrawable(new android.graphics.drawable.shapes.OvalShape())));
        }

        @Override
        protected void onDraw(android.graphics.Canvas cv) {
            float w = getWidth(), cx = w / 2f, cy = getHeight() / 2f, r = w / 2f;
            float stroke = w * 0.06f;
            if (selected) {
                p.setStyle(android.graphics.Paint.Style.STROKE);
                p.setStrokeWidth(stroke);
                p.setColor(ring);
                cv.drawCircle(cx, cy, r - stroke / 2, p);
            }
            p.setStyle(android.graphics.Paint.Style.FILL);
            p.setColor(fill);
            cv.drawCircle(cx, cy, selected ? r - stroke * 2.2f : r, p);
            if (selected) { // check mark
                p.setStyle(android.graphics.Paint.Style.STROKE);
                p.setStrokeWidth(stroke * 1.2f);
                p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                p.setColor(mark);
                android.graphics.Path path = new android.graphics.Path();
                path.moveTo(cx - r * 0.30f, cy);
                path.lineTo(cx - r * 0.08f, cy + r * 0.22f);
                path.lineTo(cx + r * 0.32f, cy - r * 0.20f);
                cv.drawPath(path, p);
            }
        }
    }

    /** M3 list subheader: small primary-colored label above a group of settings. */
    private TextView sectionHeader(String text, int top) {
        TextView t = m.text(text, 14, "google-sans-text", 500, m.primary);
        t.setPadding(m.dp(20), top, 0, 0);
        return t;
    }

    private String duration(int sec) {
        return WatchService.countdownLabel(this, sec);
    }

    interface Label { String of(int v); }

    /**
     * One setting: headline, a sentence explaining the current choice, and a row of preset
     * chips. Picking a chip saves immediately and updates the explanation.
     */
    private void setting(LinearLayout parent, String title, String key, int def, int[] presets,
                         int min, int max, String unit, Label chipLabel, Label explain, int top,
                         String enableKey, String offText) {
        // headline, with an on/off switch on the right when the setting can be turned off
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(m.titleMedium(title, m.onSurface), new LinearLayout.LayoutParams(0, WRAP, 1));
        M3.Toggle sw = null;
        if (enableKey != null) {
            sw = m3Switch(prefs.getBoolean(enableKey, true));
            sw.setContentDescription(title);
            head.addView(sw);
        }
        parent.addView(head, lp(MATCH, WRAP, top));
        TextView desc = m.bodyMedium("", m.onSurfaceVariant);
        parent.addView(desc, lp(MATCH, WRAP, m.dp(4)));
        // Chips share the row equally, so long translations never get cut off.
        LinearLayout chips = new LinearLayout(this);
        chips.setBaselineAligned(false);
        parent.addView(chips, lp(MATCH, WRAP, m.dp(12)));
        // Manual entry: a text button under the chips; it turns into a highlighted
        // "Custom: 7%" button when the current value is not one of the presets.
        android.widget.Button manual = new android.widget.Button(this);
        manual.setAllCaps(false);
        manual.setStateListAnimator(null);
        manual.setTextSize(14);
        manual.setTypeface(M3.font("google-sans-text", 500));
        manual.setMinHeight(m.dp(40));
        manual.setMinimumHeight(m.dp(40));
        manual.setPadding(m.dp(12), 0, m.dp(16), 0);
        LinearLayout.LayoutParams mp = lp(WRAP, m.dp(40), m.dp(8));
        mp.leftMargin = -m.dp(4);
        parent.addView(manual, mp);

        Runnable[] render = new Runnable[1];
        render[0] = () -> {
            int cur = prefs.getInt(key, def);
            boolean on = enableKey == null || prefs.getBoolean(enableKey, true);
            desc.setText(on ? explain.of(cur) : offText);
            setEnabledDeep(chips, on);
            setEnabledDeep(manual, on);
            boolean custom = true;
            for (int pv : presets) if (pv == cur) custom = false;
            manual.setText(custom ? "✎  " + getString(R.string.custom_selected, chipLabel.of(cur))
                                  : "✎  " + getString(R.string.custom_enter));
            manual.setTextColor(custom ? m.onSecondaryContainer : m.primary);
            manual.setBackground(m.ripple(m.shape(custom ? m.secondaryContainer : Color.TRANSPARENT, 100),
                    m.primary, 100));
            chips.removeAllViews();
            java.util.TreeSet<Integer> values = new java.util.TreeSet<>();
            for (int v : presets) values.add(v);
            boolean first = true;
            for (int v : values) {
                TextView chip = m.filterChip(chipLabel.of(v), v == cur);
                chip.setPadding(m.dp(4), 0, m.dp(4), 0);
                chip.setSingleLine(false); // auto-size needs maxLines instead of singleLine
                chip.setMaxLines(1);
                chip.setAutoSizeTextTypeUniformWithConfiguration(10, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
                chip.setOnClickListener(x -> { prefs.edit().putInt(key, v).apply(); render[0].run(); });
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, m.dp(36), 1);
                if (!first) cp.leftMargin = m.dp(8);
                chips.addView(chip, cp);
                first = false;
            }
        };
        manual.setOnClickListener(v -> askValue(title, prefs.getInt(key, def), min, max, unit, val -> {
            prefs.edit().putInt(key, val).apply();
            render[0].run();
        }));
        if (sw != null) sw.setOnCheckedChangeListener((b, checked) -> {
            prefs.edit().putBoolean(enableKey, checked).apply();
            render[0].run();
            Monitor.check(this, true); // e.g. switching the warning on at 3% alerts right away
        });
        render[0].run();
    }

    private M3.Toggle m3Switch(boolean checked) {
        M3.Toggle sw = new M3.Toggle(this, m);
        sw.setChecked(checked);
        return sw;
    }

    /** Dims and disables a view and all its children (M3: 38% opacity for disabled content). */
    private static void setEnabledDeep(View v, boolean on) {
        v.setEnabled(on);
        v.setAlpha(on ? 1f : 0.38f);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                g.getChildAt(i).setEnabled(on);
                g.getChildAt(i).setClickable(on);
            }
        }
    }

    private static final String[] DELIVERY_KEYS = AlertModes.DELIVERIES;
    private static final int[] DELIVERY_NAMES = {R.string.delivery_notification, R.string.delivery_screen,
            R.string.delivery_both};
    private static final int[] DELIVERY_DESCS = {R.string.delivery_desc_notification,
            R.string.delivery_desc_screen, R.string.delivery_desc_both};

    /** How to alert: notification, full screen, or both. */
    private void deliverySetting(LinearLayout parent) {
        parent.addView(m.titleMedium(getString(R.string.delivery_title), m.onSurface), lp(MATCH, WRAP, m.dp(16)));
        TextView desc = m.bodyMedium("", m.onSurfaceVariant);
        parent.addView(desc, lp(MATCH, WRAP, m.dp(4)));
        LinearLayout chips = new LinearLayout(this);
        chips.setBaselineAligned(false);
        parent.addView(chips, lp(MATCH, WRAP, m.dp(12)));
        Runnable[] render = new Runnable[1];
        render[0] = () -> {
            String cur = AlertModes.delivery(this);
            chips.removeAllViews();
            for (int i = 0; i < DELIVERY_KEYS.length; i++) {
                String k = DELIVERY_KEYS[i];
                if (k.equals(cur)) desc.setText(DELIVERY_DESCS[i]);
                TextView chip = m.filterChip(getString(DELIVERY_NAMES[i]), k.equals(cur));
                chip.setPadding(m.dp(4), 0, m.dp(4), 0);
                chip.setSingleLine(false);
                chip.setMaxLines(1);
                chip.setAutoSizeTextTypeUniformWithConfiguration(10, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
                chip.setOnClickListener(x -> {
                    prefs.edit().putString(AlertModes.PREF_DELIVERY, k).apply();
                    render[0].run();
                    updateColorEnabled();
                });
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, m.dp(36), 1);
                if (i > 0) cp.leftMargin = m.dp(8);
                chips.addView(chip, cp);
            }
        };
        render[0].run();
    }

    private LinearLayout colorBox;

    /** The screen color only matters when the full-screen alert is used. */
    private void updateColorEnabled() {
        if (colorBox == null) return;
        boolean on = AlertModes.screen(this);
        colorBox.setAlpha(on ? 1f : 0.38f); // dim once, here; children only lose clickability
        setClickableDeep(colorBox, on);
    }

    private static void setClickableDeep(View v, boolean on) {
        if (v instanceof Swatch) { v.setClickable(on); v.setEnabled(on); }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) setClickableDeep(g.getChildAt(i), on);
        }
    }

    interface IntSink { void put(int v); }

    /** M3-style dialog with a number field; the value is clamped to [min, max]. */
    private void askValue(String title, int current, int min, int max, String unit, IntSink sink) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(m.dp(24), m.dp(8), m.dp(24), 0);
        EditText e = m.outlinedField(current);
        e.setSelectAllOnFocus(true);
        e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        box.addView(e, lp(MATCH, WRAP, 0));
        TextView help = m.bodyMedium(getString(R.string.custom_range, min, max) + " " + unit, m.onSurfaceVariant);
        help.setPadding(m.dp(16), 0, 0, 0);
        box.addView(help, lp(MATCH, WRAP, m.dp(6)));

        Runnable apply = () -> {
            try {
                int v = Integer.parseInt(e.getText().toString().trim());
                sink.put(Math.max(min, Math.min(max, v)));
            } catch (NumberFormatException ignored) {}
        };
        android.app.AlertDialog d = new android.app.AlertDialog.Builder(this, m.dark
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
                .setTitle(title)
                .setView(box)
                .setPositiveButton(android.R.string.ok, (di, w) -> apply.run())
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        e.setOnEditorActionListener((v, action, ev) -> { apply.run(); d.dismiss(); return true; });
        d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        d.show();
        e.requestFocus();
    }

    private View languageCard() {
        LinearLayout c = m.card(m.surfaceContainer);
        c.setPadding(m.dp(20), m.dp(8), m.dp(20), m.dp(8));
        String cur = Lang.current(this);
        // The phone's own language (not the app's per-app override).
        // LocaleManager.getSystemLocales() exists only since Android 13; before that the app has no
        // per-app locale from the system, so Resources.getSystem() already reports the phone language.
        java.util.Locale sys = android.os.Build.VERSION.SDK_INT >= 33
                ? getSystemService(android.app.LocaleManager.class).getSystemLocales().get(0)
                : android.content.res.Resources.getSystem().getConfiguration().getLocales().get(0);
        for (int i = 0; i < Lang.TAGS.length; i++) {
            String tag = Lang.TAGS[i];
            String headline, supporting;
            if (i == 0) {
                // Written in the phone's language, not the app's: it describes the system choice.
                // (Unsupported phone languages fall back to English via values/.)
                android.content.res.Configuration sc = new android.content.res.Configuration(getResources().getConfiguration());
                sc.setLocales(new android.os.LocaleList(sys));
                headline = createConfigurationContext(sc).getString(R.string.language_system);
                supporting = cap(sys.getDisplayLanguage(sys));     // e.g. "English", "Čeština"
            } else {
                headline = Lang.NATIVE_NAMES[i]; // native name only, no translation underneath
                supporting = null;
            }
            LinearLayout.LayoutParams p = lp(MATCH, WRAP, 0);
            p.leftMargin = -m.dp(12);
            p.rightMargin = -m.dp(12);
            c.addView(langOption(tag, headline, supporting, cur), p);
        }
        return c;
    }

    private static String cap(String s) {
        return s == null || s.isEmpty() ? s : s.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + s.substring(1);
    }

    /** M3 list item with a leading radio: headline + optional supporting text, 56dp min. */
    private View langOption(String tag, String headline, String supporting, String cur) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(m.dp(56));
        row.setPadding(m.dp(12), m.dp(8), m.dp(12), m.dp(8));
        row.setBackground(m.ripple(m.shape(Color.TRANSPARENT, 16), m.onSurface, 16));
        M3.Radio radio = new M3.Radio(this, m.primary, m.onSurfaceVariant, tag.equals(cur));
        row.addView(radio, new LinearLayout.LayoutParams(m.dp(20), m.dp(20)));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(m.dp(16), 0, 0, 0);
        texts.addView(m.bodyLarge(headline, m.onSurface));
        if (supporting != null) texts.addView(m.bodyMedium(supporting, m.onSurfaceVariant), lp(WRAP, WRAP, m.dp(2)));
        row.addView(texts, new LinearLayout.LayoutParams(0, WRAP, 1));
        row.setOnClickListener(v -> { if (!tag.equals(Lang.current(this))) Lang.set(this, tag); });
        return row;
    }
}
