package com.arsdportal.ui.feed

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * What the Updates tab offers, in which order, and which section it opens on, tested without drawing
 * a screen.
 *
 * He asked for the app's own posts first and selected by default. The college's own first-year
 * channel is a restricted channel: the app does not read it and must not offer a section for it, not
 * even one that is hidden when it is empty.
 */
class UpdatesSectionsTest {

    @Test
    fun updatesIsTheAppsOwnPostsThenTheCollegesPublicNotices() {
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
    fun aFirstVisitOpensOnTheAppsOwnPosts() {
        // The section a first visit opens on is the first one offered, so the default and the order
        // cannot drift apart. Neither section can be taken away by a student's batch or by the
        // college.
        assertEquals(UpdatesSection.OWN, updatesSections().first())
        assertEquals(UpdatesSection.OWN, defaultUpdatesSection())
        assertEquals(UpdatesSection.OWN, openingUpdatesSection(null))
    }

    @Test
    fun aStudentsOwnChoiceBeatsTheDefault() {
        // A student who reads the college's notices is not put back on app posts every time the app
        // starts.
        assertEquals(UpdatesSection.WEBSITE, openingUpdatesSection("WEBSITE"))
        assertEquals(UpdatesSection.OWN, openingUpdatesSection("OWN"))
    }

    @Test
    fun aSectionThisBuildNoLongerOffersOpensOnTheDefault() {
        // A name left behind by an older build is not guessed at, and neither is a blank one.
        assertEquals(UpdatesSection.OWN, openingUpdatesSection("COLLEGE"))
        assertEquals(UpdatesSection.OWN, openingUpdatesSection(""))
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
