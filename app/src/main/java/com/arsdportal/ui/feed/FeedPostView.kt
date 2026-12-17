package com.arsdportal.ui.feed

import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.arsdportal.data.ChannelPostParser
import com.arsdportal.data.FeedMedia
import com.arsdportal.data.FeedMediaKind
import com.arsdportal.data.FeedPost
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.RemoteThumbnailImage
import com.arsdportal.ui.components.openInCustomTabOrBrowser
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * One post, opened. It is the post the channel published: its own date and time, its caption, the
 * links it carries and what came with it. Nothing here is added by the app, and a file the host
 * would not take says so instead of offering a button that cannot work.
 */
@Composable
fun FeedPostDialog(
    post: FeedPost,
    channelTitle: String,
    onClose: () -> Unit,
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)? = null,
    onMessage: (String) -> Unit = {}
) {
    val fields = remember(post.id, post.text) { ChannelPostParser.parse(post.text) }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onClose) { Text("Close") }
                    Text(
                        text = channelTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (fields != null) {
                        item {
                            Text(
                                text = fields.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.semantics { heading() }
                            )
                        }
                    }
                    item {
                        // The date is the line under the title, not a heading of its own.
                        Text(
                            text = "Posted ${postedLine(post)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (fields != null) {
                        if (fields.pinned) {
                            item {
                                Text(
                                    text = "Pinned",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (fields.description.isNotBlank()) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    fields.descriptionLines.forEach { line ->
                                        if (line.isBlank()) {
                                            Spacer(Modifier.height(2.dp))
                                        } else {
                                            Text(
                                                text = line,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else if (post.text.isNotBlank()) {
                        item {
                            Text(
                                text = post.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    val links = post.links
                    if (links.isNotEmpty()) {
                        item {
                            Text(
                                text = if (links.size == 1) "The link in this post" else "The links in this post",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.semantics { heading() }
                            )
                        }
                        itemsIndexed(links, key = { index, url -> "link_${url}#$index" }) { _, url ->
                            FeedLinkRow(url = url, onMessage = onMessage)
                        }
                    }
                    if (post.media.isNotEmpty()) {
                        item {
                            Text(
                                text = "What came with it",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.semantics { heading() }
                            )
                        }
                        items(post.media.size, key = { "media_$it" }) { index ->
                            FeedMediaRow(
                                media = post.media[index],
                                position = index + 1,
                                total = post.media.size,
                                onDownloadBytes = onDownloadBytes,
                                onMessage = onMessage
                            )
                        }
                    }
                    if (!post.editedAtText.isNullOrBlank()) {
                        item {
                            Text(
                                text = "The channel edited this post on ${post.editedAtText}.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    item {
                        Text(
                            text = "This post comes from $channelTitle. It is shown as it was published.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/** A link as its own stop, with the address in words, so a reader hears where it goes. */
@Composable
private fun FeedLinkRow(url: String, onMessage: (String) -> Unit) {
    val context = LocalContext.current
    CleanSurfaceCard(onClick = { openInCustomTabOrBrowser(context, url, 0, onMessage) }) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Open this link in your browser",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = url,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** One photo, document, video or audio file that came with a post. */
@Composable
private fun FeedMediaRow(
    media: FeedMedia,
    position: Int,
    total: Int,
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)?,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember(media.url) { mutableStateOf(false) }
    var showPhoto by remember(media.url) { mutableStateOf(false) }
    val name = media.fileName ?: defaultName(media, position)
    val size = sizeText(media.sizeBytes)
    val kindWord = when (media.kind) {
        FeedMediaKind.PHOTO -> "Photo"
        FeedMediaKind.DOCUMENT -> "Document"
        FeedMediaKind.VIDEO -> "Video"
        FeedMediaKind.AUDIO -> "Audio"
        FeedMediaKind.OTHER -> "File"
    }
    val label = if (total > 1) "$kindWord $position of $total" else kindWord
    val mediaUrl = media.url

    if (!media.hosted || mediaUrl.isNullOrBlank()) {
        CleanSurfaceCard {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "$label: $name",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (size.isNotEmpty()) {
                        "$size. It is too large for the app to open here. The channel holds it."
                    } else {
                        "It is too large for the app to open here. The channel holds it."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    when (media.kind) {
        FeedMediaKind.PHOTO -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RemoteThumbnailImage(
                    url = mediaUrl,
                    contentDescription = "$label from this post",
                    onDownloadBytes = onDownloadBytes,
                    modifier = Modifier.fillMaxWidth(),
                    maxSizePx = 1440
                )
                TextButton(onClick = { showPhoto = true }) { Text("Open $label") }
            }
            if (showPhoto) {
                PhotoDialog(
                    url = mediaUrl,
                    description = "$label from this post",
                    onClose = { showPhoto = false },
                    onDownloadBytes = onDownloadBytes
                )
            }
        }
        FeedMediaKind.DOCUMENT -> {
            CleanSurfaceCard(onClick = {
                val read = onDownloadBytes
                if (!busy && read != null) {
                    busy = true
                    scope.launch {
                        val bytes = runCatching { read(mediaUrl, false) }.getOrNull()
                        busy = false
                        if (bytes == null || bytes.isEmpty()) {
                            onMessage("The document could not be read. Check your internet connection.")
                        } else if (!openDocument(context, name, media.mimeType, bytes)) {
                            onMessage("No app on this phone can open this document.")
                        }
                    }
                }
            }) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (busy) "Opening $label" else "Open $label: $name",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (size.isNotEmpty()) size else media.mimeType,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        FeedMediaKind.VIDEO, FeedMediaKind.AUDIO -> {
            // A recording is handed to whichever app on the phone plays it, the same way a
            // document is handed to the app that reads it. The app does not play it itself.
            CleanSurfaceCard(onClick = {
                val read = onDownloadBytes
                if (!busy && read != null) {
                    busy = true
                    scope.launch {
                        val bytes = runCatching { read(mediaUrl, false) }.getOrNull()
                        busy = false
                        if (bytes == null || bytes.isEmpty()) {
                            onMessage("The recording could not be read. Check your internet connection.")
                        } else if (!openDocument(context, name, media.mimeType, bytes)) {
                            onMessage("No app on this phone can play this recording.")
                        }
                    }
                }
            }) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (busy) {
                            "Opening $label"
                        } else if (media.kind == FeedMediaKind.VIDEO) {
                            "Play $label: $name"
                        } else {
                            "Listen to $label: $name"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = buildString {
                            if (size.isNotEmpty()) append(size)
                            media.durationSeconds?.let { d ->
                                if (isNotEmpty()) append(" · ")
                                append(if (d >= 60) "${d / 60} min ${d % 60} sec" else "$d sec")
                            }
                            if (isNotEmpty()) append(" · ")
                            append("opens in the app on your phone that plays it")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        else -> {
            CleanSurfaceCard(onClick = {
                val duration = media.durationSeconds?.let { d ->
                    val m = d / 60
                    val s = d % 60
                    if (m > 0) " · $m min $s sec" else " · $s sec"
                } ?: ""
                openInCustomTabOrBrowser(context, mediaUrl, 0, onMessage)
                if (duration.isNotEmpty()) onMessage("$label$duration opens in your browser.")
            }) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Open $label: $name",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = buildString {
                            if (size.isNotEmpty()) append(size)
                            media.durationSeconds?.let { d ->
                                if (isNotEmpty()) append(" · ")
                                append(if (d >= 60) "${d / 60} min ${d % 60} sec" else "$d sec")
                            }
                            if (isNotEmpty()) append(" · ")
                            append("opens in your browser")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** A photo on its own, as large as the screen allows, closed from the top left. */
@Composable
private fun PhotoDialog(
    url: String,
    description: String,
    onClose: () -> Unit,
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)? = null
) {
    val bitmap by produceState<android.graphics.Bitmap?>(initialValue = null, url) {
        value = if (onDownloadBytes == null) {
            null
        } else {
            val bytes = runCatching { onDownloadBytes(url, false) }.getOrNull()
            if (bytes == null) {
                null
            } else {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                    var sample = 1
                    while (opts.outWidth / sample > 1600 || opts.outHeight / sample > 1600) sample *= 2
                    BitmapFactory.decodeByteArray(
                        bytes, 0, bytes.size,
                        BitmapFactory.Options().apply { inSampleSize = sample }
                    )
                }.getOrNull()
            }
        }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onClose) { Text("Close") }
                }
                val bmp = bitmap
                if (bmp == null) {
                    Text(
                        text = "Reading the photo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                } else {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = description,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().padding(8.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

/** Writes the file to the app's own cache and hands it to whichever app opens that kind of file. */
private fun openDocument(
    context: android.content.Context,
    rawName: String,
    mimeType: String,
    bytes: ByteArray
): Boolean {
    val safeName = rawName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "document" }
    val dir = File(context.cacheDir, "feed-docs").apply { mkdirs() }
    val file = File(dir, safeName)
    val written = runCatching { file.writeBytes(bytes) }.isSuccess
    if (!written) return false
    val uri = runCatching {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull() ?: return false
    val type = mimeType.ifBlank { "application/octet-stream" }
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, type)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return runCatching { context.startActivity(intent) }.isSuccess
}

private fun defaultName(media: FeedMedia, position: Int): String = when (media.kind) {
    FeedMediaKind.PHOTO -> "photo $position"
    FeedMediaKind.DOCUMENT -> "document $position"
    FeedMediaKind.VIDEO -> "video $position"
    FeedMediaKind.AUDIO -> "audio $position"
    FeedMediaKind.OTHER -> "file $position"
}

private fun sizeText(bytes: Long): String {
    if (bytes <= 0L) return ""
    val kb = bytes / 1024.0
    return when {
        kb < 1024 -> String.format(java.util.Locale.US, "%.0f KB", kb)
        else -> String.format(java.util.Locale.US, "%.1f MB", kb / 1024.0)
    }
}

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
