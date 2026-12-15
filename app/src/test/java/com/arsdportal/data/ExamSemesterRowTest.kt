package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The university prints one paper code for several semesters, so a code and a date alone cannot
 * say which sitting is the student's. These rows are copied from the official December 2026
 * Generic Elective sheet: Programming using C++ (2344001101) appears four times, once for
 * semester 7 on 19-12 at 09:30, once for semester 1 on 23-12 at 02:30, once for semester 5 on
 * 24-12 at 02:30 and once again for semester 7 on 26-12 at 02:30.
 */
class ExamSemesterRowTest {

    private val sheet = "Generic Elective (GE)"
    private val url = "https://example.test/ge.pdf"

    // Each block is a date heading followed by the rows printed under it.
    // The date heading and the row under it, as the sheet prints them. The semester is the
    // number between the paper name and the paper code.
    private val officialSheet = """
        19-12-2026 09:30
        COMPUTER SCIENCE    7          2344001101   PROGRAMMING USING C++
        23-12-2026 02:30
        1          2344001101   PROGRAMMING USING C++
        24-12-2026 02:30
        5          2344001101    PROGRAMMING USING C++
        26-12-2026 02:30
        COMPUTER SCIENCE    7          2344001101   PROGRAMMING USING C++
    """.trimIndent()

    private fun rowsFor(semester: String) = ExamsRepository.parsePdfText(
        officialSheet, sheet, url, listOf("2344001101"), semester
    )

    @Test
    fun semesterOneKeepsOnlyTheTwentyThirdOfDecember() {
        val rows = rowsFor("1")
        assertEquals(1, rows.size)
        assertEquals("23-12-2026", rows.single().dateText)
        assertEquals("1", rows.single().semesterText)
        assertTrue(!rows.single().semesterUnverified)
    }

    @Test
    fun semesterFiveKeepsOnlyTheTwentyFourthOfDecember() {
        val rows = rowsFor("5")
        assertEquals(listOf("24-12-2026"), rows.map { it.dateText })
    }

    @Test
    fun semesterSevenKeepsItsTwoDatesAndNothingElse() {
        val rows = rowsFor("7")
        assertEquals(listOf("19-12-2026", "26-12-2026"), rows.map { it.dateText })
    }

    @Test
    fun aRomanSemesterFromThePortalBecomesTheNumberTheSheetPrints() {
        assertEquals("1", ExamsRepository.arabicSemester("I"))
        assertEquals("7", ExamsRepository.arabicSemester("VII"))
        assertEquals("", ExamsRepository.arabicSemester(""))
        assertEquals("", ExamsRepository.arabicSemester("Semester"))
    }

    @Test
    fun aRowThatNamesNoSemesterStaysVisibleButMarkedUnverified() {
        val text = """
            23-12-2026 02:30
            2344001101   PROGRAMMING USING C++
        """.trimIndent()
        val rows = ExamsRepository.parsePdfText(text, sheet, url, listOf("2344001101"), "1")
        assertEquals(1, rows.size)
        assertTrue(rows.single().semesterUnverified)
    }

    @Test
    fun withNoKnownSemesterEveryOfficialRowIsKept() {
        // Until the portal tells us his semester, the app must not pick one of the four.
        assertEquals(4, rowsFor("").size)
    }

    @Test
    fun thePaperNameIsComparedIgnoringCaseSpacingAndPunctuation() {
        assertEquals(
            ExamsRepository.NameVerdict.SAME,
            ExamsRepository.samePaperName("PROGRAMMING USING C++", "Programming using C++")
        )
        assertEquals(
            ExamsRepository.NameVerdict.SAME,
            ExamsRepository.samePaperName("PROGRAMMING  USING  C + +.", "Programming using C++")
        )
    }

    @Test
    fun aNameBrokenByALineWrapIsStillTheSamePaper() {
        assertEquals(
            ExamsRepository.NameVerdict.SAME,
            ExamsRepository.samePaperName("PROGRAMMING USING", "Programming Using C++")
        )
        assertEquals(
            ExamsRepository.NameVerdict.SAME,
            ExamsRepository.samePaperName("PROGRAMMING", "PROGRAMMING USING C++")
        )
    }

    @Test
    fun aGenuinelyDifferentNameIsNotTheSamePaper() {
        assertEquals(
            ExamsRepository.NameVerdict.DIFFERENT,
            ExamsRepository.samePaperName("DATA STRUCTURES", "Programming Using C++")
        )
    }

    @Test
    fun aRowWithAnotherPapersNameStaysVisibleAndIsMarked() {
        val text = """
            23-12-2026 02:30
            1          2344001101   DATA STRUCTURES
        """.trimIndent()
        val rows = ExamsRepository.parsePdfText(
            text, sheet, url, listOf("2344001101"), "1",
            mapOf("2344001101" to "Programming Using C++")
        )
        assertEquals(1, rows.size)
        assertTrue(rows.single().nameUnverified)
        assertTrue(rows.single().unsettled)
    }

    @Test
    fun aRowWithThePortalsOwnNameIsSettled() {
        val text = """
            23-12-2026 02:30
            1          2344001101   PROGRAMMING USING C++
        """.trimIndent()
        val rows = ExamsRepository.parsePdfText(
            text, sheet, url, listOf("2344001101"), "1",
            mapOf("2344001101" to "Programming using C++")
        )
        assertEquals(1, rows.size)
        assertTrue(!rows.single().unsettled)
    }

    @Test
    fun aTimePrintedOnceForTheWholeDocumentIsNotUsedAsAPapersTime() {
        val text = """
            COMMENCEMENT OF EXAMINATIONS 09:30 AM
            23-12-2026
            1          2344001101   PROGRAMMING USING C++
        """.trimIndent()
        val rows = ExamsRepository.parsePdfText(
            text, sheet, url, listOf("2344001101"), "1",
            mapOf("2344001101" to "Programming Using C++")
        )
        assertEquals(1, rows.size)
        assertEquals("", rows.single().timeText)
    }
}
