package com.arsdportal.ui.home

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arsdportal.data.CampusPhotos
import com.arsdportal.data.CollegeFeed
import com.arsdportal.data.FeedMediaKind
import com.arsdportal.data.FeedPost
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.RemoteThumbnailImage
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.feed.FeedPostDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The photo strip and the achievements strip on Updates, and the three pictures that close Home.
 *
 * Pictures come from two places: the ones that ship inside the app, and any post the developer
 * publishes on the app's own channel with a picture in it. Channel posts come first, then the
 * bundled set in its own order.
 *
 * Three rules hold here and are tested rather than assumed:
 * - a picture with no caption is not shown at all, because a picture nobody has described is not
 *   something this app puts in front of anyone;
 * - a picture keeps its own shape. The window is 16:9 and the picture is fitted inside it,
 *   letterboxed when it does not match, so nothing is ever cropped or stretched;
 * - nothing moves on its own.
 */

/**
 * One picture in the strip. Exactly one of [photoUrl] and [asset] is set: a post's picture is
 * fetched from the channel, a bundled picture is read from inside the app.
 */
data class HomeBanner(
    val caption: String,
    val photoUrl: String? = null,
    val asset: String? = null,
    /** The post this came from, when it came from one. A bundled picture has no post. */
    val post: FeedPost? = null
)

private val ACHIEVEMENT_WORD = Regex("(?i)\\bachievements?\\b")

/** The pictures the strip shows: the channel's first, then the ones that ship in the app. */
fun bannersOf(feed: CollegeFeed?, limit: Int = 40): List<HomeBanner> {
    val fromChannel = feed?.own?.posts.orEmpty()
        .sortedByDescending { it.postedAtMillis }
        .mapNotNull { post ->
            val caption = post.text.trim()
            // A picture with no caption is refused rather than shown as a bare image.
            if (caption.isEmpty()) return@mapNotNull null
            val photo = post.media.firstOrNull {
                it.kind == FeedMediaKind.PHOTO && it.hosted && !it.url.isNullOrBlank()
            }?.url ?: return@mapNotNull null
            HomeBanner(caption = caption, photoUrl = photo, post = post)
        }
    val bundled = CampusPhotos.all.map { HomeBanner(caption = it.caption, asset = it.asset) }
    return (fromChannel + bundled).take(limit)
}

/** The posts that use the word achievement, newest first. */
fun achievementsOf(feed: CollegeFeed?, limit: Int = 8): List<FeedPost> =
    feed?.own?.posts.orEmpty()
        .filter { ACHIEVEMENT_WORD.containsMatchIn(it.text) }
        .sortedByDescending { it.postedAtMillis }
        .take(limit)

/** The first line of a caption, for a label that has to stay short. */
internal fun labelOf(post: FeedPost): String {
    val first = post.text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }
        ?: return "Update"
    return if (first.length > 90) first.take(89).trimEnd() + "…" else first
}

/**
 * The photo strip. The pictures run across in a row, and "See all" turns the same set into a plain
 * vertical list for anyone who would rather read down than swipe across.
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
                items(banners, key = { it.asset ?: it.photoUrl ?: it.caption }) { banner ->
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
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        PhotoWindow(banner = banner, onDownloadBytes = onDownloadBytes)
        Spacer(Modifier.height(8.dp))
        Text(
            text = banner.caption,
            style = if (big) {
                MaterialTheme.typography.bodyMedium
            } else {
                MaterialTheme.typography.bodySmall
            },
            fontWeight = FontWeight.Medium,
            maxLines = if (big) 8 else 4,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** A fixed 16:9 window with the picture fitted inside it, so nothing is cropped or stretched. */
@Composable
private fun PhotoWindow(
    banner: HomeBanner,
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)?
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        val asset = banner.asset
        val url = banner.photoUrl
        if (asset != null) {
            BundledPicture(asset)
        } else if (url != null) {
            RemoteThumbnailImage(
                url = url,
                contentDescription = null,
                onDownloadBytes = onDownloadBytes,
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                contentScale = ContentScale.Fit
            )
        }
    }
}

/** A picture that ships inside the app, read off the main thread once and kept for the frame. */
@Composable
private fun BundledPicture(asset: String) {
    val context = LocalContext.current
    val bitmap by produceState<android.graphics.Bitmap?>(initialValue = null, asset) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(CampusPhotos.ASSET_DIR + "/" + asset).use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()
        }
    }
    val picture = bitmap ?: return
    Image(
        bitmap = picture.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
    )
}

/** The achievements strip: a short row of cards, each one a post that uses the word achievement. */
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

/** One small picture at the end of Home. Three of these are the whole of what Home shows. */
@Composable
fun HomePhotoThumb(
    banner: HomeBanner,
    channelTitle: String,
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)?,
    modifier: Modifier = Modifier
) {
    var open by remember { mutableStateOf(false) }
    CleanSurfaceCard(modifier = modifier.fillMaxWidth(), onClick = { open = true }) {
        PhotoWindow(banner = banner, onDownloadBytes = onDownloadBytes)
        Spacer(Modifier.height(6.dp))
        Text(
            text = banner.caption,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
    val post = banner.post
    if (open && post != null) {
        FeedPostDialog(
            post = post,
            channelTitle = channelTitle,
            onClose = { open = false },
            onDownloadBytes = onDownloadBytes
        )
    }
}
