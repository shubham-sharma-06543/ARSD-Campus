package com.arsdportal.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import com.arsdportal.R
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arsdportal.ui.theme.LocalSemanticColors
import com.arsdportal.ui.theme.motionMillis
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
import java.util.Locale
import com.arsdportal.ui.theme.Spacing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.width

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
        onError?.invoke("That link cannot be opened.")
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
        onError?.invoke("No app on this phone can open this link.")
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
            "Saved \"$safeName\" inside the app folder, because this version of Android does not " +
                "let the app write to Downloads."
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    /** A mark that says what the section is. Decoration to a screen reader: the words say it. */
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    /**
     * How the heading is drawn, and how much air it gets above it.
     *
     * One style for the whole app: titleMedium at SemiBold, with the same air above it. There used to
     * be four treatments for the same job - labelLarge here, a SemiBold titleMedium in Attendance, a
     * different gap again in Timetable, and nothing at all in Marks - and four headings that mean the
     * same thing should look the same. A screen with a reason to differ can still pass one.
     */
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleMedium.copy(
        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
    ),
    spaceAbove: androidx.compose.ui.unit.Dp = 16.dp
) {
    if (icon != null) {
        Row(
            modifier = modifier.padding(top = spaceAbove, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // The mark sits on the heading's own line, not in the middle of the block. At the
            // largest text size a two-line heading left it floating beside the second line, in
            // the gap between the two.
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(top = 3.dp)
                    .size(18.dp)
                    .align(Alignment.Top)
            )
            Spacer(Modifier.width(Spacing.insideCard))
            Text(
                text = title,
                style = style,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
        }
        return
    }
    Text(
        text = title,
        // A heading reads as a heading: larger than body text, in the main ink colour, with the
        // same top and bottom padding the cards use.
        style = style,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .padding(top = spaceAbove, bottom = 4.dp)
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
        Spacer(Modifier.height(Spacing.small))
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
    // The card edge has to be visible in sunlight, so it is the outline colour at 1.5dp rather
    // than a hairline of the faintest variant.
    borderColor: Color = MaterialTheme.colorScheme.outline,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val base = modifier.fillMaxWidth()
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = base.heightIn(min = Spacing.touchTarget),
            shape = MaterialTheme.shapes.medium,
            color = containerColor,
            border = BorderStroke(1.5.dp, borderColor)
        ) {
            Column(modifier = Modifier.padding(Spacing.screen), content = content)
        }
    } else {
        Surface(
            modifier = base,
            shape = MaterialTheme.shapes.medium,
            color = containerColor,
            border = BorderStroke(1.5.dp, borderColor)
        ) {
            Column(modifier = Modifier.padding(Spacing.screen), content = content)
        }
    }
}

