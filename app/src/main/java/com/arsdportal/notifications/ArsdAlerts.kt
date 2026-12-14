package com.arsdportal.notifications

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
import com.arsdportal.AcademicsTab
import com.arsdportal.MainActivity
import com.arsdportal.PrimaryTab
import com.arsdportal.R
import com.arsdportal.data.AttendancePlanner
import com.arsdportal.data.ExamResult
import com.arsdportal.data.ExamsRepository
import com.arsdportal.data.SecureStore
import com.arsdportal.data.ShortageNotifier
import com.arsdportal.data.Snapshot
import java.util.Locale

object ArsdAlerts {
    const val EXTRA_OPEN_TAB = "extra_open_tab"
    const val EXTRA_ACADEMICS_SUBTAB = "extra_academics_subtab"

    private const val CHANNEL_ATTENDANCE = "attendance"
    private const val CHANNEL_EXAMS = "exams"
    private const val WEEKLY_DIGEST_INTERVAL_MS = 7L * 24L * 60L * 60L * 1000L

    private fun canPostNotifications(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun ensureChannels(context: Context, manager: NotificationManager) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ATTENDANCE,
                context.getString(R.string.notif_channel_attendance),
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_EXAMS,
                context.getString(R.string.notif_channel_exams),
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
    }

    private fun tabPendingIntent(
        context: Context,
        requestCode: Int,
        tab: PrimaryTab,
        subTab: AcademicsTab? = null
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, tab.name)
            if (subTab != null) {
                putExtra(EXTRA_ACADEMICS_SUBTAB, subTab.name)
            }
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun notifyShortagesAndDigestIfChanged(
        context: Context,
        store: SecureStore,
        snapshot: Snapshot,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        ShortageNotifier.notifyIfChanged(context, snapshot, store)
        notifyWeeklyDigestIfChanged(context, store, snapshot, nowMillis)
    }

    fun notifyWeeklyDigestIfChanged(
        context: Context,
        store: SecureStore,
        snapshot: Snapshot,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        if (!store.shortageAlerts || !canPostNotifications(context)) return
        val target = store.targetAttendancePercent.toDouble()
        val short = AttendancePlanner.shortPapers(snapshot, target)
        if (short.isNotEmpty()) return

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        ensureChannels(context, manager)
        val openAttendance = tabPendingIntent(context, 1001, PrimaryTab.ATTENDANCE)

        if (snapshot.overallHeld > 0 && nowMillis - store.lastWeeklyDigestAt >= WEEKLY_DIGEST_INTERVAL_MS) {
            val minSafePaper = snapshot.attendance
                .filter { it.hasClasses }
                .map { it to AttendancePlanner.plan(it, target) }
                .filter { it.second.safe }
                .minByOrNull { it.second.canMiss }
            val overallPlan = AttendancePlanner.overallPlan(snapshot, target)
            val digestText = if (minSafePaper != null) {
                val (paper, plan) = minSafePaper
                String.format(
                    Locale.US,
                    "Overall %.1f%% · Safe across subjects. Tightest margin: %s (can miss %d).",
                    snapshot.overallPercentExact,
                    paper.paperName,
                    plan.canMiss
                )
            } else {
                String.format(
                    Locale.US,
                    "Overall %.1f%% · Can miss up to %d lectures overall.",
                    snapshot.overallPercentExact,
                    overallPlan.canMiss
                )
            }
            store.lastWeeklyDigestAt = nowMillis
            val digestNotif = NotificationCompat.Builder(context, CHANNEL_ATTENDANCE)
                .setSmallIcon(R.drawable.ic_school)
                .setContentTitle(context.getString(R.string.notif_attendance_digest_title))
                .setContentText(digestText)
                .setStyle(NotificationCompat.BigTextStyle().bigText(digestText))
                .setContentIntent(openAttendance)
                .setAutoCancel(true)
                .build()
            runCatching { manager.notify(1003, digestNotif) }
        }
    }

    fun notifyUpcomingExams(
        context: Context,
        store: SecureStore,
        exams: ExamResult?,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        if (!store.shortageAlerts || !canPostNotifications(context) || exams == null) return
        val soonWindow = nowMillis + 36L * 60L * 60L * 1000L
        val soon = ExamsRepository.upcomingExams(exams.entries, nowMillis)
            .filter { it.whenMillis in (nowMillis + 1)..soonWindow }
        if (soon.isEmpty()) return

        val sig = soon.joinToString("|") { "${it.code}:${it.dateText}" }
        if (sig == store.lastExamReminderSignature) return
        store.lastExamReminderSignature = sig

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        ensureChannels(context, manager)

        val first = soon.first()
        val extra = if (soon.size > 1) " (+${soon.size - 1} more upcoming)" else ""
        val body = "${first.paperName} (${first.code}) on ${first.dateText} ${first.timeText}$extra"
        val openExams = tabPendingIntent(context, 1002, PrimaryTab.ACADEMICS, AcademicsTab.EXAMS)
        val notif = NotificationCompat.Builder(context, CHANNEL_EXAMS)
            .setSmallIcon(R.drawable.ic_school)
            .setContentTitle(context.getString(R.string.notif_exam_upcoming_title))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openExams)
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(1002, notif) }
    }
}
