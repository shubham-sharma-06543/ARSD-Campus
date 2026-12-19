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
import com.arsdportal.data.UpdatePacing
import java.util.concurrent.TimeUnit

/**
 * Asks GitHub, in the background, whether a newer version is out.
 *
 * The check itself is cheap and always happens: one request, answered with "nothing changed"
 * when the last answer is still current. It is the notification that belongs to the student, so
 * the shade is only used when the update-alert switch is on. The in-app bar is the fallback: if
 * notifications are refused or the note is dismissed, the app still knows an update is waiting
 * the next time it opens.
 */
class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val store = runCatching { SecureStore(applicationContext) }.getOrNull()
                ?: return Result.success()
            val result = AppUpdater.checkForUpdate(context = applicationContext)
            // The in-app check reads this, so the two never ask GitHub within minutes of each other.
            store.nextUpdateCheckAt = System.currentTimeMillis() + UpdatePacing.nextDelayMillis()
            if (result is UpdateCheckResult.Available && store.updateAlerts &&
                ArsdAlerts.canPostNotifications(applicationContext)
            ) {
                val tag = result.info.tagName
                val alreadyHandled = tag.equals(store.lastNotifiedUpdateTag, ignoreCase = true)
                if (!alreadyHandled) {
                    ArsdAlerts.notifyUpdateAvailable(
                        context = applicationContext,
                        versionName = result.info.versionName,
                        tagName = tag
                    )
                    store.lastNotifiedUpdateTag = tag
                }
            }
            // A failed check is not retried straight away: the next scheduled run tries again.
            Result.success()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success()
        }
    }

    companion object {
        private const val UNIQUE_WORK = "arsd-update-check"

        /**
         * Twice a day, only with a network, and never in place of the check the app does when it
         * opens. The first run waits a little, and the wait is different on every phone, so a
         * campus coming online together does not arrive at GitHub as one burst.
         */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(12, TimeUnit.HOURS)
                .setInitialDelay(UpdatePacing.workerStartDelayMinutes(), TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            runCatching {
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    UNIQUE_WORK,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            }
        }

        fun cancel(context: Context) {
            runCatching { WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK) }
        }
    }
}
