package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A sheet that states two session times.
 *
 * The reader falls back to the time stated at the top of the document when a row carries none - that is
 * what makes the December 2026 CBCS sheets readable at all, since their rows carry no time. But a sheet
 * with a morning and an evening session has no single hour that belongs to every row, and borrowing the
 * first one is how a morning default reached an evening paper.
 *
 * Measured over the 41 sheets on the December 2026 page: every one states a single session time, so this
 * guard costs nothing today. It is here for the first sheet that does not.
 */
class TwoSessionSheetTest {

    private fun parse(text: String) = ExamsRepository.parsePdfText(
        text = text,
        sheet = "Two sessions",
        sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/two.pdf",
        targets = listOf("2322101101"),
        hisSemester = "3",
        expectedNames = mapOf("2322101101" to "UNDERSTANDING POLITICAL THEORY")
    )

    @Test
    fun oneStatedTimeIsUsedForEveryRow() {
        val rows = parse(
            """
            TIME OF COMMENCEMENT              :      9:30 AM TO 12:30 PM
            04th December, 2026 (Friday)                Core Papers
            Political Science      III    2322101101     UNDERSTANDING POLITICAL THEORY
            """.trimIndent()
        )
        assertEquals(1, rows.size)
        assertEquals("9:30 AM", rows.single().timeText)
    }

    @Test
    fun twoStatedTimesLeaveTheRowWithoutABorrowedTime() {
        val rows = parse(
            """
            TIME OF COMMENCEMENT              :      9:30 AM TO 12:30 PM
            04th December, 2026 (Friday)                Core Papers
            Political Science      III    2322101101     UNDERSTANDING POLITICAL THEORY
            TIME OF COMMENCEMENT              :      2:30 PM TO 5:30 PM
            05th December, 2026 (Saturday)              Core Papers
            Political Science      III    2322101101     UNDERSTANDING POLITICAL THEORY
            """.trimIndent()
        )
        assertTrue(rows.isEmpty())
    }
}
