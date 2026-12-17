package com.arsdportal.core

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The date of birth, written the way he asked for it: dd/mm/yyyy.
 *
 * The value the portal gives is not changed and not re-derived: it is read and written again, and a
 * value this build cannot read is left exactly as it came in.
 */
class DateTextTest {

    @Test
    fun thePortalsOwnWayOfWritingItBecomesDayMonthYear() {
        // What the profile was printing.
        assertEquals("14/01/2001", formatDayMonthYear("14 January 2001"))
        assertEquals("14/01/2001", formatDayMonthYear("14 Jan 2001"))
        assertEquals("14/01/2001", formatDayMonthYear("14 January, 2001"))
        assertEquals("14/01/2001", formatDayMonthYear("14 Jan, 2001"))
    }

    @Test
    fun theSingleDigitDayAndMonthArePadded() {
        assertEquals("04/01/2001", formatDayMonthYear("4 January 2001"))
        assertEquals("14/09/2001", formatDayMonthYear("14 Sep 2001"))
        assertEquals("01/01/2000", formatDayMonthYear("1/1/2000"))
    }

    @Test
    fun aDateAlreadyInTheAskedFormIsUnchanged() {
        assertEquals("14/01/2001", formatDayMonthYear("14/01/2001"))
        assertEquals("14/01/2001", formatDayMonthYear("  14/01/2001  "))
        assertEquals("14/01/2001", formatDayMonthYear("14-01-2001"))
        assertEquals("14/01/2001", formatDayMonthYear("2001-01-14"))
    }

    @Test
    fun aValueThatIsNotADateIsLeftExactlyAsItIs() {
        // Nothing is invented: a value the app cannot read is printed as the portal wrote it, and an
        // empty field stays empty so the record can say "Not given".
        assertEquals("", formatDayMonthYear(""))
        assertEquals("", formatDayMonthYear("   "))
        assertEquals("DD/MM/YYYY", formatDayMonthYear("DD/MM/YYYY"))
        assertEquals("14 January 2001 (approx)", formatDayMonthYear("14 January 2001 (approx)"))
        assertEquals("14/13/2001", formatDayMonthYear("14/13/2001"))
        // A year with two digits is not read: which century it means is a guess.
        assertEquals("14 Jan 01", formatDayMonthYear("14 Jan 01"))
        assertEquals("14/01/01", formatDayMonthYear("14/01/01"))
    }
}
