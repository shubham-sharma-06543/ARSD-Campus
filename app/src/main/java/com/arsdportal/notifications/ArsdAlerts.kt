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
import com.arsdportal.data.AttendanceSummary
import com.arsdportal.data.ExamResult
import com.arsdportal.data.ExamsRepository
import com.arsdportal.data.SecureStore
import com.arsdportal.data.UpdateCopy
import com.arsdportal.data.RecordChanges
import com.arsdportal.data.Snapshot
import java.util.Locale

/**
 * Unified notification manager for attendance shortage alerts, weekly digests,
 * upcoming DU exam reminders, and app update prompts/actions.
 */
object ArsdAlerts {

    /** The app's own mark as a bitmap, for a notification that shows a picture. */
    private fun appMark(context: Context): android.graphics.Bitmap? = runCatching {
        val drawable = androidx.core.content.ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
            ?: return null
        val size = context.resources.getDimensionPixelSize(android.R.dimen.app_icon_size)
        val bitmap = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(canvas)
        bitmap
    }.getOrNull()
    const val EXTRA_OPEN_TAB = "extra_open_tab"
    const val EXTRA_ACADEMICS_SUBTAB = "extra_academics_subtab"
    const val EXTRA_OPEN_UPDATES = "extra_open_updates"

    private const val CHANNEL_ATTENDANCE = "attendance"
    private const val CHANNEL_EXAMS = "exams"
    private const val CHANNEL_UPDATES = "updates"

    /**
     * Its own channel, at high importance, for the one note that may open the app by itself.
     * It is kept separate so the student can silence the "update finished" note without also
     * silencing the ordinary "an update is ready" one.
     */
    private const val CHANNEL_UPDATE_FINISHED = "updates_finished"
    private const val CHANNEL_RECORD = "record"
    private const val WEEKLY_DIGEST_INTERVAL_MS = 7L * 24L * 60L * 60L * 1000L

