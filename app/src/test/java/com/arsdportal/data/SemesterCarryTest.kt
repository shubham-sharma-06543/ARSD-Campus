package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The semester a block prints once, and the rows below it that print none.
 *
 * Measured on the December 2026 BA(H) sheet: 539 code rows, 75 of them with no semester of their own,
 * and 71 of those sitting in a block whose semester is known (70 in a III block, 1 in a V block). The
 * other 4 sit in a block that never prints one and stay dropped.
 *
 * The carry is bounded: within one date block and one subject group, never across a date separator or
 * a subject change, and only when the carried semester is his. The row says the semester was carried.
 */
class SemesterCarryTest {

    private fun parse(text: String, targets: List<String>, names: Map<String, String>) =
        ExamsRepository.parsePdfText(
            text = text,
            sheet = "BA(H) 25-SEM.I,III,V",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/CBCS%20PDF%20SIG/BA(H)%2025-SEM.I,III,V.pdf",
            targets = targets,
            hisSemester = "3",
            expectedNames = names
        )

    @Test
    fun aRowWithNoSemesterTakesTheBlocksSemester() {
        val text = """
            TIME OF COMMENCEMENT              :      9:30 AM TO 12:30 PM
            04th December, 2026 (Friday)                Skill Enhancement Course (SEC)
            Applied Psychology      III    12113301     Stress Management
                                           12113302     Effective Leadership
        """.trimIndent()
        val rows = parse(
            text,
            listOf("12113302"),
            mapOf("12113302" to "Effective Leadership")
        )
        assertEquals(1, rows.size)
        assertEquals("3", rows.single().semesterText)
        assertTrue(rows.single().semesterCarried)
    }

    @Test
    fun aPrintedSemesterIsNotMarkedAsCarried() {
        val text = """
            TIME OF COMMENCEMENT              :      9:30 AM TO 12:30 PM
            04th December, 2026 (Friday)                Skill Enhancement Course (SEC)
            Applied Psychology      III    12113301     Stress Management
        """.trimIndent()
        val rows = parse(text, listOf("12113301"), mapOf("12113301" to "Stress Management"))
        assertEquals(1, rows.size)
        assertFalse(rows.single().semesterCarried)
    }

    @Test
    fun theCarryStopsAtADateSeparator() {
        // A new date is a new block: the semester printed above it says nothing about the rows below.
        val text = """
            TIME OF COMMENCEMENT              :      9:30 AM TO 12:30 PM
            04th December, 2026 (Friday)                Skill Enhancement Course (SEC)
            Applied Psychology      III    12113301     Stress Management
            05th December, 2026 (Saturday)              Skill Enhancement Course (SEC)
                                           12113302     Effective Leadership
        """.trimIndent()
        val rows = parse(text, listOf("12113302"), mapOf("12113302" to "Effective Leadership"))
        assertTrue(rows.isEmpty())
    }

    @Test
    fun theCarryStopsAtASubjectChange() {
        // A new subject names its own semester; when it names none, the semester above it is not his
        // to borrow.
        val text = """
            TIME OF COMMENCEMENT              :      9:30 AM TO 12:30 PM
            04th December, 2026 (Friday)                Skill Enhancement Course (SEC)
            Applied Psychology      III    12113301     Stress Management
            Bengali                        12113302     Effective Leadership
        """.trimIndent()
        val rows = parse(text, listOf("12113302"), mapOf("12113302" to "Effective Leadership"))
        assertTrue(rows.isEmpty())
    }

    @Test
    fun aCarriedSemesterThatIsNotHisIsStillDropped() {
        val text = """
            TIME OF COMMENCEMENT              :      9:30 AM TO 12:30 PM
            04th December, 2026 (Friday)                Skill Enhancement Course (SEC)
            Applied Psychology      V      12113301     Stress Management
                                           12113302     Effective Leadership
        """.trimIndent()
        val rows = parse(text, listOf("12113302"), mapOf("12113302" to "Effective Leadership"))
        assertTrue(rows.isEmpty())
    }
}
