package com.arsdportal.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.TimeZone

/**
 * The greeting boundaries, pinned.
 *
 * The bug this guards against was not a missing feature, it was a wrong hour: the old greeting
 * followed the phone's timezone instead of Indian time, and it had no night at all. So the test
 * checks the moments either side of every boundary, and checks that a phone set to UTC, to New
 * York or to Tokyo still greets by Indian time.
 */
class GreetingTest {

    private lateinit var original: TimeZone

    @Before
    fun remember() {
        original = TimeZone.getDefault()
    }

    @After
    fun restore() {
        TimeZone.setDefault(original)
    }

    @Test
    fun theFourPartsOfTheDayStartWhereTheyShould() {
        assertEquals("Good night", Greeting.salutation(0))
        assertEquals("Good night", Greeting.salutation(4 * 60 + 59))
        assertEquals("Good morning", Greeting.salutation(5 * 60))
        assertEquals("Good morning", Greeting.salutation(11 * 60 + 59))
        assertEquals("Good afternoon", Greeting.salutation(12 * 60))
        assertEquals("Good afternoon", Greeting.salutation(16 * 60 + 59))
        assertEquals("Good evening", Greeting.salutation(17 * 60))
        assertEquals("Good evening", Greeting.salutation(20 * 60 + 59))
        assertEquals("Good night", Greeting.salutation(21 * 60))
        assertEquals("Good night", Greeting.salutation(23 * 60 + 59))
    }

    /** A minute past midnight and a minute before it are both night, not one of each. */
    @Test
    fun midnightIsNightOnBothSides() {
        assertEquals("Good night", Greeting.salutation(0))
        assertEquals("Good night", Greeting.salutation(24 * 60 - 1))
        assertEquals("Good night", Greeting.salutation(24 * 60))
    }

    /** The name is part of the line, and a missing name does not leave a dangling comma. */
    @Test
    fun theLineCarriesTheName() {
        assertEquals("Good morning, Aarav", Greeting.line("Aarav", 9 * 60))
        assertEquals("Good night, Student", Greeting.line("", 2 * 60))
    }

    /**
     * The heart of the bug: a phone that is not on Indian time must still greet by Indian time.
     *
     * 2026-12-18T18:30:00Z is midnight in India, so it is night, whatever the phone thinks. Under
     * UTC it would have been half past six in the evening - "good evening" - and under New York
     * time half past one in the afternoon - "good afternoon". Those are the wrong answers.
     */
    @Test
    fun theGreetingFollowsIndiaWhateverThePhoneIsSetTo() {
        val midnightInIndia = 1_797_618_600_000L // 2026-12-18T18:30:00Z, midnight in India
        for (zone in listOf("UTC", "America/New_York", "Asia/Tokyo", "Europe/London")) {
            TimeZone.setDefault(TimeZone.getTimeZone(zone))
            assertEquals(
                "greeting on a phone set to $zone",
                0,
                Greeting.minutesInIndia(midnightInIndia)
            )
            assertEquals(
                "line on a phone set to $zone",
                "Good night, Aarav",
                Greeting.lineAt("Aarav", midnightInIndia)
            )
        }
    }

    /** 11:30 in the morning in India, again from phones in other zones. */
    @Test
    fun aMorningInIndiaIsMorningEverywhere() {
        val halfPastEleven = 1_797_573_600_000L // 2026-12-18T06:00:00Z, 11:30 in India
        for (zone in listOf("UTC", "America/Los_Angeles", "Asia/Dubai")) {
            TimeZone.setDefault(TimeZone.getTimeZone(zone))
            assertEquals(11 * 60 + 30, Greeting.minutesInIndia(halfPastEleven))
            assertEquals("Good morning, Aarav", Greeting.lineAt("Aarav", halfPastEleven))
        }
    }

    /** Crossing a boundary gives a different greeting from the same clock, a minute later. */
    @Test
    fun aMinuteCanChangeTheGreeting() {
        assertEquals("Good morning", Greeting.salutation(11 * 60 + 59))
        assertEquals("Good afternoon", Greeting.salutation(12 * 60))
    }
}
