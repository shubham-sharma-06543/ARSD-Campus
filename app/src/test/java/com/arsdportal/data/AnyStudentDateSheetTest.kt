package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The date sheet belongs to every student, not to one. Nothing in the matching names a paper, a
 * course or a student: the only inputs are the paper codes the portal gives the logged-in student
 * and the semester the portal prints, checked against every regular sheet.
 */
class AnyStudentDateSheetTest {

    private fun sheet(codes: List<Pair<String, String>>): String = buildString {
        appendLine("DATE OF EXAM: 20TH DECEMBER, 2026 (SUNDAY) | SESSION: MORNING | TIME: 09:30 AM TO 12:30 PM")
        codes.forEach { (code, line) ->
            appendLine("20-12-         09:30")
            appendLine("                                                   1              $code   $line")
            appendLine("2026           AM")
        }
    }

    @Test
    fun aBScHonsStudentGetsTheirOwnPaper() {
        val text = sheet(listOf("2312101101" to "PHYSICAL CHEMISTRY"))
        val rows = ExamsRepository.parsePdfText(
            text = text,
            sheet = "B.Sc. (Hons) · December 2026",
            sheetUrl = "https://x/bsc.pdf",
            targets = listOf("2312101101"),
            hisSemester = "1",
            expectedNames = mapOf("2312101101" to "PHYSICAL CHEMISTRY")
        )
        assertEquals(1, rows.size)
        assertEquals("2312101101", rows[0].code)
        assertEquals("09:30 AM", rows[0].timeText)
    }

    @Test
    fun aProgrammeStudentGetsTheirOwnPaperAndNotAnotherSemester() {
        val text = sheet(listOf("2051001005" to "HINDI-B"))
        // Semester 1 is his, so the row is his.
        val mine = ExamsRepository.parsePdfText(
            text = text, sheet = "B.A. (Prog) · December 2026", sheetUrl = "https://x/bap.pdf",
            targets = listOf("2051001005"), hisSemester = "1",
            expectedNames = mapOf("2051001005" to "HINDI-B")
        )
        assertEquals(1, mine.size)
        // Semester 3 is not, so the same row is not shown to that student.
        val other = ExamsRepository.parsePdfText(
            text = text, sheet = "B.A. (Prog) · December 2026", sheetUrl = "https://x/bap.pdf",
            targets = listOf("2051001005"), hisSemester = "3",
            expectedNames = mapOf("2051001005" to "HINDI-B")
        )
        assertTrue(other.isEmpty())
    }

    @Test
    fun aMastersStudentIsMatchedTheSameWay() {
        val text = sheet(listOf("2333101101" to "ADVANCED POLITICAL THEORY"))
        val rows = ExamsRepository.parsePdfText(
            text = text,
            sheet = "M.A. Political Science · December 2026",
            sheetUrl = "https://x/ma.pdf",
            targets = listOf("2333101101"),
            hisSemester = "1",
            expectedNames = mapOf("2333101101" to "ADVANCED POLITICAL THEORY")
        )
        assertEquals(1, rows.size)
        assertEquals("2333101101", rows[0].code)
    }

    @Test
    fun aCodeTheStudentDoesNotHaveIsNeverShownToThem() {
        val text = sheet(listOf("2312101101" to "PHYSICAL CHEMISTRY"))
        val rows = ExamsRepository.parsePdfText(
            text = text, sheet = "B.Sc. (Hons)", sheetUrl = "https://x/bsc.pdf",
            targets = listOf("2399999999"), hisSemester = "1",
            expectedNames = mapOf("2399999999" to "SOMETHING ELSE")
        )
        assertTrue(rows.isEmpty())
    }
}
