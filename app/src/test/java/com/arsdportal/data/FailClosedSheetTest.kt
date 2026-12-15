package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fail closed. A row is shown only when every check passes: the semester printed on it is his, the
 * paper name agrees, the time is printed on the row or its own heading, and it is not a practical
 * paper. Anything else shows nothing, because an empty list is honest and a wrong date costs him an
 * exam.
 */
class FailClosedSheetTest {

    private val sheet = "Generic Elective (GE)"
    private val url = "https://example.test/ge.pdf"
    private val name = mapOf("2344001101" to "Programming Using C++")

    private fun rows(text: String, semester: String = "1") =
        ExamsRepository.parsePdfText(text, sheet, url, listOf("2344001101"), semester, name)

    @Test
    fun aRowWithNoSemesterPrintedIsDropped() {
        val text = """
            23-12-2026 02:30 PM
            2344001101   PROGRAMMING USING C++
        """.trimIndent()
        assertTrue(rows(text).isEmpty())
    }

    @Test
    fun aRowWithNoPrintedTimeIsDropped() {
        val text = """
            23-12-2026
            1          2344001101   PROGRAMMING USING C++
        """.trimIndent()
        assertTrue(rows(text).isEmpty())
    }

    @Test
    fun aRowWithAnotherPapersNameIsDropped() {
        val text = """
            23-12-2026 02:30 PM
            1          2344001101   DATA STRUCTURES
        """.trimIndent()
        assertTrue(rows(text).isEmpty())
    }

    @Test
    fun aPracticalRowIsDropped() {
        val text = """
            23-12-2026 02:30 PM
            1          2344001101   PROGRAMMING USING C++ PRACTICAL
        """.trimIndent()
        assertTrue(rows(text).isEmpty())
    }

    @Test
    fun withNoSemesterKnownNothingIsShown() {
        val text = """
            23-12-2026 02:30 PM
            1          2344001101   PROGRAMMING USING C++
        """.trimIndent()
        assertTrue(rows(text, semester = "").isEmpty())
    }

    @Test
    fun aRowThatPassesEveryCheckIsShown() {
        val text = """
            23-12-2026 02:30 PM
            1          2344001101   PROGRAMMING USING C++
        """.trimIndent()
        val out = rows(text)
        assertEquals(1, out.size)
        assertEquals("23-12-2026", out.single().dateText)
        assertEquals("02:30 PM", out.single().timeText)
    }
}
