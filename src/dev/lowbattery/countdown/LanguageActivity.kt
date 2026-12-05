package dev.lowbattery.countdown

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.Window
import android.widget.LinearLayout

/**
 * App language, on its own screen like "App languages" in the Settings app: "System default"
 * on top, then every language by its native name. However many languages there are, the
 * settings screen only shows one item for this.
 */
class LanguageActivity : Activity() {
    private lateinit var m: M3

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(Lang.wrap(base))
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        m = M3(this)
        val bar = m.topBar(this, getString(R.string.language_title), getString(R.string.back))
        val root = m.setupScreen(this, m.surfaceContainer, bar)
        val cur = Lang.current(this)

        root.addView(View(this), LinearLayout.LayoutParams(1, m.dp(16)))
        m.addGroup(root, listOf(option("", Lang.systemDefaultLabel(this), Lang.systemLanguageName(this), cur)))
        root.addView(View(this), LinearLayout.LayoutParams(1, m.dp(16)))
        // Alphabetical by native name (Latin, Cyrillic, Armenian), like Android's own picker.
        m.addGroup(root, Lang.TAGS.indices.drop(1).map { i -> option(Lang.TAGS[i], Lang.NATIVE_NAMES[i]!!, null, cur) })
    }

    /** Radio item, like the choices on Settings pages such as "Navigation mode". */
    private fun option(tag: String, headline: String, supporting: String?, cur: String): View {
        val item = m.listItem(headline, supporting)
        val radio = M3.Radio(this, m.primary, m.onSurfaceVariant, tag == cur)
        item.row.addView(radio, 0, LinearLayout.LayoutParams(m.dp(20), m.dp(20)).apply { leftMargin = m.dp(20) })
        item.text.setPadding(m.dp(20), m.dp(16), m.dp(16), m.dp(16))
        item.row.foreground = m.pressRipple()
        // Android 13+ recreates the open screens in the new language by itself.
        item.row.setOnClickListener { if (tag != Lang.current(this)) Lang.set(this, tag) }
        return item.row
    }
}
