package com.arsdportal.notifications

import com.arsdportal.data.ChannelNotification
import com.arsdportal.data.ChannelPostType
import com.arsdportal.data.SecureStore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Receives a push and posts it.
 *
 * The pipeline parses the post and sends the fields it already worked out; this side never
 * re-parses a push, and a push with no title or body is dropped rather than guessed at. The
 * token is kept on the phone, in the same encrypted store as everything else, so the app can
 * hand it over when the pipeline has somewhere to accept it.
 */
class ArsdMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        // A push arrives from outside the app. Whatever it carries, posting it must not be able to
        // close the app: a notification that cannot be built is recorded and dropped.
        runCatching { postPush(message) }
            .onFailure { com.arsdportal.data.CrashLog.recordStep(this, "push-post", it.toString()) }
    }

    private fun postPush(message: RemoteMessage) {
        val data = message.data
        val title = data["title"].orEmpty().trim()
        val body = data["body"].orEmpty().trim()
        if (title.isEmpty() && body.isEmpty()) return
        val type = ChannelPostType.ofWord(data["type"].orEmpty()) ?: ChannelPostType.NORMAL
        val note = ChannelNotification(
            channel = if (type == ChannelPostType.URGENT) {
                ChannelNotification.Channel.URGENT
            } else {
                ChannelNotification.Channel.POSTS
            },
            title = title.ifEmpty { body.lineSequence().first().take(ChannelNotification.TITLE_LIMIT) },
            body = body,
            tapUrl = data["link"]?.trim()?.takeIf { it.startsWith("http") },
            postId = data["post_id"].orEmpty(),
            type = type,
            pinned = data["pinned"] == "true",
            // The pipeline sends the post's picture as its address. A push that names no picture,
            // or names something that is not a web address, is posted without one.
            imageUrl = listOf("image", "image_url", "picture")
                .firstNotNullOfOrNull { key ->
                    data[key]?.trim()?.takeIf {
                        it.startsWith("https://") || it.startsWith("http://")
                    }
                }
        )
        ChannelPush.notify(this, note, data["channel_title"].orEmpty())
    }

    override fun onNewToken(token: String) {
        runCatching {
            val store = SecureStore(this)
            store.pushToken = token
            // A new token means the endpoint's copy is wrong, so it is told at once.
            PushRegistration.maybeRegister(this, store, force = true)
        }
    }
}
