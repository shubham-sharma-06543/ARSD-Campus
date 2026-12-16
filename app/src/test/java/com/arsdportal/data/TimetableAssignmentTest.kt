package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Remembered assignments, proved on invented papers and an invented workbook. */
class TimetableAssignmentTest {

    private val papers = listOf(
        RegisteredPaper("111", "Paper One of Three"),
        RegisteredPaper("222", "Another Registered Paper")
    )

    private fun result(vararg classes: AutoTimetableClass) = AutoTimetableResult(
        coreWorkbookUrl = "https://example.test/files/department.xlsx",
        classes = classes.toList(),
        unmatchedCells = classes.count { it.isUnresolved }
    )

    private fun unresolvedCell(sheetText: String) = AutoTimetableClass(
        day = 1,
        start = "09:00",
        end = "09:50",
        periodLabel = "I",
        subject = sheetText,
        rawDetails = "$sheetText I-A R-T-1",
        isUnresolved = true
    )

    @Test
    fun anAssignmentNamesTheClassAndStopsCountingIt() {
        val cell = unresolvedCell("XYZ")
        val key = TimetableMatcher.assignmentStoreKey(
            "https://example.test/files/department.xlsx",
            TimetableMatcher.assignmentKey(cell.rawDetails)
        )
        val out = CourseTimetableEngine.applyAssignments(result(cell), mapOf(key to "111"), papers)
        assertEquals("Paper One of Three", out.classes.single().subject)
        assertFalse(out.classes.single().isUnresolved)
        assertEquals("XYZ I-A R-T-1", out.classes.single().rawDetails)
        assertEquals(0, out.unmatchedCells)
    }

    @Test
    fun anAssignmentForAnotherWorkbookIsNotInherited() {
        val cell = unresolvedCell("XYZ")
        val key = TimetableMatcher.assignmentStoreKey(
            "https://example.test/files/other-department.xlsx",
            TimetableMatcher.assignmentKey(cell.rawDetails)
        )
        val out = CourseTimetableEngine.applyAssignments(result(cell), mapOf(key to "111"), papers)
        assertTrue(out.classes.single().isUnresolved)
        assertEquals(1, out.unmatchedCells)
    }

    @Test
    fun anAssignmentToAPaperTheStudentNoLongerHasIsIgnored() {
        val cell = unresolvedCell("XYZ")
        val key = TimetableMatcher.assignmentStoreKey(
            "https://example.test/files/department.xlsx",
            TimetableMatcher.assignmentKey(cell.rawDetails)
        )
        val out = CourseTimetableEngine.applyAssignments(result(cell), mapOf(key to "999"), papers)
        assertTrue(out.classes.single().isUnresolved)
        assertEquals("XYZ", out.classes.single().subject)
    }
}
