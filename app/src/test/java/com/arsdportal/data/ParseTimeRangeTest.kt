package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A time comes from the cell, or from the sheet's header, and never from a slot index. */
class ParseTimeRangeTest {

    private val header = mapOf("I" to ("08:30" to "09:30"), "X" to ("16:30" to "17:30"))

    @Test
    fun aTimePrintedInTheCellIsUsed() {
        assertEquals("09:00" to "09:50", CourseTimetableEngine.parseTimeRange("9:00-9:50", "", header))
    }

    @Test
    fun aCellWithNoTimeTakesItsPeriodsTimeFromTheHeader() {
        assertEquals("08:30" to "09:30", CourseTimetableEngine.parseTimeRange("I", "UPT I-A R-T-1", header))
    }

    @Test
    fun aPeriodTheHeaderDoesNotNameStaysUntimed() {
        // No time in the cell, and "IV" is not in the header: nothing is invented.
        assertNull(CourseTimetableEngine.parseTimeRange("IV", "UPT IV-A R-T-1", header))
    }
}
