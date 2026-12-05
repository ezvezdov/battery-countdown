package dev.lowbattery.countdown;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Tiny Material 3 toolkit without AndroidX: dynamic (wallpaper) color roles,
 * the M3 type scale in Google Sans, and M3 shaped components (buttons, cards, fields, progress).
 */
public final class M3 {
    final Context c;
    final boolean dark;
    final float density;

    int primary, onPrimary, primaryContainer, onPrimaryContainer;
    int secondaryContainer, onSecondaryContainer;
    int surface, surfaceContainerLow, surfaceContainer, surfaceContainerHigh, surfaceContainerHighest;
    int onSurface, onSurfaceVariant, outline, outlineVariant, error;

    M3(Context c) {
        this.c = c;
        density = c.getResources().getDisplayMetrics().density;
        dark = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        if (Build.VERSION.SDK_INT >= 34) loadDynamic();
        else if (Build.VERSION.SDK_INT >= 31) loadTonal();
        else loadBaseline();
    }

    private int col(int id) { return c.getColor(id); }

    private void loadDynamic() {
        if (dark) {
            primary = col(android.R.color.system_primary_dark);
            onPrimary = col(android.R.color.system_on_primary_dark);
            primaryContainer = col(android.R.color.system_primary_container_dark);
            onPrimaryContainer = col(android.R.color.system_on_primary_container_dark);
            secondaryContainer = col(android.R.color.system_secondary_container_dark);
            onSecondaryContainer = col(android.R.color.system_on_secondary_container_dark);
            surface = col(android.R.color.system_surface_dark);
            surfaceContainerLow = col(android.R.color.system_surface_container_low_dark);
            surfaceContainer = col(android.R.color.system_surface_container_dark);
            surfaceContainerHigh = col(android.R.color.system_surface_container_high_dark);
            surfaceContainerHighest = col(android.R.color.system_surface_container_highest_dark);
            onSurface = col(android.R.color.system_on_surface_dark);
            onSurfaceVariant = col(android.R.color.system_on_surface_variant_dark);
            outline = col(android.R.color.system_outline_dark);
            outlineVariant = col(android.R.color.system_outline_variant_dark);
            error = col(android.R.color.system_error_dark);
        } else {
            primary = col(android.R.color.system_primary_light);
            onPrimary = col(android.R.color.system_on_primary_light);
            primaryContainer = col(android.R.color.system_primary_container_light);
            onPrimaryContainer = col(android.R.color.system_on_primary_container_light);
            secondaryContainer = col(android.R.color.system_secondary_container_light);
            onSecondaryContainer = col(android.R.color.system_on_secondary_container_light);
            surface = col(android.R.color.system_surface_light);
            surfaceContainerLow = col(android.R.color.system_surface_container_low_light);
            surfaceContainer = col(android.R.color.system_surface_container_light);
            surfaceContainerHigh = col(android.R.color.system_surface_container_high_light);
            surfaceContainerHighest = col(android.R.color.system_surface_container_highest_light);
            onSurface = col(android.R.color.system_on_surface_light);
            onSurfaceVariant = col(android.R.color.system_on_surface_variant_light);
            outline = col(android.R.color.system_outline_light);
            outlineVariant = col(android.R.color.system_outline_variant_light);
            error = col(android.R.color.system_error_light);
        }
    }

