package dev.lowbattery.countdown

import android.app.Activity
import android.app.AlertDialog
import android.app.LocaleManager
import android.content.Context
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.OvalShape
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import dev.lowbattery.countdown.M3.Companion.MATCH
import dev.lowbattery.countdown.M3.Companion.WRAP
import dev.lowbattery.countdown.M3.Companion.lp
import java.util.Locale
import kotlin.math.max

/** Settings screen: alerts, sound & vibration, and app language. */
class SettingsActivity : Activity() {
    private lateinit var prefs: SharedPreferences
    private lateinit var m: M3
    private var colorBox: LinearLayout? = null

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(Lang.wrap(base))
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        prefs = getSharedPreferences(WatchService.PREFS, MODE_PRIVATE)
        m = M3(this)
        val root = m.setupScreen(this)

        // M3 top app bar: navigation icon + title
        val bar = LinearLayout(this)
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.minimumHeight = m.dp(64)
        val back = m.iconButton(R.drawable.ic_arrow_back, getString(R.string.back))
        back.imageTintList = ColorStateList.valueOf(m.onSurface)
        back.setOnClickListener { finish() }
        bar.addView(back)
        val title = m.titleLarge(getString(R.string.settings_title), m.onSurface)
        title.setPadding(m.dp(8), 0, 0, 0)
        bar.addView(title, LinearLayout.LayoutParams(0, WRAP, 1f))
        root.addView(bar, lp(MATCH, WRAP, 0).apply {
            leftMargin = -m.dp(8)
            bottomMargin = m.dp(8)
        })

