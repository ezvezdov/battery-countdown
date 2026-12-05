package dev.lowbattery.countdown

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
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
    @JvmField val TAGS = arrayOf("", "cs", "en", "be", "ru", "uk", "hy")
    /** Language names in their own language (index 0 is filled from resources). */
    @JvmField val NATIVE_NAMES = arrayOf(null, "Čeština", "English", "Беларуская", "Русский", "Українська", "Հայերեն")

    private fun prefs(c: Context) = c.getSharedPreferences(WatchService.PREFS, Context.MODE_PRIVATE)

    @JvmStatic
    fun current(c: Context): String {
        if (Build.VERSION.SDK_INT >= 33) {
            val l = c.getSystemService(LocaleManager::class.java).applicationLocales
            return if (l.isEmpty) "" else l[0].language
        }
        return prefs(c).getString("lang", "") ?: ""
    }

    @JvmStatic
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

    /** For Android < 13 only; on 13+ the system already applies the per-app locale. */
    @JvmStatic
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return base
        val tag = prefs(base).getString("lang", "") ?: ""
        if (tag.isEmpty()) return base
        val conf = Configuration(base.resources.configuration)
        conf.setLocales(LocaleList(Locale.forLanguageTag(tag)))
        return base.createConfigurationContext(conf)
    }
}
