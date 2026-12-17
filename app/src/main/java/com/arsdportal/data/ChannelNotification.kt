package com.arsdportal.data

/**
 * What a notification for a channel post should say, worked out once and away from Android.
 *
 * The rules are the ones he wrote down: the title is line one of the post, trimmed and capped in
 * the notification while the app keeps the whole text; the body is the preview and then the
 * description with its line breaks; the first http link in the post is what a tap opens, and with
 * no link a tap opens the post itself; a post typed URGENT goes on its own louder channel and the
 * word is not repeated in the title a student reads.
 *
 * Keeping this out of the notification code means every one of those rules is tested without a
 * phone, and the service that receives a push only has to post what this returns.
 */
data class ChannelNotification(
    val channel: Channel,
    val title: String,
    val body: String,
    /** The link a tap opens, or null when a tap should open the post in the app. */
    val tapUrl: String?,
    val postId: String,
    val type: ChannelPostType,
    val pinned: Boolean,
    /**
     * The post's own picture, when it has one, for the notification to show.
     *
     * A post without a picture keeps the plain style, which is the style a notification has always
     * had here; a picture is an addition, never a requirement. It is only an ordinary web address:
     * anything else is dropped, because a push from outside must not be able to ask this phone to
     * open a local file.
     */
    val imageUrl: String? = null
) {

    enum class Channel { POSTS, URGENT }

    /** The key that lets several posts in a minute collapse into one summary. */
    val groupKey: String
        get() = if (channel == Channel.URGENT) "channel-urgent" else "channel-posts"

    companion object {
        /** The notification caps the title here; the app keeps the whole title either way. */
        const val TITLE_LIMIT = 60

        fun forPost(post: FeedPost): ChannelNotification {
            val fields = ChannelPostParser.parse(post.text)
            if (fields == null) {
                // A post written some other way still notifies honestly: its first line is the
                // title and the rest is the body, with nothing invented.
                val lines = post.text.trim().lines()
                val first = lines.firstOrNull()?.trim().orEmpty()
                val rest = lines.drop(1).joinToString("\n").trim()
                return ChannelNotification(
                    channel = Channel.POSTS,
                    title = cap(first.ifBlank { "New post" }),
                    body = rest.ifBlank { first },
                    tapUrl = post.links.firstOrNull(),
                    postId = post.id,
                    type = ChannelPostType.NORMAL,
                    pinned = false,
                    imageUrl = firstPicture(post)
                )
            }
            val body = listOf(fields.preview, fields.description)
                .filter { it.isNotBlank() }
                .joinToString("\n")
            return ChannelNotification(
                channel = if (fields.type == ChannelPostType.URGENT) Channel.URGENT else Channel.POSTS,
                title = cap(fields.title),
                body = body.ifBlank { fields.title },
                tapUrl = fields.links.firstOrNull(),
                postId = post.id,
                type = fields.type,
                pinned = fields.pinned,
                imageUrl = firstPicture(post)
            )
        }

        /**
         * The post's own photograph, in the order the feed lists them. A document or a video is not
         * a picture; a file too big for the host to serve is not fetched either.
         */
        private fun firstPicture(post: FeedPost): String? = post.media
            .firstOrNull { it.kind == FeedMediaKind.PHOTO && it.hosted }
            ?.url
            ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }

        private fun cap(raw: String): String {
            val text = raw.trim()
            if (text.length <= TITLE_LIMIT) return text
            return text.take(TITLE_LIMIT - 1).trimEnd() + "…"
        }
    }
}
