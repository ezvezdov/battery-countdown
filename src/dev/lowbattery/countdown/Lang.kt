package dev.lowbattery.countdown

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * App language: follows the phone language by default (unsupported languages fall back
 * to English via the default values/ resources), or a language picked manually.
 * Android 13+: uses the system per-app language (also visible in Settings → Apps → Language).
 * Older Android: stored in prefs and applied through attachBaseContext.
 */
object Lang {
    /** "" = follow the system. Alphabetical by native name (Latin, Cyrillic, Armenian), like Android's picker. */
    val TAGS = arrayOf("", "cs", "en", "be", "ru", "uk", "hy")
    /** Language names in their own language (index 0 is filled from resources). */
    val NATIVE_NAMES = arrayOf(null, "Čeština", "English", "Беларуская", "Русский", "Українська", "Հայերեն")

    private fun prefs(c: Context) = c.getSharedPreferences(WatchService.PREFS, Context.MODE_PRIVATE)

    fun current(c: Context): String {
        if (Build.VERSION.SDK_INT >= 33) {
            val l = c.getSystemService(LocaleManager::class.java).applicationLocales
            return if (l.isEmpty) "" else l[0].language
        }
        return prefs(c).getString("lang", "") ?: ""
    }

    fun set(a: Activity, tag: String) {
        if (Build.VERSION.SDK_INT >= 33) {
            // The system recreates our activities and updates the service's configuration.
            a.getSystemService(LocaleManager::class.java).applicationLocales =
                if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else {
            prefs(a).edit().putString("lang", tag).commit()
            a.recreate()
        }
    }

    /** The phone's own language (not the app's per-app override). */
    fun systemLocale(c: Context): Locale =
        // LocaleManager.getSystemLocales() exists only since Android 13; before that the app has no
        // per-app locale from the system, so Resources.getSystem() already reports the phone language.
        if (Build.VERSION.SDK_INT >= 33) c.getSystemService(LocaleManager::class.java).systemLocales[0]
        else Resources.getSystem().configuration.locales[0]

    /**
     * "System default" written in the phone's language (it describes the system choice, so it
     * should not change with the app language; unsupported languages fall back to English).
     */
    fun systemDefaultLabel(c: Context): String {
        val conf = Configuration(c.resources.configuration)
        conf.setLocales(LocaleList(systemLocale(c)))
        return c.createConfigurationContext(conf).getString(R.string.language_system)
    }

    /** The phone's language by its own name, e.g. "English", "Čeština". */
    fun systemLanguageName(c: Context): String {
        val sys = systemLocale(c)
        return sys.getDisplayLanguage(sys).replaceFirstChar { it.uppercase(Locale.ROOT) }
    }

    /** Summary of the current choice: "System default (English)" or the language's native name. */
    fun currentLabel(c: Context): String {
        val i = TAGS.indexOf(current(c))
        return if (i <= 0) "${systemDefaultLabel(c)} (${systemLanguageName(c)})" else NATIVE_NAMES[i]!!
    }

    /** For Android < 13 only; on 13+ the system already applies the per-app locale. */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return base
        val tag = prefs(base).getString("lang", "") ?: ""
        if (tag.isEmpty()) return base
        val conf = Configuration(base.resources.configuration)
        conf.setLocales(LocaleList(Locale.forLanguageTag(tag)))
        return base.createConfigurationContext(conf)
    }
}
