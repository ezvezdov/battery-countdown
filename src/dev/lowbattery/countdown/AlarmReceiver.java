package dev.lowbattery.countdown;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Exact alarms from {@link Monitor}: periodic low-battery checks and the delayed test. */
public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (Monitor.ACTION_DELAYED_TEST.equals(intent.getAction())) {
            WatchService.send(ctx, WatchService.ACTION_TEST);
        } else {
            Monitor.check(ctx, true);
        }
    }
}
