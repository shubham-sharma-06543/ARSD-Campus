package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A paper code the text layer printed with a letter inside it.
 *
 * The South Campus sheets give "6t013921" for 61013921 and "610r334s" for 61013345. The letter is
 * read as a digit only when the result is one of his own codes, so the search space is his codes and
 * nothing is invented: a run that does not spell one of them stays unreadable.
 *
 * Measured over all 41 sheets: 96 rows carry a code with a letter in it, and only 12 of those have a
 * date, a shift and a semester on the row as well. So this repairs a small number, and the report says
 * how many rows depend on the repair rather than counting them as clean reads.
 */
class RepairedCodeTest {

    @Test
    fun aLetterInsideTheCodeResolvesToHisCode() {
        val line = "Friday                          6t013921          IT Tools for Business"
        val codes = ExamsRepository.codesOn(line, setOf("61013921"))
        assertEquals(listOf("6t013921" to "61013921"), codes)
    }

    @Test
    fun aCodeThatDoesNotSpellOneOfHisIsNotRepaired() {
        val line = "Friday                          6t013921          IT Tools for Business"
        assertTrue(ExamsRepository.codesOn(line, setOf("61013922")).isEmpty())
    }

    @Test
    fun aCleanCodeIsStillReadAsItself() {
        val line = "Applied Psychology      III    12113301     Stress Management"
        assertEquals(listOf("12113301" to "12113301"), ExamsRepository.codesOn(line, setOf("12113301")))
    }

    @Test
    fun aRepairedRowBecomesARowOfHis() {
        val text = """
            TIME OF COMMENCEMENT                     :      9:30 AM to 12:30 PM
            04th Dec.,2026      III
            Friday                          6t013921          IT Tools for Business
        """.trimIndent()
        val rows = ExamsRepository.parsePdfText(
            text = text,
            sheet = "Date Sheet BMS DEC-2026",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/CBCS_SOUTH/Date%20Sheet%20BMS%20DEC-2026.pdf",
            targets = listOf("61013921"),
            hisSemester = "3",
            expectedNames = mapOf("61013921" to "IT Tools for Business")
        )
        assertEquals(1, rows.size)
        assertEquals("61013921", rows.single().code)
        assertEquals("04-12-2026", rows.single().dateText)
        assertEquals("3", rows.single().semesterText)
    }
}
