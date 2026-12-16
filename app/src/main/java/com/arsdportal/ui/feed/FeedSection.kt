package com.arsdportal.ui.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arsdportal.data.ChannelPostParser
import com.arsdportal.data.FeedMediaKind
import com.arsdportal.data.FeedPost
import com.arsdportal.ui.components.CleanSurfaceCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One post as it appears in a list: when it was posted, what it says, and what came with it. */
@Composable
fun FeedPostRow(post: FeedPost, onClick: () -> Unit) {
    CleanSurfaceCard(onClick = onClick) {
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
