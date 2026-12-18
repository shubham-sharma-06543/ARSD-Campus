package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AttendanceSummaryTest {

    private fun paper(code: String, type: String, held: Int, attended: Int) = PaperAttendance(
        paperCode = code,
        paperName = "Paper $code",
        paperType = type,
        held = held,
        attended = attended,
        finalHeld = held,
        finalAttended = attended,
        faculty = "",
        months = emptyList()
    )

    private fun record(
        types: List<AttendanceTypeFigure> = listOf(
            AttendanceTypeFigure("TE", "Theory", 53.91, hasRows = true),
            AttendanceTypeFigure("PE", "Practical", 61.11, hasRows = true),
            AttendanceTypeFigure("TU", "Tutorial", null, hasRows = false)
        )
    ) = Snapshot(
        attendance = listOf(
            paper("A", "TE", 40, 36),
            paper("B", "TE", 35, 33),
            paper("C", "PE", 85, 6)
        ),
        attendanceTypes = types
    )

    @Test
    fun eachPaperTypeKeepsItsOwnCollegeFigure() {
        val board = AttendanceSummary.board(record())
        assertEquals(2, board.lines.size)
        assertEquals("Theory", board.lines[0].label)
        assertEquals("53.91%", board.lines[0].percentText)
        assertTrue(board.lines[0].fromCollege)
        assertEquals("Practical", board.lines[1].label)
        assertEquals("61.11%", board.lines[1].percentText)
        assertTrue(board.lines[1].fromCollege)
        assertEquals("As the college shows it", board.caption)
    }

    @Test
    fun aTypeWithNothingRecordedIsSaidSoAndNeverShownAsZero() {
        val board = AttendanceSummary.board(record())
        assertEquals(listOf("Tutorial"), board.emptyLines.map { it.label })
        assertTrue(board.lines.none { it.label == "Tutorial" })
    }

    @Test
    fun theAppsOwnSumIsASecondLineNotTheHeadline() {
        val board = AttendanceSummary.board(record())
        assertEquals(
            "Theory plus practical, added up by the app: 46.88% (75 of 160 classes)",
            board.secondaryText
        )
        assertTrue(board.lines.all { it.fromCollege })
    }

    @Test
    fun theProjectionRunsOnTheAppsOwnCountsNotTheColleges() {
        val line = AttendanceSummary.projectionLine(record(), 67)
        assertTrue(line, line.contains("98"))
        assertTrue(line, line.contains("theory plus practical"))
    }

    @Test
    fun aMissingCollegeFigureIsSaidOutLoudNotCoveredUp() {
        val board = AttendanceSummary.board(
            record(
                listOf(
                    AttendanceTypeFigure("TE", "Theory", null, hasRows = true),
                    AttendanceTypeFigure("PE", "Practical", 61.11, hasRows = true)
                )
            )
        )
        assertEquals("61.11%", board.lines.first { it.label == "Practical" }.percentText)
        val theory = board.lines.first { it.label == "Theory" }
        assertFalse(theory.fromCollege)
        assertEquals("92.00%", theory.percentText)
        assertEquals("added up by the app · 69 of 75 classes", theory.attribution)
        assertTrue(board.note, board.note.contains("Theory"))
    }

    @Test
    fun percentagesPrintTwoDecimalsLikeTheCollege() {
        assertEquals("46.88%", AttendanceSummary.percent(46.875))
        assertEquals("53.91%", AttendanceSummary.percent(69.0 * 100.0 / 128.0))
        assertEquals("0.00%", AttendanceSummary.percent(0.0))
    }

    @Test
    fun aRecordSavedBeforeTheCollegeLabelWasReadFallsBackHonestly() {
        val board = AttendanceSummary.board(
            Snapshot(attendance = listOf(paper("A", "TE", 40, 36), paper("B", "TE", 35, 33)))
        )
        assertEquals(1, board.lines.size)
        assertFalse(board.lines[0].fromCollege)
        assertEquals("Added up by the app", board.caption)
        assertEquals("Theory", board.lines[0].label)
        assertTrue(board.note.contains("could not be read"))
    }

    @Test
    fun aRecordWithNoClassesSaysSoInsteadOfZeroPercent() {
        val board = AttendanceSummary.board(Snapshot())
        assertFalse(board.hasAnyClasses)
        assertTrue(board.lines.isEmpty())
        assertEquals("", AttendanceSummary.projectionLine(Snapshot(), 67))
    }
}