    /**
     * Android 12-13: Material You exists, but only as raw tonal palettes (system_accent1_*, ...),
     * not as M3 color roles. Map the palettes to roles using the M3 tone table.
     */
    private void loadTonal() {
        if (dark) {
            primary = col(android.R.color.system_accent1_200);            // tone 80
            onPrimary = col(android.R.color.system_accent1_800);          // tone 20
            primaryContainer = col(android.R.color.system_accent1_700);   // tone 30
            onPrimaryContainer = col(android.R.color.system_accent1_100); // tone 90
            secondaryContainer = col(android.R.color.system_accent2_700);
            onSecondaryContainer = col(android.R.color.system_accent2_100);
            surface = col(android.R.color.system_neutral1_900);
            surfaceContainerLow = col(android.R.color.system_neutral1_900);
            surfaceContainer = col(android.R.color.system_neutral1_800);
            surfaceContainerHigh = col(android.R.color.system_neutral1_800);
            surfaceContainerHighest = col(android.R.color.system_neutral1_700);
            onSurface = col(android.R.color.system_neutral1_100);
            onSurfaceVariant = col(android.R.color.system_neutral2_200);
            outline = col(android.R.color.system_neutral2_400);
            outlineVariant = col(android.R.color.system_neutral2_700);
            error = 0xFFF2B8B5;
        } else {
            primary = col(android.R.color.system_accent1_600);            // tone 40
            onPrimary = col(android.R.color.system_accent1_0);            // tone 100
            primaryContainer = col(android.R.color.system_accent1_100);   // tone 90
            onPrimaryContainer = col(android.R.color.system_accent1_900); // tone 10
            secondaryContainer = col(android.R.color.system_accent2_100);
            onSecondaryContainer = col(android.R.color.system_accent2_900);
            surface = col(android.R.color.system_neutral1_10);
            surfaceContainerLow = col(android.R.color.system_neutral1_50);
            surfaceContainer = col(android.R.color.system_neutral1_50);
            surfaceContainerHigh = col(android.R.color.system_neutral1_100);
            surfaceContainerHighest = col(android.R.color.system_neutral1_100);
            onSurface = col(android.R.color.system_neutral1_900);
            onSurfaceVariant = col(android.R.color.system_neutral2_700);
            outline = col(android.R.color.system_neutral2_500);
            outlineVariant = col(android.R.color.system_neutral2_200);
            error = 0xFFB3261E;
        }
    }

    /** M3 baseline (purple) scheme for Android < 12. */
    private void loadBaseline() {
        if (dark) {
            primary = 0xFFD0BCFF; onPrimary = 0xFF381E72;
            primaryContainer = 0xFF4F378B; onPrimaryContainer = 0xFFEADDFF;
            secondaryContainer = 0xFF4A4458; onSecondaryContainer = 0xFFE8DEF8;
            surface = 0xFF141218; surfaceContainerLow = 0xFF1D1B20; surfaceContainer = 0xFF211F26;
            surfaceContainerHigh = 0xFF2B2930; surfaceContainerHighest = 0xFF36343B;
            onSurface = 0xFFE6E0E9; onSurfaceVariant = 0xFFCAC4D0;
            outline = 0xFF938F99; outlineVariant = 0xFF49454F; error = 0xFFF2B8B5;
        } else {
            primary = 0xFF6750A4; onPrimary = 0xFFFFFFFF;
            primaryContainer = 0xFFEADDFF; onPrimaryContainer = 0xFF21005D;
            secondaryContainer = 0xFFE8DEF8; onSecondaryContainer = 0xFF1D192B;
            surface = 0xFFFEF7FF; surfaceContainerLow = 0xFFF7F2FA; surfaceContainer = 0xFFF3EDF7;
            surfaceContainerHigh = 0xFFECE6F0; surfaceContainerHighest = 0xFFE6E0E9;
            onSurface = 0xFF1D1B20; onSurfaceVariant = 0xFF49454F;
            outline = 0xFF79747E; outlineVariant = 0xFFCAC4D0; error = 0xFFB3261E;
        }
    }

    int dp(float v) { return Math.round(v * density); }

    // ---------------------------------------------------------------- typography

    static Typeface font(String family, int weight) {
        return Typeface.create(Typeface.create(family, Typeface.NORMAL), weight, false);
    }

    TextView text(CharSequence s, float sp, String family, int weight, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTypeface(font(family, weight));
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        return t;
    }

    TextView displayLarge(CharSequence s, int color) { return text(s, 57, "google-sans", 400, color); }
    TextView headlineMedium(CharSequence s, int color) { return text(s, 28, "google-sans", 400, color); }
    TextView titleLarge(CharSequence s, int color) { return text(s, 22, "google-sans", 400, color); }
    TextView titleMedium(CharSequence s, int color) { return text(s, 16, "google-sans-text", 500, color); }
    TextView bodyLarge(CharSequence s, int color) {
        TextView t = text(s, 16, "google-sans-text", 400, color);
        t.setLineSpacing(0, 1.25f);
        return t;
    }
    TextView bodyMedium(CharSequence s, int color) {
        TextView t = text(s, 14, "google-sans-text", 400, color);
        t.setLineSpacing(0, 1.3f);
        return t;
    }
    TextView labelLarge(CharSequence s, int color) { return text(s, 14, "google-sans-text", 500, color); }

