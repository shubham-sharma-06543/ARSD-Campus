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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.foundation.layout.fillMaxSize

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
    val fromChannel = (feed?.own ?: feed)?.posts.orEmpty()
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
    (feed?.own ?: feed)?.posts.orEmpty()
        .filter { ACHIEVEMENT_WORD.containsMatchIn(it.text) }
        .sortedByDescending { it.postedAtMillis }
        .take(limit)

/** The first line of a caption, for a label that has to stay short. */
internal fun labelOf(post: FeedPost): String {
    val first = post.text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }
        ?: return "Update"
    return if (first.length > 90) first.take(89).trimEnd() + "…" else first
}

/** Every picture as a row with its caption. Its own composable, so it can be drawn and looked at. */
@Composable
fun PhotoListContent(
    banners: List<HomeBanner>,
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)?,
    /**
     * One line under the last picture, for something true of the whole set rather than of one
     * picture, such as who took them. Null for a list that has nothing to say.
     */
    footer: String? = null,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.lazy.LazyColumn(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
    ) {
        // Keyed by position, not by content: two posts can carry the same photo URL or the same
        // caption, and a repeated key throws. A picture's identity here is where it sits.
        itemsIndexed(banners, key = { index, _ -> "picture_$index" }) { _, banner ->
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
        if (footer != null) {
            // The last stop in the list, after every picture: who took them. Not a card and not a
            // heading, because a credit is a fact about the set, not another thing to open.
            item(key = "picture_credit") {
                Text(
                    text = footer,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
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
 *
 * The last four are kept, the least recently used one dropped first. The pictures are 1600 by 900,
 * which is 5.5 MB each once decoded, so holding all fifteen was 82 MB of a heap a 2 GB phone caps
 * well below that.
 */
object BundledPictures {
    private const val KEEP = 4

    private val decoded = object : LinkedHashMap<String, android.graphics.Bitmap>(8, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, android.graphics.Bitmap>?
        ): Boolean = size > KEEP
    }

    @Synchronized
    fun get(asset: String): android.graphics.Bitmap? = decoded[asset]

    @Synchronized
    fun put(asset: String, bitmap: android.graphics.Bitmap) {
        decoded[asset] = bitmap
    }
}

/**
 * A bundled picture at the width it is drawn at, never larger. Read whole, one file is 5.5 MB; read
 * at the width of the screen it fills, it is a quarter of that on a 720p phone, and the picture is
 * no softer because the pixels left out were never on screen.
 */
private fun decodeBundled(
    context: android.content.Context,
    asset: String,
    targetWidthPx: Int
): android.graphics.Bitmap? {
    val path = CampusPhotos.ASSET_DIR + "/" + asset
    val bytes = runCatching { context.assets.open(path).use { it.readBytes() } }.getOrNull()
        ?: return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val wanted = targetWidthPx.coerceAtLeast(1)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= wanted) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return runCatching {
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }.getOrNull()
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
    val density = LocalDensity.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val targetWidthPx = with(density) { screenWidthDp.dp.roundToPx() }
    val bitmap by produceState<android.graphics.Bitmap?>(
        initialValue = null,
        asset,
        targetWidthPx
    ) {
        value = withContext(Dispatchers.IO) {
            decodeBundled(context, asset, targetWidthPx)?.also { BundledPictures.put(asset, it) }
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
            onClose = { openPostId = null }
        )
    }
}

/**
 * The college's pictures as their own screen, reached from the You tab. Full width, one picture
 * per row with the words written for it, and back returns to You because the route's parent tab
 * is You. Nothing advances on its own and nothing is a slideshow.
 */
@Composable
fun CampusPicturesScreen(
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)? = null
) {
    val banners = remember { bannersOf(null) }
    PhotoListContent(
        banners = banners,
        onDownloadBytes = onDownloadBytes,
        // The pictures in this screen are Ankit Pal's. The credit says so once, at the end, where
        // a student who has looked through them reaches it.
        footer = "Photographs by Ankit Pal.",
        modifier = Modifier.fillMaxSize()
    )
}
