package com.arsdportal.ui.profile

import com.arsdportal.data.Profile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * How the date of birth is written on the record.
 *
 * The portal states it with the month's name and that is what the profile was printing. He asked for
 * dd/mm/yyyy. The value stored is not changed: this is only the line the record draws.
 */
class DateOfBirthDisplayTest {

    private fun dateOfBirthOn(stored: String): String =
        recordSections(Profile(name = "AARAV MEHTA", dateOfBirth = stored))
            .flatMap { it.rows + it.more }
            .first { it.first == "Date of birth" }
            .second

    @Test
    fun theDateOfBirthIsPrintedAsDayMonthYear() {
        assertEquals("14/01/2001", dateOfBirthOn("14 January 2001"))
        assertEquals("14/02/2001", dateOfBirthOn("14 Feb 2001"))
    }

    @Test
    fun theSameDateIsWrittenTheSameWayWhereverItCameFrom() {
        // Three ways the portal has written the same day: one line on the record, one way of
        // writing it.
        assertEquals("14/01/2001", dateOfBirthOn("14 January 2001"))
        assertEquals("14/01/2001", dateOfBirthOn("14/01/2001"))
        assertEquals("14/01/2001", dateOfBirthOn("2001-01-14"))
    }

    @Test
    fun anEmptyOrUnreadableDateIsNotInvented() {
        assertEquals("Not given", dateOfBirthOn(""))
        assertEquals("Not given", dateOfBirthOn("DD/MM/YYYY"))
        assertTrue(dateOfBirthOn("14 January 2001 (approx)").startsWith("14 January 2001"))
    }
}
