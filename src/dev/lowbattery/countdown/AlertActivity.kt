package dev.lowbattery.countdown

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import dev.lowbattery.countdown.M3.Companion.MATCH
import dev.lowbattery.countdown.M3.Companion.WRAP
import dev.lowbattery.countdown.M3.Companion.lp
import kotlin.math.max

/**
 * Full-screen countdown screen in Material 3 style (red by default, the color is chosen in Settings).
 * Shows over the lock screen and turns the screen on.
 */
class AlertActivity : Activity() {
    private val h = Handler(Looper.getMainLooper())
    private lateinit var m: M3
    private lateinit var c: AlertColors
    private lateinit var chip: TextView
    private lateinit var title: TextView
    private lateinit var big: TextView
    private lateinit var sub: TextView
    private lateinit var bar: M3.Progress
    private lateinit var icon: M3.BatteryIcon

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        // No FLAG_KEEP_SCREEN_ON: the display is the biggest consumer, and keeping it on at 3%
        // would shorten exactly the time the alert is about. It times out as usual; the alert
        // stays in the notification and on the lock screen.
        m = M3(this)
        c = AlertColors.current(this, m)
        window.decorView.setBackgroundColor(c.bg)
        @Suppress("DEPRECATION") // still needed below Android 15
        window.setDecorFitsSystemWindows(false) // edge-to-edge on Android < 15 too (insets padding)
        @Suppress("DEPRECATION")
        window.navigationBarColor = Color.TRANSPARENT
        window.isNavigationBarContrastEnforced = false // no dark band behind 3-button nav

        val frame = FrameLayout(this)
        frame.setBackgroundColor(c.bg)
        // dark status/navigation bar icons on light backgrounds (yellow, light accent)
        val lightBars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        window.insetsController?.setSystemBarsAppearance(if (c.lightBg) lightBars else 0, lightBars)
        val side = m.dp(32)
        frame.setOnApplyWindowInsetsListener { v, insets ->
            val i = insets.getInsets(WindowInsets.Type.systemBars())
            v.setPadding(side, i.top + m.dp(24), side, i.bottom + m.dp(24))
            WindowInsets.CONSUMED
        }

        // --- centered content
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        // icon inside a tonal circle
        val iconBox = FrameLayout(this)
        iconBox.background = m.shape(c.subtle, 100f)
        icon = M3.BatteryIcon(this, c.onBg)
        iconBox.addView(icon, FrameLayout.LayoutParams(m.dp(56), m.dp(56), Gravity.CENTER))
        col.addView(iconBox, LinearLayout.LayoutParams(m.dp(96), m.dp(96)))

        chip = m.labelLarge(getString(R.string.alert_test), c.onBg).apply {
            background = GradientDrawable().apply {
                cornerRadius = m.dp(8).toFloat()
                setStroke(m.dp(1), c.outline)
            }
            setPadding(m.dp(16), m.dp(8), m.dp(16), m.dp(8))
        }
        col.addView(chip, lp(WRAP, WRAP, m.dp(20)))

        title = m.text("", 28f, "google-sans", 400, c.onBg).apply {
            M3.center(this)
            setLineSpacing(0f, 1.15f)
        }
        col.addView(title, lp(MATCH, WRAP, m.dp(24)))

        big = m.text("", 112f, "google-sans", 500, c.onBg).apply {
            fontFeatureSettings = "tnum"
            M3.center(this)
        }
        col.addView(big, lp(MATCH, WRAP, m.dp(12)))

        bar = M3.Progress(this, c.onBg, c.track, m.dp(8).toFloat())
        col.addView(bar, lp(MATCH, WRAP, m.dp(24)))

        sub = m.bodyLarge("", c.onBgVariant).apply {
            textSize = 18f
            M3.center(this)
        }
        col.addView(sub, lp(MATCH, WRAP, m.dp(28)))

        frame.addView(col, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER))

        // --- bottom button (M3 filled, large)
        val close = Button(this).apply {
            setText(R.string.alert_close)
            isAllCaps = false
            textSize = 16f
            typeface = M3.font("google-sans-text", 500)
            setTextColor(c.onContainer)
            stateListAnimator = null
            minHeight = m.dp(56)
            minimumHeight = m.dp(56)
            background = m.ripple(m.shape(c.container, 100f), c.onContainer, 100f)
            setOnClickListener { WatchService.instance?.hide() ?: finish() }
        }
        frame.addView(close, FrameLayout.LayoutParams(MATCH, m.dp(56), Gravity.BOTTOM))

        setContentView(frame)
    }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(Lang.wrap(base))
    }

    override fun onResume() {
        super.onResume()
        val first = current !== this
        current = this
        if (first) WatchService.instance?.onAlertScreenShown()
        h.post(refresh)
    }

    override fun onPause() {
        super.onPause()
        h.removeCallbacks(refresh)
    }

    override fun onDestroy() {
        if (current === this) current = null
        super.onDestroy()
    }

    private val refresh = object : Runnable {
        override fun run() {
            val s = WatchService.instance
            if (s == null || s.mode == WatchService.MODE_NONE) {
                finish()
                return
            }
            chip.visibility = if (s.testMode) View.VISIBLE else View.GONE
            icon.setLevel(if (s.level >= 0) s.level / 100f else 0.05f)
            if (s.mode == WatchService.MODE_COUNTDOWN) {
                title.setText(R.string.alert_countdown_title)
                big.text = if (s.displaySec <= 0) getString(R.string.alert_now) else WatchService.fmt(s.displaySec)
                bar.set((s.displaySec / max(1.0, s.countdownTotal)).toFloat())
                sub.setText(R.string.alert_charge)
            } else {
                title.setText(R.string.alert_low_title)
                big.text = "${s.level}%"
                bar.set(s.level / 100f)
                sub.setText(R.string.alert_charge) // no time estimate here: just the level
            }
            h.postDelayed(this, nextRefreshMs(s))
        }
    }

    /**
     * The countdown changes its number exactly when a second passes, in step with the system's
     * timers in the notification and the status bar chip (a fixed 250 ms poll could lag them).
     */
    private fun nextRefreshMs(s: WatchService): Long {
        if (s.mode != WatchService.MODE_COUNTDOWN) return 250
        val ms = (s.displaySec * 1000).toLong()
        if (ms <= 0) return 250
        val untilChange = ms % 1000
        return (if (untilChange == 0L) 1000 else untilChange) + 5
    }

    companion object {
        @Volatile var current: AlertActivity? = null
    }
}
