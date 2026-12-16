package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Picking the right sheet, and the right block inside a sheet, from the sixteen real workbooks.
 *
 * The names below are the college's own, including the abbreviations that used to be read as
 * section letters and the single sheet that holds four semesters stacked.
 */
class TimetableSheetPickTest {

    private fun cell(details: String, time: String = "10:30AM - 11:30AM") =
        XlsxPeriodCell(periodLabel = "II", timeLabel = time, details = details)

    private fun sheet(name: String, days: List<Pair<String, String>>, subtitle: String = ""): XlsxSheetContent =
        XlsxSheetContent(
            name = name,
            subtitle = subtitle,
            daySchedules = days.map { (day, details) -> XlsxDaySchedule(day, listOf(cell(details))) },
            fallbackRows = emptyList()
        )

    private val physicsSheets = listOf(
        sheet("B.Sc(H) PH- Sec-A 1st Sem", listOf("Monday" to "APS", "Tuesday" to "MK")),
        sheet("B.Sc(H) PH- Sec-B 1st Sem", listOf("Monday" to "AS", "Tuesday" to "BS")),
        sheet("B.Sc(H) PH- Sec-A 3rd Sem", listOf("Monday" to "PC", "Tuesday" to "AVB")),
        sheet("B.Sc(H) PH- Sec-B 3rd Sem", listOf("Monday" to "GUEST", "Tuesday" to "MK"))
    )

    @Test
    fun aSectionLetterInsideACourseNameIsNotASection() {
        // "B.Sc(H)" carries a "B", and that used to make the Sec-A sheet match a section-B student.
        val forB = CourseTimetableEngine.pickBestSheet(physicsSheets, targetSem = 1, section = "B")
        assertEquals("B.Sc(H) PH- Sec-B 1st Sem", forB?.name)
        val forA = CourseTimetableEngine.pickBestSheet(physicsSheets, targetSem = 1, section = "A")
        assertEquals("B.Sc(H) PH- Sec-A 1st Sem", forA?.name)
        val thirdB = CourseTimetableEngine.pickBestSheet(physicsSheets, targetSem = 3, section = "B")
        assertEquals("B.Sc(H) PH- Sec-B 3rd Sem", thirdB?.name)
    }

    @Test
    fun aTrailingSectionLetterStillCounts() {
        val sheets = listOf(
            sheet("H 1st Sem A", listOf("Monday" to "Anupriya")),
            sheet("H 1st Sem B", listOf("Monday" to "Kokila"))
        )
        assertEquals("H 1st Sem B", CourseTimetableEngine.pickBestSheet(sheets, 1, "B")?.name)
    }

    @Test
    fun aWorkbookWhoseTabsAreCalledSheetOneIsReadByItsHeader() {
        // The AEC and Chemistry workbooks name their tabs "Sheet1" and "Sheet2". The name filter
        // used to drop them before the semester printed in row 3 was ever read.
        val sheets = listOf(
            sheet("Sheet1", listOf("Monday" to "EVS Theory"), subtitle = "First Year I Semester"),
            sheet("Sheet2", listOf("Monday" to "EVS Theory"), subtitle = "Second Year III Semester")
        )
        assertEquals("Sheet1", CourseTimetableEngine.pickBestSheet(sheets, 1, "")?.name)
        assertEquals("Sheet2", CourseTimetableEngine.pickBestSheet(sheets, 3, "")?.name)
    }

    @Test
    fun aSheetThatIsNotATimetableIsNotACandidate() {
        val sheets = listOf(
            sheet("Sheet3", emptyList()),
            sheet("I SEM A", listOf("Monday" to "RS DSC-IMME R-24"))
        )
        assertEquals("I SEM A", CourseTimetableEngine.pickBestSheet(sheets, 1, "A")?.name)
    }

    private val stacked = XlsxSheetContent(
        name = "Sheet1",
        subtitle = "",
        daySchedules = listOf(
            XlsxDaySchedule("Monday", listOf(cell("BSc(H) Chem Sem I Sec A Physical Chemistry Theo"))),
            XlsxDaySchedule("Tuesday", listOf(cell("BSc(H) Chem Sem I Sec A Organic Chemistry Theo"))),
            XlsxDaySchedule("Wednesday", listOf(cell("BSc(H) Chem Sem I Sec A Inorganic Chemistry Theo"))),
            XlsxDaySchedule("Monday", listOf(cell("BSc(H) Chem Sem III Sec B Physical Chem Theo"))),
            XlsxDaySchedule("Tuesday", listOf(cell("BSc(H) Chem Sem III Sec B Organic Chem Theo"))),
            XlsxDaySchedule("Wednesday", listOf(cell("BSc(H) Chem Sem III Sec B Inorganic Chem Theo")))
        ),
        fallbackRows = emptyList()
    )