    fun canPostNotifications(context: Context): Boolean {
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
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_RECORD,
                "Changes to your record",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Attendance, marks and exam changes the app found for you."
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_UPDATES,
                context.getString(R.string.notif_channel_updates),
                NotificationManager.IMPORTANCE_HIGH
            )
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_UPDATE_FINISHED,
                "Updates that finished",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Says when an update is installed, and offers to open the app again."
            }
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

    internal fun shouldNotifyShortageOrDigest(shortageAlertsEnabled: Boolean): Boolean =
        shortageAlertsEnabled

    @Suppress("UNUSED_PARAMETER")
    /** Exam reminders answer to their own switch, not the attendance one. */
    internal fun shouldNotifyUpcomingExams(examRemindersEnabled: Boolean): Boolean = examRemindersEnabled

    /**
     * One notification for a change in his own record, and only when something really changed. It
     * carries every change one sync found in a single line, so three things moving is one
     * notification rather than three, and it is quiet: his own record should not interrupt him.
     */
    fun notifyRecordChanged(context: Context, store: SecureStore, changes: RecordChanges) {
        if (!store.recordNotifications || !canPostNotifications(context)) return
        if (changes.isEmpty) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        ensureChannels(context, manager)
        val text = changes.summary()
        val tab = when {
            changes.attendance.isNotEmpty() -> PrimaryTab.ATTENDANCE
            changes.marks.isNotEmpty() || changes.exams.isNotEmpty() -> PrimaryTab.ACADEMICS
            else -> PrimaryTab.HOME
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_RECORD)
            .setSmallIcon(R.drawable.ic_school)
            .setContentTitle("Your record changed")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(tabPendingIntent(context, 1006, tab))
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(1006, notification) }
    }

    /**
     * Takes this phone's notifications out of the tray.
     *
     * Signing out runs it. Without it the last student's lines stay on the lock screen after the
     * phone is signed out: an attendance warning naming a paper, an exam reminder with a date, a
     * change to a record that is no longer this phone's. Those are the same details the app is
     * careful never to leave anywhere else, so the tray is cleared with the rest.
     */
    fun cancelAll(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        runCatching { manager.cancelAll() }
    }

    fun notifyShortagesIfChanged(
        context: Context,
        store: SecureStore,
        snapshot: Snapshot
    ) {
        if (!shouldNotifyShortageOrDigest(store.shortageAlerts) || !canPostNotifications(context)) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        ensureChannels(context, manager)

        val targetPct = store.targetAttendancePercent
        val short = AttendancePlanner.shortPapers(snapshot, targetPct.toDouble())
        if (short.isEmpty()) {
            store.lastShortageSignature = ""
            return
        }
        val signature = short.joinToString("|") { "${it.paperId}:${it.attended}/${it.held}" }
        if (signature == store.lastShortageSignature) return

        val names = short.take(3).joinToString(", ") { it.paperName }
        val extra = if (short.size > 3) " and ${short.size - 3} more" else ""
        val text = context.getString(R.string.attendance_alert_body, targetPct.toString(), "$names$extra")
        val openAttendance = tabPendingIntent(context, 1001, PrimaryTab.ATTENDANCE)
        val notification = NotificationCompat.Builder(context, CHANNEL_ATTENDANCE)
            .setSmallIcon(R.drawable.ic_school)
            .setContentTitle(context.getString(R.string.attendance_alert_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openAttendance)
            .setAutoCancel(true)
            .build()
        val posted = runCatching {
            manager.notify(1001, notification)
            true
        }.getOrDefault(false)
        if (posted) {
            store.lastShortageSignature = signature
        }
    }

    fun notifyShortagesAndDigestIfChanged(
        context: Context,
        store: SecureStore,
        snapshot: Snapshot,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        notifyShortagesIfChanged(context, store, snapshot)
        notifyWeeklyDigestIfChanged(context, store, snapshot, nowMillis)
    }

    fun notifyWeeklyDigestIfChanged(
        context: Context,
        store: SecureStore,
        snapshot: Snapshot,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        if (!shouldNotifyShortageOrDigest(store.shortageAlerts) || !canPostNotifications(context)) return
        val target = store.targetAttendancePercent.toDouble()
        val short = AttendancePlanner.shortPapers(snapshot, target)
        if (short.isNotEmpty()) return

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        ensureChannels(context, manager)
        val openAttendance = tabPendingIntent(context, 1001, PrimaryTab.ATTENDANCE)

        val age = nowMillis - store.lastWeeklyDigestAt
        if (snapshot.overallHeld > 0 && (store.lastWeeklyDigestAt == 0L || age >= WEEKLY_DIGEST_INTERVAL_MS)) {
            val minSafePaper = snapshot.attendance
                .filter { it.hasClasses }
                .map { it to AttendancePlanner.plan(it, target) }
                .filter { it.second.safe }
                .minByOrNull { it.second.canMiss }
            val overallPlan = AttendancePlanner.overallPlan(snapshot, target)
            val board = AttendanceSummary.board(snapshot)
            val lead = if (board.lines.isEmpty()) {
                "Attendance"
            } else {
                board.lines.joinToString(", ") { "${it.label} ${it.percentText}" } + " (${board.caption.lowercase(Locale.US)})"
            }
            val own = AttendanceSummary.ownSumShort(snapshot).let { if (it.isBlank()) "" else " · $it" }
            val marginText = if (minSafePaper != null) {
                val (paper, plan) = minSafePaper
                String.format(
                    Locale.US,
                    " · Safe across subjects. Tightest margin: %s (can miss %d).",
                    paper.paperName,
                    plan.canMiss
                )
            } else {
                String.format(
                    Locale.US,
                    " · Can miss up to %d classes on that figure.",
                    overallPlan.canMiss
                )
            }
            val digestText = lead + own + marginText
            val digestNotif = NotificationCompat.Builder(context, CHANNEL_ATTENDANCE)
                .setSmallIcon(R.drawable.ic_school)
                .setContentTitle(context.getString(R.string.notif_attendance_digest_title))
                .setContentText(digestText)
                .setStyle(NotificationCompat.BigTextStyle().bigText(digestText))
                .setContentIntent(openAttendance)
                .setAutoCancel(true)
                .build()
            val posted = runCatching {
                manager.notify(1003, digestNotif)
                true
            }.getOrDefault(false)
            if (posted) {
                store.lastWeeklyDigestAt = nowMillis
            }
        }
    }

    fun notifyUpcomingExams(
        context: Context,
        store: SecureStore,
        exams: ExamResult?,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        if (!shouldNotifyUpcomingExams(store.examReminders) || !canPostNotifications(context) || exams == null) return
        val soonWindow = nowMillis + 36L * 60L * 60L * 1000L
        val soon = ExamsRepository.upcomingExams(exams.entries, nowMillis)
            .filter { it.whenMillis in (nowMillis + 1)..soonWindow }
        if (soon.isEmpty()) return

        val sig = soon.joinToString("|") { "${it.code}:${it.dateText}" }
        if (sig == store.lastExamReminderSignature) return

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        ensureChannels(context, manager)

        val first = soon.first()
        val extra = if (soon.size > 1) " (+${soon.size - 1} more upcoming)" else ""
        val name = first.paperName.ifBlank { "Exam paper" }
        val body = "$name on ${first.dateText} ${first.timeText}$extra".trim()
        val openExams = tabPendingIntent(context, 1002, PrimaryTab.ACADEMICS, AcademicsTab.EXAMS)
        val notif = NotificationCompat.Builder(context, CHANNEL_EXAMS)
            .setSmallIcon(R.drawable.ic_school)
            .setContentTitle(context.getString(R.string.notif_exam_upcoming_title))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openExams)
            .setAutoCancel(true)
            .build()
        val posted = runCatching {
            manager.notify(1002, notif)
            true
        }.getOrDefault(false)
        if (posted) {
            store.lastExamReminderSignature = sig
        }
    }

    /**
     * Posts a high-priority notification when the Android package installer requires user
     * confirmation while the app is backgrounded (avoids Android 14/15 BAL blocks).
     */
    fun notifyUpdateActionRequired(
        context: Context,
        title: String,
        body: String,
        confirmIntent: Intent? = null
    ) {
        if (!canPostNotifications(context)) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        ensureChannels(context, manager)
        val contentIntent = if (confirmIntent != null) {
            PendingIntent.getActivity(
                context,
                1004,
                confirmIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            val openApp = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_UPDATES, true)
            }
            PendingIntent.getActivity(
                context,
                1004,
                openApp,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
        val notif = NotificationCompat.Builder(context, CHANNEL_UPDATES)
            .setSmallIcon(R.drawable.ic_school)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(contentIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(1004, notif) }
    }

    /**
     * Says a newer version is waiting, without the app being open. Tapping it, or its Update
     * action, opens the app on the update so the student can read what changed and install it.
     */
    fun notifyUpdateAvailable(context: Context, versionName: String, tagName: String) {
        if (!canPostNotifications(context)) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        ensureChannels(context, manager)
        val label = versionName.ifBlank { tagName.removePrefix("v") }
        val openApp = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_UPDATES, true)
        }
        val pending = PendingIntent.getActivity(
            context,
            1005,
            openApp,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val body = UpdateCopy.updateReadyNotification(label)
        val notif = NotificationCompat.Builder(context, CHANNEL_UPDATES)
            .setSmallIcon(R.drawable.ic_school)
            .setLargeIcon(appMark(context))
            .setContentTitle(UpdateCopy.NOTIFICATION_UPDATE_READY_TITLE)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .addAction(0, UpdateCopy.BUTTON_UPDATE, pending)
            .build()
        runCatching { manager.notify(1005, notif) }
    }

    /**
     * Says the update finished, and is the app's way of coming back on its own.
     *
     * When [openItself] is true the note carries a full-screen intent. With the screen off, locked
     * or on an always-on display, Android launches the app itself, so it is simply there when the
     * student looks. When they are already using the phone Android deliberately shows a heads-up
     * instead of taking the screen, which is one tap. Neither case is a promise: this is the
     * mechanism the phone offers, and the notification is always there as the floor.
     */
    fun notifyUpdateFinished(
        context: Context,
        versionName: String,
        openItself: Boolean = false
    ) {
        if (!canPostNotifications(context)) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        ensureChannels(context, manager)
        val body = UpdateCopy.updatedNotification(versionName)
        val openApp = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            1005,
            openApp,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_UPDATE_FINISHED)
            .setSmallIcon(R.drawable.ic_school)
            .setLargeIcon(appMark(context))
            .setContentTitle(UpdateCopy.NOTIFICATION_UPDATED_TITLE)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pending)
            .addAction(0, UpdateCopy.NOTIFICATION_OPEN, pending)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true)
        if (openItself) {
            // Same mechanism as a two-step verification prompt. Android shows this as a heads-up
            // when the student is using the phone, and launches the app when they are not.
            builder.setFullScreenIntent(pending, true)
        }
        runCatching { manager.notify(1005, builder.build()) }
    }
}