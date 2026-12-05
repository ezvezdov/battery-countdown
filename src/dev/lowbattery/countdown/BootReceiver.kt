package dev.lowbattery.countdown

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            // The phone just booted: if the last thing we saw was ~1% on battery,
            // it most likely died; use that to calibrate the "zero" point.
            WatchService.calibrateAfterBoot(ctx)
        }
        Monitor.check(ctx, true)
    }
}
