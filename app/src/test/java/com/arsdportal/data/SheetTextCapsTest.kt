package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The reader's caps. Nothing here is about a real date sheet: these are the limits that stop a
 * malformed or hostile file from being read, split and parsed without bound. Running out of memory
 * is an Error rather than an Exception, so an unbounded read did not fail politely - it killed the
 * app, and the cached bytes made it kill the app again on the next refresh.
 */
class SheetTextCapsTest {

    @Test
    fun aSmallSheetIsUntouched() {
        val text = "DATE OF EXAM: 20TH DECEMBER, 2026\n2322101101 UNDERSTANDING POLITICAL THEORY\n"
        assertEquals(text, ExamsRepository.capSheetText(text))
    }

    @Test
    fun aHugeSheetIsCutToTheCharacterCap() {
        val text = "A".repeat(ExamsRepository.MAX_SHEET_TEXT_CHARS + 500_000)
        val capped = ExamsRepository.capSheetText(text)
        assertEquals(ExamsRepository.MAX_SHEET_TEXT_CHARS, capped.length)
    }

    @Test
    fun aSheetWithTooManyLinesIsCutToTheLineCap() {
        val line = "2322101101 UNDERSTANDING POLITICAL THEORY\n"
        val text = line.repeat(ExamsRepository.MAX_SHEET_TEXT_LINES + 500)
        val capped = ExamsRepository.capSheetText(text)
        val lines = capped.count { it == '\n' }
        assertTrue(lines <= ExamsRepository.MAX_SHEET_TEXT_LINES)
        assertTrue(capped.length < text.length)
    }

    @Test
    fun aCutSheetStillParsesWithoutThrowing() {
        // The caps cut a sheet mid-row. That is a truncated sheet, not an exception: the reader has
        // to take what it got and say nothing about the rest.
        val line = "20-12-         09:30\n   1   2322101101 UNDERSTANDING POLITICAL THEORY\n2026           AM\n"
        val text = ExamsRepository.capSheetText(line.repeat(ExamsRepository.MAX_SHEET_TEXT_LINES + 10))
        val parsed = runCatching {
            ExamsRepository.parsePdfText(
                text = text,
                sheet = "B.A. (Hons) · December 2026",
                sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/bahons.pdf",
                targets = listOf("2322101101"),
                hisSemester = "3",
                expectedNames = mapOf("2322101101" to "UNDERSTANDING POLITICAL THEORY")
            )
        }
        assertTrue(parsed.isSuccess)
    }

    @Test
    fun thePageCapIsAWholeSheet() {
        // Sixty pages is far more than a date sheet needs and far less than a document that would
        // exhaust the heap.
        assertEquals(60, ExamsRepository.MAX_SHEET_PAGES)
        assertTrue(ExamsRepository.MAX_SHEET_TEXT_CHARS <= 8_000_000)
    }
}
