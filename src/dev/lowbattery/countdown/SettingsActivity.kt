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
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.OvalShape
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import dev.lowbattery.countdown.M3.Companion.MATCH
import dev.lowbattery.countdown.M3.Companion.WRAP
import dev.lowbattery.countdown.M3.Companion.lp
import java.util.Locale

/**
 * Settings screen, laid out like the Android 16+ Settings app: a pinned title bar with a round
 * back button, groups of rounded items on a tinted background, Expressive switches, and values
 * picked in a dialog (presets, or any value entered by hand).
 */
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
        val bar = m.topBar(this, getString(R.string.settings_title), getString(R.string.back))
        val root = m.setupScreen(this, m.surfaceContainer, bar)

        root.addView(m.groupHeader(getString(R.string.alerts_title), m.dp(24)))
        m.addGroup(root, listOf(warnItem(), countdownItem(), deliveryItem(), colorItem()))
        updateColorEnabled()

        root.addView(m.groupHeader(getString(R.string.feedback_title), m.dp(26)))
        m.addGroup(root, listOf(
            switchItem(getString(R.string.vibrate_title), getString(R.string.vibrate_desc), AlertFeedback.PREF_VIBRATE),
            switchItem(getString(R.string.sound_title), getString(R.string.sound_desc), AlertFeedback.PREF_SOUND),
        ))

        root.addView(m.groupHeader(getString(R.string.language_title), m.dp(26)))
        m.addGroup(root, languageItems())
    }

    private val dialogTheme
        get() = if (m.dark) android.R.style.Theme_DeviceDefault_Dialog_Alert
                else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert

    // ---------------------------------------------------------------- alerts

    private fun warnItem() = valueSwitchItem(
        getString(R.string.warn_title), "warnLevel", 3, intArrayOf(2, 3, 5, 10), 1, 50,
        getString(R.string.unit_percent), { "$it%" }, { getString(R.string.warn_desc, it) },
        AlertModes.PREF_WARN, getString(R.string.warn_off_desc),
    )

    private fun countdownItem() = valueSwitchItem(
        getString(R.string.countdown_title), "countdownStart", 120, intArrayOf(30, 60, 120, 300), 10, 3600,
        getString(R.string.unit_seconds), ::duration, { getString(R.string.countdown_desc, duration(it)) },
        AlertModes.PREF_COUNTDOWN, getString(R.string.countdown_off_desc),
    )

    private fun duration(sec: Int): String = WatchService.countdownLabel(this, sec)

    /**
     * Two-target item, like "Adaptive brightness" in Settings: the text opens a picker for the
     * value, the switch after the divider turns the alert on or off.
     */
    private fun valueSwitchItem(
        title: String, key: String, def: Int, presets: IntArray, min: Int, max: Int, unit: String,
        label: (Int) -> String, explain: (Int) -> String, enableKey: String, offText: String,
    ): View {
        val item = m.listItem(title, "")
        item.text.background = m.pressRipple()
        item.row.addView(m.targetDivider())
        val sw = M3.Toggle(this, m)
        sw.isChecked = prefs.getBoolean(enableKey, true)
        sw.contentDescription = title
        item.row.addView(sw)

        fun render() {
            val on = prefs.getBoolean(enableKey, true)
            item.summary.text = if (on) explain(prefs.getInt(key, def)) else offText
        }
        item.text.setOnClickListener {
            pickValue(title, key, def, presets, min, max, unit, label) { render() }
        }
        sw.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean(enableKey, checked).apply()
            render()
            Monitor.check(this, true) // e.g. switching the warning on at 3% alerts right away
        }
        render()
        return item.row
    }

    /** Picker dialog: the presets as radio choices, plus "Enter manually…" for any other value. */
    private fun pickValue(
        title: String, key: String, def: Int, presets: IntArray, min: Int, max: Int, unit: String,
        label: (Int) -> String, done: () -> Unit,
    ) {
        val cur = prefs.getInt(key, def)
        val values = presets.sorted().distinct()
        val custom = cur !in values
        val manual = if (custom) getString(R.string.custom_selected, label(cur)) else getString(R.string.custom_enter) + "…"
        val labels = (values.map(label) + manual).toTypedArray()
        AlertDialog.Builder(this, dialogTheme)
            .setTitle(title)
            .setSingleChoiceItems(labels, if (custom) values.size else values.indexOf(cur)) { d, which ->
                d.dismiss()
                if (which < values.size) {
                    prefs.edit().putInt(key, values[which]).apply()
                    done()
                } else {
                    askValue(title, cur, min, max, unit) { v ->
                        prefs.edit().putInt(key, v).apply()
                        done()
                    }
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /** How to alert: notification, full screen, or both (a radio picker, like Settings). */
    private fun deliveryItem(): View {
        val item = m.listItem(getString(R.string.delivery_title), "")
        item.row.foreground = m.pressRipple()
        fun render() {
            item.summary.setText(DELIVERY_DESCS[AlertModes.DELIVERIES.indexOf(AlertModes.delivery(this))])
        }
        item.row.setOnClickListener {
            val cur = AlertModes.DELIVERIES.indexOf(AlertModes.delivery(this))
            val labels = DELIVERY_NAMES.map { getString(it) }.toTypedArray()
            AlertDialog.Builder(this, dialogTheme)
                .setTitle(R.string.delivery_title)
                .setSingleChoiceItems(labels, cur) { d, which ->
                    d.dismiss()
                    prefs.edit().putString(AlertModes.PREF_DELIVERY, AlertModes.DELIVERIES[which]).apply()
                    render()
                    updateColorEnabled()
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
        render()
        return item.row
    }

    /** Alert screen color: the color's name, four swatches and a small live preview. */
    private fun colorItem(): View {
        val outer = LinearLayout(this)
        outer.orientation = LinearLayout.VERTICAL
        val box = LinearLayout(this) // dimmed as a whole when the full-screen alert is off
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(0, 0, 0, m.dp(16))
        outer.addView(box, lp(MATCH, WRAP, 0))
        colorBox = box

        val item = m.listItem(getString(R.string.alert_color_title), "")
        box.addView(item.row, lp(MATCH, WRAP, 0))

        val row = LinearLayout(this)
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(m.dp(16), 0, m.dp(16), 0)
        box.addView(row, lp(MATCH, WRAP, 0))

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
        box.addView(preview, lp(MATCH, WRAP, m.dp(16)).apply {
            leftMargin = m.dp(16)
            rightMargin = m.dp(16)
        })

        fun render() {
            val cur = AlertColors.key(this)
            row.removeAllViews()
            AlertColors.KEYS.forEachIndexed { i, key ->
                val ac = AlertColors.of(key, m)
                if (key == cur) item.summary.setText(COLOR_NAMES[i])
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
        return outer
    }

    /** The screen color only matters when the full-screen alert is used. */
    private fun updateColorEnabled() {
        val box = colorBox ?: return
        val on = AlertModes.screen(this)
        box.alpha = if (on) 1f else 0.38f // M3 disabled content; the item's surface stays
        setClickableDeep(box, on)
    }

    // ---------------------------------------------------------------- sound & vibration

    /** Plain switch item: the whole row toggles the switch. */
    private fun switchItem(title: String, onText: String, key: String): View {
        val offText = getString(R.string.feedback_off)
        val item = m.listItem(title, "")
        val sw = M3.Toggle(this, m)
        sw.isChecked = prefs.getBoolean(key, false)
        sw.contentDescription = title
        item.row.addView(sw)
        item.row.foreground = m.pressRipple()
        item.row.setOnClickListener { sw.toggle() }
        item.summary.text = if (sw.isChecked) onText else offText
        sw.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean(key, checked).apply()
            item.summary.text = if (checked) onText else offText
        }
        return item.row
    }

    // ---------------------------------------------------------------- language

    private fun languageItems(): List<View> {
        val cur = Lang.current(this)
        // The phone's own language (not the app's per-app override).
        // LocaleManager.getSystemLocales() exists only since Android 13; before that the app has no
        // per-app locale from the system, so Resources.getSystem() already reports the phone language.
        val sys: Locale = if (Build.VERSION.SDK_INT >= 33) {
            getSystemService(LocaleManager::class.java).systemLocales[0]
        } else {
            Resources.getSystem().configuration.locales[0]
        }
        return Lang.TAGS.mapIndexed { i, tag ->
            if (i == 0) {
                // Written in the phone's language, not the app's: it describes the system choice.
                // (Unsupported phone languages fall back to English via values/.)
                val sc = Configuration(resources.configuration)
                sc.setLocales(LocaleList(sys))
                val headline = createConfigurationContext(sc).getString(R.string.language_system)
                val supporting = sys.getDisplayLanguage(sys).replaceFirstChar { it.uppercase(Locale.ROOT) }
                langOption(tag, headline, supporting, cur)
            } else {
                langOption(tag, Lang.NATIVE_NAMES[i]!!, null, cur) // native name only
            }
        }
    }

    /** Radio item, like the choices on Settings pages such as "Navigation mode". */
    private fun langOption(tag: String, headline: String, supporting: String?, cur: String): View {
        val item = m.listItem(headline, supporting)
        val radio = M3.Radio(this, m.primary, m.onSurfaceVariant, tag == cur)
        item.row.addView(radio, 0, LinearLayout.LayoutParams(m.dp(20), m.dp(20)).apply { leftMargin = m.dp(20) })
        item.text.setPadding(m.dp(20), m.dp(16), m.dp(16), m.dp(16))
        item.row.foreground = m.pressRipple()
        item.row.setOnClickListener { if (tag != Lang.current(this)) Lang.set(this, tag) }
        return item.row
    }

    // ---------------------------------------------------------------- manual entry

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
        val d = AlertDialog.Builder(this, dialogTheme)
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

    private companion object {
        val COLOR_NAMES = intArrayOf(R.string.color_red, R.string.color_orange, R.string.color_yellow, R.string.color_accent)
        val DELIVERY_NAMES = intArrayOf(R.string.delivery_notification, R.string.delivery_screen, R.string.delivery_both)
        val DELIVERY_DESCS = intArrayOf(
            R.string.delivery_desc_notification, R.string.delivery_desc_screen, R.string.delivery_desc_both
        )

        fun setClickableDeep(v: View, on: Boolean) {
            if (v is Swatch) {
                v.isClickable = on
                v.isEnabled = on
            }
            if (v is ViewGroup) for (i in 0 until v.childCount) setClickableDeep(v.getChildAt(i), on)
        }
    }
}
