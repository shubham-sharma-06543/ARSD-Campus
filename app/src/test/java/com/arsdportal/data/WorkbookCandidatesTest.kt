package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which workbooks a week is read from, and how two workbooks' classes merge. */
class WorkbookCandidatesTest {

    private fun link(title: String) = DepartmentTimetableLink(title = title, url = "https://example.test/$title")

    private fun cls(day: Int, start: String, subject: String) = AutoTimetableClass(
        day = day, start = start, end = "10:00", periodLabel = "I", subject = subject
    )

    @Test
    fun theElectiveWorkbooksAreNamedAsSuch() {
        assertTrue(WorkbookCandidates.isElectiveWorkbook("16 SEC & VAC (3RD & 5TH SEMESTER)"))
        assertTrue(WorkbookCandidates.isElectiveWorkbook("11 GE III & V SEMESTER"))
        assertTrue(WorkbookCandidates.isElectiveWorkbook("01 AEC EVS (ENVIRONMENTAL SCIENCE)"))
        assertFalse(WorkbookCandidates.isElectiveWorkbook("14 PHYSICS (HONS.)"))
    }

    @Test
    fun theOwnCourseWorkbookIsFoundByItsName() {
        assertTrue(WorkbookCandidates.isOwnCourseWorkbook("15 POLITICAL SCIENCE (HONS.)", "Political Science"))
        assertFalse(WorkbookCandidates.isOwnCourseWorkbook("14 PHYSICS (HONS.)", "Political Science"))
    }

    @Test
    fun candidatesAreTheOwnCourseFirstThenTheElectives() {
        val links = listOf(
            link("14 PHYSICS (HONS.)"),
            link("16 SEC & VAC (3RD & 5TH SEMESTER)"),
            link("15 POLITICAL SCIENCE (HONS.)"),
            link("11 GE III & V SEMESTER")
        )
        val picked = WorkbookCandidates.candidates(links, "Political Science").map { it.title }
        assertEquals(
            listOf("15 POLITICAL SCIENCE (HONS.)", "16 SEC & VAC (3RD & 5TH SEMESTER)", "11 GE III & V SEMESTER"),
            picked
        )
    }

    @Test
    fun aClassInTwoWorkbooksIsKeptOnceFromTheFirst() {
        val merged = WorkbookCandidates.mergeWeeks(
            listOf(
                "15 POLITICAL SCIENCE" to listOf(cls(1, "09:00", "Understanding Political Theory")),
                "16 SEC & VAC" to listOf(cls(1, "09:00", "Understanding Political Theory"), cls(2, "10:00", "Digital Empowerment"))
            )
        )
        assertEquals(2, merged.size)
        assertEquals("15 POLITICAL SCIENCE", merged.first { it.subject.startsWith("Understanding") }.sourceWorkbook)
        assertEquals("16 SEC & VAC", merged.first { it.subject == "Digital Empowerment" }.sourceWorkbook)
    }
}
