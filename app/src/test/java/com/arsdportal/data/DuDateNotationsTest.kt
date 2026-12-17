package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The three date notations, and the continuation markers, measured on the five real files.
 *
 * Rule 3 was measured before it was coded: over the five files, every line that is actually a date row
 * parses, and the lines that do not parse are not date rows - prose ("Admissions of 2020 & 2021 only"),
 * a subject description carrying a year range ("Economic History of India (1857-1947)"), and a wrapped
 * title. So this commit adds no reader rule; it pins the three notations and both continuation markers
 * so a future change cannot quietly lose one of them.
 */
class DuDateNotationsTest {

    private fun parse(text: String, targets: List<String> = emptyList(), his: String = "3") =
        ExamsRepository.parsePdfText(
            text = text,
            sheet = "BA(H) 25-SEM.I,III,V",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/CBCS%20PDF%20SIG/BA(H)%2025-SEM.I,III,V.pdf",
            targets = targets,
            hisSemester = his,
            expectedNames = targets.associateWith { "STRESS MANAGEMENT" }
        )

    private val row = "Applied Psychology      III    12113301     Stress Management"

    @Test
    fun theFullWidthRowNotationIsRead() {
        // "28th July, 2025 (Monday)   Generic Elective", as the June 2025 NEP sheet prints it.
        val rows = parse(
            """
            TIME OF COMMENCEMENT              :      9:30 AM TO 12:30 PM
            28th July, 2025 (Monday)                    Generic Elective
            $row
            """.trimIndent(),
            listOf("12113301")
        )
        assertEquals("28-07-2025", rows.single().dateText)
    }

    @Test
    fun theColumnValueNotationIsRead() {
        val rows = parse(
            """
            TIME OF COMMENCEMENT              :      9:30 AM TO 12:30 PM
            04-12-2026         09:30
            $row
            """.trimIndent(),
            listOf("12113301")
        )
        assertEquals("04-12-2026", rows.single().dateText)
    }

    @Test
    fun theSeparatorRowNotationIsRead() {
        val rows = parse(
            """
            TIME OF COMMENCEMENT              :      9:30 AM TO 12:30 PM
            04th December, 2026 (Friday)                Skill Enhancement Course (SEC)
            $row
            """.trimIndent(),
            listOf("12113301")
        )
        assertEquals("04-12-2026", rows.single().dateText)
    }

    @Test
    fun bothContinuationMarkersLeaveTheDateIntact() {
        // The sheets continue a block on a later page with "Contd.." (nine times in the Dec 2026
        // BA(H) sheet) and once with "Contd…" - two different ellipsis characters.
        for (marker in listOf("Contd..", "Contd…")) {
            val rows = parse(
                """
                TIME OF COMMENCEMENT              :      9:30 AM TO 12:30 PM
                04th December, 2026 (Friday) $marker   Skill Enhancement Course (SEC)
                $row
                """.trimIndent(),
                listOf("12113301")
            )
            assertEquals("04-12-2026", rows.single().dateText)
        }
    }

    @Test
    fun aYearOnItsOwnLineCompletesTheDateAbove() {
        // The NEP sheets wrap a date across two lines: "20-12-" then "2026".
        val rows = parse(
            """
            TIME OF COMMENCEMENT              :      9:30 AM TO 12:30 PM
            20-12-         09:30
            2026           AM
            $row
            """.trimIndent(),
            listOf("12113301")
        )
        assertTrue(rows.isNotEmpty())
        assertEquals("20-12-2026", rows.single().dateText)
    }

    @Test
    fun aRowBetweenTheTwoHalvesWaitsForTheYear() {
        // The real NEP shape: the row sits between "20-12-" and "2026", so at the moment the row is
        // read its date does not exist yet. It is held, and completed when the year arrives.
        val rows = parse(
            """
            TIME OF COMMENCEMENT              :      9:30 AM TO 12:30 PM
            20-12-         09:30
            Applied Psychology      III    12113301     Stress Management
            2026           AM
            """.trimIndent(),
            listOf("12113301")
        )
        assertEquals(1, rows.size)
        assertEquals("20-12-2026", rows.single().dateText)
    }

    @Test
    fun twoRowsBetweenTheHalvesAreEachEmittedOnceAndInOrder() {
        val rows = parse(
            """
            TIME OF COMMENCEMENT              :      9:30 AM TO 12:30 PM
            20-12-         09:30
            Applied Psychology      III    12113301     Stress Management
            Bengali                 III    12113302     Stress Management
            2026           AM
            """.trimIndent(),
            listOf("12113301", "12113302")
        )
        assertEquals(listOf("12113301", "12113302"), rows.map { it.code })
        assertTrue(rows.all { it.dateText == "20-12-2026" })
    }

    @Test
    fun aHeldRowIsDroppedRatherThanGivenTheNextBlocksDate() {
        // No year ever arrives, and a new date line does. The held row must not inherit it: that
        // would put a paper on a date the sheet never printed against it.
        val rows = parse(
            """
            TIME OF COMMENCEMENT              :      9:30 AM TO 12:30 PM
            20-12-         09:30
            Applied Psychology      III    12113301     Stress Management
            04th December, 2026 (Friday)                Skill Enhancement Course (SEC)
            Bengali                 III    12113302     Stress Management
            """.trimIndent(),
            listOf("12113301", "12113302")
        )
        assertTrue(rows.none { it.code == "12113301" })
        assertEquals("04-12-2026", rows.single().dateText)
        assertEquals("12113302", rows.single().code)
    }

    @Test
    fun aDateRowGovernsEveryPaperUnderIt() {
        // A date row is the whole block's date: failing to read it loses every row below, which is
        // why all three notations have to work.
        val rows = parse(
            """
            TIME OF COMMENCEMENT              :      9:30 AM TO 12:30 PM
            04th December, 2026 (Friday)                Skill Enhancement Course (SEC)
            Applied Psychology      III    12113301     Stress Management
            Bengali                 III    12113302     Stress Management
            """.trimIndent(),
            listOf("12113301", "12113302")
        )
        assertEquals(2, rows.size)
        assertTrue(rows.all { it.dateText == "04-12-2026" })
    }
}
