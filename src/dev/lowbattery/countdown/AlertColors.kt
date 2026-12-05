package dev.lowbattery.countdown

import android.content.Context
import android.graphics.Color

/**
 * Color schemes for the full-screen alert. Each one is a complete, contrast-checked set:
 * background, text on it, the progress track, and the M3 filled "Close" button.
 */
class AlertColors private constructor(
    @JvmField val bg: Int,
    @JvmField val onBg: Int,
    @JvmField val container: Int,
    @JvmField val onContainer: Int,
) {
    private val rgb = onBg and 0x00FFFFFF
    @JvmField val onBgVariant = 0xD9000000.toInt() or rgb // 85%
    @JvmField val track = 0x40000000 or rgb                // 25%
    @JvmField val subtle = 0x26000000 or rgb               // 15%, icon circle
    @JvmField val outline = 0x99000000.toInt() or rgb      // 60%, "Test" chip
    /** True when the background is light, so system bar icons must be dark. */
    @JvmField val lightBg = luminance(bg) > 0.5

    companion object {
        const val PREF = "alertColor"
        const val DEFAULT = "red"
        @JvmField val KEYS = arrayOf("red", "orange", "yellow", "accent")

        @JvmStatic
        fun key(c: Context): String =
            c.getSharedPreferences(WatchService.PREFS, Context.MODE_PRIVATE).getString(PREF, DEFAULT) ?: DEFAULT

        @JvmStatic
        fun current(c: Context, m: M3) = of(key(c), m)

        @JvmStatic
        fun of(key: String, m: M3) = when (key) {
            // M3 orange tones: 35 / 100, container 90 / 10
            "orange" -> AlertColors(0xFFA33E00.toInt(), Color.WHITE, 0xFFFFDBCB.toInt(), 0xFF351000.toInt())
            // light yellow (tone 85) needs dark text; dark button for contrast
            "yellow" -> AlertColors(0xFFF5C518.toInt(), 0xFF231B00.toInt(), 0xFF3B2F00.toInt(), 0xFFFFE086.toInt())
            // Material You: primary + container from the wallpaper palette
            "accent" -> AlertColors(m.primary, m.onPrimary, m.primaryContainer, m.onPrimaryContainer)
            // the original red
            else -> AlertColors(Color.rgb(150, 0, 0), Color.WHITE, 0xFFFFDAD6.toInt(), 0xFF410002.toInt())
        }

        private fun luminance(c: Int) =
            (0.2126 * Color.red(c) + 0.7152 * Color.green(c) + 0.0722 * Color.blue(c)) / 255.0
    }
}