@Composable
fun CompactActionRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    painter: Painter? = null,
    trailingText: String? = null,
    /** True when the row opens a screen. Rows that only act pass false and show no chevron. */
    showsChevron: Boolean = true,
    /** Set for a destructive row so its title carries the warning colour. */
    titleColor: Color = Color.Unspecified,
    /**
     * A row that cannot act yet. Disabled rather than hidden, because a row that disappears leaves the
     * student wondering whether the feature exists, and a row that stays and explains is a fact.
     * [disabledReason] is spoken, so a reader hears why rather than meeting a silent grey row.
     */
    enabled: Boolean = true,
    disabledReason: String? = null,
    onClick: () -> Unit
) {
    // One stop per row. Without the merge a row with a title, a subtitle and a trailing value was
    // three focus stops for one action, so a reader walked through the same row three times.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Spacing.touchTarget)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.screen, vertical = Spacing.betweenCards)
            .semantics(mergeDescendants = true) {
                if (!enabled && !disabledReason.isNullOrBlank()) stateDescription = disabledReason
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        // The mark holds the row's first line. Centred in the row it drifted to the middle of a
        // three-line subtitle at the largest text size, level with a line it does not belong to.
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
                    .align(Alignment.Top)
            )
            Spacer(Modifier.width(Spacing.betweenCards))
        } else if (painter != null) {
            Icon(
                painter = painter,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
                    .align(Alignment.Top)
            )
            Spacer(Modifier.width(Spacing.betweenCards))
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
                modifier = Modifier.padding(end = Spacing.tight)
            )
        }
        // A row that only runs an action does not lead anywhere, so it carries no chevron: a
        // chevron promises a screen and then does something else.
        if (showsChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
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
            .heightIn(min = Spacing.touchTarget)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            // No inset of its own. Every call site puts this row inside a card that already
            // pads 16dp, so the row was 32dp from the card's edge while the row above it, a
            // Theme or a Text size, was 16dp: two left edges in one card, from two numbers
            // nobody chose together.
            .padding(vertical = Spacing.insideCard),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = Spacing.betweenCards)) {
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
            modifier = Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.medium),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // A shape as well as a colour: an error and a warning are told apart by the mark, not
            // only by the tint. The message itself says what happened, so the mark is decoration
            // and carries no description of its own.
            Icon(
                imageVector = if (isError) Icons.Filled.Warning else Icons.Filled.Info,
                contentDescription = null,
                tint = border,
                modifier = Modifier.padding(end = Spacing.medium).size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = fg,
                modifier = Modifier.weight(1f)
            )
            if (actionLabel != null && onAction != null) {
                TextButton(
                    onClick = onAction,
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
        verticalArrangement = Arrangement.spacedBy(Spacing.insideCard)
    ) {
        // Something to look at. A bare sentence reads as a screen that failed; the app's own
        // mark says the screen is empty on purpose, and it is the same mark every empty state
        // in the app now uses.
        StateMark()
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
            Spacer(Modifier.height(Spacing.tight))
            TextButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun DecorativeProgressBar(
    fraction: Float,
    isWarning: Boolean,
    /**
     * Where the target sits on the bar, 0 to 1. A tick is the one mark that turns the bar from a
     * shape into an answer: a reader of the screen can see whether the fill is past it.
     */
    targetFraction: Float? = null
) {
    val sem = LocalSemanticColors.current
    val animatedFraction by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        // Reduced motion: the bar still shows the right value, it just does not travel to it.
        animationSpec = tween(durationMillis = motionMillis(650)),
        label = "progress_bar"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clearAndSetSemantics { }
    ) {
        LinearProgressIndicator(
            progress = { animatedFraction },
            color = if (isWarning) sem.warning else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
        )
        if (targetFraction != null) {
            // The tick crosses two surfaces, so it needs a colour for each. A single colour
            // measured 1.59 to 1 where it crosses the fill in light mode, and 1.12 to 1 against
            // the track in dark: the one mark that turns the bar into an answer was the one mark
            // that could not be seen. Surface over the filled part, onSurface over the empty.
            val overFill = MaterialTheme.colorScheme.surface
            val overTrack = MaterialTheme.colorScheme.onSurface
            Box(
                Modifier
                    .matchParentSize()
                    .drawBehind {
                        val x = size.width * targetFraction.coerceIn(0f, 1f)
                        val fillEnd = size.width * animatedFraction
                        drawRect(
                            color = if (x <= fillEnd) overFill else overTrack,
                            topLeft = Offset(x - 1.dp.toPx(), 0f),
                            size = Size(2.dp.toPx(), size.height)
                        )
                    }
            )
        }
    }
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
                .padding(Spacing.insideCard),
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

/**
 * How long ago something was fetched, with no verb of its own: "just now", "5 min ago", or the
 * clock time when it is older than a day. A line that names its own subject ("Date sheet checked
 * ...") reads as one sentence instead of two glued together.
 */
fun formatRelativeAge(millis: Long): String {
    if (millis <= 0L) return "never"
    val diff = System.currentTimeMillis() - millis
    val mins = diff / 60_000L
    return when {
        mins < 1 -> "just now"
        mins < 60 -> "$mins min ago"
        mins < 24 * 60 -> "${mins / 60} h ago"
        else -> SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(millis))
    }
}

/** The same age with the word the sync lines use, so "Synced" is written in one place. */
fun formatRelativeSyncTime(millis: Long): String =
    if (millis <= 0L) "Not read from the portal yet" else "Read from the portal " + formatRelativeAge(millis)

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
    val bmpState = produceState<Bitmap?>(initialValue = null, url) {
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
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, dec)
            }.getOrNull()
        }
    }
    val bmp = bmpState.value ?: return
    var visible by remember(url) { mutableStateOf(false) }
    LaunchedEffect(bmp) { visible = true }
    val fade by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = motionMillis(320)),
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
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(placeholder) },
        singleLine = true,
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Filled.Clear, contentDescription = clearDescription)
                }
            }
        } else null,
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
    /**
     * A colour to show beside a choice, when the choice *is* a colour.
     *
     * The swatch never carries the meaning on its own: the name is always next to it in the button
     * and in every item, and the button's description is that name, so a student who cannot see the
     * colour picks by reading it.
     */
    swatch: (K) -> Color? = { null }
) {
    // Read before the modifier: a resource lookup is composable, and the lambda inside
    // semantics { } is not.
    val stateText = stringResource(if (expanded) R.string.dropdown_expanded else R.string.dropdown_collapsed)
    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { onExpandedChange(true) },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = "$accessibilityLabel: $activeLabel"
                    // Without this the button sounds the same before and after a tap, so a
                    // screen-reader user cannot tell whether the menu opened.
                    stateDescription = stateText
                }
        ) {
            val activeSwatch = swatch(selectedKey)
            if (activeSwatch != null) {
                SwatchDot(activeSwatch)
                Spacer(Modifier.width(Spacing.small))
            }
            Text(
                text = activeLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            // One set of choices, so a reader treats the items as alternatives rather than as
            // unrelated buttons.
            modifier = Modifier.selectableGroup()
        ) {
            options.forEach { (key, label) ->
                val isSelected = key == selectedKey
                DropdownMenuItem(
                    // Bold and the primary colour show the choice on screen; this says it out
                    // loud, which is the only way it is said at all for a reader.
                    modifier = Modifier.semantics { selected = isSelected },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val itemSwatch = swatch(key)
                            if (itemSwatch != null) {
                                SwatchDot(itemSwatch)
                                Spacer(Modifier.width(Spacing.small))
                            }
                            Text(
                                text = label,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    onClick = {
                        onSelect(key)
                        onExpandedChange(false)
                    }
                )
            }
        }
    }
}

