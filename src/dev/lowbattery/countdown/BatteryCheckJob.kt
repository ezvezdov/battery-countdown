package dev.lowbattery.countdown

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context

/**
 * Periodic battery check (every ~15 min, no notification). When the battery is low, it hands over
 * to [Monitor]'s exact alarms, which check every few minutes and start the alert.
 */
class BatteryCheckJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        Monitor.check(this, false) // jobs may not start foreground services
        return false // nothing left running
    }

    override fun onStopJob(params: JobParameters): Boolean = true

    companion object {
        private const val JOB_ID = 1

        @JvmStatic
        fun schedule(ctx: Context) {
            val js = ctx.getSystemService(JobScheduler::class.java)
            if (js.getPendingJob(JOB_ID) != null) return
            js.schedule(
                JobInfo.Builder(JOB_ID, ComponentName(ctx, BatteryCheckJob::class.java))
                    .setPeriodic(15 * 60 * 1000L)
                    .setPersisted(true) // survives reboots (RECEIVE_BOOT_COMPLETED)
                    .build()
            )
        }
    }
}
