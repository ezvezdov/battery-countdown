package dev.lowbattery.countdown

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Build
import android.text.InputType
import android.text.TextUtils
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
class M3(val c: Context) {
    val density: Float = c.resources.displayMetrics.density
    val dark: Boolean = (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    var primary = 0
    var onPrimary = 0
    var primaryContainer = 0
    var onPrimaryContainer = 0
    var secondaryContainer = 0
    var onSecondaryContainer = 0
    var surface = 0
    var surfaceContainerLow = 0
    var surfaceContainer = 0
    var surfaceContainerHigh = 0
    var surfaceContainerHighest = 0
    /** Items of a Settings-style list sit on this, over a surfaceContainer background. */
    var surfaceBright = 0
    var onSurface = 0
    var onSurfaceVariant = 0
    var outline = 0
    var outlineVariant = 0
    var error = 0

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
            surfaceBright = col(android.R.color.system_surface_bright_dark)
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
            surfaceBright = col(android.R.color.system_surface_bright_light)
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
            surfaceBright = col(android.R.color.system_neutral1_700)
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
            surfaceBright = col(android.R.color.system_neutral1_10)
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
            surfaceBright = 0xFF3B383E.toInt()
            onSurface = 0xFFE6E0E9.toInt(); onSurfaceVariant = 0xFFCAC4D0.toInt()
            outline = 0xFF938F99.toInt(); outlineVariant = 0xFF49454F.toInt(); error = 0xFFF2B8B5.toInt()
        } else {
            primary = 0xFF6750A4.toInt(); onPrimary = 0xFFFFFFFF.toInt()
            primaryContainer = 0xFFEADDFF.toInt(); onPrimaryContainer = 0xFF21005D.toInt()
            secondaryContainer = 0xFFE8DEF8.toInt(); onSecondaryContainer = 0xFF1D192B.toInt()
            surface = 0xFFFEF7FF.toInt(); surfaceContainerLow = 0xFFF7F2FA.toInt()
            surfaceContainer = 0xFFF3EDF7.toInt(); surfaceContainerHigh = 0xFFECE6F0.toInt()
            surfaceContainerHighest = 0xFFE6E0E9.toInt()
            surfaceBright = 0xFFFEF7FF.toInt()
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

    /** M3 filter chip: 32dp tall, 8dp corners; selected = secondary container (with a check mark). */
    fun filterChip(label: CharSequence, selected: Boolean, check: Boolean = true) = text(
        if (selected && check) TextUtils.concat("✓  ", label) else label, 14f, "google-sans-text", 500,
        if (selected) onSecondaryContainer else onSurfaceVariant
    ).apply {
        gravity = Gravity.CENTER
        isSingleLine = true
        setPadding(dp(if (selected && check) 12 else 16), 0, dp(16), 0)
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
     * (no band at the bottom). Without [header], it scrolls under a scrim at the status bar;
     * with one, the header (e.g. [topBar]) stays pinned below the status bar, like in the
     * Settings app. Calls setContentView and returns the vertical container to fill.
     */
    fun setupScreen(a: Activity, background: Int = surface, header: View? = null): LinearLayout {
        val w = a.window
        w.decorView.setBackgroundColor(background)
        w.isNavigationBarContrastEnforced = false
        // Android 15+ is edge-to-edge by default; older versions need it requested explicitly,
        // otherwise the insets listener below never runs and the content loses its margins.
        @Suppress("DEPRECATION")
        w.setDecorFitsSystemWindows(false)
        @Suppress("DEPRECATION")
        w.statusBarColor = Color.TRANSPARENT
        @Suppress("DEPRECATION")
        w.navigationBarColor = Color.TRANSPARENT
        val lightBars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        w.insetsController?.setSystemBarsAppearance(if (dark) 0 else lightBars, lightBars)

        val frame = FrameLayout(a)
        frame.setBackgroundColor(background)
        val sv = ScrollView(a)
        sv.clipToPadding = false
        sv.isVerticalScrollBarEnabled = false // no scrollbar flash when a screen opens
        val root = LinearLayout(a)
        root.orientation = LinearLayout.VERTICAL
        sv.addView(root)
        val side = dp(16)
        if (header == null) {
            val scrim = View(a)
            scrim.setBackgroundColor(background)
            frame.addView(sv, FrameLayout.LayoutParams(MATCH, MATCH))
            frame.addView(scrim, FrameLayout.LayoutParams(MATCH, 0))
            frame.setOnApplyWindowInsetsListener { _, insets ->
                val i = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
                sv.setPadding(side, i.top, side, i.bottom + side)
                scrim.layoutParams.height = i.top
                scrim.requestLayout()
                WindowInsets.CONSUMED
            }
        } else {
            val col = LinearLayout(a)
            col.orientation = LinearLayout.VERTICAL
            col.addView(header, LinearLayout.LayoutParams(MATCH, WRAP))
            col.addView(sv, LinearLayout.LayoutParams(MATCH, 0, 1f))
            frame.addView(col, FrameLayout.LayoutParams(MATCH, MATCH))
            frame.setOnApplyWindowInsetsListener { _, insets ->
                val i = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
                col.setPadding(i.left, i.top, i.right, 0)
                sv.setPadding(side, 0, side, i.bottom + side)
                WindowInsets.CONSUMED
            }
        }
        a.setContentView(frame)
        return root
    }

    // ---------------------------------------------------------------- Settings-app style (Android 16+)

    /** Top app bar of the Settings app: round tonal back button and the page title. */
    fun topBar(a: Activity, title: String, backDescription: String): View {
        val bar = LinearLayout(a)
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.minimumHeight = dp(56)
        val back = ImageButton(a).apply {
            setImageResource(R.drawable.ic_arrow_back)
            imageTintList = ColorStateList.valueOf(onSurface)
            contentDescription = backDescription
            scaleType = ImageView.ScaleType.CENTER
            background = ripple(shape(surfaceContainerHighest, 100f), onSurface, 100f)
            setOnClickListener { a.finish() }
        }
        bar.addView(back, LinearLayout.LayoutParams(dp(40), dp(40)).apply { leftMargin = dp(24) })
        bar.addView(text(title, 22f, "google-sans", 400, onSurface), LinearLayout.LayoutParams(0, WRAP, 1f).apply {
            leftMargin = dp(20)
            rightMargin = dp(16)
        })
        return bar
    }

    /** Category title above a group: small primary-colored text. */
    fun groupHeader(text: String, top: Int) = text(text, 14f, "google-sans-text", 500, primary).apply {
        setPadding(dp(8), top, dp(8), dp(10))
    }

    /** One item's background in a group: 24dp corners at the group's ends, 4dp between items. */
    fun groupShape(color: Int, index: Int, count: Int): GradientDrawable {
        val outer = dp(24).toFloat()
        val inner = dp(4).toFloat()
        val t = if (index == 0) outer else inner
        val b = if (index == count - 1) outer else inner
        return GradientDrawable().apply {
            setColor(color)
            cornerRadii = floatArrayOf(t, t, t, t, b, b, b, b)
        }
    }

    /** Adds [items] as one group: each item its own rounded surface, 2dp apart. */
    fun addGroup(parent: LinearLayout, items: List<View>) {
        items.forEachIndexed { i, v ->
            v.background = groupShape(surfaceBright, i, items.size)
            v.clipToOutline = true // keeps ripples inside the rounded corners
            parent.addView(v, lp(MATCH, WRAP, if (i == 0) 0 else dp(2)))
        }
    }

    /** Pressed-state layer for a clickable area inside a group item (clipped by the item). */
    fun pressRipple(): Drawable =
        RippleDrawable(ColorStateList.valueOf((onSurface and 0x00FFFFFF) or 0x1F000000), null, ColorDrawable(Color.WHITE))

    /** A Settings list item: title (16sp) and optional summary (14sp), at least 72dp tall. */
    class Item(val row: LinearLayout, val text: LinearLayout, val title: TextView, val summary: TextView)

    fun listItem(title: String, summary: String? = null): Item {
        val row = LinearLayout(c)
        row.gravity = Gravity.CENTER_VERTICAL
        row.minimumHeight = dp(72)
        val texts = LinearLayout(c)
        texts.orientation = LinearLayout.VERTICAL
        texts.gravity = Gravity.CENTER_VERTICAL
        texts.minimumHeight = dp(72)
        texts.setPadding(dp(16), dp(16), dp(16), dp(16))
        // The font's natural line height, as in Settings (no extra spacing).
        val t = text(title, 16f, "google-sans-text", 400, onSurface)
        val s = text(summary, 14f, "google-sans-text", 400, onSurfaceVariant).apply {
            visibility = if (summary == null) View.GONE else View.VISIBLE
        }
        texts.addView(t)
        texts.addView(s, lp(MATCH, WRAP, dp(2)))
        row.addView(texts, LinearLayout.LayoutParams(0, WRAP, 1f))
        return Item(row, texts, t, s)
    }

    /** Vertical divider of a two-target item (between "open" and the switch). */
    fun targetDivider() = View(c).apply {
        setBackgroundColor(outline)
        layoutParams = LinearLayout.LayoutParams(max(1, dp(1)), dp(40))
    }

    /** M3 linear progress indicator (rounded track, gap between active and track, stop dot). */
    class Progress(c: Context, var active: Int, var track: Int, private val h: Float) : View(c) {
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
     * M3 Expressive switch, as in the Android 16+ Settings app: 52x32dp track, 24dp thumb with a
     * check mark when on (primary track) and a cross when off (outlined track); the thumb slides.
     * A CompoundButton, so checked state, click toggling and accessibility ("Switch") come for free.
     */
    class Toggle(c: Context, private val m: M3) : CompoundButton(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val argb = ArgbEvaluator()
        private val icon = Path()
        private var pos = 0f // 0 = off, 1 = on; animated in between
        private var anim: ValueAnimator? = null
        private var ready = false // setChecked also runs inside the super constructor

        init {
            buttonDrawable = null
            background = null
            isClickable = true // not clickable by default when created without a style
            isFocusable = true
            pos = if (isChecked) 1f else 0f
            ready = true
        }

        override fun onMeasure(w: Int, h: Int) {
            setMeasuredDimension(m.dp(12 + 52 + 16), m.dp(48)) // 16dp to the item's edge, as in Settings
        }

        override fun getAccessibilityClassName(): CharSequence = Switch::class.java.name

        override fun setChecked(checked: Boolean) {
            val changed = checked != isChecked
            super.setChecked(checked)
            if (!ready) return // called from the super constructor, before our fields exist
            val target = if (checked) 1f else 0f
            anim?.cancel()
            if (changed && isAttachedToWindow && isLaidOut) {
                anim = ValueAnimator.ofFloat(pos, target).apply {
                    duration = 200
                    addUpdateListener {
                        pos = it.animatedValue as Float
                        invalidate()
                    }
                    start()
                }
            } else {
                pos = target
                invalidate()
            }
        }

        private fun mix(a: Int, b: Int) = argb.evaluate(pos, a, b) as Int

        override fun onDraw(cv: Canvas) {
            val d = m.density
            val tw = 52 * d
            val th = 32 * d
            val left = m.dp(12).toFloat()
            val top = (height - th) / 2f
            val r = th / 2f
            val alpha = if (isEnabled) 255 else (255 * 0.38f).toInt()

            // track
            p.style = Paint.Style.FILL
            p.color = mix(m.surfaceContainerHighest, m.primary)
            p.alpha = alpha
            cv.drawRoundRect(left, top, left + tw, top + th, r, r, p)
            if (pos < 1f) { // outline fades out as the switch turns on
                p.style = Paint.Style.STROKE
                p.strokeWidth = 2 * d
                p.color = m.outline
                p.alpha = (alpha * (1 - pos)).toInt()
                cv.drawRoundRect(left + d, top + d, left + tw - d, top + th - d, r - d, r - d, p)
            }

            // thumb
            val cy = top + r
            val cx = left + r + (tw - th) * pos
            p.style = Paint.Style.FILL
            p.color = mix(m.outline, m.onPrimary)
            p.alpha = alpha
            cv.drawCircle(cx, cy, 12 * d, p)

            // icon: cross when off, check mark when on
            icon.reset()
            if (pos >= 0.5f) {
                icon.moveTo(cx - 4.5f * d, cy + 0.2f * d)
                icon.lineTo(cx - 1.4f * d, cy + 3.2f * d)
                icon.lineTo(cx + 4.8f * d, cy - 3.0f * d)
                p.color = m.primary
            } else {
                val s = 3.6f * d
                icon.moveTo(cx - s, cy - s); icon.lineTo(cx + s, cy + s)
                icon.moveTo(cx + s, cy - s); icon.lineTo(cx - s, cy + s)
                p.color = m.surfaceContainerHighest
            }
            p.alpha = alpha
            p.style = Paint.Style.STROKE
            p.strokeWidth = 1.8f * d
            p.strokeCap = Paint.Cap.ROUND
            p.strokeJoin = Paint.Join.ROUND
            cv.drawPath(icon, p)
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

        fun font(family: String, weight: Int): Typeface =
            Typeface.create(Typeface.create(family, Typeface.NORMAL), weight, false)

        fun lp(w: Int, h: Int, topMargin: Int) = LinearLayout.LayoutParams(w, h).apply { this.topMargin = topMargin }

        fun space(c: Context, heightPx: Int) = View(c).apply { layoutParams = LinearLayout.LayoutParams(1, heightPx) }

        fun center(t: TextView) {
            t.gravity = Gravity.CENTER_HORIZONTAL
        }
    }
}
