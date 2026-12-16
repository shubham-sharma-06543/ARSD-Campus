package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The December 2026 page and its sheets, as measured from the live files.
 *
 * Rule 1: the page writes its hrefs with backslashes - "assets\NEP\B.A. (Hons) · December 2026.pdf" -
 * and resolved literally the server answers 404 for all 41 of them.
 *
 * Rule 2: the CBCS sheets state the time once, in the page header ("TIME OF COMMENCEMENT : 9:30 AM TO
 * 12:30 PM"), and the rows carry none. Measured on BA(H) 25-SEM.I,III,V.pdf: 539 code rows, none with
 * a time of its own.
 */
class DuSheetFormatTest {

    private val indexUrl = "https://misc.exam.du.ac.in/datesheetnd26/"

    // ---- Rule 1 ----

    @Test
    fun aBackslashHrefBecomesAReadableAddress() {
        val href = "assets\\NEP\\B.A. (Hons) · December 2026.pdf"
        assertEquals(
            "assets/NEP/B.A.%20%28Hons%29%20%C2%B7%20December%202026.pdf",
            ExamsRepository.encodePath(href)
        )
    }

    @Test
    fun theResolvedAddressHasNoBackslashAndStaysOnTheUniversityHost() {
        val href = "assets\\CBCS PDF SIG\\BA(H) 25-SEM.I,III,V.pdf"
        val encoded = ExamsRepository.encodePath(href)
        val url = java.net.URL(java.net.URL(indexUrl), encoded).toString()
        assertFalse(url.contains("\\"))
        assertFalse(url.contains(" "))
        assertTrue(url.startsWith("https://misc.exam.du.ac.in/datesheetnd26/assets/CBCS%20PDF%20SIG/"))
        assertTrue(ExamHosts.allows(url))
    }

    @Test
    fun anAlreadyEncodedHrefIsNotEncodedTwice() {
        val href = "assets/NEP/B.A.%20(Hons)%20%C2%B7%20December%202026.pdf"
        assertEquals(href, ExamsRepository.encodePath(href))
    }

    @Test
    fun aSheetLinkFromTheRealPageBecomesASheet() {
        val html = """
            <html><body>
              <a href="assets\NEP\B.A. (Hons) · December 2026.pdf">B.A. (Hons) · December 2026</a>
            </body></html>
        """.trimIndent()
        val doc = org.jsoup.Jsoup.parse(html, indexUrl)
        val sheets = ExamsRepository.discoverAllSheets(doc, indexUrl)
        assertEquals(1, sheets.size)
        assertTrue(sheets.single().url.startsWith("https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/"))
    }

    // ---- Rule 2 ----

    private val decemberCbcsSheet = """
        SEMESTER EXAMINATIONS - (DECEMBER-2026)
        Date-Sheet for B.A. (Hons) Choice Based Credit System (CBCS-LOCF)
        TIME OF COMMENCEMENT              :      9:30 AM TO 12:30 PM
        04th December, 2026 (Friday)                Skill Enhancement Course (SEC)
        Political Science      III    2322101101     UNDERSTANDING POLITICAL THEORY
    """.trimIndent()

    @Test
    fun aRowWithNoTimeOfItsOwnTakesThePageHeadersTime() {
        val rows = ExamsRepository.parsePdfText(
            text = decemberCbcsSheet,
            sheet = "BA(H) 25-SEM.I,III,V",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/CBCS%20PDF%20SIG/BA(H)%2025-SEM.I,III,V.pdf",
            targets = listOf("2322101101"),
            hisSemester = "3",
            expectedNames = mapOf("2322101101" to "UNDERSTANDING POLITICAL THEORY")
        )
        assertEquals(1, rows.size)
        assertEquals("9:30 AM", rows[0].timeText)
        assertEquals("04-12-2026", rows[0].dateText)
    }

    @Test
    fun aRomanSemesterIsReadAsTheDigitHisPortalPrints() {
        // 0 of this sheet's 539 code rows print a digit semester and 464 print a roman one, so
        // without this the whole sheet produced nothing.
        val rows = ExamsRepository.parsePdfText(
            text = decemberCbcsSheet,
            sheet = "BA(H) 25-SEM.I,III,V",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/CBCS%20PDF%20SIG/BA(H)%2025-SEM.I,III,V.pdf",
            targets = listOf("2322101101"),
            hisSemester = "3",
            expectedNames = mapOf("2322101101" to "UNDERSTANDING POLITICAL THEORY")
        )
        // The row exists because his semester matched, and it was printed on the row rather than
        // carried down from a block above it - which is what proves the roman numeral was read.
        assertFalse(rows.single().semesterCarried)
    }

    @Test
    fun anotherSemestersRowIsStillNotHis() {
        val text = decemberCbcsSheet.replace("      III    ", "      V    ")
        val rows = ExamsRepository.parsePdfText(
            text = text,
            sheet = "BA(H) 25-SEM.I,III,V",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/CBCS%20PDF%20SIG/BA(H)%2025-SEM.I,III,V.pdf",
            targets = listOf("2322101101"),
            hisSemester = "3",
            expectedNames = mapOf("2322101101" to "UNDERSTANDING POLITICAL THEORY")
        )
        assertTrue(rows.isEmpty())
    }

    @Test
    fun aRowWithNoTimeAnywhereIsStillDropped() {
        // The fallback is the page header, not a default. With no header time there is no sitting to
        // show, and a paper with no sitting must not reach his calendar.
        val text = decemberCbcsSheet.lines().filterNot { it.contains("COMMENCEMENT") }.joinToString("\n")
        val rows = ExamsRepository.parsePdfText(
            text = text,
            sheet = "BA(H) 25-SEM.I,III,V",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/CBCS%20PDF%20SIG/BA(H)%2025-SEM.I,III,V.pdf",
            targets = listOf("2322101101"),
            hisSemester = "3",
            expectedNames = mapOf("2322101101" to "UNDERSTANDING POLITICAL THEORY")
        )
        assertTrue(rows.isEmpty())
    }
}
