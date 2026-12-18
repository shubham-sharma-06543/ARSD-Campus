package com.arsdportal.ui.components

import com.arsdportal.ui.theme.ArsdIcons
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.arsdportal.data.PublicLoadNotice
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arsdportal.ui.theme.LocalArsdTheme
import com.arsdportal.ui.theme.motionMillis
import com.arsdportal.ui.theme.LocalSemanticColors
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.TimeZone
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PullRefreshHost(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val pullState = rememberPullToRefreshState()
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            if (!pullState.isRefreshing) pullState.startRefresh()
        } else {
            pullState.endRefresh()
        }
    }
    LaunchedEffect(pullState.isRefreshing, isRefreshing) {
        if (pullState.isRefreshing && !isRefreshing) {
            onRefresh()
            delay(250)
            if (!isRefreshing && pullState.isRefreshing) {
                pullState.endRefresh()
            }
        }
    }
    Box(modifier = modifier.nestedScroll(pullState.nestedScrollConnection)) {
        content()
        if (pullState.progress > 0f || pullState.isRefreshing) {
            PullToRefreshContainer(
                state = pullState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .clearAndSetSemantics { }
            )
        }
    }
}

fun safeOpenExternalUri(context: Context, rawUrl: String, onError: ((String) -> Unit)? = null) {
    val uri = runCatching { Uri.parse(rawUrl.trim()) }.getOrNull()
    val scheme = uri?.scheme?.lowercase(Locale.US)
    if (uri == null || scheme !in setOf("https", "http", "mailto", "tel")) {
        onError?.invoke("Unsupported or invalid link.")
        return
    }
    val action = when (scheme) {
        "mailto" -> Intent.ACTION_SENDTO
        "tel" -> Intent.ACTION_DIAL
        else -> Intent.ACTION_VIEW
    }
    runCatching {
        context.startActivity(Intent(action, uri))
    }.onFailure {
        onError?.invoke("No compatible app found to open this link.")
    }
}

fun openInCustomTabOrBrowser(
    context: Context,
    rawUrl: String,
    toolbarColorArgb: Int,
    onError: ((String) -> Unit)? = null
) {
    val uri = runCatching { Uri.parse(rawUrl.trim()) }.getOrNull()
    val scheme = uri?.scheme?.lowercase(Locale.US)
    if (uri == null || scheme !in setOf("https", "http")) {
        safeOpenExternalUri(context, rawUrl, onError)
        return
    }
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        putExtras(Bundle().apply {
            putBinder("android.support.customtabs.extra.SESSION", null)
        })
        putExtra("android.support.customtabs.extra.TOOLBAR_COLOR", toolbarColorArgb)
        putExtra("android.support.customtabs.extra.TITLE_VISIBILITY", 1)
    }
    val opened = runCatching { context.startActivity(intent); true }.getOrElse { false }
    if (!opened) {
        safeOpenExternalUri(context, rawUrl, onError)
    }
}

fun saveBytesToDownloads(
    context: Context,
    rawFileName: String,
    mimeType: String,
    bytes: ByteArray
): Result<String> = runCatching {
    val safeName = rawFileName
        .replace(Regex("[^A-Za-z0-9._-]"), "_")
        .trim('_')
        .ifBlank { "arsd_document_${System.currentTimeMillis()}" }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/ARSD Campus")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException(com.arsdportal.core.PlainLanguage.FILE_NOT_SAVED)
        try {
            resolver.openOutputStream(uri)?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: throw IllegalStateException(com.arsdportal.core.PlainLanguage.FILE_NOT_SAVED)
            val ready = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(uri, ready, null, null)
        } catch (e: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
        "Saved \"$safeName\" to Downloads/ARSD Campus."
    } else {
        // API 21-28: write into the phone's real Downloads folder when the storage
        // permission is already granted. When it is not, the file goes into the app's
        // own folder and the message says so, instead of claiming Downloads.
        val publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val publicTarget = File(File(publicDir, "ARSD Campus"), safeName)
        val canWrite = androidx.core.content.ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val folderReady = publicTarget.parentFile?.let { it.exists() || it.mkdirs() } == true
        if (canWrite && folderReady) {
            publicTarget.writeBytes(bytes)
            "Saved \"$safeName\" to Downloads/ARSD Campus."
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: File(context.filesDir, "downloads")
            if (!dir.exists()) dir.mkdirs()
            File(dir, safeName).writeBytes(bytes)
            "Saved \"$safeName\" inside the app folder, because this Android version needs " +
                "storage permission for the public Downloads folder."
        }
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .padding(top = 8.dp, bottom = 4.dp)
            .semantics { heading() }
    )
}

