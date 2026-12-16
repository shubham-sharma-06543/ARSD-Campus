package com.arsdportal.data

import android.content.res.Resources
import com.arsdportal.R

/**
 * What a sync found that is actually new.
 *
 * A refresh that found nothing must never become a notification, so this compares what was saved
 * with what the portal just said, field by field, and reports only real differences. Several
 * differences in one sync are carried together, so the student gets one notification that says
 * what changed rather than five that say a refresh happened.
 */
data class RecordChanges(
    val attendance: List<String> = emptyList(),
    val marks: List<String> = emptyList(),
    val exams: List<String> = emptyList(),
    val timetable: List<String> = emptyList()
) {
    val isEmpty: Boolean
        get() = attendance.isEmpty() && marks.isEmpty() && exams.isEmpty() && timetable.isEmpty()

    /**
     * One line naming what changed, for the body of a single notification.
     *
     * The count comes from the app's plural resources, so the word beside it is the phone's
     * language rather than an "s" added in Kotlin. The caller has the context this needs.
     */
    fun summary(resources: Resources): String {
        val parts = ArrayList<String>(4)
        if (attendance.isNotEmpty()) {
            parts.add(
                if (attendance.size == 1) "Attendance updated for ${attendance.first()}"
                else "Attendance updated for ${resources.getQuantityString(R.plurals.papers, attendance.size, attendance.size)}"
            )
        }
        if (marks.isNotEmpty()) {
            parts.add(
                if (marks.size == 1) "New marks for ${marks.first()}"
                else "New marks for ${resources.getQuantityString(R.plurals.papers, marks.size, marks.size)}"
            )
        }
        if (exams.isNotEmpty()) {
            parts.add(
                if (exams.size == 1) "Exam update for ${exams.first()}"
                else "Exam updates for ${resources.getQuantityString(R.plurals.papers, exams.size, exams.size)}"
            )
        }
        if (timetable.isNotEmpty()) {
            parts.add(if (timetable.size == 1) "Timetable changed" else "Timetable changed in ${timetable.size} places")
        }
        return parts.joinToString(" · ")
    }
}

object RecordDiff {

    /**
     * The difference between the record that was saved and the one just read. A first sync has
     * nothing to compare against, so it is not news and reports nothing.
     */
    fun between(
        previous: Snapshot?,
        fresh: Snapshot,
        examsBefore: ExamResult? = null,
        examsAfter: ExamResult? = null,
        classesBefore: List<ClassSlot> = emptyList(),
        classesAfter: List<ClassSlot> = emptyList()
    ): RecordChanges {
        if (previous == null) return RecordChanges()

        val attendance = changedAttendance(previous.attendance, fresh.attendance)
        val marks = changedMarks(previous.marks, fresh.marks)
        val exams = changedExams(examsBefore, examsAfter)
        val timetable = changedTimetable(classesBefore, classesAfter)
        return RecordChanges(attendance, marks, exams, timetable)
    }

    private fun changedAttendance(before: List<PaperAttendance>, after: List<PaperAttendance>): List<String> {
        val old = before.associateBy { it.paperCode.ifBlank { it.paperName } }
        return after.mapNotNull { now ->
            val key = now.paperCode.ifBlank { now.paperName }
            val was = old[key] ?: return@mapNotNull null
            // Compare the figures the app shows, not the raw month sums: a revision the
            // college makes to its own total is a change the student should hear about.
            if (was.effectiveHeld == now.effectiveHeld &&
                was.effectiveAttended == now.effectiveAttended
            ) null else now.paperName
        }.distinct()
    }

    private fun changedMarks(before: List<MarksRow>, after: List<MarksRow>): List<String> {
        val old = before.associateBy { it.paperCode.ifBlank { it.paperName } }
        return after.mapNotNull { now ->
            val key = now.paperCode.ifBlank { now.paperName }
            val was = old[key]
            val changed = was == null || was.maxIa != now.maxIa || was.ia != now.ia ||
                was.maxTu != now.maxTu || was.tu != now.tu ||
                was.classTest != now.classTest || was.maxClassTest != now.maxClassTest ||
                was.assignment != now.assignment || was.maxAssignment != now.maxAssignment
            if (changed) now.paperName else null
        }.distinct()
    }

    private fun changedExams(before: ExamResult?, after: ExamResult?): List<String> {
        if (before == null || after == null) return emptyList()
        val old = before.entries.associateBy { it.code }
        return after.entries.mapNotNull { now ->
            val was = old[now.code]
            val changed = was == null || was.dateText != now.dateText || was.timeText != now.timeText
            if (changed) now.paperName.ifBlank { now.code } else null
        }.distinct()
    }

    private fun changedTimetable(before: List<ClassSlot>, after: List<ClassSlot>): List<String> {
        if (before.isEmpty()) return emptyList()
        val old = before.associateBy { it.id }
        val now = after.associateBy { it.id }
        val touched = ArrayList<String>()
        for ((id, slot) in now) {
            val was = old[id]
            if (was == null || was.day != slot.day || was.start != slot.start ||
                was.end != slot.end || was.subject != slot.subject
            ) {
                touched.add(slot.id)
            }
        }
        for (id in old.keys) if (id !in now) touched.add(id)
        return touched.distinct()
    }
}
