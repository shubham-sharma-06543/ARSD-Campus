package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The attendance card: one figure per paper type, the college's own, and the app's own
 * all-types sum kept beside it as a second line rather than as the headline.
 */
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

    /**
     * The record this patch was written from: theory rows of 75 of 160 across all types
     * (46.88%), where the college prints 69 of 128 (53.91%) for Theory and 6 of 20 for
     * Practical. Tutorial is offered by the college page with nothing recorded.
     */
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
        // No type figure is the app's own sum: every type shown is the college's number.
        assertTrue(board.lines.all { it.fromCollege })
    }

    @Test
    fun theProjectionRunsOnTheAppsOwnCountsNotTheColleges() {
        val line = AttendanceSummary.projectionLine(record(), 67)
        // 75 attended of 160 held needs 98 more in a row to pass 67%. Worked out on the college's
        // 53.91% it would be a different number, which is the bug this pins down.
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
        // The theory rows alone are 69 of 75, which is the app's own sum for that type. The
        // 46.88% is the all-types sum and does not stand in for a type's figure.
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