/**
 * A line that says work is happening, and says it out loud once.
 *
 * A spinner on its own is silent to a screen reader and reads as a frozen screen to everyone
 * else, so the words are part of the component rather than the caller's problem. The line is a
 * polite live region: it is announced when it appears, and it does not interrupt anything.
 */
@Composable
fun LoadingLine(message: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        )
    }
}

@Composable
fun CleanSurfaceCard(
    modifier: Modifier = Modifier,
    borderColor: Color = Color.Unspecified,
    containerColor: Color = Color.Unspecified,
    shadowElevation: androidx.compose.ui.unit.Dp? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    // A card takes its edge, its fill and its lift from the theme unless a caller overrides them
    // for a reason of its own (a warning card, for instance). Before the theme system every card
    // was the same outlined box; now the treatment is part of the theme, so "outlined" is the
    // Campus look rather than the only look. outlineVariant is read as "the theme's own edge",
    // because that was the old default and callers that passed it were asking for nothing special.
    val theme = LocalArsdTheme.current
    val themeEdge = borderColor == Color.Unspecified ||
        borderColor == MaterialTheme.colorScheme.outlineVariant
    val resolvedBorder = if (themeEdge) theme.cardBorder else borderColor
    val resolvedContainer = if (containerColor == Color.Unspecified) theme.cardContainer else containerColor
    val resolvedShadow = shadowElevation ?: theme.cardElevation
    val border = if (resolvedBorder == Color.Transparent) null else BorderStroke(1.dp, resolvedBorder)
    val base = modifier.fillMaxWidth()
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = base.heightIn(min = 52.dp),
            shape = MaterialTheme.shapes.medium,
            color = resolvedContainer,
            shadowElevation = resolvedShadow,
            border = border
        ) {
            Column(modifier = Modifier.padding(16.dp), content = content)
        }
    } else {
        Surface(
            modifier = base,
            shape = MaterialTheme.shapes.medium,
            color = resolvedContainer,
            shadowElevation = resolvedShadow,
            border = border
        ) {
            Column(modifier = Modifier.padding(16.dp), content = content)
        }
    }
}

@Composable
fun CompactActionRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    painter: Painter? = null,
    tintPainter: Boolean = false,
    trailingText: String? = null,
    /** True when the row opens a screen. Rows that only act pass false and show no chevron. */
    showsChevron: Boolean = true,
    /** Set for a destructive row so its title carries the warning colour. */
    titleColor: Color = Color.Unspecified,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(14.dp))
        } else if (painter != null) {
            if (tintPainter) {
                Icon(
                    painter = painter,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Image(
                    painter = painter,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                )
            }
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (titleColor == Color.Unspecified) MaterialTheme.colorScheme.onSurface else titleColor
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    // A reassurance that gets cut off is not a reassurance: these rows carry the
                    // sentences that tell him what an action will and will not delete.
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = 4.dp)
            )
        }
        // A row that only runs an action does not lead anywhere, so it carries no chevron: a
        // chevron promises a screen and then does something else.
        if (showsChevron) {
            Icon(
                imageVector = ArsdIcons.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Accessible Switch row: entire row acts as a single Role.Switch stop,
 * preventing duplicate label reading.
 */
@Composable
fun AccessibleSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            modifier = Modifier.clearAndSetSemantics { }
        )
    }
}

