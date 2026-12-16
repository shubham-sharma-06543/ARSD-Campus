package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The period a cell prints, which is not the same as the cell's index. */
class PeriodNumberTest {

    @Test
    fun romanLabelsAreRead() {
        assertEquals(1, CourseTimetableEngine.periodNumberFrom("I"))
        assertEquals(3, CourseTimetableEngine.periodNumberFrom("III"))
        assertEquals(4, CourseTimetableEngine.periodNumberFrom("IV"))
        assertEquals(9, CourseTimetableEngine.periodNumberFrom("IX"))
        assertEquals(10, CourseTimetableEngine.periodNumberFrom("X"))
    }

    @Test
    fun digitLabelsAreRead() {
        assertEquals(3, CourseTimetableEngine.periodNumberFrom("3"))
        assertEquals(10, CourseTimetableEngine.periodNumberFrom("10"))
    }

    @Test
    fun anythingElseIsNotAPeriod() {
        assertNull(CourseTimetableEngine.periodNumberFrom("Slot 3"))
        assertNull(CourseTimetableEngine.periodNumberFrom(""))
        assertNull(CourseTimetableEngine.periodNumberFrom("XI"))
    }
}
