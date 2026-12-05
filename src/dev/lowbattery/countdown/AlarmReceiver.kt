package dev.lowbattery.countdown

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Exact alarms from [Monitor]: periodic low-battery checks and the delayed test. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == Monitor.ACTION_DELAYED_TEST) {
            WatchService.send(ctx, WatchService.ACTION_TEST)
        } else {
            Monitor.check(ctx, true)
        }
    }
}
