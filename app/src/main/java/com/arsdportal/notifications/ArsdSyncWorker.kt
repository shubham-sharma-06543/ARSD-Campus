package com.arsdportal.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.arsdportal.data.ExamsRepository
import com.arsdportal.data.PortalRepository
import com.arsdportal.data.SecureStore
import com.arsdportal.widget.AttendanceWidget
import com.arsdportal.widget.NextClassWidget
import java.util.concurrent.TimeUnit

/**
 * Periodic background worker (every 12 hours when online) that keeps attendance alerts,
 * weekly attendance digest, exam reminders, and home-screen widgets fresh even while closed.
 */
class ArsdSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val store = runCatching { SecureStore(ctx) }.getOrNull() ?: return Result.success()
        if (!store.hasStoredRecord() || !store.shortageAlerts) {
            return Result.success()
        }

        ExamsRepository.init(ctx)
        val repo = PortalRepository(store)
        val snapshot = if (store.hasLogin() && repo.isSyncNeeded()) {
            runCatching { repo.refresh(force = false) }.getOrNull() ?: store.loadSnapshot()
        } else {
            store.loadSnapshot()
        }

        if (snapshot != null) {
            ArsdAlerts.notifyShortagesAndDigestIfChanged(ctx, store, snapshot)
        }
        ArsdAlerts.notifyUpcomingExams(ctx, store, store.loadExams())
        AttendanceWidget.refresh(ctx)
        NextClassWidget.refresh(ctx)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "arsd_background_sync_alerts"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<ArsdSyncWorker>(12, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            runCatching {
                WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    req
                )
            }
        }

        fun cancel(context: Context) {
            runCatching {
                WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
            }
        }
    }
}
