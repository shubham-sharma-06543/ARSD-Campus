package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The feed a phone already holds is shown with the time it was saved at, never with the time of the
 * read that failed. The screen prints "Checked <time>" under the posts, so a saved copy stamped
 * with the current time told a student his posts were current when they could be a day old.
 */
class FeedSavedCopyTest {

    private val sample = """
        {"schema":1,"announcements":{"channel":{"id":1,"title":"ARSD 2026 Batch","post_count":0},
         "posts":[],"generated_at":"2026-12-15T14:03:11+05:30"}}
    """.trimIndent()

    @Test
    fun aFeedReadFromTheHostIsNotMarkedAsSaved() {
        val read = CollegeFeedParser.parse(sample) as FeedRead.Read
        assertFalse("a read that came off the host is not a saved copy", read.fromCache)
    }

    @Test
    fun aSavedCopySaysSo() {
        val feed = (CollegeFeedParser.parse(sample) as FeedRead.Read).feed
        assertTrue(FeedRead.Read(feed, fromCache = true).fromCache)
        assertEquals("ARSD 2026 Batch", FeedRead.Read(feed, fromCache = true).feed.channel.title)
    }
}
