package com.arsdportal.ui.feed

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * What the Updates tab offers, and what a failed read says, tested without drawing a screen.
 *
 * The college's own first-year channel is a restricted channel: the app does not read it and must
 * not offer a section for it, not even one that is hidden when it is empty. What is left is the
 * app's own channel, which every student sees, and the college website's public notices.
 */
class UpdatesSectionsTest {

    @Test
    fun updatesIsTheAppsOwnChannelAndTheCollegesPublicNotices() {
        assertEquals(
            listOf(UpdatesSection.OWN, UpdatesSection.WEBSITE),
            updatesSections()
        )
    }

    @Test
    fun thereIsNoSectionForTheCollegesRestrictedChannel() {
        assertEquals(2, UpdatesSection.entries.size)
        assertEquals(listOf("OWN", "WEBSITE"), UpdatesSection.entries.map { it.name })
    }

    @Test
    fun theTabOpensOnAChannelThatExistsForEveryStudent() {
        // The first section is the one the tab opens on: it must never be a section that a
        // student's batch or the college's approval can take away.
        assertEquals(UpdatesSection.OWN, updatesSections().first())
    }

    @Test
    fun aFailedReadIsNeverDrawnAsAnEmptyChannel() {
        val failed = channelTabState(
            feed = null,
            problem = "The channel could not be read. Check your internet connection.",
            loading = false,
            emptyLine = "The app's own channel has not posted anything yet."
        )
        assertEquals(
            ChannelTabState.Problem("The channel could not be read. Check your internet connection."),
            failed
        )
    }

    @Test
    fun aReadInProgressSaysItIsWaitingAndNotThatNothingWasPosted() {
        assertEquals(
            ChannelTabState.Waiting,
            channelTabState(feed = null, problem = null, loading = true, emptyLine = "nothing yet")
        )
    }

    @Test
    fun aChannelThatWasReadWithNoPostsSaysSoPlainly() {
        assertEquals(
            ChannelTabState.Empty("nothing yet"),
            channelTabState(feed = null, problem = null, loading = false, emptyLine = "nothing yet")
        )
    }
}
