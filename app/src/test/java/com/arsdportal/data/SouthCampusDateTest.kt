package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The date shapes the South Campus sheets print.
 *
 * Measured over all 41 sheets on the December 2026 page: nine of them printed "04th Dec.,2026" or
 * "04tnDec.,2026" - a comma before the period, a mangled ordinal, no space before the month - and the
 * reader's stricter form matched none of them, so every paper in nine programmes was invisible.
 *
 * The rule is the shape, not the two strings: digits, an optional two-letter ordinal, an optional
 * space, a month name, optional punctuation, a four-digit year. The month is still checked against the
 * twelve, so a loose match cannot invent a date.
 */
class SouthCampusDateTest {

    private fun parse(text: String) = ExamsRepository.parsePdfText(
        text = text,
        sheet = "Date Sheet BMS DEC-2026",
        sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/CBCS_SOUTH/Date%20Sheet%20BMS%20DEC-2026.pdf",
        targets = listOf("61013921"),
        hisSemester = "3",
        expectedNames = mapOf("61013921" to "IT Tools for Business")
    )

    @Test
    fun aCommaBeforeThePeriodIsStillADate() {
        val rows = parse(
            """
            TIME OF COMMENCEMENT                     :      9:30 AM to 12:30 PM
            04th Dec.,2026      III
            Friday                          61013921          IT Tools for Business
            """.trimIndent()
        )
        assertEquals(1, rows.size)
        assertEquals("04-12-2026", rows.single().dateText)
    }

    @Test
    fun aMangledOrdinalWithNoSpaceIsStillADate() {
        val rows = parse(
            """
            TIME OF COMMENCEMENT                     :      9:30 AM to 12:30 PM
            04tnDec.,2026      III
            Friday                          61013921          IT Tools for Business
            """.trimIndent()
        )
        assertEquals(1, rows.size)
        assertEquals("04-12-2026", rows.single().dateText)
    }

    @Test
    fun theOrdinaryFormsStillReadTheSame() {
        for (line in listOf(
            "04th December, 2026 (Friday)",
            "04 December 2026",
            "28th July, 2025 (Monday)",
            "04th Dec., 2026"
        )) {
            val rows = parse(
                """
                TIME OF COMMENCEMENT                     :      9:30 AM to 12:30 PM
                $line      III
                Friday                          61013921          IT Tools for Business
                """.trimIndent()
            )
            assertTrue("no row for: $line", rows.isNotEmpty())
        }
    }

    @Test
    fun aMonthThatIsNotAMonthMakesNoDate() {
        // The loose shape must not turn prose into a date: the month name decides.
        val rows = parse(
            """
            TIME OF COMMENCEMENT                     :      9:30 AM to 12:30 PM
            04 Paper Code 2026      III
            Friday                          61013921          IT Tools for Business
            """.trimIndent()
        )
        assertTrue(rows.isEmpty())
    }
}
