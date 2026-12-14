package com.arsdportal.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.arsdportal.MainActivity
import com.arsdportal.PrimaryTab
import com.arsdportal.R
import com.arsdportal.data.AttendancePlanner
import com.arsdportal.data.SecureStore
import com.arsdportal.notifications.ArsdAlerts
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Home-screen attendance widget backed by encrypted storage.
 * Immediately clears student data on logout and hides data when biometric lock is active.
 */
class AttendanceWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { paint(context, manager, it) }
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, AttendanceWidget::class.java))
            if (ids.isNotEmpty()) {
                ids.forEach { paint(context, manager, it) }
            }
        }

        private fun paint(context: Context, manager: AppWidgetManager, id: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_attendance)
            val store = runCatching { SecureStore(context) }.getOrNull()
            // A saved record is still worth showing when the session has expired; the
            // numbers are labelled with when they were read.
            val signedIn = store?.hasStoredRecord() == true
            val locked = store?.biometricLock == true
            val snapshot = if (signedIn && !locked) store?.loadSnapshot() else null

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(ArsdAlerts.EXTRA_OPEN_TAB, PrimaryTab.ATTENDANCE.name)
            }
            val open = PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, open)

            when {
                !signedIn -> {
                    views.setTextViewText(R.id.widget_label, "ARSD CAMPUS")
                    views.setViewVisibility(R.id.widget_stamp, View.GONE)
                    views.setTextViewText(R.id.widget_percent, "--")
                    views.setTextViewText(R.id.widget_count, "Sign in to view attendance")
                    views.setViewVisibility(R.id.widget_weak, View.GONE)
                    views.setContentDescription(R.id.widget_root, "ARSD Campus widget. Sign in to view attendance.")
                }
                locked -> {
                    views.setTextViewText(R.id.widget_label, "ATTENDANCE")
                    views.setViewVisibility(R.id.widget_stamp, View.GONE)
                    views.setTextViewText(R.id.widget_percent, "Locked")
                    views.setTextViewText(R.id.widget_count, "Unlock ARSD Campus to view")
                    views.setViewVisibility(R.id.widget_weak, View.GONE)
                    views.setContentDescription(R.id.widget_root, "Attendance widget locked. Unlock ARSD Campus to view.")
                }
                snapshot == null || snapshot.attendance.isEmpty() -> {
                    views.setTextViewText(R.id.widget_label, "ATTENDANCE")
                    views.setViewVisibility(R.id.widget_stamp, View.GONE)
                    views.setTextViewText(R.id.widget_percent, "--")
                    views.setTextViewText(R.id.widget_count, "Open ARSD Campus to sync")
                    views.setViewVisibility(R.id.widget_weak, View.GONE)
                    views.setContentDescription(R.id.widget_root, "Attendance widget. Open ARSD Campus to sync.")
                }
                else -> {
                    val target = (store?.targetAttendancePercent ?: 67).toDouble()
                    val percent = if (snapshot.overallHeld <= 0) "--"
                    else String.format(Locale.US, "%.1f%%", snapshot.overallPercentExact)
                    val countText = if (snapshot.overallHeld > 0) "${snapshot.overallAttended} of ${snapshot.overallHeld} lectures"
                    else "No lectures recorded yet"
                    views.setTextViewText(R.id.widget_label, "ATTENDANCE")
                    views.setTextViewText(R.id.widget_percent, percent)
                    views.setTextViewText(R.id.widget_count, countText)
                    val short = AttendancePlanner.shortPapers(snapshot, target).firstOrNull()
                    val detailText = if (short != null) {
                        val s = String.format(Locale.US, "Short: %s (%.1f%%)", short.paperName, short.percent)
                        views.setTextViewText(R.id.widget_weak, s)
                        views.setTextColor(R.id.widget_weak, 0xFFFFB020.toInt())
                        views.setViewVisibility(R.id.widget_weak, View.VISIBLE)
                        s
                    } else {
                        val lowest = snapshot.attendance.filter { it.hasClasses }.minByOrNull { it.percentExact }
                        val s = if (lowest != null) {
                            String.format(Locale.US, "Lowest: %s (%.1f%%)", lowest.paperName, lowest.percentExact)
                        } else {
                            "No lectures recorded yet"
                        }
                        views.setTextViewText(R.id.widget_weak, s)
                        views.setTextColor(R.id.widget_weak, 0xFF9AA7BD.toInt())
                        views.setViewVisibility(R.id.widget_weak, View.VISIBLE)
                        s
                    }
                    val fmt = SimpleDateFormat("d MMM, h:mm a", Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("Asia/Kolkata")
                    }
                    val stamp = if (snapshot.fetchedAt > 0) fmt.format(Date(snapshot.fetchedAt)) else ""
                    if (stamp.isNotBlank()) {
                        views.setTextViewText(R.id.widget_stamp, stamp)
                        views.setViewVisibility(R.id.widget_stamp, View.VISIBLE)
                    } else {
                        views.setViewVisibility(R.id.widget_stamp, View.GONE)
                    }
                    views.setContentDescription(
                        R.id.widget_root,
                        "Attendance $percent, $countText. $detailText. Tap to open attendance."
                    )
                }
            }
            manager.updateAppWidget(id, views)
        }
    }
}