    // ---------------------------------------------------------------- shapes

    GradientDrawable shape(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    Drawable ripple(Drawable content, int contentColor, float radiusDp) {
        int rippleColor = (contentColor & 0x00FFFFFF) | 0x29000000; // ~16% pressed state layer
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, shape(Color.WHITE, radiusDp));
    }

    // ---------------------------------------------------------------- components

    private Button baseButton(String label, int container, int content, int strokeColor) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTypeface(font("google-sans-text", 500));
        b.setTextColor(content);
        b.setStateListAnimator(null);
        b.setElevation(0);
        b.setMinHeight(dp(48));
        b.setMinimumHeight(dp(48));
        b.setPadding(dp(24), 0, dp(24), 0);
        GradientDrawable bg = shape(container, 100);
        if (strokeColor != 0) bg.setStroke(dp(1), strokeColor);
        b.setBackground(ripple(bg, content, 100));
        return b;
    }

    Button filledButton(String label) { return baseButton(label, primary, onPrimary, 0); }
    Button tonalButton(String label) { return baseButton(label, secondaryContainer, onSecondaryContainer, 0); }
    Button outlinedButton(String label) { return baseButton(label, Color.TRANSPARENT, primary, outlineVariant); }

    /** M3 filled card. */
    LinearLayout card(int color) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(shape(color, 24));
        l.setPadding(dp(20), dp(20), dp(20), dp(20));
        return l;
    }

    /** M3 outlined text field: rounded 4dp outline, 2dp primary when focused, floating-style label above. */
    EditText outlinedField(int value) {
        EditText e = new EditText(c);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setText(String.valueOf(value));
        e.setTextSize(16);
        e.setTypeface(font("google-sans-text", 400));
        e.setTextColor(onSurface);
        e.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable normal = new GradientDrawable();
        normal.setCornerRadius(dp(4));
        normal.setStroke(dp(1), outline);
        GradientDrawable focused = new GradientDrawable();
        focused.setCornerRadius(dp(4));
        focused.setStroke(dp(2), primary);
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, focused);
        s.addState(new int[]{}, normal);
        e.setBackground(s);
        GradientDrawable cursor = shape(primary, 1);
        cursor.setSize(dp(2), dp(20));
        e.setTextCursorDrawable(cursor);
        return e;
    }

    /** M3 filled card with a title (and optional supporting text). */
    LinearLayout sectionCard(String title, String subtitle) {
        LinearLayout c = card(surfaceContainer);
        c.addView(titleMedium(title, onSurface));
        if (subtitle != null) c.addView(bodyMedium(subtitle, onSurfaceVariant), lp(MATCH, WRAP, dp(4)));
        return c;
    }

    /** M3 filter chip: 32dp tall, 8dp corners; selected = secondary container with a check mark. */
    TextView filterChip(String label, boolean selected) {
        TextView t = text((selected ? "✓  " : "") + label, 14, "google-sans-text", 500,
                selected ? onSecondaryContainer : onSurfaceVariant);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setPadding(dp(selected ? 12 : 16), 0, dp(16), 0);
        t.setMinHeight(dp(32));
        GradientDrawable bg = shape(selected ? secondaryContainer : Color.TRANSPARENT, 8);
        if (!selected) bg.setStroke(dp(1), outlineVariant);
        t.setBackground(ripple(bg, onSurface, 8));
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    /** M3 divider: 1dp outline-variant line. */
    View divider() {
        View v = new View(c);
        v.setBackgroundColor(outlineVariant);
        v.setLayoutParams(new LinearLayout.LayoutParams(MATCH, Math.max(1, dp(1))));
        return v;
    }

    /** M3 standard icon button: 48dp touch target, 24dp icon, circular state layer. */
    android.widget.ImageButton iconButton(int drawableRes, String description) {
        android.widget.ImageButton b = new android.widget.ImageButton(c);
        b.setImageResource(drawableRes);
        b.setImageTintList(ColorStateList.valueOf(onSurfaceVariant));
        b.setContentDescription(description);
        b.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        b.setBackground(new RippleDrawable(
                ColorStateList.valueOf((onSurface & 0x00FFFFFF) | 0x1F000000), null, shape(Color.WHITE, 100)));
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        return b;
    }

    /**
     * Edge-to-edge scrolling screen: content scrolls behind the transparent gesture bar
     * (no band at the bottom) and under a surface-colored scrim at the status bar.
     * Calls setContentView and returns the vertical container to fill.
     */
    LinearLayout setupScreen(android.app.Activity a) {
        android.view.Window w = a.getWindow();
        w.getDecorView().setBackgroundColor(surface);
        w.setNavigationBarContrastEnforced(false);
        // Android 15+ is edge-to-edge by default; older versions need it requested explicitly,
        // otherwise the insets listener below never runs and the content loses its margins.
        w.setDecorFitsSystemWindows(false);
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        int light = dark ? 0 : android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        w.getInsetsController().setSystemBarsAppearance(light,
                android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);

        android.widget.FrameLayout frame = new android.widget.FrameLayout(a);
        frame.setBackgroundColor(surface);
        android.widget.ScrollView sv = new android.widget.ScrollView(a);
        sv.setClipToPadding(false);
        sv.setVerticalScrollBarEnabled(false); // no scrollbar flash when a screen opens
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        sv.addView(root);
        View scrim = new View(a);
        scrim.setBackgroundColor(surface);
        frame.addView(sv, new android.widget.FrameLayout.LayoutParams(MATCH, MATCH));
        frame.addView(scrim, new android.widget.FrameLayout.LayoutParams(MATCH, 0));
        int side = dp(16);
        frame.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets i = insets.getInsets(
                    android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.ime());
            sv.setPadding(side, i.top, side, i.bottom + side);
            scrim.getLayoutParams().height = i.top;
            scrim.requestLayout();
            return android.view.WindowInsets.CONSUMED;
        });
        a.setContentView(frame);
        return root;
    }

    static LinearLayout.LayoutParams lp(int w, int h, int topMargin) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = topMargin;
        return p;
    }

    static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    /** M3 linear progress indicator (rounded track, gap between active and track, stop dot). */
    static class Progress extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float value = 0;
        int active, track;
        private final float h, gap;

        Progress(Context c, int active, int track, float heightPx) {
            super(c);
            this.active = active;
            this.track = track;
            this.h = heightPx;
            this.gap = heightPx;
        }

        void set(float v) {
            v = Math.max(0, Math.min(1, v));
            if (v != value) { value = v; invalidate(); }
        }

        @Override
        protected void onMeasure(int w, int hs) {
            setMeasuredDimension(MeasureSpec.getSize(w), (int) Math.ceil(h));
        }

        @Override
        protected void onDraw(Canvas cv) {
            float w = getWidth(), r = h / 2;
            float x = w * value;
            if (value > 0) {
                p.setColor(active);
                cv.drawRoundRect(new RectF(0, 0, Math.max(x, h), h), r, r, p);
            }
            float trackStart = value > 0 ? Math.max(x, h) + gap : 0;
            if (trackStart < w) {
                p.setColor(track);
                cv.drawRoundRect(new RectF(trackStart, 0, w, h), r, r, p);
                p.setColor(active); // stop indicator
                cv.drawCircle(w - r, r, r / 2, p);
            }
        }
    }

    /** Simple battery glyph (outline + fill level), drawn so we need no icon resources. */
    static class BatteryIcon extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float level = 0.05f;
        private final int color;

        BatteryIcon(Context c, int color) {
            super(c);
            this.color = color;
        }

        void setLevel(float l) { level = Math.max(0, Math.min(1, l)); invalidate(); }

        @Override
        protected void onDraw(Canvas cv) {
            float w = getWidth(), hgt = getHeight();
            float bodyW = w * 0.48f, bodyH = hgt * 0.78f;
            float left = (w - bodyW) / 2, top = hgt * 0.14f;
            float stroke = w * 0.06f, r = w * 0.09f;
            p.setColor(color);
            // terminal
            float tw = bodyW * 0.4f;
            cv.drawRoundRect(new RectF((w - tw) / 2, top - hgt * 0.07f, (w + tw) / 2, top + r), r / 2, r / 2, p);
            // body outline
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(stroke);
            cv.drawRoundRect(new RectF(left, top, left + bodyW, top + bodyH), r, r, p);
            // fill
            p.setStyle(Paint.Style.FILL);
            float inset = stroke * 1.6f;
            float innerH = bodyH - 2 * inset;
            float fillH = Math.max(innerH * 0.08f, innerH * level);
            cv.drawRoundRect(new RectF(left + inset, top + bodyH - inset - fillH,
                    left + bodyW - inset, top + bodyH - inset), r / 3, r / 3, p);
        }
    }

    /**
     * M3 switch: 52x32dp track; on = primary track with a 24dp onPrimary thumb on the right,
     * off = outlined track with a 16dp outline-colored thumb on the left. A CompoundButton, so
     * checked state, click toggling and accessibility ("Switch") come for free.
     */
    static class Toggle extends android.widget.CompoundButton {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final M3 m;

        Toggle(Context c, M3 m) {
            super(c);
            this.m = m;
            setButtonDrawable(null);
            setBackground(null);
            setClickable(true);  // not clickable by default when created without a style
            setFocusable(true);
            setMinimumWidth(m.dp(52 + 8));
            setMinimumHeight(m.dp(48));
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension(m.dp(52 + 8), m.dp(48));
        }

        @Override
        public CharSequence getAccessibilityClassName() {
            return android.widget.Switch.class.getName();
        }

        @Override
        public void setChecked(boolean checked) {
            super.setChecked(checked);
            invalidate(); // drawn in onDraw, not by a state-list drawable
        }

        @Override
        protected void onDraw(Canvas cv) {
            float tw = m.dp(52), th = m.dp(32);
            float left = getWidth() - tw - m.dp(4), top = (getHeight() - th) / 2f, r = th / 2f;
            RectF track = new RectF(left, top, left + tw, top + th);
            boolean on = isChecked();
            float alpha = isEnabled() ? 1f : 0.38f;
            p.setAlpha(255);
            if (on) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(m.primary);
                p.setAlpha((int) (255 * alpha));
                cv.drawRoundRect(track, r, r, p);
                p.setColor(m.onPrimary);
                p.setAlpha((int) (255 * alpha));
                cv.drawCircle(track.right - r, track.centerY(), m.dp(12), p);
            } else {
                p.setStyle(Paint.Style.FILL);
                p.setColor(m.surfaceContainerHighest);
                p.setAlpha((int) (255 * alpha));
                cv.drawRoundRect(track, r, r, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(m.dp(2));
                p.setColor(m.outline);
                p.setAlpha((int) (255 * alpha));
                RectF inner = new RectF(track.left + m.dp(1), track.top + m.dp(1), track.right - m.dp(1), track.bottom - m.dp(1));
                cv.drawRoundRect(inner, r - m.dp(1), r - m.dp(1), p);
                p.setStyle(Paint.Style.FILL);
                cv.drawCircle(track.left + r, track.centerY(), m.dp(8), p);
            }
        }
    }

    /** M3 radio button glyph: 2dp ring, filled 10dp dot when selected. */
    static class Radio extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int on, off;
        private final boolean checked;

        Radio(Context c, int on, int off, boolean checked) {
            super(c);
            this.on = on;
            this.off = off;
            this.checked = checked;
        }

        @Override
        protected void onDraw(Canvas cv) {
            float s = Math.min(getWidth(), getHeight()), cx = getWidth() / 2f, cy = getHeight() / 2f;
            float stroke = s * 0.1f;
            p.setColor(checked ? on : off);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(stroke);
            cv.drawCircle(cx, cy, s / 2 - stroke / 2, p);
            if (checked) {
                p.setStyle(Paint.Style.FILL);
                cv.drawCircle(cx, cy, s * 0.25f, p);
            }
        }
    }

    static View space(Context c, int heightPx) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, heightPx));
        return v;
    }

    static void center(TextView t) { t.setGravity(Gravity.CENTER_HORIZONTAL); }
}
