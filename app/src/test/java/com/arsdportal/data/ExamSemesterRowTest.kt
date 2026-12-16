package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        19-12-2026 09:30 AM
        COMPUTER SCIENCE    7          2344001101   PROGRAMMING USING C++
        23-12-2026 02:30 PM
        1          2344001101   PROGRAMMING USING C++
        24-12-2026 02:30 PM
        5          2344001101    PROGRAMMING USING C++
        26-12-2026 02:30 PM
        COMPUTER SCIENCE    7          2344001101   PROGRAMMING USING C++
    """.trimIndent()

    private val names = mapOf("2344001101" to "Programming Using C++")

    private fun rowsFor(semester: String) = ExamsRepository.parsePdfText(
        officialSheet, sheet, url, listOf("2344001101"), semester, names
    )

    @Test
    fun semesterOneKeepsOnlyTheTwentyThirdOfDecember() {
        val rows = rowsFor("1")
        assertEquals(1, rows.size)
        assertEquals("23-12-2026", rows.single().dateText)
        // Kept because the row prints its own semester, not because one was carried down to it.
        assertFalse(rows.single().semesterCarried)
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
    fun aRowThatNamesNoSemesterIsDropped() {
        val text = """
            23-12-2026 02:30 PM
            2344001101   PROGRAMMING USING C++
        """.trimIndent()
        val rows = ExamsRepository.parsePdfText(text, sheet, url, listOf("2344001101"), "1", names)
        assertTrue(rows.isEmpty())
    }

    @Test
    fun withNoKnownSemesterNothingIsShown() {
        // Fail closed: with no semester to check against, no row can be shown.
        assertTrue(rowsFor("").isEmpty())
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
    fun aRowWithAnotherPapersNameIsDropped() {
        val text = """
            23-12-2026 02:30 PM
            1          2344001101   DATA STRUCTURES
        """.trimIndent()
        val rows = ExamsRepository.parsePdfText(
            text, sheet, url, listOf("2344001101"), "1",
            mapOf("2344001101" to "Programming Using C++")
        )
        assertTrue(rows.isEmpty())
    }

    @Test
    fun aRowWithThePortalsOwnNameIsSettled() {
        val text = """
            23-12-2026 02:30 PM
            1          2344001101   PROGRAMMING USING C++
        """.trimIndent()
        val rows = ExamsRepository.parsePdfText(
            text, sheet, url, listOf("2344001101"), "1",
            mapOf("2344001101" to "Programming using C++")
        )
        assertEquals(1, rows.size)
    }

    @Test
    fun aPaperWithNoPrintedTimeOfItsOwnIsDropped() {
        val text = """
            COMMENCEMENT OF EXAMINATIONS 09:30 AM
            23-12-2026
            1          2344001101   PROGRAMMING USING C++
        """.trimIndent()
        val rows = ExamsRepository.parsePdfText(
            text, sheet, url, listOf("2344001101"), "1",
            mapOf("2344001101" to "Programming Using C++")
        )
        assertTrue(rows.isEmpty())
    }
}
