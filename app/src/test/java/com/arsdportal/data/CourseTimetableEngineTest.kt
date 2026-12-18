package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CourseTimetableEngineTest {

    @Test
    fun parseTimeRangePreservesMorningStartBeforeAfternoonEnd() {
        val range = CourseTimetableEngine.parseTimeRange("11:30 AM - 12:30 PM")
        assertNotNull(range)
        assertEquals("11:30", range!!.first)
        assertEquals("12:30", range.second)

        val afternoon = CourseTimetableEngine.parseTimeRange("1:30 PM - 2:30 PM")
        assertNotNull(afternoon)
        assertEquals("13:30", afternoon!!.first)
        assertEquals("14:30", afternoon.second)
    }

    @Test
    fun inferStudentSectionIgnoresDegreePrefixLikeBa() {
        val snap = Snapshot(
            papers = listOf(
                PaperDetail("2322101101", "Political Theory", section = "BA"),
                PaperDetail("2322101102", "Constitutional Government", section = "Sec C")
            )
        )
        assertEquals("C", CourseTimetableEngine.inferStudentSection(snap))
    }

    @Test
    fun pickCourseWorkbookExcludesStandaloneGeSecVacWorkbooks() {
        val session = CourseTimetableEngine.AcademicSessionInfo("2026-27", true, "Odd Sem (Jul–Dec)")
        val links = listOf(
            DepartmentTimetableLink("GE Courses All Colleges", "https://arsdcollege.ac.in/time-table/ge.xlsx"),
            DepartmentTimetableLink("B.A. (Hons.) Political Science", "https://arsdcollege.ac.in/time-table/pol.xlsx")
        )
        val picked = CourseTimetableEngine.pickCourseWorkbook(links, "B.A. (Hons.) Political Science", session)
        assertEquals("B.A. (Hons.) Political Science", picked?.title)

        val noMatch = CourseTimetableEngine.pickCourseWorkbook(
            listOf(DepartmentTimetableLink("SEC and VAC Timetable", "https://arsdcollege.ac.in/time-table/sec_vac.xlsx")),
            "B.A. (Hons.) History",
            session
        )
        assertNull(noMatch)
    }

    @Test
    fun pickCourseWorkbookDoesNotMatchCsInsidePhysicsOrMathematics() {
        val session = CourseTimetableEngine.AcademicSessionInfo("2026-27", true, "Odd Sem (Jul–Dec)")
        val onlyPhysics = listOf(
            DepartmentTimetableLink("B.Sc. (Hons.) Physics", "https://arsdcollege.ac.in/time-table/phy.xlsx"),
            DepartmentTimetableLink("B.Sc. (Hons.) Mathematics", "https://arsdcollege.ac.in/time-table/math.xlsx")
        )
        assertNull(CourseTimetableEngine.pickCourseWorkbook(onlyPhysics, "B.Sc. (Hons.) Computer Science", session))

        val withCs = onlyPhysics + DepartmentTimetableLink(
            "B.Sc. (Hons.) Computer Science",
            "https://arsdcollege.ac.in/time-table/cs.xlsx"
        )
        assertEquals(
            "B.Sc. (Hons.) Computer Science",
            CourseTimetableEngine.pickCourseWorkbook(withCs, "B.Sc. (Hons.) Computer Science", session)?.title
        )
    }

    @Test
    fun collectRegisteredPapersKeepsMultipleUncodedPapersSeparate() {
        val snap = Snapshot(
            papers = listOf(
                PaperDetail("", "Environmental Studies"),
                PaperDetail("", "Communication Skills")
            )
        )
        val collected = CourseTimetableEngine.collectRegisteredPapers(snap)
        assertEquals(2, collected.size)
        assertEquals(setOf("Environmental Studies", "Communication Skills"), collected.map { it.second }.toSet())
    }
}
