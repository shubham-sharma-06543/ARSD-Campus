package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/**
 * The countdown, in one place.
 *
 * The same sentence was written twice - on Home's exam card and on the exam row - so the two could
 * disagree about what "today" means. Both call this now.
 */
class ExamCountdownTest {

    private val ist = TimeZone.getTimeZone("Asia/Kolkata")

    private fun at(year: Int, month: Int, day: Int, hour: Int = 9): Long =
        Calendar.getInstance(ist).apply {
            clear(); set(year, month, day, hour, 0)
        }.timeInMillis

    @Test
    fun todayTomorrowAndLater() {
        val now = at(2026, Calendar.DECEMBER, 16)
        assertEquals("Today", ExamsRepository.examCountdown(at(2026, Calendar.DECEMBER, 16), now))
        assertEquals("Tomorrow", ExamsRepository.examCountdown(at(2026, Calendar.DECEMBER, 17), now))
        assertEquals("In 8 days", ExamsRepository.examCountdown(at(2026, Calendar.DECEMBER, 24), now))
    }

    @Test
    fun aSittingWithNoDateSaysNothing() {
        assertEquals("", ExamsRepository.examCountdown(0L))
        assertEquals("", ExamsRepository.examCountdown(-1L))
    }

    @Test
    fun theDayIsCountedInIndiaTimeNotUtc() {
        // 23:30 IST on the 16th is already the 17th in UTC. A countdown that counted in UTC would say
        // "Tomorrow" for a paper tomorrow evening and "Today" for one this evening.
        val lateEvening = Calendar.getInstance(ist).apply {
            clear(); set(2026, Calendar.DECEMBER, 16, 23, 30)
        }.timeInMillis
        assertEquals(
            "Tomorrow",
            ExamsRepository.examCountdown(at(2026, Calendar.DECEMBER, 17), lateEvening)
        )
    }
}
