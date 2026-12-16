package com.arsdportal.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.arsdportal.data.AppUpdater
import com.arsdportal.data.SecureStore
import com.arsdportal.data.UpdateCheckResult
import java.util.concurrent.TimeUnit

/**
 * Asks GitHub, in the background, whether a newer version is out, and says so in the notification
 * shade. Nothing is asked of the student: this worker only runs when the update-alert switch is on,
 * and it never asks for a permission.
 *
 * The in-app banner stays the fallback: if notifications are refused or the notification is
 * dismissed, the next time the app opens it still shows that an update is waiting.
 */
class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val store = SecureStore(applicationContext)
        if (!store.updateAlerts) return Result.success()
        // A refused notification permission is not a failure: there is simply nothing to say.
        if (!ArsdAlerts.canPostNotifications(applicationContext)) return Result.success()
        val now = System.currentTimeMillis()
        if (!com.arsdportal.core.UpdateCheckPolicy.automaticDue(store.lastUpdateCheckAt, now)) {
            return Result.success()
        }
        if (com.arsdportal.core.UpdateCheckPolicy.inCooldown(store.updateCooldownUntil, now)) {
            return Result.success()
        }
        return when (val result = AppUpdater.checkForUpdate()) {
            is UpdateCheckResult.Available -> {
                ArsdAlerts.notifyUpdateAvailable(
                    context = applicationContext,
                    versionName = result.info.versionName,
                    tagName = result.info.tagName
                )
                Result.success()
            }
            UpdateCheckResult.RateLimited -> {
                // The same hour of quiet the app keeps, shared with it through the store.
                store.updateCooldownUntil = com.arsdportal.core.UpdateCheckPolicy.cooldownUntil(now)
                Result.success()
            }
            // Every other answer means there is nothing worth a notification. A failed check is
            // not retried straight away: the next scheduled run tries again.
            else -> Result.success()
        }
    }

    companion object {
        private const val UNIQUE_WORK = "arsd-update-check"

        /** Twice a day, only with a network, and never in place of the check the app does when it opens. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(12, TimeUnit.HOURS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK)
        }
    }
}
