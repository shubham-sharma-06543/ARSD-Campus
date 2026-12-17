package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What Home shows of the app's own posts.
 *
 * He asked to see four or five posts at once instead of one and a count. Home shows the five newest,
 * newest first, and says how many are left over only when there are more than that.
 */
class HomePostsTest {

    private fun post(id: String, postedAt: Long) = FeedPost(
        id = id,
        postedAtMillis = postedAt,
        postedAtText = "2026-12-16T10:00:00+05:30",
        text = "Normal: $id",
        media = emptyList()
    )

    @Test
    fun homeShowsFivePosts() {
        assertEquals(5, HomePosts.SHOWN)
        val posts = (1..8).map { post("p$it", it.toLong()) }
        assertEquals(5, HomePosts.visible(posts).size)
    }

    @Test
    fun theFiveItShowsAreTheNewestOnesNewestFirst() {
        // The feed arrives in order, but Home must not depend on that: a channel that publishes an
        // old post late would otherwise push it to the top.
        val posts = listOf(
            post("old", 1_000L),
            post("newest", 9_000L),
            post("middle", 5_000L),
            post("newer", 7_000L),
            post("oldest", 500L),
            post("late", 3_000L)
        )
        assertEquals(
            listOf("newest", "newer", "middle", "late", "old"),
            HomePosts.visible(posts).map { it.id }
        )
    }

    @Test
    fun thereIsNoOverflowLineWhileEverythingFits() {
        assertEquals(0, HomePosts.hidden(emptyList()))
        assertEquals(0, HomePosts.hidden((1..4).map { post("p$it", it.toLong()) }))
        // Exactly five visible posts and nothing left over: the line would say "0 more".
        assertEquals(0, HomePosts.hidden((1..5).map { post("p$it", it.toLong()) }))
    }

    @Test
    fun theOverflowLineCountsOnlyThePostsThatAreNotShown() {
        assertEquals(1, HomePosts.hidden((1..6).map { post("p$it", it.toLong()) }))
        assertEquals(7, HomePosts.hidden((1..12).map { post("p$it", it.toLong()) }))
    }

    @Test
    fun everyPostIsShownWhenThereAreFewerThanFive() {
        val posts = (1..3).map { post("p$it", it.toLong()) }
        val shown = HomePosts.visible(posts)
        assertEquals(3, shown.size)
        assertTrue(shown.all { it.id in posts.map { p -> p.id } })
    }
}
