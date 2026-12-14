package com.arsdportal.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.arsdportal.MainActivity
import com.arsdportal.R

/**
 * The one attendance alert. It lives outside the view model so the same code can be run
 * by a sync while the app is open and by the daily background check, and so the two can
 * never disagree about when an alert has already been sent.
 *
 * One alert per change of the shortage list, not one per refresh: the list is stored and
 * compared, so reopening the app does not repeat the same warning.
 */
object ShortageNotifier {

    private const val CHANNEL_ID = "attendance"
    private const val NOTIFICATION_ID = 1001

    fun notifyIfChanged(context: Context, snapshot: Snapshot, store: SecureStore) {
        if (!store.shortageAlerts) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val target = store.targetAttendancePercent.toDouble()
        val short = AttendancePlanner.shortPapers(snapshot, target)
        if (short.isEmpty()) {
            store.lastShortageSignature = ""
            return
        }
        val signature = short.joinToString("|") { "${it.paperId}:${it.attended}/${it.held}" }
        if (signature == store.lastShortageSignature) return
        store.lastShortageSignature = signature

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Attendance Alerts",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
        val names = short.take(3).joinToString(", ") { it.paperName }
        val extra = if (short.size > 3) " and ${short.size - 3} more" else ""
        val text = "Below $target%: $names$extra"

        // Tapping the alert opens the app on Attendance.
        val openAttendance = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_OPEN_TAB, "attendance")
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_school)
            .setContentTitle(context.getString(R.string.attendance_alert_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openAttendance)
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(NOTIFICATION_ID, notification) }
    }
}