    @Test
    fun aStackedSheetIsSplitAtEachRepeatedDayHeader() {
        val blocks = CourseTimetableEngine.splitBlocks(stacked)
        assertEquals(2, blocks.size)
        assertEquals(3, blocks[0].daySchedules.size)
        assertTrue(blocks[0].daySchedules.first().entries.first().details.contains("Sem I"))
        assertTrue(blocks[1].daySchedules.first().entries.first().details.contains("Sem III"))
    }

    @Test
    fun theBlockForTheStudentIsTheOneWithTheirSemesterAndSection() {
        val first = CourseTimetableEngine.pickBlock(stacked, targetSem = 1, section = "A")
        assertNotNull(first)
        assertTrue(first!!.block.daySchedules.first().entries.first().details.contains("Sem I Sec A"))
        assertTrue(first.matchedSection)
        val thirdB = CourseTimetableEngine.pickBlock(stacked, targetSem = 3, section = "B")
        assertTrue(thirdB!!.block.daySchedules.first().entries.first().details.contains("Sem III Sec B"))
        assertTrue(thirdB.matchedSection)
    }

    @Test
    fun aStackedSheetWithNoMatchingBlockIsNotReadAtAll() {
        // Semester V is not in this sheet, so there is no block to show, and a week built from
        // both blocks would be two semesters in one.
        assertNull(CourseTimetableEngine.pickBlock(stacked, targetSem = 5, section = "A"))
    }

    @Test
    fun anOrdinarySheetIsItsOwnBlock() {
        val single = sheet("I SEM A", listOf("Monday" to "RS DSC-IMME", "Tuesday" to "SN DSC-ISE"))
        val pick = CourseTimetableEngine.pickBlock(single, 1, "A")
        assertSame(single, pick?.block)
        // The sheet name says A, but the block itself said nothing about a section, so the caller
        // must not claim one.
        assertEquals(false, pick?.matchedSection)
    }

    /** Two blocks of the same semester, whose section is written in a header row, not in every cell. */
    private val sameSemester = XlsxSheetContent(
        name = "Sheet1",
        subtitle = "",
        daySchedules = listOf(
            XlsxDaySchedule("Monday", listOf(cell("Section A"))),
            XlsxDaySchedule("Tuesday", listOf(cell("BSc(H) Chem Sem I Physical Chemistry Theo"))),
            XlsxDaySchedule("Wednesday", listOf(cell("BSc(H) Chem Sem I Physical Chemistry Lab"))),
            XlsxDaySchedule("Monday", listOf(cell("Section B"))),
            XlsxDaySchedule("Tuesday", listOf(cell("BSc(H) Chem Sem I Organic Chemistry Theo"))),
            XlsxDaySchedule("Wednesday", listOf(cell("BSc(H) Chem Sem I Organic Chemistry Lab")))
        ),
        fallbackRows = emptyList()
    )

    @Test
    fun twoBlocksOfTheSameSemesterAreToldApartByTheSectionEachOneStates() {
        val forB = CourseTimetableEngine.pickBlock(sameSemester, targetSem = 1, section = "B")
        assertNotNull(forB)
        assertTrue(forB!!.matchedSection)
        assertTrue(forB.block.daySchedules.first().entries.first().details.contains("Section B"))
        val forA = CourseTimetableEngine.pickBlock(sameSemester, targetSem = 1, section = "A")
        assertTrue(forA!!.block.daySchedules.first().entries.first().details.contains("Section A"))
    }

    @Test
    fun aSectionNeitherBlockStatesIsNotGuessed() {
        // Both blocks are semester I and neither says C, so there is no answer, and the first one
        // is not quietly taken as if it were.
        assertNull(CourseTimetableEngine.pickBlock(sameSemester, targetSem = 1, section = "C"))
    }

    @Test
    fun oneBlockOfASemesterIsTakenAndOnlyTheSemesterIsClaimed() {
        // Two blocks, one of semester I and one of semester III, asked for without a section: the
        // single semester-I block is unambiguous, and no section is claimed for it.
        val pick = CourseTimetableEngine.pickBlock(stacked, targetSem = 1, section = "")
        assertNotNull(pick)
        assertEquals(false, pick!!.matchedSection)
    }
}
