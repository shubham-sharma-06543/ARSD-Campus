package com.arsdportal.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.View
import android.widget.RemoteViews
import com.arsdportal.MainActivity
import com.arsdportal.PrimaryTab
import com.arsdportal.R
import com.arsdportal.data.AttendancePlanner
import com.arsdportal.data.AttendanceSummary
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
        val pending = goAsync()
        widgetScope.launch {
            // Paint straight from background; if anything fails, any existing widget stays intact.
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
            targetPercent: Int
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
                count = "Open ARSD Campus to sync",
                detail = null,
                detailIsWarning = false,
                stamp = null,
                contentDescription = "Attendance widget. Open ARSD Campus to sync."
            )
            else -> {
                val target = targetPercent.toDouble()
                val board = AttendanceSummary.board(snapshot)
                val first = board.lines.firstOrNull()
                val percent = first?.percentText ?: "--"
                val countText = when {
                    first == null -> "No classes recorded yet"
                    first.fromCollege -> "${first.label}, as the college shows it"
                    else -> "${first.label}, added up by the app"
                }
                val short = AttendancePlanner.shortPapers(snapshot, target).firstOrNull()
                val otherTypes = board.lines.drop(1).joinToString(", ") { "${it.label} ${it.percentText}" }
                val detailPair: Pair<String?, Boolean> = if (short != null) {
                    String.format(Locale.US, "Short: %s (%.2f%%)", short.paperName, short.percent) to true
                } else if (otherTypes.isNotBlank()) {
                    otherTypes to false
                } else if (board.secondaryText.isNotBlank()) {
                    board.secondaryText to false
                } else {
                    val lowest = snapshot.attendance.filter { it.hasClasses }.minByOrNull { it.percentExact }
                    val txt = lowest?.let {
                        String.format(Locale.US, "Lowest: %s (%.2f%%)", it.paperName, it.percentExact)
                    }
                    txt to false
                }
                val fmt = SimpleDateFormat("d MMM, h:mm a", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("Asia/Kolkata")
                }
                val stamp = if (snapshot.fetchedAt > 0) fmt.format(Date(snapshot.fetchedAt)) else null
                val spokenDetail = detailPair.first?.let { "$it. " } ?: ""
                AttendanceWidgetUiModel(
                    label = "ATTENDANCE",
                    percent = percent,
                    count = countText,
                    detail = detailPair.first,
                    detailIsWarning = detailPair.second,
                    stamp = stamp,
                    contentDescription = "Attendance $percent, $countText. ${spokenDetail}Tap to open attendance."
                )
            }
        }

        fun refresh(context: Context) {
            val appCtx = context.applicationContext
            val manager = runCatching { AppWidgetManager.getInstance(appCtx) }.getOrNull() ?: return
            val ids = runCatching {
                manager.getAppWidgetIds(ComponentName(appCtx, AttendanceWidget::class.java))
            }.getOrNull() ?: return
            if (ids.isEmpty()) return
            if (Looper.myLooper() == Looper.getMainLooper()) {
                widgetScope.launch { runCatching { paintAllOffMain(appCtx, manager, ids) } }
            } else {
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
                targetPercent = store?.targetAttendancePercent ?: 67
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
