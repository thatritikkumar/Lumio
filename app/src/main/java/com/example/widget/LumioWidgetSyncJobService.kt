package com.example.widget

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.provider.CalendarContract
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Background JobService that automatically syncs real device telemetry,
 * live Open-Meteo weather, and CalendarContract changes to all pinned Lumio
 * home screen widgets without requiring manual user refresh.
 */
class LumioWidgetSyncJobService : JobService() {

    private var activeScope: CoroutineScope? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        activeScope = scope
        scope.launch {
            try {
                val forceWeather = params.jobId == JOB_ID_PERIODIC_SYNC
                LumioAppWidgetProvider.syncAllWidgetsSuspend(
                    context = applicationContext,
                    fetchWeather = forceWeather,
                )
            } finally {
                // Re-arm calendar content trigger job after each CalendarContract change
                if (params.jobId == JOB_ID_CALENDAR_TRIGGER) {
                    scheduleCalendarTrigger(applicationContext)
                }
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        activeScope?.cancel()
        activeScope = null
        return true
    }

    companion object {
        private const val JOB_ID_PERIODIC_SYNC = 4101
        private const val JOB_ID_CALENDAR_TRIGGER = 4102
        private const val PERIODIC_INTERVAL_MS = 15 * 60 * 1000L

        fun scheduleAll(context: Context) {
            schedulePeriodicSync(context)
            scheduleCalendarTrigger(context)
        }

        fun cancelAll(context: Context) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            scheduler.cancel(JOB_ID_PERIODIC_SYNC)
            scheduler.cancel(JOB_ID_CALENDAR_TRIGGER)
        }

        private fun schedulePeriodicSync(context: Context) {
            runCatching {
                val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
                val existing = scheduler.getPendingJob(JOB_ID_PERIODIC_SYNC)
                if (existing != null) return

                val component = ComponentName(context, LumioWidgetSyncJobService::class.java)
                val builder = JobInfo.Builder(JOB_ID_PERIODIC_SYNC, component)
                    .setPeriodic(PERIODIC_INTERVAL_MS)
                    .setPersisted(true)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_NONE)
                scheduler.schedule(builder.build())
            }
        }

        private fun scheduleCalendarTrigger(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
            runCatching {
                val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
                val component = ComponentName(context, LumioWidgetSyncJobService::class.java)
                val triggerUri = JobInfo.TriggerContentUri(
                    CalendarContract.CONTENT_URI,
                    JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS,
                )
                val job = JobInfo.Builder(JOB_ID_CALENDAR_TRIGGER, component)
                    .addTriggerContentUri(triggerUri)
                    .setTriggerContentUpdateDelay(1500L)
                    .setTriggerContentMaxDelay(5000L)
                    .build()
                scheduler.schedule(job)
            }
        }
    }
}
