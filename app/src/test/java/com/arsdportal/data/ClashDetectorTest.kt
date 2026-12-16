package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Classes at the same time on the same day. */
class ClashDetectorTest {

    private fun slot(id: String, day: Int, start: String, end: String, subject: String) =
        ClassSlot(id = id, day = day, start = start, end = end, subject = subject)

    @Test
    fun twoClassesAtTheSameTimeClash() {
        val slots = listOf(
            slot("1", 1, "09:00", "09:50", "Paper One"),
            slot("2", 1, "09:30", "10:20", "Paper Two")
        )
        val clashes = ClashDetector.clashingSlots(slots)
        assertEquals(listOf("Paper Two"), clashes["1"])
        assertEquals(listOf("Paper One"), clashes["2"])
    }

    @Test
    fun backToBackClassesDoNotClash() {
        val slots = listOf(
            slot("1", 1, "09:00", "09:50", "Paper One"),
            slot("2", 1, "09:50", "10:40", "Paper Two")
        )
        assertTrue(ClashDetector.clashingSlots(slots).isEmpty())
    }

    @Test
    fun theSameTimeOnAnotherDayDoesNotClash() {
        val slots = listOf(
            slot("1", 1, "09:00", "09:50", "Paper One"),
            slot("2", 2, "09:00", "09:50", "Paper Two")
        )
        assertTrue(ClashDetector.clashingSlots(slots).isEmpty())
    }

    @Test
    fun timesThatAreNotTimesNeverClash() {
        assertFalse(ClashDetector.overlaps("9 AM", "10 AM", "09:00", "10:00"))
        assertEquals(null, ClashDetector.minutesOf("Tutorial"))
    }
}
