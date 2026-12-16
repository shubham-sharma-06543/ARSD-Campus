package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The attendance-mark bands, from Ordinance VIII as amended by the university notification
 * CNC-II/093/1(22)/2022-23 of 10.02.2023: 67 to 70 is 1.2 of 6, 70 to 75 is 2.4, 75 to 80 is
 * 3.6, 80 to 85 is 4.8, 85 and above is 6.0, and below 67 is nothing.
 *
 * Each band is inclusive at its lower bound, which is what "up to 70%" means in the sentence the
 * app shows: 70 itself earns the 2.4 band, not the 1.2 one.
 */
class AttendanceMarksTest {

    @Test
    fun theBandsAreInclusiveAtTheirLowerBound() {
        assertEquals(0.0, AttendanceMarks.outOfSix(66.99), 0.0001)
        assertEquals(1.2, AttendanceMarks.outOfSix(67.0), 0.0001)
        assertEquals(1.2, AttendanceMarks.outOfSix(69.9), 0.0001)
        assertEquals(2.4, AttendanceMarks.outOfSix(70.0), 0.0001)
        assertEquals(3.6, AttendanceMarks.outOfSix(75.0), 0.0001)
        assertEquals(4.8, AttendanceMarks.outOfSix(80.0), 0.0001)
        assertEquals(6.0, AttendanceMarks.outOfSix(85.0), 0.0001)
        assertEquals(6.0, AttendanceMarks.outOfSix(100.0), 0.0001)
    }

    @Test
    fun aThirtyMarkPaperIsOutOfSix() {
        val award = AttendanceMarks.award(80.0, 30)
        assertEquals(4.8, award?.earned ?: -1.0, 0.0001)
        assertEquals(6, award?.outOf ?: -1)
    }

    @Test
    fun aTwentyFiveMarkPaperIsOutOfFiveAtTheSameProportion() {
        assertEquals(1.0, AttendanceMarks.award(67.0, 25)?.earned ?: -1.0, 0.0001)
        assertEquals(4.0, AttendanceMarks.award(80.0, 25)?.earned ?: -1.0, 0.0001)
        assertEquals(5.0, AttendanceMarks.award(85.0, 25)?.earned ?: -1.0, 0.0001)
        assertEquals(5, AttendanceMarks.award(80.0, 25)?.outOf ?: -1)
    }

    @Test
    fun aPaperOfAnyOtherSizeHasNoPublishedBand() {
        assertNull(AttendanceMarks.award(80.0, 20))
        assertNull(AttendanceMarks.award(80.0, 40))
        assertNull(AttendanceMarks.award(80.0, 0))
    }

    @Test
    fun onlyTheTypesThatCarryAnAttendanceComponentGetMarks() {
        assertTrue(AttendanceMarks.carriesAttendanceMarks(PaperCategory.THEORY))
        assertTrue(AttendanceMarks.carriesAttendanceMarks(PaperCategory.TUTORIAL))
        // Practical continuous assessment has no attendance component in the notification.
        assertFalse(AttendanceMarks.carriesAttendanceMarks(PaperCategory.PRACTICAL))
        // A type the app could not read is not a licence to guess.
        assertFalse(AttendanceMarks.carriesAttendanceMarks(PaperCategory.OTHER))
    }

    @Test
    fun theCollegesOwnMarkIsOnlyReadWhenItIsAMark() {
        // Nothing uploaded yet: the field is empty and there is no figure to show.
        assertNull(AttendanceMarks.awardedByCollege("", 6))
        assertNull(AttendanceMarks.awardedByCollege("  ", 6))
        // A real mark, including one the college has given as zero.
        assertEquals(3.6, AttendanceMarks.awardedByCollege("3.6", 6) ?: -1.0, 0.0001)
        assertEquals(0.0, AttendanceMarks.awardedByCollege("0", 6) ?: -1.0, 0.0001)
        // A figure that cannot be a mark out of six is not one, whatever column it came from.
        assertNull(AttendanceMarks.awardedByCollege("73.21", 6))
        assertNull(AttendanceMarks.awardedByCollege("25", 6))
        assertNull(AttendanceMarks.awardedByCollege("-1", 6))
        assertNull(AttendanceMarks.awardedByCollege("not a number", 6))
    }

    @Test
    fun theMinimumToSitIsTwoThirds() {
        assertEquals(66.67, AttendanceMarks.MIN_PERCENT_TO_SIT, 0.0001)
        // A paper between the minimum and the first band can sit the exam and earns nothing.
        assertEquals(0.0, AttendanceMarks.outOfSix(66.9), 0.0001)
    }
}
