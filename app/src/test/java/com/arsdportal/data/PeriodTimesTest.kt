package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Both shapes the sheets use for their period-to-time header, and the pair the reader actually
 * gets from them - a hand-built map would hide a broken reader, which is how a whole week of
 * classes once disappeared.
 */
class PeriodTimesTest {

    @Test
    fun timesInsideTheHeaderCellsBecomeRealStartAndEnd() {
        val times = PeriodTimes.fromRows(listOf(listOf("Period/Day", "I\n8:30AM", "II\n9:30AM", "X\n5:30PM")))
        assertEquals("08:30" to "09:30", times["I"])
        assertEquals("09:30" to "10:30", times["II"])
        assertEquals("17:30" to "18:30", times["X"])
    }

    @Test
    fun timesInARowBelowTheNumeralsBecomeRealStartAndEnd() {
        val times = PeriodTimes.fromRows(
            listOf(
                listOf("Period", "I", "II", "III"),
                listOf("Time", "8:30-9:30", "9:30-10:30", "10:30-11:30")
            )
        )
        assertEquals("08:30" to "09:30", times["I"])
        assertEquals("10:30" to "11:30", times["III"])
    }

    @Test
    fun theMapFromTheHeaderIsWhatTheReaderConsumes() {
        val times = PeriodTimes.fromRows(listOf(listOf("Period/Day", "I\n8:30AM", "II\n9:30AM")))
        // The exact call the reader makes, with the map it actually gets.
        assertEquals("08:30" to "09:30", CourseTimetableEngine.parseTimeRange("I", "UPT I-A R-T-1", times))
        assertEquals("09:30" to "10:30", CourseTimetableEngine.parseTimeRange("II", "CNI I-A R-T-2", times))
    }

    @Test
    fun aPeriodWithNoTimeIsAbsentRatherThanInvented() {
        val times = PeriodTimes.fromRows(listOf(listOf("Period", "I", "II"), listOf("Time", "8:30-9:30")))
        assertEquals("08:30" to "09:30", times["I"])
        assertTrue("II" !in times)
        assertNull(CourseTimetableEngine.parseTimeRange("II", "UPT II-A R-T-1", times))
    }
}