/**
 * One colour, as a small filled circle inside a hairline ring.
 *
 * The ring is what makes it readable on a surface of the same colour: without it a dark accent on a
 * dark card was an invisible dot. It is decoration only, so it is kept out of the semantics tree.
 */
@Composable
private fun SwatchDot(color: Color) {
    Box(
        modifier = Modifier
            .size(14.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .clearAndSetSemantics { }
    )
}

/**
 * A labelled choice: the words on the left, the chosen value in a dropdown on the right.
 *
 * Settings and the sign-in screen each wrote this row themselves, and both gave the dropdown a
 * fixed 136dp. At the largest text size the app offers, "System" no longer fits in 136dp, so the
 * value the student picked was the thing that got cut off. At a large text size the dropdown takes
 * a line of its own at full width instead, where nothing has to be cut.
 *
 * The title is drawn in the same style as the switch rows beside it, so one card no longer shows a
 * smaller heading on its first two rows than on its next two.
 */
@Composable
fun <K> LabeledDropdownRow(
    title: String,
    subtitle: String,
    activeLabel: String,
    options: List<Pair<K, String>>,
    selectedKey: K,
    onSelect: (K) -> Unit,
    accessibilityLabel: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val label: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    val dropdown: @Composable (Modifier) -> Unit = { place ->
        CompactDropdownSelector(
            activeLabel = activeLabel,
            options = options,
            selectedKey = selectedKey,
            onSelect = onSelect,
            accessibilityLabel = accessibilityLabel,
            expanded = expanded,
            onExpandedChange = onExpandedChange,
            modifier = place
        )
    }
    if (LocalDensity.current.fontScale >= 1.5f) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {}
        ) {
            label()
            Spacer(Modifier.height(Spacing.insideCard))
            dropdown(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f).padding(end = Spacing.medium)) { label() }
            dropdown(Modifier.width(136.dp))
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
    // These used to be an if / else if chain, so a student who was offline and whose session
    // had expired saw only "Session expired" and a Sign in button that could not work without
    // a connection, and nothing on the screen said why. Both facts are shown now, and when both
    // are true the line says what the button is waiting for.
    if (sessionExpired && isOffline) {
        StatusBanner(
            message = "The college signed you out, and you are offline. Showing saved records; signing in will work once you are back online.",
            isError = true,
            actionLabel = "Sign in",
            onAction = onSignInAgain,
            announceOnAppear = true
        )
    } else if (sessionExpired) {
        StatusBanner(
            message = "The college signed you out. Showing saved records.",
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
    }
    // A sync error is a fact of its own, so it is no longer hidden behind the two above.
    if (!syncError.isNullOrBlank()) {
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
            modifier = Modifier.padding(Spacing.medium),
            verticalArrangement = Arrangement.spacedBy(Spacing.tight)
        ) {
            Text(
                text = notice.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            TextButton(onClick = onRetry) { Text(notice.actionLabel) }
        }
    }
}

/**
 * Title for an empty list, taken from the fact the screen is facing rather than guessed.
 * A site that answered with nothing and a site that could not be reached are not the same news.
 */
fun publicEmptyTitle(notice: PublicLoadNotice?, fallback: String): String = when (notice?.state) {
    com.arsdportal.data.PublicLoadState.NothingFound -> "Nothing listed yet"
    com.arsdportal.data.PublicLoadState.CouldNotLoad -> "That did not load"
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
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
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

/**
 * A switch between full screens, drawn as the app's sub-tab row.
 *
 * Each option is one stop with the tab role and its own selected state, the row is one selectable
 * group so a reader hears "tab, 2 of 3", and both states are the same composable - a Button swapped
 * for an OutlinedButton on every tap replaces the node under the finger with a different one and
 * tells a reader nothing about which half is showing.
 *
 * Labels are passed in rather than taken from a resource, because the callers are the Academics
 * sub-tabs and the two Study and Papers switches, whose words are already in their own files.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SectionSwitchRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    // Kept so a UI test can still find the row it found before the two copies were merged.
    testTag: String? = null
) {
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .selectableGroup()
            .padding(horizontal = Spacing.betweenCards, vertical = Spacing.insideCard),
        horizontalArrangement = Arrangement.spacedBy(Spacing.insideCard),
        verticalArrangement = Arrangement.spacedBy(Spacing.insideCard)
    ) {
        labels.forEachIndexed { index, label ->
            val isSelected = index == selectedIndex
            Surface(
                modifier = Modifier.selectable(
                    selected = isSelected,
                    role = Role.Tab,
                    onClick = { onSelect(index) }
                ),
                shape = MaterialTheme.shapes.small,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    1.dp,
                    if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                )
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    ),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    // No ellipsis at a large font setting: the label wraps inside its own tab. The
                    // vertical padding puts the tab at Spacing.touchTarget with a labelLarge line,
                    // so a tab and a button are the same height to tap.
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp)
                )
            }
        }
    }
}

/**
 * A small label that says one thing about the row it sits on: "New", a category, "For your course".
 *
 * Seven of these were drawn by hand across four screens, in three containers and one faded
 * container that had no reason to be faded. One component, so the same kind of label looks the
 * same wherever it appears, and a screen never picks its own tint for it.
 */
@Composable
fun PillLabel(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Surface(shape = MaterialTheme.shapes.extraSmall, color = containerColor, modifier = modifier) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            modifier = Modifier.padding(horizontal = Spacing.small, vertical = Spacing.hairline)
        )
    }
}

