package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Two paper codes printed in one cell with nothing between them.
 *
 * The December 2024 extra-credit file prints "208100101912081001002" - 21 digits - on the line
 * "I 208100101912081001002   ABC   Basic Assamese". No single-code pattern matches that run, so the
 * row was invisible. The run is never split by guessing where one code ends: each of his own codes is
 * looked for inside it.
 */
class GluedCodeTest {

    @Test
    fun oneOfHisCodesIsFoundInsideAGluedRun() {
        val line = "               I 208100101912081001002   ABC      Basic Assamese"
        val codes = ExamsRepository.codesOn(line, setOf("2081001019", "2322101101")).map { it.second }
        assertTrue(codes.contains("2081001019"))
        assertTrue(codes.none { it.length == 21 })
    }

    @Test
    fun aGluedRunHoldingNoneOfHisCodesYieldsNothing() {
        val line = "               I 208100101912081001002   ABC      Basic Assamese"
        assertTrue(ExamsRepository.codesOn(line, setOf("2322101101")).isEmpty())
    }

    @Test
    fun anOrdinaryLineIsUnchanged() {
        val line = "Applied Psychology      III    12113301     Stress Management"
        assertEquals(
            listOf("12113301"),
            ExamsRepository.codesOn(line, setOf("12113301")).map { it.second }
        )
    }

    @Test
    fun theGluedRowBecomesARowOfHis() {
        val text = """
            TIME OF COMMENCEMENT              :      12:30 PM
            28th January, 2025 (Tuesday)                DSE/GE
                          I 208100101912081001002   ABC      Basic Assamese
        """.trimIndent()
        val rows = ExamsRepository.parsePdfText(
            text = text,
            sheet = "Extra Credit Course",
            sheetUrl = "https://exam.du.ac.in/userfiles/downloads/datesheet/2024-dec/extra.pdf",
            targets = listOf("2081001019"),
            hisSemester = "1",
            expectedNames = mapOf("2081001019" to "Basic Assamese")
        )
        assertEquals(1, rows.size)
        assertEquals("2081001019", rows.single().code)
        assertEquals("28-01-2025", rows.single().dateText)
    }
}
