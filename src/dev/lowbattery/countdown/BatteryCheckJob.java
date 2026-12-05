package dev.lowbattery.countdown;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/**
 * Periodic battery check (every ~15 min, no notification). When the battery is low, it hands over
 * to {@link Monitor}'s exact alarms, which check every few minutes and start the alert.
 */
public class BatteryCheckJob extends JobService {
    private static final int JOB_ID = 1;

    static void schedule(Context ctx) {
        JobScheduler js = ctx.getSystemService(JobScheduler.class);
        if (js.getPendingJob(JOB_ID) != null) return;
        js.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(ctx, BatteryCheckJob.class))
                .setPeriodic(15 * 60 * 1000L)
                .setPersisted(true) // survives reboots (RECEIVE_BOOT_COMPLETED)
                .build());
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        Monitor.check(this, false); // jobs may not start foreground services
        return false; // nothing left running
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}
