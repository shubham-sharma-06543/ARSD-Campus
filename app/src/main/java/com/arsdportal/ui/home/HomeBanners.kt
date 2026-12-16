package com.arsdportal.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arsdportal.data.CollegeFeed
import com.arsdportal.data.FeedMediaKind
import com.arsdportal.data.FeedPost
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.RemoteThumbnailImage
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.feed.FeedPostDialog

/**
 * The two strips at the top of Updates, both read from the app's own channel: a photo strip, where
 * every picture carries the caption that was written for it, and an achievements strip, where a
 * post that uses the word achievement becomes a card.
 *
 * Two rules hold here and are tested rather than assumed:
 * - a photo with no caption is not shown at all, because a picture nobody has described is not
 *   something this app puts in front of anyone;
 * - a photo keeps its own shape. The box is 16:9 and the picture is fitted inside it, letterboxed
 *   when it does not match, so nothing is ever cropped or stretched.
 */

/** One post from the own channel that carries a picture and a caption written for it. */
data class HomeBanner(
    val post: FeedPost,
    val photoUrl: String,
    /** The caption written for the picture. Never empty: a photo without one is refused. */
    val caption: String
)

private val ACHIEVEMENT_WORD = Regex("(?i)\\bachievements?\\b")

/** The posts that become photos in the strip: a picture and a caption, newest first. */
fun bannersOf(feed: CollegeFeed?, limit: Int = 15): List<HomeBanner> =
    feed?.own?.posts.orEmpty()
        .sortedByDescending { it.postedAtMillis }
        .mapNotNull { post ->
            val caption = post.text.trim()
            // A photo with no caption is refused rather than shown as a bare image.
            if (caption.isEmpty()) return@mapNotNull null
            val photo = post.media.firstOrNull {
                it.kind == FeedMediaKind.PHOTO && it.hosted && !it.url.isNullOrBlank()
            }?.url ?: return@mapNotNull null
            HomeBanner(post = post, photoUrl = photo, caption = caption)
        }
        .take(limit)

/** The posts that use the word achievement, newest first. */
fun achievementsOf(feed: CollegeFeed?, limit: Int = 8): List<FeedPost> =
    feed?.own?.posts.orEmpty()
        .filter { ACHIEVEMENT_WORD.containsMatchIn(it.text) }
        .sortedByDescending { it.postedAtMillis }
        .take(limit)

/** The first line of a caption, for the small label under a thumbnail. */
internal fun labelOf(post: FeedPost): String {
    val first = post.text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }
        ?: return "Update"
    return if (first.length > 90) first.take(89).trimEnd() + "…" else first
}

/**
 * The photo strip. Five pictures are in the row, the rest are a swipe away, and "See all" turns the
 * same set into a plain vertical list for anyone who would rather read down than swipe across.
 * Nothing moves on its own.
 */
@Composable
fun UpdatePhotoStrip(
    banners: List<HomeBanner>,
    channelTitle: String,
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)?,
    modifier: Modifier = Modifier
) {
    if (banners.isEmpty()) return
    var asList by remember { mutableStateOf(false) }
    var openPost by remember { mutableStateOf<FeedPost?>(null) }

    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(
                onClick = { asList = !asList },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(if (asList) "Show as a row" else "See all")
            }
        }
        if (asList) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                banners.forEach { banner ->
                    PhotoCard(banner, big = true, onDownloadBytes = onDownloadBytes) {
                        openPost = banner.post
                    }
                }
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(banners, key = { it.post.id }) { banner ->
                    Box(Modifier.width(150.dp)) {
                        PhotoCard(banner, big = false, onDownloadBytes = onDownloadBytes) {
                            openPost = banner.post
                        }
                    }
                }
            }
        }
    }

    val post = openPost
    if (post != null) {
        FeedPostDialog(
            post = post,
            channelTitle = channelTitle,
            onClose = { openPost = null },
            onDownloadBytes = onDownloadBytes
        )
    }
}

@Composable
private fun PhotoCard(
    banner: HomeBanner,
    big: Boolean,
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)?,
    onClick: () -> Unit
) {
    CleanSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { },
        onClick = onClick
    ) {
        // A fixed 16:9 window with the picture fitted inside it: a tall photo gets bars at the
        // sides rather than losing its top, and a wide one gets bars above and below.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            RemoteThumbnailImage(
                url = banner.photoUrl,
                contentDescription = null,
                onDownloadBytes = onDownloadBytes,
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                contentScale = ContentScale.Fit
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = banner.caption,
            style = if (big) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            maxLines = if (big) 6 else 3,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** The achievements strip: a short row of cards, each one a post he tagged. */
@Composable
fun UpdateAchievementsStrip(
    posts: List<FeedPost>,
    channelTitle: String,
    modifier: Modifier = Modifier
) {
    if (posts.isEmpty()) return
    var openPost by remember { mutableStateOf<FeedPost?>(null) }

    Column(modifier.fillMaxWidth()) {
        SectionHeader("Achievements")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            posts.take(2).forEach { post ->
                CleanSurfaceCard(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 96.dp),
                    onClick = { openPost = post }
                ) {
                    Text(
                        text = post.text.trim(),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = post.postedAtText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    val post = openPost
    if (post != null) {
        FeedPostDialog(
            post = post,
            channelTitle = channelTitle,
            onClose = { openPost = null }
        )
    }
}

/**
 * One small picture at the end of Home. Three of these are the whole of what Home shows, and the
 * same rules hold: a caption is always there, and the picture is fitted rather than cropped.
 */
@Composable
fun HomePhotoThumb(
    banner: HomeBanner,
    channelTitle: String,
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)?,
    modifier: Modifier = Modifier
) {
    var open by remember { mutableStateOf(false) }
    CleanSurfaceCard(modifier = modifier.fillMaxWidth(), onClick = { open = true }) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            RemoteThumbnailImage(
                url = banner.photoUrl,
                contentDescription = null,
                onDownloadBytes = onDownloadBytes,
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                contentScale = ContentScale.Fit
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = banner.caption,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
    if (open) {
        FeedPostDialog(
            post = banner.post,
            channelTitle = channelTitle,
            onClose = { open = false },
            onDownloadBytes = onDownloadBytes
        )
    }
}
