package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Both shapes the sheets use for their period-to-time header. */
class PeriodTimesTest {

    @Test
    fun timesInsideTheHeaderCellsAreRead() {
        val rows = listOf(listOf("Period/Day", "I\n8:30AM", "II\n9:30AM", "X\n5:30PM"))
        val times = PeriodTimes.fromRows(rows)
        assertEquals("8:30AM", times["I"]?.first)
        assertEquals("9:30AM", times["II"]?.first)
        assertEquals("5:30PM", times["X"]?.first)
    }

    @Test
    fun timesInARowBelowTheNumeralsAreRead() {
        val rows = listOf(
            listOf("Period", "I", "II", "III"),
            listOf("Time", "8:30-9:30", "9:30-10:30", "10:30-11:30")
        )
        val times = PeriodTimes.fromRows(rows)
        assertEquals("8:30-9:30", times["I"]?.first)
        assertEquals("10:30-11:30", times["III"]?.first)
    }

    @Test
    fun aPeriodWithNoTimeIsAbsentRatherThanInvented() {
        val rows = listOf(listOf("Period", "I", "II"), listOf("Time", "8:30-9:30"))
        val times = PeriodTimes.fromRows(rows)
        assertEquals("8:30-9:30", times["I"]?.first)
        assertTrue("II" !in times)
    }
}
