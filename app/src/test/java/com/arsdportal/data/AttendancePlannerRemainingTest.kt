package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * The classes a term still has left, which Home uses to say that a target is out of reach.
 *
 * That sentence tells the student something they cannot check for themselves, so the arithmetic
 * behind it is pinned here: the term ends with the last day of the term the app names, today
 * counts a class that has not finished yet, zero is a real answer, and only a timetable the app
 * does not have gives no answer at all.
 */
class AttendancePlannerRemainingTest {

    private val ist: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        Calendar.getInstance(ist).apply {
            clear()
            set(year, month - 1, day, hour, minute)
        }.timeInMillis

    private fun slot(id: String, day: Int, start: String, end: String) =
        ClassSlot(id = id, day = day, start = start, end = end, subject = "Political Theory")

    private fun dayOf(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply { timeZone = ist }.format(millis)

    // 15 December 2026 is a Tuesday and 31 December 2026 is a Thursday; day indexes are
    // Monday 1 to Sunday 7.

    @Test
    fun oddTermEndsWithTheLastDayOfDecember() {
        assertEquals("2026-12-31 23:59", dayOf(AttendancePlanner.termEnd(at(2026, 12, 15, 10))))
    }

    @Test
    fun evenTermEndsWithTheLastDayOfMay() {
        assertEquals("2026-05-31 23:59", dayOf(AttendancePlanner.termEnd(at(2026, 5, 20, 9))))
    }

    @Test
    fun classesStillToComeTodayAreCountedAndFinishedClassesAreNot() {
        // 10:00 on Tuesday 15 December. Every slot recurs until the term ends on the 31st, and
        // the Tuesdays left are the 22nd and the 29th; the Wednesdays are the 16th, 23rd, 30th.
        //   09:00 to 10:00 on Tuesday: today's has finished, so 2 (the 22nd and the 29th).
        //   14:00 to 15:00 on Tuesday: today's is still to come, so 3.
        //   Wednesday 09:00 to 10:00: 3.
        val classes = listOf(
            slot("tue-morning", 2, "09:00", "10:00"),
            slot("tue-afternoon", 2, "14:00", "15:00"),
            slot("wed-morning", 3, "09:00", "10:00")
        )
        assertEquals(8, AttendancePlanner.remainingClasses(classes, at(2026, 12, 15, 10)))
    }

    @Test
    fun aClassInProgressCountsAsRemaining() {
        // A class that started at 09:00 and runs to 11:00 can still be attended at 10:00, and
        // the same slot recurs on Tuesday the 22nd and Tuesday the 29th: three in all.
        val classes = listOf(slot("running", 2, "09:00", "11:00"))
        assertEquals(3, AttendancePlanner.remainingClasses(classes, at(2026, 12, 15, 10)))
    }

    @Test
    fun theLastDayOfTermStillHasItsClasses() {
        // 31 December is a teaching day: at 10:00 the 14:00 class that day is still to come.
        val classes = listOf(slot("thu-afternoon", 4, "14:00", "15:00"))
        assertEquals(1, AttendancePlanner.remainingClasses(classes, at(2026, 12, 31, 10)))
    }

    @Test
    fun aTermWithNoClassesLeftIsZeroNotUnknown() {
        // The evening of the last day of term: the morning class has finished and no day follows.
        val classes = listOf(slot("thu-morning", 4, "09:00", "10:00"))
        assertEquals(0, AttendancePlanner.remainingClasses(classes, at(2026, 12, 31, 23)))
    }

    @Test
    fun aTermThatHasEndedIsAlsoZero() {
        // June is outside both terms: the even one ended on 31 May.
        val classes = listOf(slot("mon", 1, "09:00", "10:00"))
        assertEquals(0, AttendancePlanner.remainingClasses(classes, at(2026, 6, 10, 10)))
    }

    @Test
    fun noTimetableMeansNoAnswer() {
        assertNull(AttendancePlanner.remainingClasses(emptyList(), at(2026, 12, 15, 10)))
    }

    @Test
    fun everyClassLeftCanStillFallShort() {
        // The sentence Home draws rests on this: with 10 of 20 attended and one class left, the
        // best possible outcome is 11 of 21, which is 52.4% and below a 67% target.
        val best = AttendancePlanner.project(attended = 10, held = 20, attendExtra = 1, missExtra = 0)
        assertEquals(52.38, best, 0.01)
    }
}