@Composable
fun StatusBanner(
    message: String,
    isError: Boolean = true,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    announceOnAppear: Boolean = false
) {
    val sem = LocalSemanticColors.current
    val bg = if (isError) MaterialTheme.colorScheme.errorContainer else sem.warningContainer
    val fg = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
    val border = if (isError) MaterialTheme.colorScheme.error else sem.warning
    val semModifier = if (announceOnAppear) {
        modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }
    } else {
        modifier.fillMaxWidth()
    }

    Surface(
        modifier = semModifier,
        shape = MaterialTheme.shapes.small,
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = fg,
                modifier = Modifier.weight(1f)
            )
            if (actionLabel != null && onAction != null) {
                TextButton(
                    onClick = onAction,
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = if (isError) MaterialTheme.colorScheme.error else sem.warning
                    )
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun EmptyOrErrorState(
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(4.dp))
            TextButton(
                onClick = onAction,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun DecorativeProgressBar(fraction: Float, isWarning: Boolean) {
    val sem = LocalSemanticColors.current
    val animatedFraction by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = motionMillis(650)),
        label = "progress_bar"
    )
    LinearProgressIndicator(
        progress = { animatedFraction },
        color = if (isWarning) sem.warning else MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
        strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
        modifier = Modifier
            .fillMaxWidth()
            .height(7.dp)
            .clip(RoundedCornerShape(4.dp))
            .clearAndSetSemantics { }
    )
}

@Composable
fun SubtleDivider() {
    HorizontalDivider(color = LocalSemanticColors.current.hairline, thickness = 1.dp)
}

@Composable
fun QrCodeImage(content: String, sizeDp: Int = 200) {
    val bitmapState = produceState<Bitmap?>(initialValue = null, content) {
        value = withContext(Dispatchers.Default) {
            runCatching {
                val hints = mapOf(EncodeHintType.MARGIN to 1)
                val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 512, 512, hints)
                val bmp = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
                for (x in 0 until matrix.width) {
                    for (y in 0 until matrix.height) {
                        bmp.setPixel(x, y, if (matrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
                    }
                }
                bmp
            }.getOrNull()
        }
    }
    val bmp = bitmapState.value
    if (bmp != null) {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(MaterialTheme.shapes.small)
                .background(Color.White)
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Timetable share QR code",
                modifier = Modifier.size((sizeDp - 16).dp)
            )
        }
    }
}

fun formatRelativeSyncTime(millis: Long): String {
    if (millis <= 0L) return "Not synced yet"
    val diff = System.currentTimeMillis() - millis
    val mins = diff / 60_000L
    return when {
        mins < 1 -> "Synced just now"
        mins < 60 -> "Synced $mins min ago"
        mins < 24 * 60 -> "Synced ${mins / 60} h ago"
        else -> "Synced " + ClockText.stamp(millis)
    }
}

/**
 * Every time the app prints, in one place and one convention.
 *
 * Two things went wrong when each screen formatted its own: the same moment read "12:44 am" on
 * Home and "1:34 AM" on Updates, and some screens used the phone's timezone while others used
 * college time. Both are settled here, so a screen that needs a time asks for one and cannot
 * invent a convention: India time, and lower-case am/pm.
 */
/**
 * How strongly a card is tinted when it is the one card on a screen that carries the point.
 *
 * The info screens each picked their own wash - 0.25, 0.30, 0.35 - and at 0.30 the tint measured
 * nine RGB steps from the page in dark and four in light, which is not emphasis, it is noise. One
 * value here, so a card that is meant to stand out stands out by the same amount on every screen.
 */
const val HighlightCardAlpha = 0.55f

object ClockText {

