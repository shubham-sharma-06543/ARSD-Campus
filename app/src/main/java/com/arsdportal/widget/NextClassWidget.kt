package com.arsdportal.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.arsdportal.AcademicsTab
import com.arsdportal.MainActivity
import com.arsdportal.PrimaryTab
import com.arsdportal.R
import com.arsdportal.data.SecureStore
import com.arsdportal.data.TimetableCodec
import com.arsdportal.notifications.ArsdAlerts
import java.util.Calendar

/**
 * Home-screen widget showing the student's ongoing or next scheduled class today.
 * Respects logout and biometric lock privacy invariants.
 */
class NextClassWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { paint(context, manager, it) }
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, NextClassWidget::class.java))
            if (ids.isNotEmpty()) {
                ids.forEach { paint(context, manager, it) }
            }
        }

        private fun paint(context: Context, manager: AppWidgetManager, id: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_next_class)
            val store = runCatching { SecureStore(context) }.getOrNull()
            val signedIn = store?.hasStoredRecord() == true
            val locked = store?.biometricLock == true
            val slots = if (signedIn && !locked) {
                TimetableCodec.decodeJson(store?.timetableJson.orEmpty())
            } else emptyList()

            val openTimetable = PendingIntent.getActivity(
                context,
                201,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(ArsdAlerts.EXTRA_OPEN_TAB, PrimaryTab.ACADEMICS.name)
                    putExtra(ArsdAlerts.EXTRA_ACADEMICS_SUBTAB, AcademicsTab.TIMETABLE.name)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.next_widget_root, openTimetable)

            when {
                !signedIn -> {
                    views.setTextViewText(R.id.next_widget_tag, "TIMETABLE")
                    views.setTextViewText(R.id.next_widget_subject, "Sign in to view classes")
                    views.setViewVisibility(R.id.next_widget_time, View.GONE)
                    views.setTextViewText(R.id.next_widget_meta, "Tap to open ARSD Campus")
                    views.setContentDescription(R.id.next_widget_root, "Timetable widget. Sign in to view classes.")
                }
                locked -> {
                    views.setTextViewText(R.id.next_widget_tag, "TIMETABLE")
                    views.setTextViewText(R.id.next_widget_subject, "Locked")
                    views.setViewVisibility(R.id.next_widget_time, View.GONE)
                    views.setTextViewText(R.id.next_widget_meta, "Unlock app to view classes")
                    views.setContentDescription(R.id.next_widget_root, "Timetable widget locked. Unlock ARSD Campus to view.")
                }
                slots.isEmpty() -> {
                    views.setTextViewText(R.id.next_widget_tag, "TIMETABLE")
                    views.setTextViewText(R.id.next_widget_subject, "No timetable saved")
                    views.setViewVisibility(R.id.next_widget_time, View.GONE)
                    views.setTextViewText(R.id.next_widget_meta, "Tap to add or load Auto Timetable")
                    views.setContentDescription(R.id.next_widget_root, "Timetable widget. No classes saved. Tap to add.")
                }
                else -> {
                    val cal = Calendar.getInstance()
                    val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
                    val is24 = android.text.format.DateFormat.is24HourFormat(context)
                    val today = TimetableCodec.today(slots)
                    val active = today.firstOrNull {
                        nowMin in TimetableCodec.minutes(it.start) until TimetableCodec.minutes(it.end)
                    }
                    val upcoming = today.firstOrNull { TimetableCodec.minutes(it.start) > nowMin }

                    if (active != null) {
                        val range = TimetableCodec.formatRange(active, is24)
                        val meta = listOfNotNull(
                            active.room.takeIf { it.isNotBlank() }?.let { "Room $it" },
                            active.teacher.takeIf { it.isNotBlank() }
                        ).joinToString(" · ").ifBlank { active.type }
                        views.setTextViewText(R.id.next_widget_tag, "NOW IN CLASS")
                        views.setTextViewText(R.id.next_widget_subject, active.subject)
                        views.setTextViewText(R.id.next_widget_time, range)
                        views.setViewVisibility(R.id.next_widget_time, View.VISIBLE)
                        views.setTextViewText(R.id.next_widget_meta, meta)
                        views.setContentDescription(
                            R.id.next_widget_root,
                            "Now in class: ${active.subject}, $range, $meta."
                        )
                    } else if (upcoming != null) {
                        val diff = TimetableCodec.minutes(upcoming.start) - nowMin
                        val tag = if (diff <= 60) "IN $diff MIN" else "UP NEXT TODAY"
                        val range = TimetableCodec.formatRange(upcoming, is24)
                        val meta = listOfNotNull(
                            upcoming.room.takeIf { it.isNotBlank() }?.let { "Room $it" },
                            upcoming.teacher.takeIf { it.isNotBlank() }
                        ).joinToString(" · ").ifBlank { upcoming.type }
                        views.setTextViewText(R.id.next_widget_tag, tag)
                        views.setTextViewText(R.id.next_widget_subject, upcoming.subject)
                        views.setTextViewText(R.id.next_widget_time, range)
                        views.setViewVisibility(R.id.next_widget_time, View.VISIBLE)
                        views.setTextViewText(R.id.next_widget_meta, meta)
                        views.setContentDescription(
                            R.id.next_widget_root,
                            "Up next: ${upcoming.subject}, $range, $meta."
                        )
                    } else {
                        val todayIdx = TimetableCodec.todayIndex()
                        var nextSlot: Pair<String, com.arsdportal.data.ClassSlot>? = null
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
                            val range = TimetableCodec.formatRange(slot, is24)
                            val meta = listOfNotNull(
                                slot.room.takeIf { it.isNotBlank() }?.let { "Room $it" },
                                slot.teacher.takeIf { it.isNotBlank() }
                            ).joinToString(" · ").ifBlank { slot.type }
                            views.setTextViewText(R.id.next_widget_tag, "NEXT · $lbl")
                            views.setTextViewText(R.id.next_widget_subject, slot.subject)
                            views.setTextViewText(R.id.next_widget_time, range)
                            views.setViewVisibility(R.id.next_widget_time, View.VISIBLE)
                            views.setTextViewText(R.id.next_widget_meta, meta)
                            views.setContentDescription(
                                R.id.next_widget_root,
                                "Next class $lbl: ${slot.subject}, $range, $meta."
                            )
                        }
                    }
                }
            }
            manager.updateAppWidget(id, views)
        }
    }
}
