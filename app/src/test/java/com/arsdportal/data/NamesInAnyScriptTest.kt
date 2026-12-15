package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The college prints a paper's name in the language the paper is taught in, and the portal names
 * the same paper in English. That is normal for AEC, GE, SEC, VAC and DSC papers alike, in Hindi,
 * Sanskrit, Punjabi, Urdu and every other language, so the rule has to hold for any script.
 */
class NamesInAnyScriptTest {

    @Test
    fun aSanskritPaperInDevanagariIsNotADifferentPaper() {
        assertEquals(
            ExamsRepository.NameVerdict.UNVERIFIABLE,
            ExamsRepository.samePaperName("व्यावहारिक संस्कृत", "SANSKRIT (PRACTICAL)")
        )
    }

    @Test
    fun anUrduPaperInArabicScriptIsNotADifferentPaper() {
        assertEquals(
            ExamsRepository.NameVerdict.UNVERIFIABLE,
            ExamsRepository.samePaperName("اردو زبان و ادب", "URDU LANGUAGE AND LITERATURE")
        )
    }

    @Test
    fun aPunjabiPaperInGurmukhiIsNotADifferentPaper() {
        assertEquals(
            ExamsRepository.NameVerdict.UNVERIFIABLE,
            ExamsRepository.samePaperName("ਪੰਜਾਬੀ ਲੋਕਧਾਰਾ", "PUNJABI FOLKLORE")
        )
    }

    @Test
    fun aGenericElectiveInAnotherScriptIsStillHisSitting() {
        val text = """
            DATE OF EXAM: 22ND DECEMBER, 2026 (TUESDAY) | SESSION: MORNING | TIME: 09:30 AM TO 12:30 PM
            22-12-         09:30
                                                   1              2344001205   संस्कृत साहित्य
            2026           AM
        """.trimIndent()
        val rows = ExamsRepository.parsePdfText(
            text = text,
            sheet = "Generic Elective (GE)",
            sheetUrl = "https://x/ge.pdf",
            targets = listOf("2344001205"),
            hisSemester = "1",
            expectedNames = mapOf("2344001205" to "SANSKRIT LITERATURE")
        )
        assertEquals(1, rows.size)
        assertEquals("22-12-2026", rows[0].dateText)
        assertEquals("09:30 AM", rows[0].timeText)
        // Normal, not a warning: it is not offered as an unsettled row.
        assertTrue(!rows[0].unsettled)
    }

    @Test
    fun twoDifferentNamesInTheSameScriptAreStillADifferentPaper() {
        assertEquals(
            ExamsRepository.NameVerdict.DIFFERENT,
            ExamsRepository.samePaperName("ਪੰਜਾਬੀ ਲੋਕਧਾਰਾ", "ਪੰਜਾਬੀ ਵਿਆਕਰਣ")
        )
    }
}

/** The sheets the app reads, and the ones it must never read. */
class SheetScopeTest {

    private val course = "(NEP) B.A.(HONS.) POLITICAL SCIENCE"

    @Test
    fun anotherProgrammesRegularSheetIsReadToo() {
        assertTrue(
            !ExamsRepository.isSheetForAnotherSitting(
                "B.Sc. (Hons) · December 2026", "assets/NEP/B.Sc. (Hons) · December 2026.pdf", course
            )
        )
    }

    @Test
    fun theSheetsOfAnotherSittingAreNeverRead() {
        assertTrue(ExamsRepository.isSheetForAnotherSitting("B.A. (Prog)-SOL · December 2026", "assets/NEP/B.A. (Prog)-SOL · December 2026.pdf", course))
        assertTrue(ExamsRepository.isSheetForAnotherSitting("Date Sheet for Reappear Candidates", "assets/NEP/Reappear.pdf", course))
        assertTrue(ExamsRepository.isSheetForAnotherSitting("NCWEB · December 2026", "assets/NEP/NCWEB.pdf", course))
    }
}