    private val INDIA: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    /** A formatted instant, or an empty string when there is no instant to show. */
    fun format(millis: Long, pattern: String): String {
        if (millis <= 0L) return ""
        val text = SimpleDateFormat(pattern, Locale.US)
            .apply { timeZone = INDIA }
            .format(Date(millis))
        return text.replace("AM", "am").replace("PM", "pm")
    }

    /** "12:44 am" - a time today. */
    fun time(millis: Long): String = format(millis, "h:mm a")

    /** "19 Dec, 1:34 am" - a time, with the day. */
    fun stamp(millis: Long): String = format(millis, "d MMM, h:mm a")

    /** "19 Dec 2026, 1:34 am" - a time, with the whole date. */
    fun stampWithYear(millis: Long): String = format(millis, "d MMM yyyy, h:mm a")
}

fun formatClockUpdateTime(millis: Long): String {
    if (millis <= 0L) return ""
    val now = java.util.Calendar.getInstance()
    val then = java.util.Calendar.getInstance().apply { timeInMillis = millis }
    val sameDay = now.get(java.util.Calendar.YEAR) == then.get(java.util.Calendar.YEAR) &&
        now.get(java.util.Calendar.DAY_OF_YEAR) == then.get(java.util.Calendar.DAY_OF_YEAR)
    val pattern = if (sameDay) "h:mm a" else "d MMM, h:mm a"
    return ClockText.format(millis, pattern)
}

private object RemoteThumbnailCache {
    private val cache = object : LruCache<String, Bitmap>(10 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    fun key(url: String, maxSizePx: Int): String = "$maxSizePx|$url"
    fun get(url: String, maxSizePx: Int): Bitmap? = cache.get(key(url, maxSizePx))
    fun put(url: String, maxSizePx: Int, bitmap: Bitmap) {
        cache.put(key(url, maxSizePx), bitmap)
    }
}

@Composable
fun RemoteThumbnailImage(
    url: String,
    contentDescription: String?,
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)?,
    modifier: Modifier = Modifier,
    maxSizePx: Int = 720,
    // Crop is right for a small round thumbnail. A photo that is the point of the card is fitted
    // instead, so nothing in it is ever cut off.
    contentScale: ContentScale = ContentScale.Crop
) {
    if (url.isBlank() || onDownloadBytes == null) return
    val cached = remember(url, maxSizePx) { RemoteThumbnailCache.get(url, maxSizePx) }
    val bmpState = produceState<Bitmap?>(initialValue = cached, url, maxSizePx) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            val bytes = runCatching { onDownloadBytes(url, false) }.getOrNull() ?: return@withContext null
            runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                if (opts.outWidth <= 0 || opts.outHeight <= 0) return@runCatching null
                var sample = 1
                while (opts.outHeight / sample > maxSizePx || opts.outWidth / sample > maxSizePx) {
                    sample *= 2
                }
                val dec = BitmapFactory.Options().apply { inSampleSize = sample }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, dec)?.also {
                    RemoteThumbnailCache.put(url, maxSizePx, it)
                }
            }.getOrNull()
        }
    }
    val bmp = bmpState.value ?: return
    var visible by remember(url, maxSizePx) { mutableStateOf(cached != null) }
    LaunchedEffect(bmp) { visible = true }
    val fade by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = if (cached != null) 0 else motionMillis(280)),
        label = "thumb_fade"
    )
    Image(
        bitmap = bmp.asImageBitmap(),
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier.alpha(fade)
    )
}

@Composable
fun SearchBarField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    clearDescription: String = "Clear search",
    modifier: Modifier = Modifier,
    onSubmit: (() -> Unit)? = null
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(placeholder) },
        singleLine = true,
        leadingIcon = { Icon(ArsdIcons.Search, contentDescription = null) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                TappableIconButton(onClick = { onQueryChange("") }) {
                    Icon(ArsdIcons.Clear, contentDescription = clearDescription)
                }
            }
        } else null,
        keyboardOptions = if (onSubmit != null) {
            KeyboardOptions(imeAction = ImeAction.Search)
        } else {
            KeyboardOptions.Default
        },
        keyboardActions = if (onSubmit != null) {
            KeyboardActions(onSearch = { onSubmit() })
        } else {
            KeyboardActions.Default
        },
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
    )
}

