package dev.lowbattery.countdown;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            // The phone just booted: if the last thing we saw was ~1% on battery,
            // it most likely died. WatchService uses that to calibrate the "zero" point.
            ctx.getSharedPreferences(WatchService.PREFS, Context.MODE_PRIVATE)
                    .edit().putBoolean("justBooted", true).apply();
        }
        WatchService.ensure(ctx);
    }
}
