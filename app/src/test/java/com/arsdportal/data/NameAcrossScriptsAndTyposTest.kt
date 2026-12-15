package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Two real defects from the December 2026 sheets, both found by running his own portal names
 * against the real rows.
 *
 * 1. His AEC paper is "HINDI OPCHARIK LEKHAN - HINDI-B" on the portal and
 *    "हिन्दी औपचारिक लेखन - ख" on the sheet. Different scripts, so the words cannot be compared.
 * 2. His Political Science paper is "IDEAS AND INSTITUTAION IN INDIAN POLITICAL THOUGHT" on the
 *    portal, which is the portal's own misspelling of "INSTITUTION" on the sheet.
 */
class NameAcrossScriptsAndTyposTest {

    private val aecText = """
        DATE OF EXAM: 26TH DECEMBER, 2026 (SATURDAY) | SESSION: MORNING | TIME: 09:30 AM TO 12:30 PM
        26-12-          09:30
        2026            AM
                                        HINDI           1           2051001002    हिन्दी औपचारिक लेखन - ख
    """.trimIndent()

    private val dscText = """
        DATE OF EXAM: 11TH DECEMBER, 2026 (FRIDAY) | SESSION: MORNING | TIME: 09:30 AM TO 12:30 PM
        11-12-         09:30         POLITICAL                                  IDEAS AND INSTITUTION IN
                                                    1              2322101102
        2026           AM            SCIENCE                                    INDIAN POLITICAL THOUGHT
    """.trimIndent()

    @Test
    fun aHindiPaperThePortalTransliteratesIsStillHisSitting() {
        val rows = ExamsRepository.parsePdfText(
            text = aecText,
            sheet = "Ability Enhancement Course (AEC)",
            sheetUrl = "https://x/aec.pdf",
            targets = listOf("2051001002"),
            hisSemester = "1",
            expectedNames = mapOf("2051001002" to "HINDI OPCHARIK LEKHAN - HINDI-B")
        )
        assertEquals(1, rows.size)
        assertEquals("26-12-2026", rows[0].dateText)
        assertEquals("09:30 AM", rows[0].timeText)
        // The screen has to be able to say the name was not confirmed, because it could not be.
        assertTrue(rows[0].nameUnverified)
    }

    @Test
    fun thePortalsOwnMisspellingIsStillTheSamePaper() {
        val rows = ExamsRepository.parsePdfText(
            text = dscText,
            sheet = "B.A. (Hons)",
            sheetUrl = "https://x/ba.pdf",
            targets = listOf("2322101102"),
            hisSemester = "1",
            expectedNames = mapOf("2322101102" to "IDEAS AND INSTITUTAION IN INDIAN POLITICAL THOUGHT")
        )
        assertEquals(1, rows.size)
        assertEquals("11-12-2026", rows[0].dateText)
    }

    @Test
    fun aGenuinelyDifferentNameInTheSameScriptIsStillDropped() {
        val rows = ExamsRepository.parsePdfText(
            text = dscText,
            sheet = "B.A. (Hons)",
            sheetUrl = "https://x/ba.pdf",
            targets = listOf("2322101102"),
            hisSemester = "1",
            expectedNames = mapOf("2322101102" to "INTRODUCTION TO LOGIC AND SCIENTIFIC METHOD")
        )
        assertTrue(rows.isEmpty())
    }

    @Test
    fun twoDifferentWordsAreNotASpelling() {
        assertEquals(
            ExamsRepository.NameVerdict.DIFFERENT,
            ExamsRepository.samePaperName("IDEAS AND INSTITUTION IN INDIAN POLITICAL THOUGHT",
                "IDEAS AND APPROACHES IN INDIAN POLITICAL THOUGHT")
        )
    }

    @Test
    fun aDifferentScriptIsNeitherConfirmedNorRejected() {
        assertEquals(
            ExamsRepository.NameVerdict.UNVERIFIABLE,
            ExamsRepository.samePaperName("हिन्दी औपचारिक लेखन - ख", "HINDI OPCHARIK LEKHAN - HINDI-B")
        )
    }

    @Test
    fun aMissingPortalNameStillDropsTheRow() {
        val rows = ExamsRepository.parsePdfText(
            text = aecText,
            sheet = "Ability Enhancement Course (AEC)",
            sheetUrl = "https://x/aec.pdf",
            targets = listOf("2051001002"),
            hisSemester = "1",
            expectedNames = emptyMap()
        )
        assertTrue(rows.isEmpty())
    }

    @Test
    fun theCrossScriptRuleCanBeSwitchedOffWithoutTouchingTheRest() {
        val before = ExamsRepository.acceptUnverifiableNames
        try {
            ExamsRepository.acceptUnverifiableNames = false
            val rows = ExamsRepository.parsePdfText(
                text = aecText,
                sheet = "Ability Enhancement Course (AEC)",
                sheetUrl = "https://x/aec.pdf",
                targets = listOf("2051001002"),
                hisSemester = "1",
                expectedNames = mapOf("2051001002" to "HINDI OPCHARIK LEKHAN - HINDI-B")
            )
            assertTrue(rows.isEmpty())
        } finally {
            ExamsRepository.acceptUnverifiableNames = before
        }
    }
}