@Composable
fun <K> CompactDropdownSelector(
    activeLabel: String,
    options: List<Pair<K, String>>,
    selectedKey: K,
    onSelect: (K) -> Unit,
    accessibilityLabel: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    // What the screen reader says for the current value. The label on screen may be abbreviated to
    // fit ("Auto Sem"); the spoken form spells the word out.
    spokenValue: String? = null
) {
    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { onExpandedChange(true) },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .semantics { contentDescription = "$accessibilityLabel: ${spokenValue ?: activeLabel}" }
        ) {
            Text(
                text = activeLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .clearAndSetSemantics { }
            )
            Icon(ArsdIcons.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) }
        ) {
            options.forEach { (key, label) ->
                val isSelected = key == selectedKey
                DropdownMenuItem(
                    text = {
                        Text(
                            text = label,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    },
                    onClick = {
                        onSelect(key)
                        onExpandedChange(false)
                    },
                    modifier = Modifier.semantics { selected = isSelected }
                )
            }
        }
    }
}

@Composable
fun PortalStatusBanners(
    sessionExpired: Boolean,
    isOffline: Boolean,
    syncError: String?,
    partialWarnings: List<String> = emptyList(),
    // A caller that already shows one refresh control passes null here, so the same action is not
    // offered twice on one card.
    onRefresh: (() -> Unit)?,
    onSignInAgain: () -> Unit
) {
    if (sessionExpired) {
        StatusBanner(
            message = "Session expired — showing saved records",
            isError = true,
            actionLabel = "Sign in",
            onAction = onSignInAgain,
            announceOnAppear = true
        )
    } else if (isOffline) {
        StatusBanner(
            message = "You are offline — showing saved records",
            isError = false
        )
    } else if (!syncError.isNullOrBlank()) {
        StatusBanner(
            message = syncError,
            isError = true,
            actionLabel = if (onRefresh != null) "Retry" else null,
            onAction = onRefresh ?: {},
            announceOnAppear = true
        )
    }
    if (partialWarnings.isNotEmpty()) {
        StatusBanner(
            message = partialWarnings.joinToString(" "),
            isError = false
        )
    }
}

fun formatPercent(value: Double): String =
    String.format(Locale.US, "%.2f%%", value)

/**
 * The sentence that says a saved list is being shown. Placed above the list so it is read
 * reaches it before the items, rather than after a page of data the student has already trusted.
 */
@Composable
fun SavedListNotice(notice: PublicLoadNotice, onRetry: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = notice.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            TextButton(
                onClick = onRetry,
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text(notice.actionLabel) }
        }
    }
}

/**
 * Title for an empty list, taken from the fact the screen is facing rather than guessed.
 * A site that answered with nothing and a site that could not be reached are not the same news.
 */
fun publicEmptyTitle(notice: PublicLoadNotice?, fallback: String): String = when (notice?.state) {
    com.arsdportal.data.PublicLoadState.NothingFound -> "Nothing listed"
    com.arsdportal.data.PublicLoadState.CouldNotLoad -> "Could not load"
    else -> fallback
}

/**
 * An icon button that is a full 48dp square, the size a fingertip reliably lands on.
 *
 * Material3's own icon button lays out at 40dp and keeps its click inside that 40dp box, so the
 * ring around the icon answers nothing. Every icon button in the app uses this one instead, and
 * the audit reads the size back off the screen rather than trusting this comment.
 */
@Composable
fun TappableIconButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(RoundedCornerShape(percent = 50))
            .clickable(
                enabled = enabled,
                role = androidx.compose.ui.semantics.Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            }
        ) {
            content()
        }
    }
}
