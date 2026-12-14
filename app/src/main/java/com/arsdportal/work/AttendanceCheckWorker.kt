package com.arsdportal.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.arsdportal.data.PortalRepository
import com.arsdportal.data.SecureStore
import com.arsdportal.data.ShortageNotifier
import com.arsdportal.notifications.ArsdAlerts
import com.arsdportal.widget.AttendanceWidget
import com.arsdportal.widget.NextClassWidget

/**
 * The daily attendance check that the app advertises.
 *
 * Before this, an alert could only appear while the app was open and syncing, which is
 * the opposite of when a warning is useful. This runs about once a day, needs the network,
 * and does the same read the app does: sign in with the saved credentials if the session
 * has gone, refresh, then let the shared notifier decide whether anything is worth saying.
 *
 * It writes nothing new to the screen. If the read fails it retries later rather than
 * reporting a failure nobody asked for, and a signed-out phone does nothing at all.
 */
class AttendanceCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val store = runCatching { SecureStore(applicationContext) }.getOrNull()
            ?: return Result.success()
        // No credentials, no alert: there is nothing to read and nothing to tell him.
        if (!store.hasLogin() || !store.shortageAlerts) return Result.success()

        val repo = PortalRepository(store)
        val snapshot = runCatching { repo.refresh(force = true) }.getOrNull()
            ?: return Result.retry()

        ShortageNotifier.notifyIfChanged(applicationContext, snapshot, store)
        ArsdAlerts.notifyWeeklyDigestIfChanged(applicationContext, store, snapshot)
        ArsdAlerts.notifyUpcomingExams(applicationContext, store, store.loadExams())
        AttendanceWidget.refresh(applicationContext)
        NextClassWidget.refresh(applicationContext)
        return Result.success()
    }

    companion object {
        const val UNIQUE_NAME = "daily_attendance_check"
    }
}
