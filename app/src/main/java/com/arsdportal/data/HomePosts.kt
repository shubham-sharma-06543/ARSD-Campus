package com.arsdportal.data

/**
 * What Home shows of the app's own posts.
 *
 * Home is a summary, not the feed: it shows a few posts and a line saying how many more there are.
 * He asked for four or five visible at once, so five is the number, and the overflow line appears
 * only when the channel really has more than that.
 *
 * Kept out of the screen so the count and the order can be tested without drawing Home.
 */
object HomePosts {

    /** How many posts Home shows at once: the five he asked to see without opening the tab. */
    const val SHOWN = 5

    /** The posts Home draws, newest first, and never more than [SHOWN]. */
    fun visible(posts: List<FeedPost>): List<FeedPost> =
        posts.sortedByDescending { it.postedAtMillis }.take(SHOWN)

    /** How many posts are left over after the ones Home draws, or 0 when none are. */
    fun hidden(posts: List<FeedPost>): Int = (posts.size - SHOWN).coerceAtLeast(0)
}
