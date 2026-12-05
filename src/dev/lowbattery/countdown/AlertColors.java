package dev.lowbattery.countdown;

import android.content.Context;
import android.graphics.Color;

/**
 * Color schemes for the full-screen alert. Each one is a complete, contrast-checked set:
 * background, text on it, the progress track, and the M3 filled "Close" button.
 */
final class AlertColors {
    static final String PREF = "alertColor";
    static final String[] KEYS = {"red", "orange", "yellow", "accent"};
    static final String DEFAULT = "red";

    final int bg, onBg, onBgVariant, track, subtle, outline, container, onContainer;
    /** True when the background is light, so system bar icons must be dark. */
    final boolean lightBg;

    private AlertColors(int bg, int onBg, int container, int onContainer) {
        this.bg = bg;
        this.onBg = onBg;
        this.container = container;
        this.onContainer = onContainer;
        int rgb = onBg & 0x00FFFFFF;
        onBgVariant = 0xD9000000 | rgb; // 85%
        track = 0x40000000 | rgb;       // 25%
        subtle = 0x26000000 | rgb;      // 15%, icon circle
        outline = 0x99000000 | rgb;     // 60%, "Test" chip
        lightBg = luminance(bg) > 0.5;
    }

    static String key(Context c) {
        return c.getSharedPreferences(WatchService.PREFS, Context.MODE_PRIVATE).getString(PREF, DEFAULT);
    }

    static AlertColors current(Context c, M3 m) {
        return of(key(c), m);
    }

    static AlertColors of(String key, M3 m) {
        switch (key) {
            case "orange": // M3 orange tones: 35 / 100, container 90 / 10
                return new AlertColors(0xFFA33E00, Color.WHITE, 0xFFFFDBCB, 0xFF351000);
            case "yellow": // light yellow (tone 85) needs dark text; dark button for contrast
                return new AlertColors(0xFFF5C518, 0xFF231B00, 0xFF3B2F00, 0xFFFFE086);
            case "accent": // Material You: primary + container from the wallpaper palette
                return new AlertColors(m.primary, m.onPrimary, m.primaryContainer, m.onPrimaryContainer);
            default:       // the original red
                return new AlertColors(Color.rgb(150, 0, 0), Color.WHITE, 0xFFFFDAD6, 0xFF410002);
        }
    }

    private static double luminance(int c) {
        return (0.2126 * Color.red(c) + 0.7152 * Color.green(c) + 0.0722 * Color.blue(c)) / 255.0;
    }
}
