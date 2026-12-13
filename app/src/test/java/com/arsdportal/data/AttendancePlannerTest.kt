package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AttendancePlannerTest {

    @Test
    fun zeroHeldClassesIsNotTreatedAsShortage() {
        val paper = PaperAttendance(
            paperCode = "2322101101",
            paperName = "Political Theory",
            paperType = "Theory",
            held = 0,
            attended = 0,
            faculty = "",
            months = emptyList()
        )
        val plan = AttendancePlanner.plan(paper)
        assertFalse(plan.hasClasses)
        assertTrue(plan.safe)
        assertEquals(0, plan.canMiss)
        assertEquals(0, plan.mustAttend)
        assertFalse(paper.isShort())
    }

    @Test
    fun exactThresholdBoundaryIsSafeWithZeroSkips() {
        val plan = AttendancePlanner.calculatePlan("1", "Test", attended = 67, held = 100)
        assertTrue(plan.safe)
        assertEquals(0, plan.canMiss)
        assertEquals(0, plan.mustAttend)
    }

    @Test
    fun safePaperComputesExactMaxMissesWithoutDroppingBelowTarget() {
        val plan = AttendancePlanner.calculatePlan("1", "Test", attended = 45, held = 50, targetPercent = 67.0)
        assertTrue(plan.safe)
        assertTrue((45 * 100.0) / (50 + plan.canMiss) >= 67.0)
        assertTrue((45 * 100.0) / (50 + plan.canMiss + 1) < 67.0)
    }

    @Test
    fun shortPaperComputesExactConsecutiveClassesNeeded() {
        val plan = AttendancePlanner.calculatePlan("1", "Test", attended = 10, held = 20, targetPercent = 67.0)
        assertFalse(plan.safe)
        assertTrue(plan.mustAttend > 0)
        assertTrue(((10 + plan.mustAttend) * 100.0) / (20 + plan.mustAttend) >= 67.0)
        assertTrue(((10 + plan.mustAttend - 1) * 100.0) / (20 + plan.mustAttend - 1) < 67.0)
    }

    @Test
    fun customTarget75WorksCorrectly() {
        val plan = AttendancePlanner.calculatePlan("1", "Test", attended = 70, held = 100, targetPercent = 75.0)
        assertFalse(plan.safe)
        assertEquals(20, plan.mustAttend)
    }

    @Test
    fun projectionAndRewardMarksAreAccurate() {
        assertEquals(75.0, AttendancePlanner.project(10, 20, 20, 0), 0.01)
        assertEquals(6.0, AttendancePlanner.rewardMarks(85.0), 0.01)
        assertEquals(4.8, AttendancePlanner.rewardMarks(80.0), 0.01)
        assertEquals(3.6, AttendancePlanner.rewardMarks(75.0), 0.01)
        assertEquals(2.4, AttendancePlanner.rewardMarks(70.0), 0.01)
        assertEquals(1.2, AttendancePlanner.rewardMarks(67.0), 0.01)
        assertEquals(0.0, AttendancePlanner.rewardMarks(66.9), 0.01)
    }

    @Test
    fun overallPlanAggregatesAcrossPapers() {
        val snap = Snapshot(
            attendance = listOf(
                PaperAttendance("P1", "Paper 1", "Theory", held = 30, attended = 24, finalHeld = 30, finalAttended = 24, faculty = "", months = emptyList()),
                PaperAttendance("P2", "Paper 2", "Theory", held = 20, attended = 16, finalHeld = 20, finalAttended = 16, faculty = "", months = emptyList())
            )
        )
        val overall = AttendancePlanner.overallPlan(snap, targetPercent = 67.0)
        assertTrue(overall.hasClasses)
        assertEquals(50, overall.held)
        assertEquals(40, overall.attended)
        assertTrue(overall.safe)
        assertEquals(9, overall.canMiss)
    }
}
