package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A refresh that found nothing must stay silent, and a sync that found three things must say three
 * things once.
 *
 * Robolectric supplies the Resources the summary reads its plural from.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RecordChangesTest {

    private val resources = org.robolectric.RuntimeEnvironment.getApplication().resources

    private fun attendance(name: String, held: Int, attended: Int) = PaperAttendance(
        paperCode = "1234",
        paperName = name,
        paperType = "Theory",
        held = held,
        attended = attended,
        faculty = "Dr. Nair",
        months = emptyList()
    )

    private fun snapshot(rows: List<PaperAttendance>, marks: List<MarksRow> = emptyList()) =
        Snapshot(profile = Profile(name = "AARAV"), attendance = rows, marks = marks, fetchedAt = 1L)

    @Test
    fun aFirstSyncIsNotNews() {
        val fresh = snapshot(listOf(attendance("Political Theory", 10, 9)))
        assertTrue(RecordDiff.between(previous = null, fresh = fresh).isEmpty)
    }

    @Test
    fun aRefreshThatFoundNothingIsSilent() {
        val rows = listOf(attendance("Political Theory", 10, 9))
        val changes = RecordDiff.between(previous = snapshot(rows), fresh = snapshot(rows))
        assertTrue(changes.isEmpty)
        assertEquals("", changes.summary(resources))
    }

    @Test
    fun aPaperThatMovedIsNamed() {
        val changes = RecordDiff.between(
            previous = snapshot(listOf(attendance("Political Theory", 10, 9))),
            fresh = snapshot(listOf(attendance("Political Theory", 12, 11)))
        )
        assertFalse(changes.isEmpty)
        assertEquals(listOf("Political Theory"), changes.attendance)
        assertEquals("Attendance updated for Political Theory", changes.summary(resources))
    }

    @Test
    fun severalChangesAreOneLine() {
        val before = snapshot(
            listOf(attendance("Political Theory", 10, 9), attendance("Hindi", 8, 4)),
            marks = listOf(MarksRow("1234", "Political Theory", ia = "8"))
        )
        val after = snapshot(
            listOf(attendance("Political Theory", 11, 10), attendance("Hindi", 8, 4)),
            marks = listOf(MarksRow("1234", "Political Theory", ia = "12"))
        )
        val changes = RecordDiff.between(previous = before, fresh = after)
        assertEquals(listOf("Political Theory"), changes.attendance)
        assertEquals(listOf("Political Theory"), changes.marks)
        assertEquals("Attendance updated for Political Theory · New marks for Political Theory", changes.summary(resources))
    }

    @Test
    fun aChangedExamTimeIsAChange() {
        val before = ExamResult(entries = listOf(ExamEntry("1234", "Political Theory", "18 Dec 2026", "2:30 pm", "sheet")))
        val after = ExamResult(entries = listOf(ExamEntry("1234", "Political Theory", "18 Dec 2026", "9:30 am", "sheet")))
        val changes = RecordDiff.between(
            previous = snapshot(emptyList()), fresh = snapshot(emptyList()),
            examsBefore = before, examsAfter = after
        )
        assertEquals(listOf("Political Theory"), changes.exams)
    }

    @Test
    fun aMovedClassIsAChange() {
        val before = listOf(ClassSlot("s1", 1, "09:30", "10:20", "Political Theory"))
        val after = listOf(ClassSlot("s1", 1, "11:30", "12:20", "Political Theory"))
        val changes = RecordDiff.between(
            previous = snapshot(emptyList()), fresh = snapshot(emptyList()),
            classesBefore = before, classesAfter = after
        )
        assertEquals(1, changes.timetable.size)
        assertEquals("Timetable changed", changes.summary(resources))
    }

    @Test
    fun aTimetableThatWasNeverSetIsNotNews() {
        val changes = RecordDiff.between(
            previous = snapshot(emptyList()), fresh = snapshot(emptyList()),
            classesBefore = emptyList(),
            classesAfter = listOf(ClassSlot("s1", 1, "09:30", "10:20", "Political Theory"))
        )
        assertTrue(changes.isEmpty)
    }
}
