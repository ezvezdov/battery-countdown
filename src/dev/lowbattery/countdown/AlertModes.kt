package dev.lowbattery.countdown

import android.content.Context
import android.content.SharedPreferences

/**
 * What the user wants to be alerted about, and how:
 *  - the low-battery warning (on/off) and the shutdown countdown (on/off);
 *  - delivery: a notification, the full-screen alert, or both.
 */
object AlertModes {
    const val PREF_WARN = "warnEnabled"
    const val PREF_COUNTDOWN = "countdownEnabled"
    const val PREF_DELIVERY = "delivery"
    const val NOTIFICATION = "notification"
    const val SCREEN = "screen"
    const val BOTH = "both"
    val DELIVERIES = arrayOf(NOTIFICATION, SCREEN, BOTH)

    private fun p(c: Context): SharedPreferences =
        c.getSharedPreferences(WatchService.PREFS, Context.MODE_PRIVATE)

    fun warn(c: Context) = p(c).getBoolean(PREF_WARN, true)
    fun countdown(c: Context) = p(c).getBoolean(PREF_COUNTDOWN, true)
    fun anyEnabled(c: Context) = warn(c) || countdown(c)

    fun delivery(c: Context): String = p(c).getString(PREF_DELIVERY, BOTH) ?: BOTH
    /** The full-screen alert is shown (not "notification only"). */
    fun screen(c: Context) = delivery(c) != NOTIFICATION
    /** The notification pops up and may become a status bar Live Update (not "full screen only"). */
    fun notification(c: Context) = delivery(c) != SCREEN
}
