package com.arsdportal.ui.feed

import com.arsdportal.data.CollegeFeed
import com.arsdportal.data.FeedChannel
import com.arsdportal.data.FeedPost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two rules the Updates tab was wrong about, tested without drawing a screen.
 *
 * 1. Which feeds a student is offered. A second- or third-year student used to open Updates on the
 *    app's own channel and find it empty, because the whole feed file was refused for their batch,
 *    even though that channel is for every student. The college's own first-year channel is the
 *    only part that belongs to a batch.
 * 2. What a failed read says. A failed read used to be drawn as "this channel has not posted
 *    anything yet", which is a false statement about the college.
 */
class UpdatesSectionsTest {

    private fun feed(posts: Int): CollegeFeed = CollegeFeed(
        channel = FeedChannel("college", "ARSD College 1st Year", null, posts),
        posts = (0 until posts).map {
            FeedPost(
                id = "p$it",
                postedAtMillis = 1_700_000_000_000L + it,
                postedAtText = "1 Dec 2026",
                text = "Post $it",
                media = emptyList()
            )
        },
        generatedAtText = "1 Dec 2026"
    )

    @Test
    fun everyStudentGetsTheAppsOwnChannelAndTheCollegesNotices() {
        val secondYear = updatesSections(collegeChannelVisible = false, collegeChannelHasPosts = true)
        assertEquals(
            listOf(UpdatesSection.OWN, UpdatesSection.WEBSITE),
            secondYear
        )
        // The first section is the one the tab opens on, so a student never lands on a section
        // that does not exist for them.
        assertEquals(UpdatesSection.OWN, secondYear.first())
        val thirdYear = updatesSections(collegeChannelVisible = false, collegeChannelHasPosts = false)
        assertEquals(listOf(UpdatesSection.OWN, UpdatesSection.WEBSITE), thirdYear)
    }

    @Test
    fun theCollegesBatchChannelIsOfferedOnlyToThatBatchAndOnlyWithPosts() {
        assertEquals(
            listOf(UpdatesSection.OWN, UpdatesSection.WEBSITE, UpdatesSection.COLLEGE),
            updatesSections(collegeChannelVisible = true, collegeChannelHasPosts = true)
        )
        // An empty batch channel is not offered as a tab: a tab that opens on nothing is the
        // placeholder this release removes.
        assertEquals(
            listOf(UpdatesSection.OWN, UpdatesSection.WEBSITE),
            updatesSections(collegeChannelVisible = true, collegeChannelHasPosts = false)
        )
    }

    @Test
    fun thereIsNoComingSoonSectionAnyMore() {
        assertTrue(UpdatesSection.entries.none { it.name.contains("BATCH") })
        assertEquals(3, UpdatesSection.entries.size)
    }

    @Test
    fun aFailedReadIsNeverDrawnAsAnEmptyChannel() {
        val failed = channelTabState(
            feed = null,
            problem = "The channel could not be read. Check your internet connection.",
            loading = false,
            emptyLine = "This channel has not posted anything yet."
        )
        assertTrue(failed is ChannelTabState.Problem)
        assertEquals(
            "The channel could not be read. Check your internet connection.",
            (failed as ChannelTabState.Problem).text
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
            ChannelTabState.Posts,
            channelTabState(feed = feed(0), problem = "an old problem", loading = false, emptyLine = "nothing yet")
        )
        assertEquals(
            ChannelTabState.Empty("nothing yet"),
            channelTabState(feed = null, problem = null, loading = false, emptyLine = "nothing yet")
        )
    }

    @Test
    fun aChannelWithPostsIsDrawnAsPosts() {
        assertEquals(
            ChannelTabState.Posts,
            channelTabState(feed = feed(2), problem = null, loading = false, emptyLine = "nothing yet")
        )
    }
}