/**
 * A setting with a control beside it: its name, one line that says what it does, and the control.
 *
 * Four of these were drawn by hand in Settings and a fifth on the sign-in screen, each with its own
 * padding. The rows carrying a dropdown sat 16dp from the card's edge while the switch rows in the
 * same card sat at 32dp, so a card of mixed rows did not line up. This keeps the switch row's
 * padding, which is what makes the two kinds of row agree.
 */
@Composable
fun SettingRow(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Spacing.touchTarget)
            .padding(horizontal = Spacing.screen, vertical = Spacing.betweenCards)
            // One stop per row, as the switch rows have: the name, the line under it and the control
            // are one setting, not three things to walk through.
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = Spacing.medium)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        trailing()
    }
}

/**
 * The same switch as [SectionSwitchRow], stood on its end for a screen with width to spare.
 *
 * On a tablet the four Academics sub-tabs were a row of chips across the top of a wide pane, which
 * left the width below them unused and pushed the content down the screen. Down the side they read
 * as what they are, a list of destinations, and the pane beside them keeps the full height.
 *
 * It is the same control with the same words, the same tab role, the same selectable group and the
 * same selected state, so a reader hears exactly what it heard in the row. The selected tab also
 * carries a tick, because a column of chips is read one at a time rather than compared across a
 * row, and colour alone should not be the only thing that says which one is open.
 */
@Composable
fun SectionSwitchColumn(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .selectableGroup()
            .padding(Spacing.betweenCards),
        verticalArrangement = Arrangement.spacedBy(Spacing.insideCard)
    ) {
        labels.forEachIndexed { index, label ->
            val isSelected = index == selectedIndex
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = isSelected,
                        role = Role.Tab,
                        onClick = { onSelect(index) }
                    ),
                shape = MaterialTheme.shapes.small,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    1.dp,
                    if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        ),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .padding(start = Spacing.insideCard)
                                .size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
