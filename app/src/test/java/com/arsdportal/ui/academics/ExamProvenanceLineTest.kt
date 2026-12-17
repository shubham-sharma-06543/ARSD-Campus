package com.arsdportal.ui.academics

import com.arsdportal.data.ExamNoTimePaper
import com.arsdportal.data.ExamResult
import com.arsdportal.data.SheetVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The tab used to announce three separate lines above the list - "Checked 4 sheets: A, B, C", "These
 * are the December 2026 exams", "Read from A (printed ...); B" - so a student heard the same sheet
 * names twice and the season twice, as three focus stops. This is the one line that replaced them.
 */
class ExamProvenanceLineTest {

    @Test
    fun theSittingTheSheetsAndTheirVersionsAreSaidOnce() {
        val line = provenanceLine(
            ExamResult(
                seasonLabel = "December 2026",
                sheetsRead = listOf("B.A. (Hons) · December 2026", "AEC · December 2026"),
                sheetVersions = listOf(
                    SheetVersion("B.A. (Hons) · December 2026", printedOn = "29-10-2026"),
                    SheetVersion("AEC · December 2026", fileDated = "2026-11-02")
                )
            )
        )
        assertEquals(
            "These are the December 2026 exams. Checked 2 sheets: " +
                "B.A. (Hons) · December 2026 (printed 29-10-2026); " +
                "AEC · December 2026 (file dated 2026-11-02).",
            line
        )
        // The point of the change: no sheet name is said twice.
        assertEquals(1, Regex("B\\.A\\. \\(Hons\\) · December 2026").findAll(line).count())
    }

    @Test
    fun aSheetThatCouldNotBeReadIsNamedLast() {
        val line = provenanceLine(
            ExamResult(
                seasonLabel = "December 2026",
                sheetsRead = listOf("B.A. (Hons) · December 2026"),
                skippedSheets = listOf("SEC · December 2026"),
                sheetVersions = listOf(SheetVersion("B.A. (Hons) · December 2026"))
            )
        )
        assertTrue(line.startsWith("These are the December 2026 exams."))
        assertTrue(line.endsWith("One sheet could not be read: SEC · December 2026."))
    }

    @Test
    fun anOlderCacheWithoutVersionsStillNamesTheSheets() {
        val line = provenanceLine(
            ExamResult(sheetsRead = listOf("B.A. (Hons) · December 2026"))
        )
        assertEquals("Checked 1 sheet: B.A. (Hons) · December 2026.", line)
    }

    @Test
    fun theSittingsThatAreNotForRegularStudentsAreNamedOnce() {
        // The December 2026 SEC sheet prints three Communication in Everyday Life rows marked "MEANT
        // FOR SOL STUDENTS ONLY". They are excluded, and the line says so rather than hiding them.
        val line = provenanceLine(
            ExamResult(
                seasonLabel = "December 2026",
                sheetsRead = listOf("Skill Enhancement (SEC) · December 2026"),
                sheetVersions = listOf(SheetVersion("Skill Enhancement (SEC) · December 2026")),
                excludedNonRegular = 3
            )
        )
        assertTrue(line.contains("3 exams are only for students in DU's open-learning programmes and are not shown."))
    }

    @Test
    fun aPaperWithNoPrintedTimeIsNamedWithItsReason() {
        // A sheet that prints two session times leaves rows with no time of their own; those rows are
        // dropped, so the paper has no date on screen. Before this the line said nothing and the paper
        // simply had no date, with no reason he could read.
        val line = provenanceLine(
            ExamResult(
                sheetsRead = listOf("B.A. (Hons) · December 2026"),
                sheetVersions = listOf(SheetVersion("B.A. (Hons) · December 2026")),
                noTimePapers = listOf(ExamNoTimePaper("1201", "B.A. (Hons) · December 2026"))
            )
        )
        assertTrue(
            line.endsWith(
                "The sheets print no time for 1201 on B.A. (Hons) · December 2026, " +
                    "so no date is shown for that paper."
            )
        )
    }

    @Test
    fun nothingToSayIsAnEmptyLineNotAStrayFullStop() {
        assertEquals("", provenanceLine(ExamResult()))
    }
}
