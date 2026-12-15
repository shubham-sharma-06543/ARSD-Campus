package com.arsdportal.data

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The live December 2026 date sheets print one paper code more than once, on different dates and
 * in different sessions, and they print a row's own time in its own column. These excerpts are
 * copied from the university's Generic Elective sheet so the parser is tested against the page as
 * it really is, not against a shape invented for a test.
 */
class ExamDatesheetSessionTest {

    private val code = "2344001101"

    private val sheet = "Generic Elective (GE) December 2026"
    private val url = "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/ge.pdf"

    private val istHourMinute = SimpleDateFormat("HH:mm", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("Asia/Kolkata")
    }

    private val names = mapOf(code to "PROGRAMMING USING C++")

    // A row is shown only when every check passes, so these fixtures carry the semester the sheet
    // prints and the name the portal gives for the code.
    private fun parse(text: String): List<ExamEntry> =
        ExamsRepository.parsePdfText(text.trimIndent(), sheet, url, listOf(code), "1", names)

    @Test
    fun `the same paper keeps its own date and session when the sheet prints it twice`() {
        val text = """
            Date-Sheet for Generic Elective (GE)
            (NEP-UGCF-2022) Part 1, 2, 3 & 4
             DATE OF EXAM: 19TH DECEMBER, 2026 (SATURDAY) | SESSION: MORNING | TIME: 09:30 AM TO 12:30 PM
             | TYPE: GENERIC ELECTIVE
             19-12-       09:30         COMPUTER
                                        7          2344001101   PROGRAMMING USING C++
             DATE OF EXAM: 23RD DECEMBER, 2026 (WEDNESDAY) | SESSION: EVENING | TIME: 02:30 PM TO 05:30
             PM | TYPE: GENERIC ELECTIVE
             23-12-        02:30         COMPUTER
                                        1          2344001101   PROGRAMMING USING C++
        """

        val entries = parse(text)

        // The sheet prints this paper twice: the 19th belongs to semester 7 and the 23rd to
        // semester 1. He is semester 1, so only the evening sitting is his, and it keeps its own
        // session rather than borrowing the morning one above it.
        assertEquals(1, entries.size)
        val evening = entries.single()
        assertEquals("23-12-2026", evening.dateText)
        assertEquals("the 23rd is the evening session, not the morning one", "02:30 PM", evening.timeText)
        assertEquals("14:30", istHourMinute.format(java.util.Date(evening.whenMillis)))
    }

    @Test
    fun `a bare row time takes its AM or PM from the section it sits in`() {
        val text = """
             DATE OF EXAM: 23RD DECEMBER, 2026 (WEDNESDAY) | SESSION: EVENING
             23-12-        02:30         COMPUTER
                                        1          2344001101   PROGRAMMING USING C++
        """

        val entry = parse(text).single()

        assertEquals("02:30 PM", entry.timeText)
        assertEquals("14:30", istHourMinute.format(java.util.Date(entry.whenMillis)))
    }

    @Test
    fun `a paper with no time printed anywhere is not shown at all`() {
        val text = """
             DATE OF EXAM: 24TH DECEMBER, 2026 (THURSDAY)
             24-12-        1          2344001101   PROGRAMMING USING C++
        """

        // Fail closed: a sitting with no time cannot be sat, so it is not offered.
        assertTrue(parse(text).isEmpty())
    }

    @Test
    fun `a paper that is not on the record is never returned`() {
        val text = """
             DATE OF EXAM: 23RD DECEMBER, 2026 (WEDNESDAY) | SESSION: EVENING
             23-12-        02:30         COMPUTER
                                        1          2344001101   PROGRAMMING USING C++
                                        1          2344009999   SOME OTHER PAPER
        """

        val entries = ExamsRepository.parsePdfText(
            text.trimIndent(), sheet, url, listOf("2344009999"), "1",
            mapOf("2344009999" to "SOME OTHER PAPER")
        )

        assertEquals(1, entries.size)
        assertEquals("2344009999", entries.single().code)
    }
}
