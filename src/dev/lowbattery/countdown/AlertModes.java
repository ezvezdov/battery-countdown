package dev.lowbattery.countdown;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * What the user wants to be alerted about, and how:
 *  - the low-battery warning (on/off) and the shutdown countdown (on/off);
 *  - delivery: a notification, the full-screen alert, or both.
 */
final class AlertModes {
    static final String PREF_WARN = "warnEnabled";
    static final String PREF_COUNTDOWN = "countdownEnabled";
    static final String PREF_DELIVERY = "delivery";
    static final String NOTIFICATION = "notification", SCREEN = "screen", BOTH = "both";
    static final String[] DELIVERIES = {NOTIFICATION, SCREEN, BOTH};

    private AlertModes() {}

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences(WatchService.PREFS, Context.MODE_PRIVATE);
    }

    static boolean warn(Context c) { return p(c).getBoolean(PREF_WARN, true); }
    static boolean countdown(Context c) { return p(c).getBoolean(PREF_COUNTDOWN, true); }
    static boolean anyEnabled(Context c) { return warn(c) || countdown(c); }

    static String delivery(Context c) { return p(c).getString(PREF_DELIVERY, BOTH); }
    /** The full-screen alert is shown (not "notification only"). */
    static boolean screen(Context c) { return !NOTIFICATION.equals(delivery(c)); }
    /** The notification pops up and may become a status bar Live Update (not "full screen only"). */
    static boolean notification(Context c) { return !SCREEN.equals(delivery(c)); }
}
