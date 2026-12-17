package com.arsdportal.notifications

/**
 * The tray slot a channel post's notification lives in, and which of those slots have to be taken
 * back when the channel no longer carries the post.
 *
 * A post deleted at the source left its notification in the tray, and tapping it opened nothing: the
 * post it named was gone. Nothing cancelled it, because nothing on the phone knew which notifications
 * belonged to posts. This keeps that bookkeeping in one place, with no Android in it, so the rule can
 * be tested without a phone.
 *
 * Cancelling is by the same id the notification was posted under. It is never a blanket clear: a
 * post that still exists keeps its notification, and so does everything else in the tray.
 */
object ChannelTray {

    /** The stand-in id for a push that carried no post id at all. */
    private const val NO_POST_ID = "post"

    /**
     * The notification id for one post.
     *
     * One function for both posting and cancelling: two places working the id out separately is how
     * a cancel lands on the wrong slot, or on nothing.
     */
    fun notificationId(postId: String): Int = postId.ifBlank { NO_POST_ID }.hashCode()

    /**
     * The posts whose notification must be withdrawn: the ones this phone was told about that the
     * feed no longer carries.
     *
     * A post the feed still has is never in this list, so a notification for a live post is never
     * taken away. A push with no post id cannot be matched to anything in the feed, so it is left
     * alone rather than guessed at.
     */
    fun stale(notified: Collection<String>, livePostIds: Set<String>): List<String> =
        notified.filter { it.isNotBlank() && it !in livePostIds }.distinct()

    /** What is still worth remembering after a sync: the posts the feed still carries. */
    fun kept(notified: Collection<String>, withdrawn: Collection<String>): Set<String> {
        val gone = withdrawn.toSet()
        return notified.filter { it.isNotBlank() && it !in gone }.toSet()
    }
}
