package dev.lowbattery.countdown

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Build
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Button
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Tiny Material 3 toolkit without AndroidX: dynamic (wallpaper) color roles,
 * the M3 type scale in Google Sans, and M3 shaped components (buttons, cards, fields, progress).
 */
class M3(@JvmField val c: Context) {
    @JvmField val density: Float = c.resources.displayMetrics.density
    @JvmField val dark: Boolean = (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    @JvmField var primary = 0
    @JvmField var onPrimary = 0
    @JvmField var primaryContainer = 0
    @JvmField var onPrimaryContainer = 0
    @JvmField var secondaryContainer = 0
    @JvmField var onSecondaryContainer = 0
    @JvmField var surface = 0
    @JvmField var surfaceContainerLow = 0
    @JvmField var surfaceContainer = 0
    @JvmField var surfaceContainerHigh = 0
    @JvmField var surfaceContainerHighest = 0
    @JvmField var onSurface = 0
    @JvmField var onSurfaceVariant = 0
    @JvmField var outline = 0
    @JvmField var outlineVariant = 0
    @JvmField var error = 0

    init {
        when {
            Build.VERSION.SDK_INT >= 34 -> loadDynamic()
            Build.VERSION.SDK_INT >= 31 -> loadTonal()
            else -> loadBaseline()
        }
    }

    private fun col(id: Int) = c.getColor(id)

    private fun loadDynamic() {
        if (dark) {
            primary = col(android.R.color.system_primary_dark)
            onPrimary = col(android.R.color.system_on_primary_dark)
            primaryContainer = col(android.R.color.system_primary_container_dark)
            onPrimaryContainer = col(android.R.color.system_on_primary_container_dark)
            secondaryContainer = col(android.R.color.system_secondary_container_dark)
            onSecondaryContainer = col(android.R.color.system_on_secondary_container_dark)
            surface = col(android.R.color.system_surface_dark)
            surfaceContainerLow = col(android.R.color.system_surface_container_low_dark)
            surfaceContainer = col(android.R.color.system_surface_container_dark)
            surfaceContainerHigh = col(android.R.color.system_surface_container_high_dark)
            surfaceContainerHighest = col(android.R.color.system_surface_container_highest_dark)
            onSurface = col(android.R.color.system_on_surface_dark)
            onSurfaceVariant = col(android.R.color.system_on_surface_variant_dark)
            outline = col(android.R.color.system_outline_dark)
            outlineVariant = col(android.R.color.system_outline_variant_dark)
            error = col(android.R.color.system_error_dark)
        } else {
            primary = col(android.R.color.system_primary_light)
            onPrimary = col(android.R.color.system_on_primary_light)
            primaryContainer = col(android.R.color.system_primary_container_light)
            onPrimaryContainer = col(android.R.color.system_on_primary_container_light)
            secondaryContainer = col(android.R.color.system_secondary_container_light)
            onSecondaryContainer = col(android.R.color.system_on_secondary_container_light)
            surface = col(android.R.color.system_surface_light)
            surfaceContainerLow = col(android.R.color.system_surface_container_low_light)
            surfaceContainer = col(android.R.color.system_surface_container_light)
            surfaceContainerHigh = col(android.R.color.system_surface_container_high_light)
            surfaceContainerHighest = col(android.R.color.system_surface_container_highest_light)
            onSurface = col(android.R.color.system_on_surface_light)
            onSurfaceVariant = col(android.R.color.system_on_surface_variant_light)
            outline = col(android.R.color.system_outline_light)
            outlineVariant = col(android.R.color.system_outline_variant_light)
            error = col(android.R.color.system_error_light)
        }
    }

    /**
     * Android 12-13: Material You exists, but only as raw tonal palettes (system_accent1_*, ...),
     * not as M3 color roles. Map the palettes to roles using the M3 tone table.
     */
    private fun loadTonal() {
        if (dark) {
            primary = col(android.R.color.system_accent1_200)            // tone 80
            onPrimary = col(android.R.color.system_accent1_800)          // tone 20
            primaryContainer = col(android.R.color.system_accent1_700)   // tone 30
            onPrimaryContainer = col(android.R.color.system_accent1_100) // tone 90
            secondaryContainer = col(android.R.color.system_accent2_700)
            onSecondaryContainer = col(android.R.color.system_accent2_100)
            surface = col(android.R.color.system_neutral1_900)
            surfaceContainerLow = col(android.R.color.system_neutral1_900)
            surfaceContainer = col(android.R.color.system_neutral1_800)
            surfaceContainerHigh = col(android.R.color.system_neutral1_800)
            surfaceContainerHighest = col(android.R.color.system_neutral1_700)
            onSurface = col(android.R.color.system_neutral1_100)
            onSurfaceVariant = col(android.R.color.system_neutral2_200)
            outline = col(android.R.color.system_neutral2_400)
            outlineVariant = col(android.R.color.system_neutral2_700)
            error = 0xFFF2B8B5.toInt()
        } else {
            primary = col(android.R.color.system_accent1_600)            // tone 40
            onPrimary = col(android.R.color.system_accent1_0)            // tone 100
            primaryContainer = col(android.R.color.system_accent1_100)   // tone 90
            onPrimaryContainer = col(android.R.color.system_accent1_900) // tone 10
            secondaryContainer = col(android.R.color.system_accent2_100)
            onSecondaryContainer = col(android.R.color.system_accent2_900)
            surface = col(android.R.color.system_neutral1_10)
            surfaceContainerLow = col(android.R.color.system_neutral1_50)
            surfaceContainer = col(android.R.color.system_neutral1_50)
            surfaceContainerHigh = col(android.R.color.system_neutral1_100)
            surfaceContainerHighest = col(android.R.color.system_neutral1_100)
            onSurface = col(android.R.color.system_neutral1_900)
            onSurfaceVariant = col(android.R.color.system_neutral2_700)
            outline = col(android.R.color.system_neutral2_500)
            outlineVariant = col(android.R.color.system_neutral2_200)
            error = 0xFFB3261E.toInt()
        }
    }

    /** M3 baseline (purple) scheme for Android < 12. */
    private fun loadBaseline() {
        if (dark) {
            primary = 0xFFD0BCFF.toInt(); onPrimary = 0xFF381E72.toInt()
            primaryContainer = 0xFF4F378B.toInt(); onPrimaryContainer = 0xFFEADDFF.toInt()
            secondaryContainer = 0xFF4A4458.toInt(); onSecondaryContainer = 0xFFE8DEF8.toInt()
            surface = 0xFF141218.toInt(); surfaceContainerLow = 0xFF1D1B20.toInt()
            surfaceContainer = 0xFF211F26.toInt(); surfaceContainerHigh = 0xFF2B2930.toInt()
            surfaceContainerHighest = 0xFF36343B.toInt()
            onSurface = 0xFFE6E0E9.toInt(); onSurfaceVariant = 0xFFCAC4D0.toInt()
            outline = 0xFF938F99.toInt(); outlineVariant = 0xFF49454F.toInt(); error = 0xFFF2B8B5.toInt()
        } else {
            primary = 0xFF6750A4.toInt(); onPrimary = 0xFFFFFFFF.toInt()
            primaryContainer = 0xFFEADDFF.toInt(); onPrimaryContainer = 0xFF21005D.toInt()
            secondaryContainer = 0xFFE8DEF8.toInt(); onSecondaryContainer = 0xFF1D192B.toInt()
            surface = 0xFFFEF7FF.toInt(); surfaceContainerLow = 0xFFF7F2FA.toInt()
            surfaceContainer = 0xFFF3EDF7.toInt(); surfaceContainerHigh = 0xFFECE6F0.toInt()
            surfaceContainerHighest = 0xFFE6E0E9.toInt()
            onSurface = 0xFF1D1B20.toInt(); onSurfaceVariant = 0xFF49454F.toInt()
            outline = 0xFF79747E.toInt(); outlineVariant = 0xFFCAC4D0.toInt(); error = 0xFFB3261E.toInt()
        }
    }

    fun dp(v: Float): Int = (v * density).roundToInt()
    fun dp(v: Int): Int = dp(v.toFloat())

    // ---------------------------------------------------------------- typography

    fun text(s: CharSequence?, sp: Float, family: String, weight: Int, color: Int) = TextView(c).apply {
        text = s
        textSize = sp
        typeface = font(family, weight)
        setTextColor(color)
        includeFontPadding = false
    }

    fun displayLarge(s: CharSequence?, color: Int) = text(s, 57f, "google-sans", 400, color)
    fun headlineMedium(s: CharSequence?, color: Int) = text(s, 28f, "google-sans", 400, color)
    fun titleLarge(s: CharSequence?, color: Int) = text(s, 22f, "google-sans", 400, color)
    fun titleMedium(s: CharSequence?, color: Int) = text(s, 16f, "google-sans-text", 500, color)
    fun bodyLarge(s: CharSequence?, color: Int) =
        text(s, 16f, "google-sans-text", 400, color).apply { setLineSpacing(0f, 1.25f) }
    fun bodyMedium(s: CharSequence?, color: Int) =
        text(s, 14f, "google-sans-text", 400, color).apply { setLineSpacing(0f, 1.3f) }
    fun labelLarge(s: CharSequence?, color: Int) = text(s, 14f, "google-sans-text", 500, color)

    // ---------------------------------------------------------------- shapes

    fun shape(color: Int, radiusDp: Float) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

    fun ripple(content: Drawable?, contentColor: Int, radiusDp: Float): Drawable {
        val rippleColor = (contentColor and 0x00FFFFFF) or 0x29000000 // ~16% pressed state layer
        return RippleDrawable(ColorStateList.valueOf(rippleColor), content, shape(Color.WHITE, radiusDp))
    }

    // ---------------------------------------------------------------- components

    private fun baseButton(label: String, container: Int, content: Int, strokeColor: Int) = Button(c).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        typeface = font("google-sans-text", 500)
        setTextColor(content)
        stateListAnimator = null
        elevation = 0f
        minHeight = dp(48)
        minimumHeight = dp(48)
        setPadding(dp(24), 0, dp(24), 0)
        val bg = shape(container, 100f)
        if (strokeColor != 0) bg.setStroke(dp(1), strokeColor)
        background = ripple(bg, content, 100f)
    }

