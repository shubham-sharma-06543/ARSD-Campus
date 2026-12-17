package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A deliberately slow sheet must not hold the refresh open with nothing on screen and no way out.
 * The parse takes a wall-clock deadline; a sheet that runs out of it is named as skipped rather than
 * being shown as a fraction of itself.
 */
class ParseTimeBudgetTest {

    private fun sheetText(rows: Int): String = buildString {
        appendLine("DATE OF EXAM: 20TH DECEMBER, 2026 (SUNDAY) | SESSION: MORNING | TIME: 09:30 AM TO 12:30 PM")
        repeat(rows) {
            appendLine("20-12-         09:30")
            // The semester is printed, as every real sheet prints it: a row with no semester is
            // dropped by the fail-closed rule, and this test is about the deadline, not that rule.
            appendLine("   1    III    2322101101 UNDERSTANDING POLITICAL THEORY")
            appendLine("2026           AM")
        }
    }

    @Test
    fun aSheetWithNoDeadlineIsReadWhole() {
        val rows = ExamsRepository.parsePdfText(
            text = sheetText(3),
            sheet = "B.A. (Hons) · December 2026",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/bahons.pdf",
            targets = listOf("2322101101"),
            hisSemester = "3",
            expectedNames = mapOf("2322101101" to "UNDERSTANDING POLITICAL THEORY")
        )
        assertTrue(rows.isNotEmpty())
    }

    @Test
    fun aDeadlineAlreadyPassedStopsTheParse() {
        // A budget that has already run out is the pathological case stated plainly: the reader must
        // stop at once rather than work through the sheet and report success.
        val rows = ExamsRepository.parsePdfText(
            text = sheetText(2000),
            sheet = "B.A. (Hons) · December 2026",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/bahons.pdf",
            targets = listOf("2322101101"),
            hisSemester = "3",
            expectedNames = mapOf("2322101101" to "UNDERSTANDING POLITICAL THEORY"),
            deadlineAtMillis = System.currentTimeMillis() - 1
        )
        assertEquals(0, rows.size)
    }

    @Test
    fun theBudgetsAreBounded() {
        assertTrue(ExamsRepository.MAX_SHEET_PARSE_MILLIS in 1..60_000)
        assertTrue(ExamsRepository.MAX_READ_MILLIS in ExamsRepository.MAX_SHEET_PARSE_MILLIS..600_000)
    }
}
