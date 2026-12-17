package com.arsdportal.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Which notifications are taken back when a post disappears from the channel.
 *
 * The bug: a post deleted at the source left its notification in the tray, and tapping it opened
 * nothing. The fix cancels by the id the notification was posted under, and only for posts the feed
 * no longer carries.
 */
class ChannelTrayTest {

    @Test
    fun aPostTheChannelNoLongerCarriesIsWithdrawn() {
        assertEquals(
            listOf("deleted"),
            ChannelTray.stale(notified = listOf("live", "deleted"), livePostIds = setOf("live"))
        )
    }

    @Test
    fun aPostThatIsStillThereKeepsItsNotification() {
        assertTrue(
            ChannelTray.stale(
                notified = listOf("a", "b", "c"),
                livePostIds = setOf("a", "b", "c", "d")
            ).isEmpty()
        )
    }

    @Test
    fun theChannelEmptyingWithdrawsEveryNotificationItPosted() {
        // Not a clear: only the posts this phone had a notification for, and nothing else in the tray.
        assertEquals(
            listOf("a", "b"),
            ChannelTray.stale(notified = listOf("a", "b"), livePostIds = emptySet())
        )
    }

    @Test
    fun aPushWithNoPostIdIsNeverMatchedToAPost() {
        // It cannot be tied to anything the feed carries, so it is left alone rather than guessed at.
        assertTrue(ChannelTray.stale(notified = listOf(""), livePostIds = setOf("a")).isEmpty())
        assertTrue(ChannelTray.stale(notified = listOf("  "), livePostIds = setOf("a")).isEmpty())
    }

    @Test
    fun theSamePostIsCancelledUnderTheIdItWasPostedUnder() {
        // Posting and cancelling work the id out in one place; two places working it out separately
        // is how a cancel lands on the wrong slot, or on nothing.
        assertEquals(ChannelTray.notificationId("post-42"), ChannelTray.notificationId("post-42"))
        assertNotEquals(ChannelTray.notificationId("post-42"), ChannelTray.notificationId("post-43"))
        // A push that named no post still has one stable slot, which is what it was posted under.
        assertEquals(ChannelTray.notificationId(""), ChannelTray.notificationId(""))
    }

    @Test
    fun onlyThePostsTheFeedStillHasAreRememberedAfterASync() {
        assertEquals(
            setOf("a"),
            ChannelTray.kept(notified = listOf("a", "gone"), withdrawn = listOf("gone"))
        )
        assertEquals(
            setOf("a", "b"),
            ChannelTray.kept(notified = listOf("a", "b"), withdrawn = emptyList())
        )
        // A tray entry the student already dismissed is forgotten with the rest, so the same cancel
        // is not retried on every sync.
        assertEquals(
            emptySet<String>(),
            ChannelTray.kept(notified = listOf("gone"), withdrawn = listOf("gone"))
        )
    }
}