    fun filledButton(label: String) = baseButton(label, primary, onPrimary, 0)
    fun tonalButton(label: String) = baseButton(label, secondaryContainer, onSecondaryContainer, 0)
    fun outlinedButton(label: String) = baseButton(label, Color.TRANSPARENT, primary, outlineVariant)

    /** M3 filled card. */
    fun card(color: Int) = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        background = shape(color, 24f)
        setPadding(dp(20), dp(20), dp(20), dp(20))
    }

    /** M3 outlined text field: rounded 4dp outline, 2dp primary when focused, floating-style label above. */
    fun outlinedField(value: Int) = EditText(c).apply {
        inputType = InputType.TYPE_CLASS_NUMBER
        setText(value.toString())
        textSize = 16f
        typeface = font("google-sans-text", 400)
        setTextColor(onSurface)
        setPadding(dp(16), dp(14), dp(16), dp(14))
        val normal = GradientDrawable().apply {
            cornerRadius = dp(4).toFloat()
            setStroke(dp(1), outline)
        }
        val focused = GradientDrawable().apply {
            cornerRadius = dp(4).toFloat()
            setStroke(dp(2), primary)
        }
        background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), focused)
            addState(intArrayOf(), normal)
        }
        textCursorDrawable = shape(primary, 1f).apply { setSize(dp(2), dp(20)) }
    }

    /** M3 filled card with a title (and optional supporting text). */
    fun sectionCard(title: String, subtitle: String?) = card(surfaceContainer).apply {
        addView(titleMedium(title, onSurface))
        if (subtitle != null) addView(bodyMedium(subtitle, onSurfaceVariant), lp(MATCH, WRAP, dp(4)))
    }

    /** M3 filter chip: 32dp tall, 8dp corners; selected = secondary container with a check mark. */
    fun filterChip(label: String, selected: Boolean) = text(
        (if (selected) "✓  " else "") + label, 14f, "google-sans-text", 500,
        if (selected) onSecondaryContainer else onSurfaceVariant
    ).apply {
        gravity = Gravity.CENTER
        isSingleLine = true
        setPadding(dp(if (selected) 12 else 16), 0, dp(16), 0)
        minHeight = dp(32)
        val bg = shape(if (selected) secondaryContainer else Color.TRANSPARENT, 8f)
        if (!selected) bg.setStroke(dp(1), outlineVariant)
        background = ripple(bg, onSurface, 8f)
        isClickable = true
        isFocusable = true
    }

    /** M3 divider: 1dp outline-variant line. */
    fun divider() = View(c).apply {
        setBackgroundColor(outlineVariant)
        layoutParams = LinearLayout.LayoutParams(MATCH, max(1, dp(1)))
    }

    /** M3 standard icon button: 48dp touch target, 24dp icon, circular state layer. */
    fun iconButton(drawableRes: Int, description: String) = ImageButton(c).apply {
        setImageResource(drawableRes)
        imageTintList = ColorStateList.valueOf(onSurfaceVariant)
        contentDescription = description
        scaleType = ImageView.ScaleType.CENTER
        background = RippleDrawable(
            ColorStateList.valueOf((onSurface and 0x00FFFFFF) or 0x1F000000), null, shape(Color.WHITE, 100f)
        )
        layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
    }

    /**
     * Edge-to-edge scrolling screen: content scrolls behind the transparent gesture bar
     * (no band at the bottom) and under a surface-colored scrim at the status bar.
     * Calls setContentView and returns the vertical container to fill.
     */
    fun setupScreen(a: Activity): LinearLayout {
        val w = a.window
        w.decorView.setBackgroundColor(surface)
        w.isNavigationBarContrastEnforced = false
        // Android 15+ is edge-to-edge by default; older versions need it requested explicitly,
        // otherwise the insets listener below never runs and the content loses its margins.
        w.setDecorFitsSystemWindows(false)
        @Suppress("DEPRECATION")
        w.statusBarColor = Color.TRANSPARENT
        @Suppress("DEPRECATION")
        w.navigationBarColor = Color.TRANSPARENT
        val lightBars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        w.insetsController?.setSystemBarsAppearance(if (dark) 0 else lightBars, lightBars)

        val frame = FrameLayout(a)
        frame.setBackgroundColor(surface)
        val sv = ScrollView(a)
        sv.clipToPadding = false
        sv.isVerticalScrollBarEnabled = false // no scrollbar flash when a screen opens
        val root = LinearLayout(a)
        root.orientation = LinearLayout.VERTICAL
        sv.addView(root)
        val scrim = View(a)
        scrim.setBackgroundColor(surface)
        frame.addView(sv, FrameLayout.LayoutParams(MATCH, MATCH))
        frame.addView(scrim, FrameLayout.LayoutParams(MATCH, 0))
        val side = dp(16)
        frame.setOnApplyWindowInsetsListener { _, insets ->
            val i = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
            sv.setPadding(side, i.top, side, i.bottom + side)
            scrim.layoutParams.height = i.top
            scrim.requestLayout()
            WindowInsets.CONSUMED
        }
        a.setContentView(frame)
        return root
    }

    /** M3 linear progress indicator (rounded track, gap between active and track, stop dot). */
    class Progress(c: Context, @JvmField var active: Int, @JvmField var track: Int, private val h: Float) : View(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val gap = h
        private var value = 0f

        fun set(v: Float) {
            val clamped = v.coerceIn(0f, 1f)
            if (clamped != value) {
                value = clamped
                invalidate()
            }
        }

        override fun onMeasure(w: Int, hs: Int) {
            setMeasuredDimension(MeasureSpec.getSize(w), ceil(h).toInt())
        }

        override fun onDraw(cv: Canvas) {
            val w = width.toFloat()
            val r = h / 2
            val x = w * value
            if (value > 0) {
                p.color = active
                cv.drawRoundRect(RectF(0f, 0f, max(x, h), h), r, r, p)
            }
            val trackStart = if (value > 0) max(x, h) + gap else 0f
            if (trackStart < w) {
                p.color = track
                cv.drawRoundRect(RectF(trackStart, 0f, w, h), r, r, p)
                p.color = active // stop indicator
                cv.drawCircle(w - r, r, r / 2, p)
            }
        }
    }

    /** Simple battery glyph (outline + fill level), drawn so we need no icon resources. */
    class BatteryIcon(c: Context, private val color: Int) : View(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private var level = 0.05f

        fun setLevel(l: Float) {
            level = l.coerceIn(0f, 1f)
            invalidate()
        }

        override fun onDraw(cv: Canvas) {
            val w = width.toFloat()
            val hgt = height.toFloat()
            val bodyW = w * 0.48f
            val bodyH = hgt * 0.78f
            val left = (w - bodyW) / 2
            val top = hgt * 0.14f
            val stroke = w * 0.06f
            val r = w * 0.09f
            p.color = color
            // terminal
            val tw = bodyW * 0.4f
            p.style = Paint.Style.FILL
            cv.drawRoundRect(RectF((w - tw) / 2, top - hgt * 0.07f, (w + tw) / 2, top + r), r / 2, r / 2, p)
            // body outline
            p.style = Paint.Style.STROKE
            p.strokeWidth = stroke
            cv.drawRoundRect(RectF(left, top, left + bodyW, top + bodyH), r, r, p)
            // fill
            p.style = Paint.Style.FILL
            val inset = stroke * 1.6f
            val innerH = bodyH - 2 * inset
            val fillH = max(innerH * 0.08f, innerH * level)
            cv.drawRoundRect(
                RectF(left + inset, top + bodyH - inset - fillH, left + bodyW - inset, top + bodyH - inset),
                r / 3, r / 3, p
            )
        }
    }

    /**
     * M3 switch: 52x32dp track; on = primary track with a 24dp onPrimary thumb on the right,
     * off = outlined track with a 16dp outline-colored thumb on the left. A CompoundButton, so
     * checked state, click toggling and accessibility ("Switch") come for free.
     */
    class Toggle(c: Context, private val m: M3) : CompoundButton(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)

        init {
            buttonDrawable = null
            background = null
            isClickable = true // not clickable by default when created without a style
            isFocusable = true
            minimumWidth = m.dp(52 + 8)
            minimumHeight = m.dp(48)
        }

        override fun onMeasure(w: Int, h: Int) {
            setMeasuredDimension(m.dp(52 + 8), m.dp(48))
        }

        override fun getAccessibilityClassName(): CharSequence = Switch::class.java.name

        override fun setChecked(checked: Boolean) {
            super.setChecked(checked)
            invalidate() // drawn in onDraw, not by a state-list drawable
        }

        override fun onDraw(cv: Canvas) {
            val tw = m.dp(52).toFloat()
            val th = m.dp(32).toFloat()
            val left = width - tw - m.dp(4)
            val top = (height - th) / 2f
            val r = th / 2f
            val track = RectF(left, top, left + tw, top + th)
            val alpha = ((if (isEnabled) 1f else 0.38f) * 255).toInt()
            p.style = Paint.Style.FILL
            if (isChecked) {
                p.color = m.primary
                p.alpha = alpha
                cv.drawRoundRect(track, r, r, p)
                p.color = m.onPrimary
                p.alpha = alpha
                cv.drawCircle(track.right - r, track.centerY(), m.dp(12).toFloat(), p)
            } else {
                p.color = m.surfaceContainerHighest
                p.alpha = alpha
                cv.drawRoundRect(track, r, r, p)
                p.style = Paint.Style.STROKE
                p.strokeWidth = m.dp(2).toFloat()
                p.color = m.outline
                p.alpha = alpha
                val d = m.dp(1).toFloat()
                cv.drawRoundRect(RectF(track.left + d, track.top + d, track.right - d, track.bottom - d), r - d, r - d, p)
                p.style = Paint.Style.FILL
                cv.drawCircle(track.left + r, track.centerY(), m.dp(8).toFloat(), p)
            }
        }
    }

    /** M3 radio button glyph: 2dp ring, filled 10dp dot when selected. */
    class Radio(c: Context, private val on: Int, private val off: Int, private val checked: Boolean) : View(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onDraw(cv: Canvas) {
            val s = min(width, height).toFloat()
            val cx = width / 2f
            val cy = height / 2f
            val stroke = s * 0.1f
            p.color = if (checked) on else off
            p.style = Paint.Style.STROKE
            p.strokeWidth = stroke
            cv.drawCircle(cx, cy, s / 2 - stroke / 2, p)
            if (checked) {
                p.style = Paint.Style.FILL
                cv.drawCircle(cx, cy, s * 0.25f, p)
            }
        }
    }

    companion object {
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

        @JvmStatic
        fun font(family: String, weight: Int): Typeface =
            Typeface.create(Typeface.create(family, Typeface.NORMAL), weight, false)

        @JvmStatic
        fun lp(w: Int, h: Int, topMargin: Int) = LinearLayout.LayoutParams(w, h).apply { this.topMargin = topMargin }

        @JvmStatic
        fun space(c: Context, heightPx: Int) = View(c).apply { layoutParams = LinearLayout.LayoutParams(1, heightPx) }

        @JvmStatic
        fun center(t: TextView) {
            t.gravity = Gravity.CENTER_HORIZONTAL
        }
    }
}
