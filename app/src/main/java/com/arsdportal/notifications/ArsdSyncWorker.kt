package com.arsdportal.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.arsdportal.core.LoginFailedException
import com.arsdportal.core.NetworkUnavailableException
import com.arsdportal.core.PortalUnavailableException
import com.arsdportal.core.SessionExpiredException
import com.arsdportal.data.ExamsRepository
import com.arsdportal.data.PortalRepository
import com.arsdportal.data.RecordDiff
import com.arsdportal.data.SecureStore
import com.arsdportal.widget.AttendanceWidget
import com.arsdportal.widget.NextClassWidget
import java.util.concurrent.TimeUnit

/**
 * The background check of his record, on the clock the student set in Settings (an hour by default,
 * never, or anything up to eight hours). It keeps attendance alerts, the weekly digest, exam
 * reminders and the home-screen widgets fresh while the app is closed.
 */
class ArsdSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        // Nothing in a background check may take the app down or leave WorkManager retrying
        // forever: whatever goes wrong is written to a local log and the run ends quietly. The
        // screen keeps the last good record either way, because the record is only replaced by a
        // refresh that succeeded.
        return try {
            check()
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (failure: Throwable) {
            SyncLog.record(applicationContext, "background check failed: " + failure.javaClass.simpleName)
            Result.success()
        }
    }

    private suspend fun check(): Result {
        val ctx = applicationContext
        val store = runCatching { SecureStore(ctx) }.getOrNull() ?: return Result.success()
        // Worker always runs for signed-in records to refresh widgets and post exam reminders;
        // shortage and weekly digest notifications are gated inside ArsdAlerts.
        if (!shouldRunForStoredRecord(store.hasStoredRecord())) {
            return Result.success()
        }
        // A background sign in to the portal reads his data, so it happens only when something
        // asked for it: one of the two notification switches is on, or a widget is on the home
        // screen. With both switches off and no widget placed, this run does nothing at all.
        if (!shouldRefreshInBackground(
                // Attendance alerts count only once the student has been asked and said yes; exam
                // reminders and the widgets answer to their own switches.
                alertsOn = store.attendanceAlertsActive || store.examReminders || store.recordSyncMinutes > 0,
                widgetPlaced = hasHomeScreenWidget(ctx)
            )
        ) {
            return Result.success()
        }

        ExamsRepository.init(ctx)
        // A registration that failed when the app was last opened is tried again here, so a phone
        // that is never opened again still gets its token to the server. It gates itself: no
        // permission, no token, a recent success or a recent failure all return without a request.
        runCatching { PushRegistration.maybeRegister(ctx, store) }
        val repo = PortalRepository(store)
        val before = store.loadSnapshot()
        // This worker only runs on the clock the student set, so it signs in each time it runs
        // rather than waiting out the six hour rule meant for app opens.
        val snapshot = if (store.hasLogin()) {
            try {
                repo.refresh(force = true)
            } catch (_: SessionExpiredException) {
                // The record is kept and the student is told when he next opens the app. The log
                // keeps the reason, so a check that stopped working has an answer later.
                SyncLog.record(ctx, "background check: portal session ended, sign-in needed")
                repo.clearAuthOnly()
                store.loadSnapshot()
            } catch (_: LoginFailedException) {
                SyncLog.record(ctx, "background check: portal refused the sign-in, sign-in needed")
                repo.clearAuthOnly()
                store.loadSnapshot()
            } catch (_: NetworkUnavailableException) {
                // Two tries, then it waits for the next scheduled run. A retry that never stops
                // kept this worker asking a portal that was down for hours, and the next run is
                // an hour away anyway.
                SyncLog.record(ctx, "background check: could not reach the portal")
                return retryOrWait()
            } catch (_: PortalUnavailableException) {
                SyncLog.record(ctx, "background check: the portal did not answer")
                return retryOrWait()
            } catch (_: Exception) {
                SyncLog.record(ctx, "background check: something else went wrong")
                store.loadSnapshot()
            }
        } else {
            store.loadSnapshot()
        }

        if (snapshot != null) {
            val changes = RecordDiff.between(previous = before, fresh = snapshot)
            ArsdAlerts.notifyRecordChanged(ctx, store, changes)
            ArsdAlerts.notifyShortagesAndDigestIfChanged(ctx, store, snapshot)
        }
        ArsdAlerts.notifyUpcomingExams(ctx, store, store.loadExams())
        AttendanceWidget.refresh(ctx)
        NextClassWidget.refresh(ctx)
        return Result.success()
    }

    /**
     * A failed check is retried twice with WorkManager's own backoff, then left to the next
     * scheduled run. Unbounded retries are the one thing a background worker must not do: the
     * portal being down is not fixed by asking it again every thirty seconds.
     */
    private fun retryOrWait(): Result =
        if (runAttemptCount < MAX_RETRIES_PER_RUN) Result.retry() else Result.success()

    companion object {
        private const val WORK_NAME = "arsd_background_sync_alerts"

        /** How many times one scheduled run may retry before it waits for the next one. */
        internal const val MAX_RETRIES_PER_RUN = 2

        /** Whether anything in the app still wants a background refresh. */
        internal fun shouldRefreshInBackground(alertsOn: Boolean, widgetPlaced: Boolean): Boolean =
            alertsOn || widgetPlaced

        private fun hasHomeScreenWidget(context: Context): Boolean = runCatching {
            val manager = android.appwidget.AppWidgetManager.getInstance(context)
            manager.getAppWidgetIds(android.content.ComponentName(context, AttendanceWidget::class.java)).isNotEmpty() ||
                manager.getAppWidgetIds(android.content.ComponentName(context, NextClassWidget::class.java)).isNotEmpty()
        }.getOrDefault(false)
        private const val LEGACY_ATTENDANCE_WORK = "daily_attendance_check"

        internal fun shouldRunForStoredRecord(hasStoredRecord: Boolean): Boolean = hasStoredRecord

        /**
         * How often the background check has to run, or null when nothing wants it at all.
         *
         * The interval the student picked wins. With it off, a notification switch that is on
         * still needs a check to fire, so the app checks twice a day rather than leaving two
         * switches reading on while nothing ever runs. Before this, both alert switches were on
         * out of the box and the worker was never scheduled, so neither ever sent anything.
         */
        const val ALERT_CHECK_MINUTES = 720

        internal fun intervalMinutes(
            recordSyncMinutes: Int,
            shortageAlerts: Boolean,
            examReminders: Boolean
        ): Int? = when {
            recordSyncMinutes > 0 -> recordSyncMinutes
            shortageAlerts || examReminders -> ALERT_CHECK_MINUTES
            else -> null
        }

        fun schedule(context: Context) {
            val wm = runCatching { WorkManager.getInstance(context.applicationContext) }.getOrNull() ?: return
            // Cancel any legacy duplicate worker from earlier releases.
            runCatching { wm.cancelUniqueWork(LEGACY_ATTENDANCE_WORK) }
            val store = runCatching { SecureStore(context.applicationContext) }.getOrNull()
            val minutes = intervalMinutes(
                recordSyncMinutes = store?.recordSyncMinutes ?: 0,
                // A student who has not been asked yet is not checked in the background for
                // attendance: nothing is scheduled on their behalf until they answer.
                shortageAlerts = store?.attendanceAlertsActive ?: false,
                examReminders = store?.examReminders ?: false
            )
            if (minutes == null) {
                runCatching { wm.cancelUniqueWork(WORK_NAME) }
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<ArsdSyncWorker>(minutes.toLong(), TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            runCatching {
                wm.enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    req
                )
            }
        }

        fun cancel(context: Context) {
            val wm = runCatching { WorkManager.getInstance(context.applicationContext) }.getOrNull() ?: return
            runCatching { wm.cancelUniqueWork(WORK_NAME) }
            runCatching { wm.cancelUniqueWork(LEGACY_ATTENDANCE_WORK) }
        }
    }
}
