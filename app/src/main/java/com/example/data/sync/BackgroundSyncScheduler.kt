package com.example.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.local.AutoSyncInterval
import java.util.concurrent.TimeUnit

/** Turns the "background sync" setting into (or out of) a periodic WorkManager job. */
object BackgroundSyncScheduler {

    const val WORK_NAME = "lumina_catalog_background_sync"
    private const val BACKOFF_MINUTES = 30L

    /**
     * The periodic request for [interval], or null when background sync is off.
     * The first run is due one interval after the last successful sync (now, if that is overdue).
     */
    fun buildRequest(
        interval: AutoSyncInterval,
        wifiOnly: Boolean,
        lastSyncMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): PeriodicWorkRequest? {
        if (interval == AutoSyncInterval.MANUAL || interval.intervalHours <= 0L) return null
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .setRequiresStorageNotLow(true)
            .build()
        return PeriodicWorkRequestBuilder<CatalogSyncWorker>(interval.intervalHours, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setInitialDelay(initialDelayMs(interval, lastSyncMs, nowMs), TimeUnit.MILLISECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_MINUTES, TimeUnit.MINUTES)
            .build()
    }

    fun initialDelayMs(interval: AutoSyncInterval, lastSyncMs: Long, nowMs: Long): Long {
        if (lastSyncMs <= 0L || lastSyncMs > nowMs) return 0L
        val dueAt = lastSyncMs + TimeUnit.HOURS.toMillis(interval.intervalHours)
        return (dueAt - nowMs).coerceAtLeast(0L)
    }

    const val POSTPONED_WORK_NAME = "lumina_catalog_background_sync_postponed"
    const val POSTPONE_MINUTES = 30L

    /**
     * A weak device was playing a stream: try again in [POSTPONE_MINUTES] with a separate one-time
     * job, so waiting never uses up the periodic job's failure retries and never ends with a
     * forced sync next to the playing stream.
     */
    fun postpone(context: Context, wifiOnly: Boolean) {
        val request = OneTimeWorkRequestBuilder<CatalogSyncWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                    .setRequiresBatteryNotLow(true)
                    .setRequiresStorageNotLow(true)
                    .build()
            )
            .setInitialDelay(POSTPONE_MINUTES, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(POSTPONED_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    fun apply(context: Context, interval: AutoSyncInterval, wifiOnly: Boolean, lastSyncMs: Long) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        val request = buildRequest(interval, wifiOnly, lastSyncMs)
        if (request == null) {
            workManager.cancelUniqueWork(WORK_NAME)
            workManager.cancelUniqueWork(POSTPONED_WORK_NAME)
        } else {
            workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
