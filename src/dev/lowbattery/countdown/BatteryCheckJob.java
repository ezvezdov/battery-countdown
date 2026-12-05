package dev.lowbattery.countdown;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/**
 * Android 12 and older only. There the foreground service's notification can't be hidden, so the
 * service runs only while the battery is low. This periodic job (every ~15 min, no notification)
 * checks the battery and starts the service when it is needed.
 */
public class BatteryCheckJob extends JobService {
    private static final int JOB_ID = 1;

    static void schedule(Context ctx) {
        if (!WatchService.onDemand()) return;
        JobScheduler js = ctx.getSystemService(JobScheduler.class);
        if (js.getPendingJob(JOB_ID) != null) return;
        js.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(ctx, BatteryCheckJob.class))
                .setPeriodic(15 * 60 * 1000L)
                .setPersisted(true) // survives reboots (RECEIVE_BOOT_COMPLETED)
                .build());
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        WatchService.ensure(this);
        return false; // nothing left running
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}
