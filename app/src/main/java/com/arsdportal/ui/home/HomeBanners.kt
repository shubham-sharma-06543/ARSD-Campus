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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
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
 * The pictures at the very bottom of Home: a short strip with the first few, and "See all" for the
 * whole set as a plain list of rows. One stop per picture, nothing advances on its own, and the
 * strip comes after everything else on the screen so it is never in the way of the record.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun HomePhotoStrip(
    banners: List<HomeBanner>,
    channelTitle: String,
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)?,
    modifier: Modifier = Modifier
) {
    if (banners.isEmpty()) return
    // Kept across a rotation: the list stays open instead of closing itself.
    var showAll by rememberSaveable { mutableStateOf(false) }

    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionHeader("Campus in pictures", Modifier.weight(1f))
            TextButton(onClick = { showAll = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("See all")
            }
        }
        // A caption has to fit the card it sits in. At the largest text size a narrow card broke
        // its words in the middle, so the cards are wider there and the strip scrolls further.
        val wide = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.5f
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(
                items = banners.take(3),
                key = { idx, item -> "$idx|${item.asset ?: item.photoUrl ?: item.caption}" }
            ) { _, banner ->
                Box(Modifier.width(if (wide) 240.dp else 150.dp)) {
                    // Tapping a picture opens the list it belongs to. It used to be a card that
                    // answered a tap with nothing at all.
                    PhotoCard(banner, big = false, onDownloadBytes = onDownloadBytes) {
                        showAll = true
                    }
                }
            }
        }
    }

    if (showAll) {
        PhotoListDialog(
            banners = banners,
            onDownloadBytes = onDownloadBytes,
            onClose = { showAll = false }
        )
    }
}

/** Every picture as its own row, with the words written for it. Not a grid: one picture, one row. */
@Composable
private fun PhotoListDialog(
    banners: List<HomeBanner>,
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)? = null,
    onClose: () -> Unit
) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        androidx.compose.material3.Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .semantics { paneTitle = "Campus in pictures" },
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(Modifier.fillMaxWidth().fillMaxHeight().systemBarsPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Campus in pictures",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() }
                    )
                    TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Close")
                    }
                }
                PhotoListContent(
                    banners = banners,
                    onDownloadBytes = onDownloadBytes,
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            }
        }
    }
}

/** Every picture as a row with its caption. Its own composable, so it can be drawn and looked at. */
@Composable
fun PhotoListContent(
    banners: List<HomeBanner>,
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)?,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.lazy.LazyColumn(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
    ) {
        itemsIndexed(
            items = banners,
            key = { idx, item -> "$idx|${item.asset ?: item.photoUrl ?: item.caption}" }
        ) { _, banner ->
            Column(Modifier.fillMaxWidth()) {
                PhotoWindow(banner = banner, onDownloadBytes = onDownloadBytes)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = banner.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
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
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction("See all campus photos") {
                        onClick()
                        true
                    }
                )
            },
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

/**
 * The bundled pictures, decoded once and kept in memory. Scrolling the strip and opening See all
 * would otherwise decode the same file over and over, and a test can put a picture here to prove
 * that it paints.
 */
object BundledPictures {
    private val decoded = java.util.concurrent.ConcurrentHashMap<String, android.graphics.Bitmap>()

    fun get(asset: String): android.graphics.Bitmap? = decoded[asset]

    fun put(asset: String, bitmap: android.graphics.Bitmap) {
        decoded[asset] = bitmap
    }
}

/** A picture that ships inside the app, read off the main thread once and kept for the frame. */
@Composable
private fun BundledPicture(asset: String) {
    // A picture already decoded paints on the first frame, with no blank box in between.
    val ready = BundledPictures.get(asset)
    if (ready != null) {
        Image(
            bitmap = ready.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
        )
        return
    }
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
    BundledPictures.put(asset, picture)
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
    modifier: Modifier = Modifier,
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)? = null,
    onMessage: (String) -> Unit = {}
) {
    if (posts.isEmpty()) return
    // Kept by id, so an open post survives a rotation like the list it came from.
    var openPostId by rememberSaveable { mutableStateOf<String?>(null) }
    val openPost = remember(openPostId, posts) {
        openPostId?.let { id -> posts.firstOrNull { it.id == id } }
    }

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
                    onClick = { openPostId = post.id }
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
                        text = com.arsdportal.ui.feed.postedLine(post),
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
            onClose = { openPostId = null },
            onDownloadBytes = onDownloadBytes,
            onMessage = onMessage
        )
    }
}
