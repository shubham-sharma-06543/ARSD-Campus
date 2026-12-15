package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The notification rules he wrote down, checked without a phone: the title, the body, the link a
 * tap opens, and the louder channel for an urgent post with the word kept out of what he reads.
 */
class ChannelNotificationTest {

    private fun post(text: String, id: String = "p1") = FeedPost(
        id = id,
        postedAtMillis = 1L,
        postedAtText = "",
        text = text,
        media = emptyList()
    )

    @Test
    fun theTitleAndBodyComeFromTheFields() {
        val raw = """
Notice: Date sheet published
Preview: The December date sheet is out.
Description: Check your paper code and the reporting time.

- Reporting time is 9:30 am.

Pinned: No
""".trimStart('\n')
        val notification = ChannelNotification.forPost(post(raw))
        assertEquals(ChannelNotification.Channel.POSTS, notification.channel)
        assertEquals("Date sheet published", notification.title)
        assertEquals(
            "The December date sheet is out.\nCheck your paper code and the reporting time.\n\n- Reporting time is 9:30 am.",
            notification.body
        )
        assertNull(notification.tapUrl)
        assertEquals(ChannelPostType.NOTICE, notification.type)
    }

    @Test
    fun anUrgentPostGoesOnTheLouderChannelWithTheWordGone() {
        val raw = """
Urgent: College closed today
Preview: The college is closed.
Description: All classes are cancelled.
Pinned: No
""".trimStart('\n')
        val notification = ChannelNotification.forPost(post(raw))
        assertEquals(ChannelNotification.Channel.URGENT, notification.channel)
        assertEquals("College closed today", notification.title)
        assertTrue("the word must not be repeated", !notification.title.contains("Urgent", ignoreCase = true))
        assertEquals("channel-urgent", notification.groupKey)
    }

    @Test
    fun theFirstLinkIsWhatATapOpens() {
        val raw = """
Exam: Date sheet published
Preview: Out now.
Description: The sheet is at https://example.org/sheet.pdf and the notice is at https://example.org/notice
Pinned: No
""".trimStart('\n')
        assertEquals("https://example.org/sheet.pdf", ChannelNotification.forPost(post(raw)).tapUrl)
    }

    @Test
    fun anEmailIsNeverTheTapTarget() {
        val raw = """
Normal: Write to us
Preview: Feedback welcome.
Description: Send it to student@example.org and we will read it.
Pinned: No
""".trimStart('\n')
        assertNull(ChannelNotification.forPost(post(raw)).tapUrl)
    }

    @Test
    fun aLongTitleIsCappedInTheNotification() {
        val long = "A".repeat(120)
        val raw = "Normal: $long\nPreview: x\nDescription: y\nPinned: No"
        val title = ChannelNotification.forPost(post(raw)).title
        assertTrue("title must be capped", title.length <= ChannelNotification.TITLE_LIMIT)
        assertTrue("a cut title says it was cut", title.endsWith("…"))
    }

    @Test
    fun aPostWrittenAnotherWayStillNotifies() {
        val notification = ChannelNotification.forPost(
            post("The library will stay open till 6 pm.\nThe reading room is open for group study.")
        )
        assertEquals(ChannelNotification.Channel.POSTS, notification.channel)
        assertEquals("The library will stay open till 6 pm.", notification.title)
        assertEquals("The reading room is open for group study.", notification.body)
    }

    @Test
    fun severalPostsShareOneGroupKey() {
        val a = ChannelNotification.forPost(post("Notice: One\nPreview: a\nDescription: a", "p1"))
        val b = ChannelNotification.forPost(post("Notice: Two\nPreview: b\nDescription: b", "p2"))
        assertEquals(a.groupKey, b.groupKey)
        assertEquals("p1", a.postId)
        assertEquals("p2", b.postId)
    }
}
