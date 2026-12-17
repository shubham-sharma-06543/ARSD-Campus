package com.arsdportal.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationCompat
import com.arsdportal.MainActivity
import com.arsdportal.PrimaryTab
import com.arsdportal.R
import com.arsdportal.data.ChannelNotification
import com.arsdportal.data.ChannelPostType

/**
 * Posts the notification for a channel post.
 *
 * It draws nothing itself: what to say was decided in [ChannelNotification], so this file only
 * has to put the right icon in the status bar, put an urgent post on its own louder channel, and
 * give the student Open and Share. The small icon is the type of post, because that is the one
 * thing a glance at the status bar can tell him.
 */
object ChannelPush {
    const val CHANNEL_POSTS = "channel-posts"
    const val CHANNEL_URGENT = "channel-urgent"
    private const val KEY_COUNT = "channelPushCount"

    /** The posts this phone has a notification for, so one can be taken back when its post goes. */
    private const val KEY_NOTIFIED = "channelPushNotifiedPosts"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("channel_push", Context.MODE_PRIVATE)

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_POSTS, "Channel posts", NotificationManager.IMPORTANCE_DEFAULT).apply {
                lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
                description = "Posts from the channels you follow."
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_URGENT, "Urgent channel posts", NotificationManager.IMPORTANCE_HIGH).apply {
                lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
                description = "Posts the channel marked urgent."
            }
        )
    }

    /** The colour of the post's category, for the ones that have one. */
    fun colorFor(type: ChannelPostType): Int = when (type) {
        ChannelPostType.URGENT -> Color.parseColor("#B3261E")
        ChannelPostType.EXAM -> Color.parseColor("#1F5FAF")
        ChannelPostType.HOLIDAY -> Color.parseColor("#1E6B3A")
        else -> Color.parseColor("#3F4A5A")
    }

    /** The word that says what kind of post this is, so the category is never colour alone. */
    fun categoryWord(type: ChannelPostType): String? = when (type) {
        ChannelPostType.URGENT -> "Urgent"
        ChannelPostType.EXAM -> "Exam"
        ChannelPostType.HOLIDAY -> "Holiday"
        ChannelPostType.NOTICE -> "Notice"
        ChannelPostType.NORMAL -> null
    }

    /** A raw address in the body is read aloud one letter at a time, so it is taken out. */
    internal fun withoutRawLinks(text: String): String =
        text.replace(Regex("https?://\\S+"), " ").replace(Regex("[ \\t]+"), " ").trim()

    /** The status-bar icon for a post: its type, drawn as one flat shape. */
    fun smallIconFor(type: ChannelPostType): Int = when (type) {
        ChannelPostType.URGENT -> R.drawable.ic_post_urgent
        ChannelPostType.EXAM -> R.drawable.ic_post_exam
        ChannelPostType.HOLIDAY -> R.drawable.ic_post_holiday
        else -> R.drawable.ic_post_normal
    }

    /** Where a tap goes: the post's own link, or the app on the channel tab when it has none. */
    private fun openIntent(context: Context, note: ChannelNotification): PendingIntent {
        val intent = note.tapUrl?.let { url ->
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
        } ?: Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ArsdAlerts.EXTRA_OPEN_TAB, PrimaryTab.NOTICES.name)
        }
        return PendingIntent.getActivity(
            context,
            note.postId.hashCode() and 0xFFFF,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun shareIntent(context: Context, note: ChannelNotification): PendingIntent {
        val shared = note.tapUrl ?: note.title
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, if (note.tapUrl != null) "$shared" else note.title)
        }
        return PendingIntent.getActivity(
            context,
            (note.postId.hashCode() and 0xFFFF) + 1,
            Intent.createChooser(send, "Share this post"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun notify(context: Context, note: ChannelNotification, channelTitle: String) {
        if (!ArsdAlerts.canPostNotifications(context)) return
        ensureChannels(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val prefs = prefs(context)
        val count = prefs.getInt(KEY_COUNT, 0) + 1
        prefs.edit().putInt(KEY_COUNT, count).apply()

        // The body carries the category as a word and never a raw address: the address a tap
        // opens is the Open action, not something read out letter by letter.
        val said = withoutRawLinks(note.body).ifBlank { withoutRawLinks(note.title) }
        val word = categoryWord(note.type)
        val body = if (word != null && !said.startsWith(word, ignoreCase = true)) "$word: $said" else said
        val id = ChannelTray.notificationId(note.postId)
        // The notification goes out first, in the plain big-text style, so a picture that is slow,
        // missing or broken can never be the reason a post does not arrive. When the picture does
        // arrive, the same notification is replaced with the one that has it.
        runCatching { manager.notify(id, build(context, note, body, count).build()) }
            .onSuccess { rememberNotified(context, note.postId) }
        if (NotificationPicture.isFetchable(note.imageUrl)) {
            runCatching {
                pictureLoader.execute { upgradeWithPicture(context.applicationContext, note, body, count, id) }
            }
        }
    }

    /** Every post notification is built here; only the style changes when there is a picture. */
    private fun build(
        context: Context,
        note: ChannelNotification,
        body: String,
        count: Int
    ): NotificationCompat.Builder {
        val builder = NotificationCompat.Builder(context, channelOf(note))
            // A post's title and body stay off the lock screen.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setSmallIcon(smallIconFor(note.type))
            .setColor(colorFor(note.type))
            .setContentTitle(note.title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openIntent(context, note))
            .setGroup(note.groupKey)
            .setAutoCancel(true)
            .addAction(0, "Open", openIntent(context, note))
            .addAction(0, "Share", shareIntent(context, note))
        if (count > 1) builder.setSubText("$count new posts")
        if (note.channel == ChannelNotification.Channel.URGENT) {
            builder.setPriority(NotificationCompat.PRIORITY_HIGH)
        }
        return builder
    }

    /**
     * Notes that this phone has a notification for a post, so a later sync can take it back.
     *
     * Only a post the push named is worth remembering: a notification with no post id cannot be
     * matched to anything the feed carries, and taking back the wrong slot is worse than leaving one
     * behind.
     */
    private fun rememberNotified(context: Context, postId: String) {
        if (postId.isBlank()) return
        val prefs = prefs(context)
        val ids = LinkedHashSet(prefs.getStringSet(KEY_NOTIFIED, emptySet()).orEmpty())
        if (!ids.add(postId)) return
        prefs.edit().putStringSet(KEY_NOTIFIED, ids).apply()
    }

    /**
     * Takes back the notification for every post the channel no longer carries.
     *
     * Run on a feed read that really came from the host: a copy served from the phone proves nothing
     * about what the channel still has. A post that is still in the feed keeps its notification, and
     * nothing else in the tray is touched - this is a cancel per post, never a clear.
     *
     * A tray entry the student already dismissed is not a failure: cancelling an id that is not there
     * does nothing, and the post is forgotten either way, so the same cancel is not retried forever.
     */
    fun withdrawRemoved(context: Context, livePostIds: Set<String>) {
        val prefs = prefs(context)
        val notified = prefs.getStringSet(KEY_NOTIFIED, emptySet()).orEmpty().toSet()
        val withdrawn = ChannelTray.stale(notified, livePostIds)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (manager != null) {
            withdrawn.forEach { postId ->
                runCatching { manager.cancel(ChannelTray.notificationId(postId)) }
            }
        }
        prefs.edit().putStringSet(KEY_NOTIFIED, LinkedHashSet(ChannelTray.kept(notified, withdrawn))).apply()
    }

    /**
     * Replaces the posted notification with the same one carrying the post's own picture.
     *
     * It runs off the main thread, because fetching a picture on the thread that received the push
     * would hold up the app's message handling, and a slow picture must not become a hang. A picture
     * that cannot be fetched, is too big, or does not decode leaves the notification exactly as it
     * already is: the post has already been delivered without it.
     */
    private fun upgradeWithPicture(
        context: Context,
        note: ChannelNotification,
        body: String,
        count: Int,
        id: Int
    ) {
        if (!ArsdAlerts.canPostNotifications(context)) return
        val bitmap = NotificationPicture.load(note.imageUrl) ?: return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val withPicture = build(context, note, body, count)
            .setStyle(
                NotificationCompat.BigPictureStyle()
                    .bigPicture(bitmap)
                    // The type is already in the small icon and the colour, so the big slot is left
                    // to the picture rather than repeating the app icon over it.
                    .bigLargeIcon(null as android.graphics.Bitmap?)
                    .setSummaryText(body)
            )
            .build()
        runCatching { manager.notify(id, withPicture) }
    }

    /**
     * One thread for pictures, so several posts arriving together are fetched in turn instead of
     * starting a thread each. The work ends with the process; nothing waits on it.
     */
    private val pictureLoader: java.util.concurrent.ExecutorService =
        java.util.concurrent.Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "notification-picture").apply { isDaemon = true }
        }

    private fun channelOf(note: ChannelNotification): String =
        if (note.channel == ChannelNotification.Channel.URGENT) CHANNEL_URGENT else CHANNEL_POSTS
}
