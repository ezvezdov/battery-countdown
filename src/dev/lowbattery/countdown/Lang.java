package dev.lowbattery.countdown;

import android.app.Activity;
import android.app.LocaleManager;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import android.os.LocaleList;

import java.util.Locale;

/**
 * App language: follows the phone language by default (unsupported languages fall back
 * to English via the default values/ resources), or a language picked manually.
 * Android 13+: uses the system per-app language (also visible in Settings → Apps → Language).
 * Older Android: stored in prefs and applied through attachBaseContext.
 */
final class Lang {
    /** "" = follow the system. */
    // Alphabetical by native name (Latin, then Cyrillic, then Armenian), like Android's own picker.
    static final String[] TAGS = {"", "cs", "en", "be", "ru", "uk", "hy"};
    /** Language names in their own language (index 0 is filled from resources). */
    static final String[] NATIVE_NAMES = {null, "Čeština", "English", "Беларуская", "Русский", "Українська", "Հայերեն"};

    private Lang() {}

    static String current(Context c) {
        if (Build.VERSION.SDK_INT >= 33) {
            LocaleList l = c.getSystemService(LocaleManager.class).getApplicationLocales();
            return l.isEmpty() ? "" : l.get(0).getLanguage();
        }
        return c.getSharedPreferences(WatchService.PREFS, Context.MODE_PRIVATE).getString("lang", "");
    }

    static void set(Activity a, String tag) {
        if (Build.VERSION.SDK_INT >= 33) {
            // The system recreates our activities and updates the service's configuration.
            a.getSystemService(LocaleManager.class).setApplicationLocales(
                    tag.isEmpty() ? LocaleList.getEmptyLocaleList() : LocaleList.forLanguageTags(tag));
        } else {
            a.getSharedPreferences(WatchService.PREFS, Context.MODE_PRIVATE)
                    .edit().putString("lang", tag).commit();
            a.recreate();
        }
    }

    /** For Android < 13 only; on 13+ the system already applies the per-app locale. */
    static Context wrap(Context base) {
        if (Build.VERSION.SDK_INT >= 33) return base;
        String tag = base.getSharedPreferences(WatchService.PREFS, Context.MODE_PRIVATE).getString("lang", "");
        if (tag.isEmpty()) return base;
        Configuration conf = new Configuration(base.getResources().getConfiguration());
        conf.setLocales(new LocaleList(Locale.forLanguageTag(tag)));
        return base.createConfigurationContext(conf);
    }
}
