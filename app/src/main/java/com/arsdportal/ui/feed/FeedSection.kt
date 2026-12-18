package com.arsdportal.ui.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arsdportal.data.CollegeFeed
import com.arsdportal.data.ChannelPostParser
import com.arsdportal.data.FeedMediaKind
import com.arsdportal.data.FeedPost
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.LoadingLine
import com.arsdportal.ui.components.RemoteThumbnailImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A channel the student's batch belongs to, on Home. It says which channel it is, because a
 * able to tell the college's posts apart from the app's own words, and it shows the newest few
 * posts with the exact date and time each was posted.
 */
@Composable
fun FeedSection(
    feed: CollegeFeed?,
    problem: String?,
    fetchedAt: Long,
    loading: Boolean,
    onViewAll: () -> Unit,
    onOpenPost: (FeedPost) -> Unit = {},
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)? = null,
    /** What a failed read offers: one tap that tries again. */
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onMessage: (String) -> Unit = {}
) {
    if (feed == null && problem == null && !loading) return
    // The opened post is remembered by its id: the post itself is not something a rotation can
    // carry, but the id is, and the list it came from is right here.
    var openPostId by rememberSaveable { mutableStateOf<String?>(null) }
    val openPost = remember(openPostId, feed) {
        openPostId?.let { id -> feed?.posts?.firstOrNull { it.id == id } }
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val photo = feed?.channel?.photoUrl
            if (!photo.isNullOrBlank()) {
                RemoteThumbnailImage(
                    url = photo,
                    contentDescription = null,
                    onDownloadBytes = onDownloadBytes,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                )
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = feed?.channel?.title ?: "College channel",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            if (feed != null) {
                TextButton(
                    onClick = onViewAll,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("View all")
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        when {
            feed == null && !problem.isNullOrBlank() -> {
                Text(
                    text = problem,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (onRetry != null) {
                    TextButton(
                        onClick = onRetry,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Try again")
                    }
                }
            }
            feed == null -> {
                // A line that moves and says what it is doing, so the wait never looks like a
                // frozen screen and is announced once.
                LoadingLine("Reading the channel.")
            }
            feed.posts.isEmpty() -> {
                Text(
                    text = "The channel has no posts the app can read.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            else -> {
                feed.posts.take(3).forEach { post ->
                    FeedPostRow(post = post, onClick = {
                        openPostId = post.id
                        onOpenPost(post)
                    })
                }
                if (fetchedAt > 0L) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Checked ${clockOf(fetchedAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
    openPost?.let { post ->
        FeedPostDialog(
            post = post,
            channelTitle = feed?.channel?.title.orEmpty().ifBlank { "College channel" },
            onClose = { openPostId = null },
            onDownloadBytes = onDownloadBytes,
            onMessage = onMessage
        )
    }
}

/** One post as it appears in a list: when it was posted, what it says, and what came with it. */
@Composable
fun FeedPostRow(post: FeedPost, onClick: () -> Unit) {
    CleanSurfaceCard(
        modifier = Modifier.semantics {
            customActions = listOf(
                CustomAccessibilityAction("Open post") {
                    onClick()
                    true
                }
            )
        },
        onClick = onClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = postedLine(post),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val fields = remember(post.id, post.text) { ChannelPostParser.parse(post.text) }
            if (fields != null) {
                Text(
                    text = fields.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (fields.preview.isNotBlank()) {
                    Text(
                        text = fields.preview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (fields.pinned) {
                    Text(
                        text = "Pinned",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else if (post.text.isNotBlank()) {
                Text(
                    text = post.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val mediaLine = mediaSummary(post)
            if (mediaLine != null) {
                Text(
                    text = mediaLine,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/**
 * The exact moment a post was made, in the words a student reads: the day, the month and the time,
 * in the timezone the college keeps.
 */
fun postedLine(post: FeedPost): String {
    val millis = post.postedAtMillis
    if (millis <= 0L) return post.postedAtText
    val format = SimpleDateFormat("d MMM yyyy, h:mm a", Locale.US)
    format.timeZone = java.util.TimeZone.getTimeZone("Asia/Kolkata")
    return format.format(Date(millis))
}

/** What came with a post, in words, so a reader knows what opens before they open it. */
fun mediaSummary(post: FeedPost): String? {
    if (post.media.isEmpty()) return null
    val counts = post.media.groupingBy { it.kind }.eachCount()
    val parts = counts.map { (kind, n) ->
        val name = when (kind) {
            FeedMediaKind.PHOTO -> if (n == 1) "1 photo" else "$n photos"
            FeedMediaKind.DOCUMENT -> if (n == 1) "1 document" else "$n documents"
            FeedMediaKind.VIDEO -> if (n == 1) "1 video" else "$n videos"
            FeedMediaKind.AUDIO -> if (n == 1) "1 audio" else "$n audio"
            FeedMediaKind.OTHER -> if (n == 1) "1 file" else "$n files"
        }
        name
    }
    val notHosted = post.media.count { !it.hosted }
    val suffix = if (notHosted > 0) " · $notHosted too large to open here" else ""
    return parts.joinToString(", ") + suffix
}

private fun clockOf(millis: Long): String {
    val format = SimpleDateFormat("d MMM, h:mm a", Locale.US)
    format.timeZone = java.util.TimeZone.getTimeZone("Asia/Kolkata")
    return format.format(Date(millis))
}
