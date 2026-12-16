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
 * behind it is pinned here: the term ends on the last day of the term the app names, today counts
 * only the classes whose time has not passed, and a timetable the app does not have gives no
 * answer at all rather than zero.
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
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = ist }.format(millis)

    // 15 December 2026 is a Tuesday; day indexes are Monday 1 to Sunday 7.

    @Test
    fun oddTermEndsOnTheLastDayOfDecember() {
        assertEquals("2026-12-31", dayOf(AttendancePlanner.termEnd(at(2026, 12, 15, 10))))
    }

    @Test
    fun evenTermEndsOnTheLastDayOfMay() {
        assertEquals("2026-05-31", dayOf(AttendancePlanner.termEnd(at(2026, 5, 20, 9))))
    }

    @Test
    fun classesStillToComeTodayAreCountedAndClassesAlreadyPassedAreNot() {
        // 10:00 on a Tuesday. The 09:00 class has gone; the 14:00 one has not. The Wednesday
        // class falls on 16, 23 and 30 December before the term ends on the 31st.
        val classes = listOf(
            slot("tue-morning", 2, "09:00", "10:00"),
            slot("tue-afternoon", 2, "14:00", "15:00"),
            slot("wed-morning", 3, "09:00", "10:00")
        )
        assertEquals(4, AttendancePlanner.remainingClasses(classes, at(2026, 12, 15, 10)))
    }

    @Test
    fun aClassAtTheSameMinuteHasPassed() {
        // 09:00 exactly: a class that starts at 09:00 is not still to come.
        val classes = listOf(slot("today", 2, "09:00", "10:00"))
        assertNull(AttendancePlanner.remainingClasses(classes, at(2026, 12, 15, 9)))
    }

    @Test
    fun theEvenTermCountsItsOwnRemainingWeeks() {
        // 20 May 2026 is a Wednesday; the Thursdays left before 31 May are the 21st and the 28th.
        val classes = listOf(slot("thu", 4, "10:00", "11:00"))
        assertEquals(2, AttendancePlanner.remainingClasses(classes, at(2026, 5, 20, 9)))
    }

    @Test
    fun noTimetableMeansNoAnswer() {
        assertNull(AttendancePlanner.remainingClasses(emptyList(), at(2026, 12, 15, 10)))
    }

    @Test
    fun aTermThatHasEndedMeansNoAnswer() {
        // June is outside both terms: the even one ended on 31 May.
        val classes = listOf(slot("mon", 1, "09:00", "10:00"))
        assertNull(AttendancePlanner.remainingClasses(classes, at(2026, 6, 10, 10)))
    }

    @Test
    fun everyClassLeftCanStillFallShort() {
        // The sentence Home draws rests on this: with 10 of 20 attended and one class left, the
        // best possible outcome is 11 of 21, which is 52.4% and below a 67% target.
        val best = AttendancePlanner.project(attended = 10, held = 20, attendExtra = 1, missExtra = 0)
        assertEquals(52.38, best, 0.01)
    }
}
