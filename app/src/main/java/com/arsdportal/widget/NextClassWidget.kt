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
import com.arsdportal.AcademicsTab
import com.arsdportal.MainActivity
import com.arsdportal.PrimaryTab
import com.arsdportal.R
import com.arsdportal.data.ClassSlot
import com.arsdportal.data.SecureStore
import com.arsdportal.data.TimetableCodec
import com.arsdportal.notifications.ArsdAlerts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Calendar

internal data class NextClassWidgetUiModel(
    val tag: String,
    val subject: String,
    val time: String?,
    val meta: String,
    val contentDescription: String
)

/**
 * Home-screen widget showing the student's ongoing or next scheduled class today.
 * Never performs keystore or JSON decoding on the main thread.
 */
class NextClassWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        if (ids.isEmpty()) return
        val appCtx = context.applicationContext
        val open = openTimetableIntent(appCtx)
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

        internal fun loadingPlaceholder(): NextClassWidgetUiModel = NextClassWidgetUiModel(
            tag = "TIMETABLE",
            subject = "Loading timetable...",
            time = null,
            meta = "Updating class schedule",
            contentDescription = "Timetable widget loading."
        )

        internal fun buildUiModel(
            signedIn: Boolean,
            locked: Boolean,
            slots: List<ClassSlot>,
            now: Calendar = Calendar.getInstance(),
            is24Hour: Boolean = false
        ): NextClassWidgetUiModel = when {
            !signedIn -> NextClassWidgetUiModel(
                tag = "TIMETABLE",
                subject = "Sign in to view classes",
                time = null,
                meta = "Tap to open ARSD Campus",
                contentDescription = "Timetable widget. Sign in to view classes."
            )
            locked -> NextClassWidgetUiModel(
                tag = "TIMETABLE",
                subject = "Locked",
                time = null,
                meta = "Unlock app to view classes",
                contentDescription = "Timetable widget locked. Unlock ARSD Campus to view."
            )
            slots.isEmpty() -> NextClassWidgetUiModel(
                tag = "TIMETABLE",
                subject = "No timetable saved",
                time = null,
                meta = "Tap to add or load Auto Timetable",
                contentDescription = "Timetable widget. No classes saved. Tap to add."
            )
            else -> {
                val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
                val todayIdx = TimetableCodec.todayIndex(now)
                val today = TimetableCodec.forDay(slots, todayIdx)
                val active = today.firstOrNull {
                    nowMin in TimetableCodec.minutes(it.start) until TimetableCodec.minutes(it.end)
                }
                val upcoming = today.firstOrNull { TimetableCodec.minutes(it.start) > nowMin }

                if (active != null) {
                    val range = TimetableCodec.formatRange(active, is24Hour)
                    val meta = listOfNotNull(
                        active.room.takeIf { it.isNotBlank() }?.let { "Room $it" },
                        active.teacher.takeIf { it.isNotBlank() }
                    ).joinToString(" · ").ifBlank { active.type }
                    NextClassWidgetUiModel(
                        tag = "NOW IN CLASS",
                        subject = active.subject,
                        time = range,
                        meta = meta,
                        contentDescription = "Now in class: ${active.subject}, $range, $meta."
                    )
                } else if (upcoming != null) {
                    val diff = TimetableCodec.minutes(upcoming.start) - nowMin
                    val tag = if (diff <= 60) "IN $diff MIN" else "UP NEXT TODAY"
                    val range = TimetableCodec.formatRange(upcoming, is24Hour)
                    val meta = listOfNotNull(
                        upcoming.room.takeIf { it.isNotBlank() }?.let { "Room $it" },
                        upcoming.teacher.takeIf { it.isNotBlank() }
                    ).joinToString(" · ").ifBlank { upcoming.type }
                    NextClassWidgetUiModel(
                        tag = tag,
                        subject = upcoming.subject,
                        time = range,
                        meta = meta,
                        contentDescription = "Up next: ${upcoming.subject}, $range, $meta."
                    )
                } else {
                    var nextSlot: Pair<String, ClassSlot>? = null
                    for (offset in 1..7) {
                        val checkIdx = ((todayIdx - 1 + offset) % 7) + 1
                        val dayList = TimetableCodec.forDay(slots, checkIdx)
                        if (dayList.isNotEmpty()) {
                            val lbl = if (offset == 1) "TOMORROW" else TimetableCodec.dayNames[checkIdx - 1].uppercase()
                            nextSlot = lbl to dayList.first()
                            break
                        }
                    }
                    if (nextSlot != null) {
                        val (lbl, slot) = nextSlot
                        val range = TimetableCodec.formatRange(slot, is24Hour)
                        val meta = listOfNotNull(
                            slot.room.takeIf { it.isNotBlank() }?.let { "Room $it" },
                            slot.teacher.takeIf { it.isNotBlank() }
                        ).joinToString(" · ").ifBlank { slot.type }
                        NextClassWidgetUiModel(
                            tag = "NEXT · $lbl",
                            subject = slot.subject,
                            time = range,
                            meta = meta,
                            contentDescription = "Next class $lbl: ${slot.subject}, $range, $meta."
                        )
                    } else {
                        NextClassWidgetUiModel(
                            tag = "TIMETABLE",
                            subject = "No upcoming classes",
                            time = null,
                            meta = "Tap to view timetable",
                            contentDescription = "Timetable widget. No upcoming classes."
                        )
                    }
                }
            }
        }

        fun refresh(context: Context) {
            val appCtx = context.applicationContext
            val manager = AppWidgetManager.getInstance(appCtx) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(appCtx, NextClassWidget::class.java))
            if (ids.isEmpty()) return
            if (Looper.myLooper() == Looper.getMainLooper()) {
                widgetScope.launch { runCatching { paintAllOffMain(appCtx, manager, ids) } }
            } else {
                // Reached from a background coroutine. A widget that cannot be drawn leaves the old
                // one in place; it must never take the app down with it.
                runCatching { paintAllOffMain(appCtx, manager, ids) }
            }
        }

        private fun openTimetableIntent(context: Context): PendingIntent = PendingIntent.getActivity(
            context,
            201,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(ArsdAlerts.EXTRA_OPEN_TAB, PrimaryTab.ACADEMICS.name)
                putExtra(ArsdAlerts.EXTRA_ACADEMICS_SUBTAB, AcademicsTab.TIMETABLE.name)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        private fun paintAllOffMain(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val store = runCatching { SecureStore(context) }.getOrNull()
            val signedIn = store?.hasStoredRecord() == true
            val locked = store?.biometricLock == true
            val slots = if (signedIn && !locked) {
                TimetableCodec.decodeJson(store?.timetableJson.orEmpty())
            } else emptyList()
            val model = buildUiModel(
                signedIn = signedIn,
                locked = locked,
                slots = slots,
                now = Calendar.getInstance(),
                is24Hour = android.text.format.DateFormat.is24HourFormat(context)
            )
            val open = openTimetableIntent(context)
            val views = buildRemoteViews(context, open, model)
            ids.forEach { id -> manager.updateAppWidget(id, views) }
        }

        private fun buildRemoteViews(
            context: Context,
            open: PendingIntent,
            model: NextClassWidgetUiModel
        ): RemoteViews = RemoteViews(context.packageName, R.layout.widget_next_class).apply {
            setOnClickPendingIntent(R.id.next_widget_root, open)
            setTextViewText(R.id.next_widget_tag, model.tag)
            setTextViewText(R.id.next_widget_subject, model.subject)
            if (!model.time.isNullOrBlank()) {
                setTextViewText(R.id.next_widget_time, model.time)
                setViewVisibility(R.id.next_widget_time, View.VISIBLE)
            } else {
                setViewVisibility(R.id.next_widget_time, View.GONE)
            }
            setTextViewText(R.id.next_widget_meta, model.meta)
            setContentDescription(R.id.next_widget_root, model.contentDescription)
        }
    }
}
