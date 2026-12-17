package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A paper is named as having no date only when the sheets gave it none.
 *
 * The list of missing papers used to be asked of a map keyed "code|date", so a bare code was never
 * a key in it and every paper came back missing - including the ones whose date was in the list
 * right above, which the screen then labelled "No exam date has been published for this paper yet".
 */
class ExamMissingPapersTest {

    private fun entry(code: String, date: String = "20-12-2026") = ExamEntry(
        code = code,
        paperName = "A paper",
        dateText = date,
        timeText = "09:30 AM",
        sheet = "B.A. (Hons) · December 2026",
        sheetUrl = "https://example.test/sheet.pdf",
        whenMillis = 1_797_000_000_000L
    )

    @Test
    fun aPaperWithASittingIsNotNamedAsMissing() {
        val missing = ExamsRepository.missingPapers(
            targets = listOf("2312101101", "2312101102"),
            found = listOf(entry("2312101101"), entry("2312101102"))
        )
        assertTrue("both papers have a date, so neither is missing: $missing", missing.isEmpty())
    }

    @Test
    fun onlyThePaperWithNoSittingIsNamed() {
        val missing = ExamsRepository.missingPapers(
            targets = listOf("2312101101", "2312101102"),
            found = listOf(entry("2312101101"))
        )
        assertEquals(listOf("2312101102"), missing)
    }

    @Test
    fun theSameCodeWithDifferentSpacingCountsAsFound() {
        // The portal prints the code one way and the sheet another; it is still the same paper.
        val missing = ExamsRepository.missingPapers(
            targets = listOf("2312101101"),
            found = listOf(entry("2312 101 101"))
        )
        assertTrue("a space in the sheet's code is not a missing paper: $missing", missing.isEmpty())
    }

    @Test
    fun aPaperOnTwoDatesIsStillOnlyOnePaper() {
        val missing = ExamsRepository.missingPapers(
            targets = listOf("2312101101"),
            found = listOf(entry("2312101101", "20-12-2026"), entry("2312101101", "22-12-2026"))
        )
        assertTrue(missing.isEmpty())
    }
}
