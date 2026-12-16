package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The attendance arithmetic, on the counts.
 *
 * Every decision here is made by cross-multiplication on Ints, so a paper sitting exactly on the
 * target is not decided by a floating point error, and the two answers the app gives from a
 * percentage, "how many can I still miss" and "how many must I attend", are solved rather than
 * searched for.
 */
class AttendancePlannerMathTest {

    @Test
    fun aPaperExactlyOnTheTargetIsAtTheTarget() {
        // 67 of 100 is exactly 67%. In Double arithmetic this is the case that can fall either
        // side of the line; on the counts it cannot.
        assertTrue(AttendancePlanner.meetsTarget(67, 100, 67.0))
        val plan = AttendancePlanner.calculatePlan("P", "Paper", attended = 67, held = 100, targetPercent = 67.0)
        assertTrue(plan.safe)
        assertEquals(0, plan.canMiss)
        assertEquals(PaperStatus.CLOSE, AttendancePlanner.statusOf(plan))
    }

    @Test
    fun twoOfThreeIsBelowTwoThirds() {
        // 66.666...% against a 66.67% floor: 20000 against 20001 hundredths. The counts say no.
        assertFalse(AttendancePlanner.meetsTarget(20, 30, 66.67))
        assertTrue(AttendancePlanner.meetsTarget(20, 30, 66.66))
    }

    @Test
    fun theClassesYouCanStillMissAreSolvedNotSearched() {
        // 18 of 24 is 75%. Two more misses hold 67% (18 of 26 is 69.2%), a third does not
        // (18 of 27 is 66.7%).
        val plan = AttendancePlanner.calculatePlan("P", "Paper", attended = 18, held = 24)
        assertTrue(plan.safe)
        assertEquals(2, plan.canMiss)
        assertEquals(0, plan.mustAttend)
        assertTrue(AttendancePlanner.meetsTarget(18, 24 + plan.canMiss, 67.0))
        assertFalse(AttendancePlanner.meetsTarget(18, 24 + plan.canMiss + 1, 67.0))
    }

    @Test
    fun theClassesYouMustAttendAreSolvedNotSearched() {
        // 10 of 24 needs 19 more: 29 of 43 is 67.4%, and 28 of 42 is 66.7%.
        val plan = AttendancePlanner.calculatePlan("P", "Paper", attended = 10, held = 24)
        assertFalse(plan.safe)
        assertEquals(19, plan.mustAttend)
        assertEquals(0, plan.canMiss)
        assertTrue(AttendancePlanner.meetsTarget(10 + plan.mustAttend, 24 + plan.mustAttend, 67.0))
        assertFalse(AttendancePlanner.meetsTarget(10 + plan.mustAttend - 1, 24 + plan.mustAttend - 1, 67.0))
    }

    @Test
    fun aPerfectRecordStillStopsAtTheSameCeiling() {
        // 500 of 500 at 100%: 246 more misses hold 67% (500 of 746), 247 do not (500 of 747).
        val plan = AttendancePlanner.calculatePlan("P", "Paper", attended = 500, held = 500)
        assertEquals(246, plan.canMiss)
        assertTrue(AttendancePlanner.meetsTarget(500, 746, 67.0))
        assertFalse(AttendancePlanner.meetsTarget(500, 747, 67.0))
    }

    @Test
    fun aPaperWithNoClassesIsNotShort() {
        assertTrue(AttendancePlanner.meetsTarget(0, 0, 67.0))
        val plan = AttendancePlanner.calculatePlan("P", "Paper", attended = 0, held = 0)
        assertEquals(PaperStatus.NO_CLASSES, AttendancePlanner.statusOf(plan))
    }

    @Test
    fun marksAreMatchedToAPaperWhateverThePageDidWithSpacesAndCase() {
        val snapshot = Snapshot(
            marks = listOf(
                MarksRow(paperCode = "2322 1011 01", paperName = "Political Theory", maxIa = "30"),
                MarksRow(paperCode = "2322101102", paperName = "Hindi", maxIa = "25")
            )
        )
        assertEquals("30", snapshot.marksFor("2322101101")?.maxIa)
        assertEquals("25", snapshot.marksFor("2322101102")?.maxIa)
        assertNull(snapshot.marksFor(""))
        assertNull(snapshot.marksFor("9999999999"))
    }

    @Test
    fun theRecordIsIndexedByPaperId() {
        val paper = PaperAttendance(
            paperCode = "2322101101",
            paperName = "Political Theory",
            paperType = "TE",
            held = 24,
            attended = 18,
            faculty = "Dr. Rao",
            months = emptyList()
        )
        val snapshot = Snapshot(attendance = listOf(paper))
        assertEquals(paper, snapshot.attendanceById[paper.id])
        assertNull(snapshot.attendanceById["nothing"])
    }
}
