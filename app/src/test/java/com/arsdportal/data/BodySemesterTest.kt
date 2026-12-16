package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The semester a sheet's own body states, which outranks the tab name. */
class BodySemesterTest {

    private fun sheet(name: String, subtitle: String) =
        XlsxSheetContent(name = name, subtitle = subtitle, daySchedules = emptyList(), fallbackRows = emptyList())

    @Test
    fun theBodyIsReadInEveryShapeTheSheetsUse() {
        assertEquals(1, CourseTimetableEngine.bodySemester(sheet("II(H)A", "Semester I")))
        assertEquals(3, CourseTimetableEngine.bodySemester(sheet("IV(H)", "III SEM")))
        assertEquals(3, CourseTimetableEngine.bodySemester(sheet("Sheet1", "B.A. (Prog) 3rd sem timetable")))
        assertEquals(1, CourseTimetableEngine.bodySemester(sheet("Sheet1", "First Year / I Semester")))
    }

    @Test
    fun aYearAloneStatesNoSemester() {
        assertNull(CourseTimetableEngine.bodySemester(sheet("Sheet1", "First Year")))
        assertNull(CourseTimetableEngine.bodySemester(sheet("I-A", "")))
    }

    @Test
    fun theBodyOutranksTheTabName() {
        val sheets = listOf(
            sheet("II(H)A", "Semester III"),
            sheet("III(H)A", "Semester V")
        )
        assertEquals("II(H)A", CourseTimetableEngine.pickBestSheet(sheets, 3, "")?.name)
    }

    @Test
    fun theFourthYearTabStatesSeventhSemester() {
        // "IV(H)" is the fourth year, which is semester VII. The tab numeral is a year, not a semester.
        assertEquals(7, CourseTimetableEngine.bodySemester(sheet("IV(H)", "BSc(H)Maths- VII Sem Riemann")))
    }

    @Test
    fun oneStrayLabelDoesNotOutvoteTheSheet() {
        // The GE workbook's Sem-3 tab carries one cell reading II among a full sheet of III.
        val day = XlsxDaySchedule(
            dayName = "Monday",
            entries = (1..12).map { i ->
                XlsxPeriodCell(
                    periodLabel = "$i",
                    timeLabel = "",
                    details = if (i == 7) "Paper Two Sem II R-1" else "Paper One Sem III R-1"
                )
            }
        )
        val sheet = XlsxSheetContent(
            name = "Sem-3",
            subtitle = "",
            daySchedules = listOf(day),
            fallbackRows = emptyList()
        )
        val evidence = CourseTimetableEngine.semesterEvidence(sheet)
        assertEquals(3, evidence.semester)
        assertEquals(11, evidence.count)
        assertEquals(2, evidence.runnerUp)
        assertFalse(evidence.disagrees)
    }

    @Test
    fun aSheetSplitNearHalfDisagreesWithItself() {
        val day = XlsxDaySchedule(
            dayName = "Monday",
            entries = (1..10).map { i ->
                XlsxPeriodCell(
                    periodLabel = "$i",
                    timeLabel = "",
                    details = if (i <= 6) "Paper One Sem III R-1" else "Paper Two Sem V R-1"
                )
            }
        )
        val sheet = XlsxSheetContent(name = "Sheet1", subtitle = "", daySchedules = listOf(day), fallbackRows = emptyList())
        val evidence = CourseTimetableEngine.semesterEvidence(sheet)
        assertNull(evidence.semester)
        assertTrue(evidence.disagrees)
    }

    @Test
    fun theRealMathematicsLabelWinsForItsTrueSemester() {
        // The label text as the file prints it, repeated ten times, on a tab named II(H)A.
        val label = "BSc(H)Maths- III Sem Riemann-RKB (R-36)"
        val day = XlsxDaySchedule(
            dayName = "Monday",
            entries = (1..10).map { i -> XlsxPeriodCell(periodLabel = "$i", timeLabel = "", details = label) }
        )
        val sheet = XlsxSheetContent(name = "II(H)A", subtitle = "", daySchedules = listOf(day), fallbackRows = emptyList())
        val evidence = CourseTimetableEngine.semesterEvidence(sheet)
        assertEquals(3, evidence.semester)
        assertEquals(10, evidence.count)
        assertEquals(0, evidence.runnerUpCount)
        assertEquals("II(H)A", CourseTimetableEngine.pickBestSheet(listOf(sheet), 3, "")?.name)
    }
}
