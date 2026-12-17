package com.arsdportal.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.os.Looper
import android.view.View
import android.widget.RemoteViews
import com.arsdportal.MainActivity
import com.arsdportal.PrimaryTab
import com.arsdportal.R
import com.arsdportal.core.formatPercent
import com.arsdportal.data.AttendancePlanner
import com.arsdportal.data.SecureStore
import com.arsdportal.data.Snapshot
import com.arsdportal.notifications.ArsdAlerts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal data class AttendanceWidgetUiModel(
    val label: String,
    val percent: String,
    val count: String,
    val detail: String?,
    val detailIsWarning: Boolean,
    val stamp: String?,
    val contentDescription: String
)

/**
 * Home-screen attendance widget backed by encrypted storage.
 * Never touches disk, keystore, or JSON on the main thread: renders an immediate
 * placeholder on update and hydrates off-thread via Dispatchers.IO + goAsync().
 */
class AttendanceWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        if (ids.isEmpty()) return
        val appCtx = context.applicationContext
        val open = openAttendanceIntent(appCtx)
        // Immediate non-blocking first render placeholder
        ids.forEach { id ->
            manager.updateAppWidget(id, buildRemoteViews(appCtx, open, loadingPlaceholder()))
        }
        val pending = goAsync()
        widgetScope.launch {
            // A widget that cannot be drawn leaves the old one in place. It must never take the
            // app down with it.
            try {
                runCatching { paintAllOffMain(appCtx, manager, ids) }
            } finally {
                runCatching { pending?.finish() }
            }
        }
    }

    companion object {
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        internal fun loadingPlaceholder(): AttendanceWidgetUiModel = AttendanceWidgetUiModel(
            label = "ATTENDANCE",
            percent = "...",
            count = "Loading attendance",
            detail = null,
            detailIsWarning = false,
            stamp = null,
            contentDescription = "Attendance widget loading."
        )

        internal fun buildUiModel(
            signedIn: Boolean,
            locked: Boolean,
            snapshot: Snapshot?,
            targetPercent: Int,
            // The count is read from the app's plural resources, so the word beside it is the
            // phone's language rather than an "s" added in Kotlin.
            resources: Resources
        ): AttendanceWidgetUiModel = when {
            !signedIn -> AttendanceWidgetUiModel(
                label = "ARSD CAMPUS",
                percent = "--",
                count = "Sign in to view attendance",
                detail = null,
                detailIsWarning = false,
                stamp = null,
                contentDescription = "ARSD Campus widget. Sign in to view attendance."
            )
            locked -> AttendanceWidgetUiModel(
                label = "ATTENDANCE",
                percent = "Locked",
                count = "Unlock ARSD Campus to view",
                detail = null,
                detailIsWarning = false,
                stamp = null,
                contentDescription = "Attendance widget locked. Unlock ARSD Campus to view."
            )
            snapshot == null || snapshot.attendance.isEmpty() -> AttendanceWidgetUiModel(
                label = "ATTENDANCE",
                percent = "--",
                count = "Open ARSD Campus to refresh",
                detail = null,
                detailIsWarning = false,
                stamp = null,
                contentDescription = "Attendance widget. Open ARSD Campus to refresh."
            )
            else -> {
                val target = targetPercent.toDouble()
                val percent = if (snapshot.overallHeld <= 0) "--"
                else formatPercent(snapshot.overallPercentExact)
                val countText = if (snapshot.overallHeld > 0) {
                    "${snapshot.overallAttended} of ${
                        resources.getQuantityString(R.plurals.classes, snapshot.overallHeld, snapshot.overallHeld)
                    }"
                } else {
                    "No classes recorded yet"
                }
                val short = AttendancePlanner.shortPapers(snapshot, target).firstOrNull()
                val detailPair = if (short != null) {
                    "Below target: ${short.paperName} (${formatPercent(short.percent)})" to true
                } else {
                    val lowest = snapshot.attendance.filter { it.hasClasses }.minByOrNull { it.percentExact }
                    val txt = if (lowest != null) {
                        "Lowest: ${lowest.paperName} (${formatPercent(lowest.percentExact)})"
                    } else {
                        "No classes recorded yet"
                    }
                    txt to false
                }
                val fmt = SimpleDateFormat("d MMM, h:mm a", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("Asia/Kolkata")
                }
                val stamp = if (snapshot.fetchedAt > 0) fmt.format(Date(snapshot.fetchedAt)) else null
                AttendanceWidgetUiModel(
                    label = "ATTENDANCE",
                    percent = percent,
                    count = countText,
                    detail = detailPair.first,
                    detailIsWarning = detailPair.second,
                    stamp = stamp,
                    contentDescription = "Attendance $percent, $countText. ${detailPair.first}. Tap to open attendance."
                )
            }
        }

        fun refresh(context: Context) {
            val appCtx = context.applicationContext
            val manager = AppWidgetManager.getInstance(appCtx) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(appCtx, AttendanceWidget::class.java))
            if (ids.isEmpty()) return
            if (Looper.myLooper() == Looper.getMainLooper()) {
                widgetScope.launch { runCatching { paintAllOffMain(appCtx, manager, ids) } }
            } else {
                // Reached from a background coroutine. A widget that cannot be drawn leaves the old
                // one in place; it must never take the app down with it.
                runCatching { paintAllOffMain(appCtx, manager, ids) }
            }
        }

        private fun openAttendanceIntent(context: Context): PendingIntent {
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(ArsdAlerts.EXTRA_OPEN_TAB, PrimaryTab.ATTENDANCE.name)
            }
            return PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun paintAllOffMain(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val store = runCatching { SecureStore(context) }.getOrNull()
            val signedIn = store?.hasStoredRecord() == true
            val locked = store?.biometricLock == true
            val snapshot = if (signedIn && !locked) store?.loadSnapshot() else null
            val model = buildUiModel(
                signedIn = signedIn,
                locked = locked,
                snapshot = snapshot,
                targetPercent = store?.targetAttendancePercent ?: 67,
                resources = context.resources
            )
            val open = openAttendanceIntent(context)
            val views = buildRemoteViews(context, open, model)
            ids.forEach { id -> manager.updateAppWidget(id, views) }
        }

        private fun buildRemoteViews(
            context: Context,
            open: PendingIntent,
            model: AttendanceWidgetUiModel
        ): RemoteViews = RemoteViews(context.packageName, R.layout.widget_attendance).apply {
            setOnClickPendingIntent(R.id.widget_root, open)
            setTextViewText(R.id.widget_label, model.label)
            setTextViewText(R.id.widget_percent, model.percent)
            setTextViewText(R.id.widget_count, model.count)
            if (!model.detail.isNullOrBlank()) {
                setTextViewText(R.id.widget_weak, model.detail)
                setTextColor(R.id.widget_weak, if (model.detailIsWarning) 0xFFFFB020.toInt() else 0xFF9AA7BD.toInt())
                setViewVisibility(R.id.widget_weak, View.VISIBLE)
            } else {
                setViewVisibility(R.id.widget_weak, View.GONE)
            }
            if (!model.stamp.isNullOrBlank()) {
                setTextViewText(R.id.widget_stamp, model.stamp)
                setViewVisibility(R.id.widget_stamp, View.VISIBLE)
            } else {
                setViewVisibility(R.id.widget_stamp, View.GONE)
            }
            setContentDescription(R.id.widget_root, model.contentDescription)
        }
    }
}
