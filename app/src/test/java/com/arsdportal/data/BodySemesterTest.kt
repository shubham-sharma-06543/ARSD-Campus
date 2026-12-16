package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
