package dev.lowbattery.countdown

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Exact alarms from [Monitor]: low-battery checks, the alert service's wake-ups, the delayed test. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            Monitor.ACTION_DELAYED_TEST -> WatchService.send(ctx, WatchService.ACTION_TEST)
            Monitor.ACTION_WAKE -> WatchService.instance?.onWake() ?: Monitor.check(ctx, true)
            else -> Monitor.check(ctx, true)
        }
    }
}