        root.addView(sectionHeader(getString(R.string.alerts_title), 0))
        root.addView(alertsCard(), lp(MATCH, WRAP, m.dp(8)))
        root.addView(sectionHeader(getString(R.string.feedback_title), m.dp(24)))
        root.addView(feedbackCard(), lp(MATCH, WRAP, m.dp(8)))
        root.addView(sectionHeader(getString(R.string.language_title), m.dp(24)))
        root.addView(languageCard(), lp(MATCH, WRAP, m.dp(8)))
    }

    private fun divider(card: LinearLayout) = card.addView(m.divider(), lp(MATCH, max(1, m.dp(1)), m.dp(16)))

    /** Optional vibration and sound (off by default). */
    private fun feedbackCard(): View {
        val c = m.card(m.surfaceContainer)
        switchRow(c, getString(R.string.vibrate_title), getString(R.string.vibrate_desc), AlertFeedback.PREF_VIBRATE, 0)
        divider(c)
        switchRow(c, getString(R.string.sound_title), getString(R.string.sound_desc), AlertFeedback.PREF_SOUND, m.dp(16))
        return c
    }

    /** Title + switch on one line, with an explanation below that follows the switch. */
    private fun switchRow(parent: LinearLayout, title: String, onText: String, key: String, top: Int) {
        val head = LinearLayout(this)
        head.gravity = Gravity.CENTER_VERTICAL
        head.addView(m.titleMedium(title, m.onSurface), LinearLayout.LayoutParams(0, WRAP, 1f))
        val sw = M3.Toggle(this, m)
        sw.contentDescription = title
        sw.isChecked = prefs.getBoolean(key, false)
        head.addView(sw)
        parent.addView(head, lp(MATCH, WRAP, top))
        val offText = getString(R.string.feedback_off)
        val desc = m.bodyMedium(if (sw.isChecked) onText else offText, m.onSurfaceVariant)
        parent.addView(desc, lp(MATCH, WRAP, m.dp(4)))
        sw.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean(key, checked).apply()
            desc.text = if (checked) onText else offText
        }
    }

    private fun alertsCard(): View {
        val c = m.card(m.surfaceContainer)
        setting(
            c, getString(R.string.warn_title), "warnLevel", 3, intArrayOf(2, 3, 5, 10), 1, 50,
            getString(R.string.unit_percent), { "$it%" }, { getString(R.string.warn_desc, it) }, 0,
            AlertModes.PREF_WARN, getString(R.string.warn_off_desc)
        )
        divider(c)
        setting(
            c, getString(R.string.countdown_title), "countdownStart", 120, intArrayOf(30, 60, 120, 300), 10, 3600,
            getString(R.string.unit_seconds), ::duration, { getString(R.string.countdown_desc, duration(it)) },
            m.dp(16), AlertModes.PREF_COUNTDOWN, getString(R.string.countdown_off_desc)
        )
        divider(c)
        deliverySetting(c)
        divider(c)
        colorSetting(c)
        updateColorEnabled()
        return c
    }

    /** Alert screen color: four swatches, the color's name, and a small live preview. */
    private fun colorSetting(card: LinearLayout) {
        val parent = LinearLayout(this)
        parent.orientation = LinearLayout.VERTICAL
        card.addView(parent, lp(MATCH, WRAP, 0))
        colorBox = parent
        parent.addView(m.titleMedium(getString(R.string.alert_color_title), m.onSurface), lp(MATCH, WRAP, m.dp(16)))
        val name = m.bodyMedium("", m.onSurfaceVariant)
        parent.addView(name, lp(MATCH, WRAP, m.dp(4)))

        val row = LinearLayout(this)
        row.gravity = Gravity.CENTER_VERTICAL
        parent.addView(row, lp(MATCH, WRAP, m.dp(12)))

        // preview: a miniature of the alert screen in the chosen colors
        val preview = LinearLayout(this)
        preview.gravity = Gravity.CENTER_VERTICAL
        preview.setPadding(m.dp(20), m.dp(16), m.dp(16), m.dp(16))
        val texts = LinearLayout(this)
        texts.orientation = LinearLayout.VERTICAL
        val pTitle = m.text(getString(R.string.alert_countdown_title), 14f, "google-sans", 400, 0)
        val pBig = m.text("1:47", 40f, "google-sans", 500, 0)
        pBig.fontFeatureSettings = "tnum"
        texts.addView(pTitle)
        texts.addView(pBig, lp(WRAP, WRAP, m.dp(4)))
        preview.addView(texts, LinearLayout.LayoutParams(0, WRAP, 1f))
        val pBtn = m.labelLarge(getString(R.string.alert_close), 0)
        pBtn.gravity = Gravity.CENTER
        pBtn.setPadding(m.dp(16), m.dp(8), m.dp(16), m.dp(8))
        preview.addView(pBtn)
        parent.addView(preview, lp(MATCH, WRAP, m.dp(16)))

        fun render() {
            val cur = AlertColors.key(this)
            row.removeAllViews()
            AlertColors.KEYS.forEachIndexed { i, key ->
                val ac = AlertColors.of(key, m)
                if (key == cur) name.setText(COLOR_NAMES[i])
                val sw = Swatch(this, ac.bg, ac.onBg, m.onSurface, key == cur)
                sw.contentDescription = getString(COLOR_NAMES[i])
                sw.setOnClickListener {
                    prefs.edit().putString(AlertColors.PREF, key).apply()
                    render()
                    updateColorEnabled()
                }
                row.addView(sw, LinearLayout.LayoutParams(m.dp(48), m.dp(48)).apply {
                    if (i > 0) leftMargin = m.dp(12)
                })
            }
            val ac = AlertColors.current(this, m)
            preview.background = m.shape(ac.bg, 16f)
            pTitle.setTextColor(ac.onBg)
            pBig.setTextColor(ac.onBg)
            pBtn.setTextColor(ac.onContainer)
            pBtn.background = m.shape(ac.container, 100f)
        }
        render()
    }

    /** Round color swatch; the selected one gets an outer ring and a check mark. */
    class Swatch(c: Context, private val fill: Int, private val mark: Int, private val ring: Int,
                 private val selected: Boolean) : View(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)

        init {
            isClickable = true
            isFocusable = true
            foreground = RippleDrawable(
                ColorStateList.valueOf(0x33000000 or (ring and 0xFFFFFF)), null, ShapeDrawable(OvalShape())
            )
        }

        override fun onDraw(cv: Canvas) {
            val w = width.toFloat()
            val cx = w / 2f
            val cy = height / 2f
            val r = w / 2f
            val stroke = w * 0.06f
            if (selected) {
                p.style = Paint.Style.STROKE
                p.strokeWidth = stroke
                p.color = ring
                cv.drawCircle(cx, cy, r - stroke / 2, p)
            }
            p.style = Paint.Style.FILL
            p.color = fill
            cv.drawCircle(cx, cy, if (selected) r - stroke * 2.2f else r, p)
            if (selected) { // check mark
                p.style = Paint.Style.STROKE
                p.strokeWidth = stroke * 1.2f
                p.strokeCap = Paint.Cap.ROUND
                p.color = mark
                val path = Path().apply {
                    moveTo(cx - r * 0.30f, cy)
                    lineTo(cx - r * 0.08f, cy + r * 0.22f)
                    lineTo(cx + r * 0.32f, cy - r * 0.20f)
                }
                cv.drawPath(path, p)
            }
        }
    }

    /** M3 list subheader: small primary-colored label above a group of settings. */
    private fun sectionHeader(text: String, top: Int) =
        m.text(text, 14f, "google-sans-text", 500, m.primary).apply { setPadding(m.dp(20), top, 0, 0) }

    private fun duration(sec: Int): String = WatchService.countdownLabel(this, sec)

    /** A one-line chip whose text shrinks instead of being cut off in long translations. */
    private fun autoSizeChip(label: String, selected: Boolean) = m.filterChip(label, selected).apply {
        setPadding(m.dp(4), 0, m.dp(4), 0)
        isSingleLine = false // auto-size needs maxLines instead of singleLine
        maxLines = 1
        setAutoSizeTextTypeUniformWithConfiguration(10, 14, 1, TypedValue.COMPLEX_UNIT_SP)
    }

    /**
     * One setting: headline (with an on/off switch when [enableKey] is given), a sentence
     * explaining the current choice, and a row of preset chips. Picking a chip saves immediately
     * and updates the explanation; any other value can be entered by hand.
     */
    private fun setting(
        parent: LinearLayout, title: String, key: String, def: Int, presets: IntArray,
        min: Int, max: Int, unit: String, chipLabel: (Int) -> String, explain: (Int) -> String, top: Int,
        enableKey: String?, offText: String,
    ) {
        val head = LinearLayout(this)
        head.gravity = Gravity.CENTER_VERTICAL
        head.addView(m.titleMedium(title, m.onSurface), LinearLayout.LayoutParams(0, WRAP, 1f))
        val sw = enableKey?.let {
            M3.Toggle(this, m).apply {
                isChecked = prefs.getBoolean(it, true)
                contentDescription = title
                head.addView(this)
            }
        }
        parent.addView(head, lp(MATCH, WRAP, top))
        val desc = m.bodyMedium("", m.onSurfaceVariant)
        parent.addView(desc, lp(MATCH, WRAP, m.dp(4)))
        // Chips share the row equally, so long translations never get cut off.
        val chips = LinearLayout(this)
        chips.isBaselineAligned = false
        parent.addView(chips, lp(MATCH, WRAP, m.dp(12)))
        // Manual entry: a text button under the chips; it turns into a highlighted
        // "Custom: 7%" button when the current value is not one of the presets.
        val manual = Button(this).apply {
            isAllCaps = false
            stateListAnimator = null
            textSize = 14f
            typeface = M3.font("google-sans-text", 500)
            minHeight = m.dp(40)
            minimumHeight = m.dp(40)
            setPadding(m.dp(12), 0, m.dp(16), 0)
        }
        parent.addView(manual, lp(WRAP, m.dp(40), m.dp(8)).apply { leftMargin = -m.dp(4) })

        fun render() {
            val cur = prefs.getInt(key, def)
            val on = enableKey == null || prefs.getBoolean(enableKey, true)
            desc.text = if (on) explain(cur) else offText
            setEnabledDeep(chips, on)
            setEnabledDeep(manual, on)
            val custom = cur !in presets
            manual.text = "✎  " + if (custom) getString(R.string.custom_selected, chipLabel(cur))
                                  else getString(R.string.custom_enter)
            manual.setTextColor(if (custom) m.onSecondaryContainer else m.primary)
            manual.background = m.ripple(
                m.shape(if (custom) m.secondaryContainer else Color.TRANSPARENT, 100f), m.primary, 100f
            )
            chips.removeAllViews()
            presets.sorted().distinct().forEachIndexed { i, v ->
                val chip = autoSizeChip(chipLabel(v), v == cur)
                chip.setOnClickListener {
                    prefs.edit().putInt(key, v).apply()
                    render()
                }
                chips.addView(chip, LinearLayout.LayoutParams(0, m.dp(36), 1f).apply {
                    if (i > 0) leftMargin = m.dp(8)
                })
            }
        }
        manual.setOnClickListener {
            askValue(title, prefs.getInt(key, def), min, max, unit) { v ->
                prefs.edit().putInt(key, v).apply()
                render()
            }
        }
        sw?.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean(enableKey, checked).apply()
            render()
            Monitor.check(this, true) // e.g. switching the warning on at 3% alerts right away
        }
        render()
    }

    /** How to alert: notification, full screen, or both. */
    private fun deliverySetting(parent: LinearLayout) {
        parent.addView(m.titleMedium(getString(R.string.delivery_title), m.onSurface), lp(MATCH, WRAP, m.dp(16)))
        val desc = m.bodyMedium("", m.onSurfaceVariant)
        parent.addView(desc, lp(MATCH, WRAP, m.dp(4)))
        val chips = LinearLayout(this)
        chips.isBaselineAligned = false
        parent.addView(chips, lp(MATCH, WRAP, m.dp(12)))
        fun render() {
            val cur = AlertModes.delivery(this)
            chips.removeAllViews()
            AlertModes.DELIVERIES.forEachIndexed { i, k ->
                if (k == cur) desc.setText(DELIVERY_DESCS[i])
                val chip = autoSizeChip(getString(DELIVERY_NAMES[i]), k == cur)
                chip.setOnClickListener {
                    prefs.edit().putString(AlertModes.PREF_DELIVERY, k).apply()
                    render()
                    updateColorEnabled()
                }
                chips.addView(chip, LinearLayout.LayoutParams(0, m.dp(36), 1f).apply {
                    if (i > 0) leftMargin = m.dp(8)
                })
            }
        }
        render()
    }

    /** The screen color only matters when the full-screen alert is used. */
    private fun updateColorEnabled() {
        val box = colorBox ?: return
        val on = AlertModes.screen(this)
        box.alpha = if (on) 1f else 0.38f // dim once, here; children only lose clickability
        setClickableDeep(box, on)
    }

    /** M3-style dialog with a number field; the value is clamped to [min, max]. */
    private fun askValue(title: String, current: Int, min: Int, max: Int, unit: String, sink: (Int) -> Unit) {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(m.dp(24), m.dp(8), m.dp(24), 0)
        val e = m.outlinedField(current)
        e.setSelectAllOnFocus(true)
        e.imeOptions = EditorInfo.IME_ACTION_DONE
        box.addView(e, lp(MATCH, WRAP, 0))
        val help = m.bodyMedium(getString(R.string.custom_range, min, max) + " " + unit, m.onSurfaceVariant)
        help.setPadding(m.dp(16), 0, 0, 0)
        box.addView(help, lp(MATCH, WRAP, m.dp(6)))

        fun apply() {
            e.text.toString().trim().toIntOrNull()?.let { sink(it.coerceIn(min, max)) }
        }
        val theme = if (m.dark) android.R.style.Theme_DeviceDefault_Dialog_Alert
                    else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
        val d = AlertDialog.Builder(this, theme)
            .setTitle(title)
            .setView(box)
            .setPositiveButton(android.R.string.ok) { _, _ -> apply() }
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        e.setOnEditorActionListener { _, _, _ ->
            apply()
            d.dismiss()
            true
        }
        d.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        d.show()
        e.requestFocus()
    }

    private fun languageCard(): View {
        val c = m.card(m.surfaceContainer)
        c.setPadding(m.dp(20), m.dp(8), m.dp(20), m.dp(8))
        val cur = Lang.current(this)
        // The phone's own language (not the app's per-app override).
        // LocaleManager.getSystemLocales() exists only since Android 13; before that the app has no
        // per-app locale from the system, so Resources.getSystem() already reports the phone language.
        val sys: Locale = if (Build.VERSION.SDK_INT >= 33) {
            getSystemService(LocaleManager::class.java).systemLocales[0]
        } else {
            Resources.getSystem().configuration.locales[0]
        }
        Lang.TAGS.forEachIndexed { i, tag ->
            val headline: String
            val supporting: String?
            if (i == 0) {
                // Written in the phone's language, not the app's: it describes the system choice.
                // (Unsupported phone languages fall back to English via values/.)
                val sc = Configuration(resources.configuration)
                sc.setLocales(LocaleList(sys))
                headline = createConfigurationContext(sc).getString(R.string.language_system)
                supporting = sys.getDisplayLanguage(sys).replaceFirstChar { it.uppercase(Locale.ROOT) } // "Čeština"
            } else {
                headline = Lang.NATIVE_NAMES[i]!! // native name only, no translation underneath
                supporting = null
            }
            c.addView(langOption(tag, headline, supporting, cur), lp(MATCH, WRAP, 0).apply {
                leftMargin = -m.dp(12)
                rightMargin = -m.dp(12)
            })
        }
        return c
    }

    /** M3 list item with a leading radio: headline + optional supporting text, 56dp min. */
    private fun langOption(tag: String, headline: String, supporting: String?, cur: String): View {
        val row = LinearLayout(this)
        row.gravity = Gravity.CENTER_VERTICAL
        row.minimumHeight = m.dp(56)
        row.setPadding(m.dp(12), m.dp(8), m.dp(12), m.dp(8))
        row.background = m.ripple(m.shape(Color.TRANSPARENT, 16f), m.onSurface, 16f)
        row.addView(M3.Radio(this, m.primary, m.onSurfaceVariant, tag == cur), LinearLayout.LayoutParams(m.dp(20), m.dp(20)))
        val texts = LinearLayout(this)
        texts.orientation = LinearLayout.VERTICAL
        texts.setPadding(m.dp(16), 0, 0, 0)
        texts.addView(m.bodyLarge(headline, m.onSurface))
        if (supporting != null) texts.addView(m.bodyMedium(supporting, m.onSurfaceVariant), lp(WRAP, WRAP, m.dp(2)))
        row.addView(texts, LinearLayout.LayoutParams(0, WRAP, 1f))
        row.setOnClickListener { if (tag != Lang.current(this)) Lang.set(this, tag) }
        return row
    }

    private companion object {
        val COLOR_NAMES = intArrayOf(R.string.color_red, R.string.color_orange, R.string.color_yellow, R.string.color_accent)
        val DELIVERY_NAMES = intArrayOf(R.string.delivery_notification, R.string.delivery_screen, R.string.delivery_both)
        val DELIVERY_DESCS = intArrayOf(
            R.string.delivery_desc_notification, R.string.delivery_desc_screen, R.string.delivery_desc_both
        )

        /** Dims and disables a view and all its children (M3: 38% opacity for disabled content). */
        fun setEnabledDeep(v: View, on: Boolean) {
            v.isEnabled = on
            v.alpha = if (on) 1f else 0.38f
            if (v is ViewGroup) {
                for (i in 0 until v.childCount) {
                    v.getChildAt(i).isEnabled = on
                    v.getChildAt(i).isClickable = on
                }
            }
        }

        fun setClickableDeep(v: View, on: Boolean) {
            if (v is Swatch) {
                v.isClickable = on
                v.isEnabled = on
            }
            if (v is ViewGroup) for (i in 0 until v.childCount) setClickableDeep(v.getChildAt(i), on)
        }
    }
}
