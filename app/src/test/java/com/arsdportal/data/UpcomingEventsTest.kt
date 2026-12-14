package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class UpcomingEventsTest {

    private fun event(title: String, dateText: String) = CampusEventItem(
        id = title,
        title = title,
        dateText = dateText,
        timeText = "",
        venue = "",
        summary = "",
        url = "https://arsdcollege.ac.in/event/$title"
    )

    /** A fixed "now": 14 December 2026, midday, so the split does not depend on when it runs. */
    private val now: Long = Calendar.getInstance().apply {
        clear()
        set(2026, Calendar.DECEMBER, 14, 12, 0, 0)
    }.timeInMillis

    private fun dayOffset(days: Int): String {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = now
        calendar.add(Calendar.DAY_OF_YEAR, days)
        return java.text.SimpleDateFormat("d MMM yyyy", Locale.US).format(calendar.time)
    }

    @Test
    fun aListWithPastAndFutureKeepsOnlyTheFutureOneAhead() {
        val events = listOf(
            event("past", dayOffset(-3)),
            event("future", dayOffset(5))
        )
        val split = splitUpcomingEvents(events, now)
        assertEquals(listOf("future"), split.upcoming.map { it.title })
        assertEquals(1, split.passedCount)
        assertEquals(0, split.undatedCount)
        assertNull(nothingUpcomingSentence(split))
    }

    @Test
    fun anEventDatedTodayIsStillAhead() {
        val split = splitUpcomingEvents(listOf(event("today", dayOffset(0))), now)
        assertEquals(listOf("today"), split.upcoming.map { it.title })
        assertEquals(0, split.passedCount)
    }

    @Test
    fun anAllPastListSaysNothingIsComingUpAndNeverThatTheCollegeListedNone() {
        val events = listOf(
            event("a", dayOffset(-10)),
            event("b", dayOffset(-4)),
            event("c", dayOffset(-1))
        )
        val split = splitUpcomingEvents(events, now)
        assertTrue(split.upcoming.isEmpty())
        assertEquals(3, split.passedCount)

        val sentence = nothingUpcomingSentence(split)
        assertTrue(sentence != null)
        val text = sentence.orEmpty()
        assertTrue(text.contains("Nothing is coming up"))
        assertTrue(text.contains("3 events"))
        assertFalse(text.contains("listed none"))
        assertFalse(text.contains("No campus events"))
    }

    @Test
    fun anEventWithNoReadableDateIsKeptRatherThanDropped() {
        val split = splitUpcomingEvents(
            listOf(event("undated", ""), event("odd", "some time in the winter")),
            now
        )
        assertEquals(listOf("undated", "odd"), split.upcoming.map { it.title })
        assertEquals(2, split.undatedCount)
        // A list that still has an undated card on screen needs no "nothing is coming up" line.
        assertNull(nothingUpcomingSentence(split))
    }

    @Test
    fun anEmptyListHasNothingToExplain() {
        val split = splitUpcomingEvents(emptyList(), now)
        assertTrue(split.upcoming.isEmpty())
        assertEquals(0, split.passedCount)
        assertNull(nothingUpcomingSentence(split))
    }

    @Test
    fun theNoneListedSentenceIsOnlyUsedWhenTheSiteReallyListedNothing() {
        val nothingListed = publicLoadNotice(PublicSource.Events, 0, PublicFetchOutcome.EmptyFromSite)
        val nothingText = nothingListed?.message.orEmpty()
        assertTrue(nothingText.contains("could not read a list"))
        assertFalse(nothingText.contains("listed none"))
        assertFalse(nothingText.contains("No campus events"))

        // Once a successful empty answer clears the saved copy, the screen can no longer show a
        // saved list under that sentence.
        val nothingAfterClearing = publicLoadNotice(PublicSource.Events, 0, PublicFetchOutcome.EmptyFromSite)
        assertEquals(PublicLoadState.NothingFound, nothingAfterClearing?.state)
    }
}
