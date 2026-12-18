package com.arsdportal.ui.viewer

import com.arsdportal.data.ExportCache
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import android.view.accessibility.AccessibilityManager
import com.arsdportal.core.DocumentTooLargeException
import com.arsdportal.data.ArticleDetail
import com.arsdportal.data.CourseTimetableEngine
import com.arsdportal.data.DocumentKind
import com.arsdportal.data.InAppDocument
import com.arsdportal.data.TimetableCodec
import com.arsdportal.data.XlsxWorkbookData
import com.arsdportal.data.XlsxWorkbookParser
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.StatusBanner
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.components.openInCustomTabOrBrowser
import com.arsdportal.ui.components.saveBytesToDownloads
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import com.arsdportal.ui.components.TappableIconButton
import androidx.compose.foundation.layout.heightIn

internal object DocumentViewerLogic {
    const val SCANNED_PDF_NOTICE =
        "This paper is a scan with no selectable text inside it, so it cannot be read as text. Showing page images below."

    fun hasReadableText(extractedText: List<String>): Boolean =
        extractedText.any { it.isNotBlank() }

    fun initialPdfTextMode(
        hasText: Boolean,
        hasSearchQuery: Boolean,
        touchExplorationEnabled: Boolean
    ): Boolean = hasText && (hasSearchQuery || touchExplorationEnabled)

    fun scannedPdfBannerOrNull(hasText: Boolean): String? =
        if (hasText) null else SCANNED_PDF_NOTICE
}

private class SafePdfHandle(
    val fd: ParcelFileDescriptor,
    val renderer: PdfRenderer,
    val mutex: Mutex = Mutex()
) {
    @Volatile var closed: Boolean = false
}

private sealed interface ViewerPayload {
    data object Loading : ViewerPayload
    data class PdfReady(
        val file: File,
        val pageCount: Int,
        val extractedText: List<String>
    ) : ViewerPayload
    data class ImageReady(val file: File, val bitmap: Bitmap) : ViewerPayload
    data class XlsxReady(val workbook: XlsxWorkbookData, val rawBytes: ByteArray) : ViewerPayload
    data class ArticleReady(val article: ArticleDetail, val images: List<Pair<String, Bitmap>>) : ViewerPayload
    data class Failed(val message: String) : ViewerPayload
}

@Composable
fun DocumentViewerScreen(
    document: InAppDocument,
    studentSemester: String,
    onDownloadBytes: suspend (String, Boolean) -> ByteArray?,
    onLoadArticle: suspend (String) -> ArticleDetail,
    onOpenNestedDocument: (InAppDocument) -> Unit,
    onImportSlot: (day: Int, start: String, end: String, subject: String, teacher: String, room: String, type: String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toolbarColor = MaterialTheme.colorScheme.surface.toArgb()
    var reloadKey by remember(document.url) { mutableIntStateOf(0) }
    var payload by remember(document.url) { mutableStateOf<ViewerPayload>(ViewerPayload.Loading) }

    val resolvedKind = remember(document) { detectKind(document) }

    fun saveCurrentPayload() {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    when (val st = payload) {
                        is ViewerPayload.PdfReady -> {
                            val name = "${document.title.take(48).trim()}.pdf"
                            saveBytesToDownloads(context, name, "application/pdf", st.file.readBytes()).getOrThrow()
                        }
                        is ViewerPayload.ImageReady -> {
                            val ext = st.file.extension.ifBlank { "jpg" }
                            val name = "${document.title.take(48).trim()}.$ext"
                            saveBytesToDownloads(context, name, "image/$ext", st.file.readBytes()).getOrThrow()
                        }
                        is ViewerPayload.XlsxReady -> {
                            val name = "${document.title.take(48).trim()}.xlsx"
                            saveBytesToDownloads(
                                context,
                                name,
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                st.rawBytes
                            ).getOrThrow()
                        }
                        else -> "Nothing to save for this view."
                    }
                }
            }
            onMessage(result.getOrElse { com.arsdportal.core.PlainLanguage.FILE_NOT_SAVED })
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        // saveBytesToDownloads handles both granted (public Downloads) and denied (app-private folder) cleanly.
        saveCurrentPayload()
    }

    LaunchedEffect(document.url, reloadKey) {
        payload = ViewerPayload.Loading
        val bypassCache = reloadKey > 0
        payload = when (resolvedKind) {
            DocumentKind.PDF -> loadPdfPayload(context, document.url) { u -> onDownloadBytes(u, bypassCache) }
            DocumentKind.IMAGE -> loadImagePayload(context, document.url) { u -> onDownloadBytes(u, bypassCache) }
            DocumentKind.XLSX -> loadXlsxPayload(document.url) { u -> onDownloadBytes(u, bypassCache) }
            DocumentKind.ARTICLE, DocumentKind.AUTO -> loadArticleOrFallback(
                document.url,
                { u -> onDownloadBytes(u, bypassCache) },
                onLoadArticle
            )
        }
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        ViewerActionBar(
            document = document,
            payload = payload,
            onSaveToDownloads = {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED
                ) {
                    storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                } else {
                    saveCurrentPayload()
                }
            },
            onShare = {
                shareCurrentPayload(context, document, payload, onMessage)
            },
            onOpenExternal = {
                openInCustomTabOrBrowser(context, document.url, toolbarColor, onMessage)
            },
            onReload = { reloadKey++ }
        )
        SubtleDivider()

        when (val state = payload) {
            ViewerPayload.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(32.dp))
                        Text(
                            text = "Opening ${document.sourceLabel}...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            is ViewerPayload.Failed -> {
                Column(Modifier.fillMaxWidth()) {
                    EmptyOrErrorState(
                        title = "Could not open inside the app",
                        body = state.message,
                        actionLabel = "Retry",
                        onAction = { reloadKey++ }
                    )
                    OutlinedButton(
                        onClick = { openInCustomTabOrBrowser(context, document.url, toolbarColor, onMessage) },
                        modifier = Modifier
                            .padding(horizontal = 24.dp)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Open in Chrome tab")
                    }
                }
            }

            is ViewerPayload.PdfReady -> PdfContentView(
                state = state,
                initialSearchQuery = document.initialSearchQuery
            )

            is ViewerPayload.ImageReady -> ImageContentView(bitmap = state.bitmap, title = document.title)

            is ViewerPayload.XlsxReady -> XlsxContentView(
                workbook = state.workbook,
                studentSemester = studentSemester,
                onImportSlot = { day, start, end, subject, teacher, room, type ->
                    onImportSlot(day, start, end, subject, teacher, room, type)
                    onMessage("Added $subject to your timetable.")
                }
            )

            is ViewerPayload.ArticleReady -> ArticleContentView(
                article = state.article,
                images = state.images,
                onOpenImage = { imgUrl ->
                    onOpenNestedDocument(
                        InAppDocument(
                            title = state.article.title,
                            url = imgUrl,
                            sourceLabel = document.sourceLabel,
                            kind = DocumentKind.IMAGE
                        )
                    )
                },
                onOpenAttachment = { label, url ->
                    onOpenNestedDocument(
                        InAppDocument(
                            title = label,
                            url = url,
                            sourceLabel = document.sourceLabel
                        )
                    )
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ViewerActionBar(
    document: InAppDocument,
    payload: ViewerPayload,
    onSaveToDownloads: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit,
    onReload: () -> Unit
) {
    val subtitle = when (payload) {
        is ViewerPayload.PdfReady -> "${payload.pageCount} page${if (payload.pageCount == 1) "" else "s"} · PDF"
        is ViewerPayload.ImageReady -> "Image preview · Pinch or tap zoom"
        is ViewerPayload.XlsxReady -> "${payload.workbook.sheets.size} sheets · Spreadsheet"
        is ViewerPayload.ArticleReady -> payload.article.dateText.ifBlank { "Official update" }
        ViewerPayload.Loading -> "Loading..."
        is ViewerPayload.Failed -> "Unavailable offline"
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        val compact = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f || maxWidth < 400.dp
        val meta = @Composable { m: Modifier ->
            Column(m) {
                Text(
                    text = document.sourceLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        val actions = @Composable {
            if (payload is ViewerPayload.PdfReady || payload is ViewerPayload.ImageReady || payload is ViewerPayload.XlsxReady) {
                TextButton(
                    onClick = onSaveToDownloads,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Save", maxLines = 1)
                }
            }
            TappableIconButton(onClick = onReload) {
                Icon(Icons.Filled.Refresh, contentDescription = "Reload document")
            }
            TappableIconButton(onClick = onShare) {
                Icon(Icons.Filled.Share, contentDescription = "Share document")
            }
            TextButton(
                onClick = onOpenExternal,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Web", maxLines = 1)
            }
        }
        if (compact) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                meta(Modifier.fillMaxWidth())
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    actions()
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                meta(Modifier.weight(1f))
                actions()
            }
        }
    }
}

@Composable
private fun PdfContentView(
    state: ViewerPayload.PdfReady,
    initialSearchQuery: String = ""
) {
    val context = LocalContext.current
    val hasReadableText = remember(state.extractedText) {
        DocumentViewerLogic.hasReadableText(state.extractedText)
    }
    val touchExplorationEnabled = remember(context) {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        am?.isTouchExplorationEnabled == true
    }
    val defaultTextMode = remember(state.file.absolutePath, hasReadableText, initialSearchQuery, touchExplorationEnabled) {
        DocumentViewerLogic.initialPdfTextMode(
            hasText = hasReadableText,
            hasSearchQuery = initialSearchQuery.isNotBlank(),
            touchExplorationEnabled = touchExplorationEnabled
        )
    }
    var textMode by rememberSaveable(state.file.absolutePath, hasReadableText) {
        mutableStateOf(defaultTextMode)
    }
    var zoom by rememberSaveable(state.file.absolutePath) { mutableFloatStateOf(1f) }
    var textQuery by rememberSaveable(state.file.absolutePath, initialSearchQuery) {
        mutableStateOf(initialSearchQuery)
    }

    var handle by remember(state.file) { mutableStateOf<SafePdfHandle?>(null) }
    var opening by remember(state.file) { mutableStateOf(true) }

    val pageCache = remember(state.file) {
        object : LruCache<Int, Bitmap>(18 * 1024 * 1024) {
            override fun sizeOf(key: Int, value: Bitmap): Int = value.byteCount
        }
    }

    LaunchedEffect(state.file) {
        opening = true
        var openedInIo: SafePdfHandle? = null
        try {
            val opened = withContext(Dispatchers.IO) {
                var fd: ParcelFileDescriptor? = null
                runCatching {
                    fd = ParcelFileDescriptor.open(state.file, ParcelFileDescriptor.MODE_READ_ONLY)
                    val h = SafePdfHandle(fd!!, PdfRenderer(fd!!))
                    openedInIo = h
                    h
                }.getOrElse {
                    runCatching { fd?.close() }
                    null
                }
            }
            handle = opened
            openedInIo = null
        } finally {
            val leftover = openedInIo
            if (leftover != null && leftover != handle) {
                withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                    leftover.closed = true
                    runCatching { leftover.renderer.close() }
                    runCatching { leftover.fd.close() }
                }
            }
            opening = false
        }
    }

    DisposableEffect(handle) {
        val current = handle
        onDispose {
            if (current != null) {
                current.closed = true
                CoroutineScope(Dispatchers.IO).launch {
                    current.mutex.withLock {
                        runCatching { current.renderer.close() }
                        runCatching { current.fd.close() }
                    }
                }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    modifier = Modifier.heightIn(min = 48.dp),
                    selected = !textMode || !hasReadableText,
                    onClick = { textMode = false },
                    label = { Text("Pages (${state.pageCount})") }
                )
                if (hasReadableText) {
                    FilterChip(
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = textMode,
                        onClick = { textMode = true },
                        label = { Text("Page text") }
                    )
                }
            }
            if (initialSearchQuery.isNotBlank() && hasReadableText && (!textMode || textQuery != initialSearchQuery)) {
                FilterChip(
                    modifier = Modifier.heightIn(min = 48.dp),
                    selected = false,
                    onClick = {
                        textQuery = initialSearchQuery
                        textMode = true
                    },
                    label = { Text("Find \"${initialSearchQuery.take(14)}\"") }
                )
            }
            if (!textMode || !hasReadableText) {
                TextButton(
                    onClick = {
                        zoom = when {
                            zoom < 1.2f -> 1.4f
                            zoom < 1.7f -> 1.9f
                            else -> 1f
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        when {
                            zoom < 1.2f -> "Zoom 1.4x"
                            zoom < 1.7f -> "Zoom 1.9x"
                            else -> "Fit width"
                        }
                    )
                }
            }
        }

        val scanNotice = DocumentViewerLogic.scannedPdfBannerOrNull(hasReadableText)
        if (scanNotice != null) {
            StatusBanner(
                message = scanNotice,
                isError = false,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        if (textMode && hasReadableText) {
            val trimmedQuery = textQuery.trim()
            val pageText = state.extractedText
            val nonBlankPages = remember(pageText) {
                pageText.mapIndexedNotNull { idx, txt ->
                    val paragraphs = txt.replace("\r\n", "\n")
                        .split(Regex("\n\\s*\n"))
                        .map { it.replace('\n', ' ').replace(Regex("\\s+"), " ").trim() }
                        .filter { it.isNotEmpty() }
                    if (paragraphs.isEmpty()) null else (idx + 1) to paragraphs
                }
            }
            val matchingPages = remember(nonBlankPages, trimmedQuery) {
                if (trimmedQuery.isBlank()) nonBlankPages
                else nonBlankPages.mapNotNull { (pageNum, paras) ->
                    val hits = paras.filter { it.contains(trimmedQuery, ignoreCase = true) }
                    if (hits.isEmpty()) null else pageNum to hits
                }
            }

            if (state.pageCount > 80) {
                StatusBanner(
                    message = "Large document (${state.pageCount} pages). The text view extracts the first 80 pages; every page is visible in the Pages view.",
                    isError = false,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            if (nonBlankPages.isNotEmpty()) {
                OutlinedTextField(
                    value = textQuery,
                    onValueChange = { textQuery = it },
                    placeholder = { Text("Search paper code, subject or text") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = if (textQuery.isNotEmpty()) {
                        {
                            TappableIconButton(onClick = { textQuery = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear PDF search")
                            }
                        }
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (nonBlankPages.isEmpty()) {
                    item(key = "scanned_notice") {
                        EmptyOrErrorState(
                            title = "This paper is a scan",
                            body = "The paper has no text inside it that can be selected or copied. The pages are shown instead."
                        )
                    }
                } else if (matchingPages.isEmpty()) {
                    item(key = "no_matches") {
                        EmptyOrErrorState(
                            title = "No text matches",
                            body = "Nothing matched \"$trimmedQuery\" in the extracted pages.",
                            actionLabel = "Clear search",
                            onAction = { textQuery = "" }
                        )
                    }
                } else {
                    matchingPages.forEach { (pageNum, lines) ->
                        item(key = "pg_hdr_$pageNum") {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = if (pageNum > 1) 8.dp else 0.dp)
                            ) {
                                Text(
                                    text = "Page $pageNum · ${lines.size} section${if (lines.size == 1) "" else "s"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                        .semantics { heading() }
                                )
                            }
                        }
                        itemsIndexed(lines, key = { lineIdx, _ -> "pg_${pageNum}_ln_$lineIdx" }) { lineIdx, line ->
                            val isHit = trimmedQuery.isNotEmpty() && line.contains(trimmedQuery, ignoreCase = true)
                            Surface(
                                shape = MaterialTheme.shapes.extraSmall,
                                color = if (isHit) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                                tonalElevation = if (lineIdx % 2 == 0) 0.dp else 1.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = line,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isHit) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else if (opening) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (handle == null) {
            EmptyOrErrorState(
                title = "This page could not be drawn",
                body = "The phone could not draw this page. Try opening it in the page view above."
            )
        } else {
            // Held in a local for the list below: the opened file can be closed while the list is
            // still composed, and reading it back from the state each time could hand the page a
            // null handle and take the app down.
            val openHandle = handle ?: return@Column
            val horizScroll = rememberScrollState()
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                val basePageWidth = (maxWidth - 24.dp).coerceAtLeast(320.dp)
                val listModifier = if (zoom > 1.05f) {
                    Modifier
                        .fillMaxSize()
                        .horizontalScroll(horizScroll)
                } else {
                    Modifier.fillMaxSize()
                }
                LazyColumn(
                    modifier = listModifier,
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.pageCount, key = { it }) { pageIndex ->
                        PdfPageCard(
                            handle = openHandle,
                            pageIndex = pageIndex,
                            zoom = zoom,
                            baseWidth = basePageWidth,
                            cache = pageCache
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPageCard(
    handle: SafePdfHandle,
    pageIndex: Int,
    zoom: Float,
    baseWidth: androidx.compose.ui.unit.Dp,
    cache: LruCache<Int, Bitmap>
) {
    var renderFailed by remember(pageIndex, handle) { mutableStateOf(false) }
    val bmp by produceState<Bitmap?>(initialValue = cache.get(pageIndex), pageIndex, handle) {
        cache.get(pageIndex)?.let {
            value = it
            return@produceState
        }
        val rendered = withContext(Dispatchers.IO) {
            handle.mutex.withLock {
                if (handle.closed) return@withLock null
                cache.get(pageIndex)?.let { return@withLock it }
                try {
                    handle.renderer.openPage(pageIndex).use { page ->
                        val targetWidth = 1240
                        val ratio = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val targetHeight = (targetWidth * ratio).toInt().coerceIn(400, 2100)
                        val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                        Canvas(bitmap).drawColor(AndroidColor.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        cache.put(pageIndex, bitmap)
                        bitmap
                    }
                } catch (_: Throwable) {
                    null
                }
            }
        }
        if (rendered == null && !handle.closed) {
            renderFailed = true
        }
        value = rendered
    }

    Surface(
        modifier = if (zoom > 1.05f) Modifier.width(baseWidth * zoom) else Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = Color.White,
        tonalElevation = 1.dp
    ) {
        val pageBmp = bmp
        if (pageBmp == null) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(260.dp),
                contentAlignment = Alignment.Center
            ) {
                if (renderFailed) {
                    Text(
                        text = "Page ${pageIndex + 1} could not be rendered.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(24.dp)
                            .semantics { contentDescription = "Loading page ${pageIndex + 1}" }
                    )
                }
            }
        } else {
            val ratio = pageBmp.width.toFloat() / pageBmp.height.coerceAtLeast(1).toFloat()
            Image(
                bitmap = pageBmp.asImageBitmap(),
                contentDescription = "PDF page ${pageIndex + 1}",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(ratio)
            )
        }
    }
}

@Composable
private fun ImageContentView(bitmap: Bitmap, title: String) {
    var scale by remember(bitmap) { mutableFloatStateOf(1f) }
    var offsetX by remember(bitmap) { mutableFloatStateOf(0f) }
    var offsetY by remember(bitmap) { mutableFloatStateOf(0f) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(
                onClick = {
                    if (scale > 1.1f) {
                        scale = 1f
                        offsetX = 0f
                        offsetY = 0f
                    } else {
                        scale = 2f
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(if (scale > 1.1f) "Reset zoom" else "Zoom 2x")
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .onSizeChanged { boxSize = it }
                .pointerInput(bitmap) {
                    detectTransformGestures { _, pan, zoomChange, _ ->
                        val nextScale = (scale * zoomChange).coerceIn(1f, 4f)
                        scale = nextScale
                        if (nextScale > 1f) {
                            val maxX = ((nextScale - 1f) * boxSize.width / 2f).coerceAtLeast(0f)
                            val maxY = ((nextScale - 1f) * boxSize.height / 2f).coerceAtLeast(0f)
                            offsetX = (offsetX + pan.x).coerceIn(-maxX, maxX)
                            offsetY = (offsetY + pan.y).coerceIn(-maxY, maxY)
                        } else {
                            offsetX = 0f
                            offsetY = 0f
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offsetX,
                        translationY = offsetY
                    )
            )
        }
    }
}

@Composable
private fun XlsxContentView(
    workbook: XlsxWorkbookData,
    studentSemester: String,
    onImportSlot: (day: Int, start: String, end: String, subject: String, teacher: String, room: String, type: String) -> Unit
) {
    if (workbook.sheets.isEmpty()) {
        EmptyOrErrorState(
            title = "Empty workbook",
            body = "No readable timetable sheets were found in this Excel file."
        )
        return
    }

    val defaultSheetIdx = remember(workbook, studentSemester) {
        val semDigit = Regex("\\d+").find(studentSemester)?.value
        if (semDigit != null) {
            workbook.sheets.indexOfFirst { it.name.contains(semDigit) }.takeIf { it >= 0 } ?: 0
        } else 0
    }
    val wbKey = remember(workbook) { workbook.sheets.joinToString("|") { it.name } }
    var selectedSheetIdx by rememberSaveable(wbKey) { mutableIntStateOf(defaultSheetIdx) }
    val sheet = workbook.sheets.getOrElse(selectedSheetIdx) { workbook.sheets.first() }
    var selectedDayIdx by rememberSaveable(sheet.name) { mutableIntStateOf(0) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader("Section / semester sheets (${workbook.sheets.size})")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                workbook.sheets.forEachIndexed { idx, item ->
                    val selected = idx == selectedSheetIdx
                    FilterChip(
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = selected,
                        onClick = { selectedSheetIdx = idx },
                        label = { Text(item.name) }
                    )
                }
            }
        }

        if (sheet.subtitle.isNotBlank()) {
            item {
                Text(
                    text = sheet.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (sheet.daySchedules.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    sheet.daySchedules.forEachIndexed { idx, d ->
                        val selected = idx == selectedDayIdx
                        FilterChip(
                            modifier = Modifier.heightIn(min = 48.dp),
                            selected = selected,
                            onClick = { selectedDayIdx = idx },
                            label = { Text(d.dayName.take(3)) }
                        )
                    }
                }
            }

            val daySchedule = sheet.daySchedules.getOrNull(selectedDayIdx) ?: sheet.daySchedules.first()
            val dayPrefix = daySchedule.dayName.trim().take(3)
            val dayNumber = (TimetableCodec.dayNames.indexOfFirst {
                it.startsWith(dayPrefix, ignoreCase = true)
            }.takeIf { it >= 0 } ?: 0) + 1

            items(daySchedule.entries) { entry ->
                val parsedRange = parseSheetTimeRange(entry.timeLabel)
                CleanSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "${entry.periodLabel} · ${entry.timeLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = entry.details,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (parsedRange != null) {
                            TappableIconButton(
                                onClick = {
                                    val firstLine = entry.details.lines().firstOrNull().orEmpty()
                                    val parts = firstLine.split(',').map { it.trim() }.filter { it.isNotBlank() }
                                    val subj = parts.firstOrNull().orEmpty().ifBlank { firstLine.take(40) }
                                    val teacher = parts.getOrNull(1).orEmpty()
                                    val room = parts.getOrNull(2).orEmpty()
                                    val type = when {
                                        firstLine.contains("TUT", ignoreCase = true) -> "Tutorial"
                                        firstLine.contains("PRAC", ignoreCase = true) || firstLine.contains("LAB", ignoreCase = true) -> "Practical"
                                        else -> "Theory"
                                    }
                                    onImportSlot(dayNumber, parsedRange.first, parsedRange.second, subj, teacher, room, type)
                                }
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Add to my timetable")
                            }
                        }
                    }
                }
            }
        } else {
            items(sheet.fallbackRows) { row ->
                CleanSurfaceCard(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                    Text(
                        text = row.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun ArticleContentView(
    article: ArticleDetail,
    images: List<Pair<String, Bitmap>>,
    onOpenImage: (String) -> Unit,
    onOpenAttachment: (String, String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val banner = images.firstOrNull()
        if (banner != null) {
            item {
                val bmp = banner.second
                val ratio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = article.title,
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(ratio.coerceIn(0.6f, 3f))
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(role = Role.Button, onClickLabel = "Open image full screen") { onOpenImage(banner.first) }
                )
            }
        }
        item {
            Text(
                text = article.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() }
            )
            if (article.dateText.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = article.dateText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        items(article.paragraphs) { para ->
            Text(
                text = para,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        val extraImages = images.drop(1)
        if (extraImages.isNotEmpty()) {
            item { SectionHeader("Photos") }
            itemsIndexed(extraImages, key = { idx, pair -> "img_${idx}_${pair.first}" }) { _, (imgUrl, bmp) ->
                val ratio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "${article.title} photo",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(ratio.coerceIn(0.7f, 2.6f))
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(role = Role.Button, onClickLabel = "Open image full screen") { onOpenImage(imgUrl) }
                )
            }
        }
        if (article.attachmentUrls.isNotEmpty()) {
            item { SectionHeader("Attachments") }
            items(article.attachmentUrls) { (label, url) ->
                CleanSurfaceCard(onClick = { onOpenAttachment(label, url) }) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

private fun detectKind(doc: InAppDocument): DocumentKind {
    if (doc.kind != DocumentKind.AUTO) return doc.kind
    val clean = doc.url.substringBefore('?').lowercase(Locale.US)
    return when {
        clean.endsWith(".pdf") -> DocumentKind.PDF
        clean.endsWith(".jpeg") || clean.endsWith(".jpg") ||
            clean.endsWith(".png") || clean.endsWith(".webp") -> DocumentKind.IMAGE
        clean.endsWith(".xlsx") -> DocumentKind.XLSX
        else -> DocumentKind.ARTICLE
    }
}

private suspend fun loadPdfPayload(
    context: Context,
    url: String,
    downloadBytes: suspend (String) -> ByteArray?
): ViewerPayload = withContext(Dispatchers.IO) {
    val bytes = try {
        downloadBytes(url)
    } catch (e: DocumentTooLargeException) {
        return@withContext ViewerPayload.Failed(
            "${e.message ?: "This PDF exceeds the in-app size limit."} Tap Open in Chrome tab or Web below to view or download it."
        )
    }
    if (bytes == null) {
        return@withContext ViewerPayload.Failed("Could not download this PDF notice. Check your internet connection.")
    }
    val head = String(bytes, 0, minOf(bytes.size, 1024), Charsets.ISO_8859_1)
    if (bytes.size < 4 || !head.contains("%PDF-")) {
        return@withContext ViewerPayload.Failed("The linked file is not a valid PDF document.")
    }
    val dir = ExportCache.dir(context)
    cleanOldViewerFiles(dir)
    val file = File(dir, "viewer_${url.hashCode()}.pdf")
    val wroteOk = runCatching {
        file.writeBytes(bytes)
        file.setLastModified(System.currentTimeMillis())
        true
    }.getOrDefault(false)
    if (!wroteOk) {
        return@withContext ViewerPayload.Failed("Could not save this PDF on your phone. Check free storage and try again.")
    }

    val pages = runCatching {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { it.pageCount }
        }
    }.getOrDefault(0)

    if (pages <= 0) {
        return@withContext ViewerPayload.Failed("This PDF file has no readable pages.")
    }

    val extracted = runCatching {
        PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly()).use { pd ->
            val stripper = PDFTextStripper().apply {
                sortByPosition = true
            }
            (1..pd.numberOfPages.coerceAtMost(80)).map { p ->
                stripper.startPage = p
                stripper.endPage = p
                stripper.getText(pd).trim()
            }
        }
    }.getOrElse { emptyList() }

    ViewerPayload.PdfReady(file = file, pageCount = pages, extractedText = extracted)
}

private suspend fun loadImagePayload(
    context: Context,
    url: String,
    downloadBytes: suspend (String) -> ByteArray?
): ViewerPayload = withContext(Dispatchers.IO) {
    val bytes = downloadBytes(url)
        ?: return@withContext ViewerPayload.Failed("Could not download this notice image.")
    val bitmap = decodeSampledBitmap(bytes, 1600, 1600)
        ?: return@withContext ViewerPayload.Failed("The downloaded image could not be decoded.")
    val dir = ExportCache.dir(context)
    cleanOldViewerFiles(dir)
    val ext = url.substringAfterLast('.', "jpg").substringBefore('?').lowercase(Locale.US)
        .let { if (it in setOf("jpg", "jpeg", "png", "webp")) it else "jpg" }
    val file = runCatching {
        File(dir, "viewer_${url.hashCode()}.$ext").apply { writeBytes(bytes) }
    }.getOrNull() ?: return@withContext ViewerPayload.Failed("Could not save this image on your phone. Check free storage and try again.")
    ViewerPayload.ImageReady(file = file, bitmap = bitmap)
}

private suspend fun loadXlsxPayload(
    url: String,
    downloadBytes: suspend (String) -> ByteArray?
): ViewerPayload = withContext(Dispatchers.IO) {
    val bytes = downloadBytes(url)
        ?: return@withContext ViewerPayload.Failed("Could not download this timetable spreadsheet.")
    val workbook = runCatching { XlsxWorkbookParser.parse(bytes) }.getOrNull()
        ?: return@withContext ViewerPayload.Failed("This spreadsheet could not be read.")
    if (workbook.sheets.isEmpty()) {
        return@withContext ViewerPayload.Failed("No sheets found inside this timetable file.")
    }
    ViewerPayload.XlsxReady(workbook, bytes)
}

private suspend fun loadArticleOrFallback(
    url: String,
    downloadBytes: suspend (String) -> ByteArray?,
    loadArticle: suspend (String) -> ArticleDetail
): ViewerPayload = withContext(Dispatchers.IO) {
    val detail = runCatching { loadArticle(url) }.getOrNull()
        ?: return@withContext ViewerPayload.Failed("Could not load this college page. Try opening it in your browser.")
    val urls = detail.imageUrls.ifEmpty {
        listOfNotNull(detail.imageUrl.takeIf { it.isNotBlank() })
    // Three pictures at 960 by 720 is about 2.8 MB each in memory, so the whole page stays near
    // 8 MB rather than the 21 MB four full-size photos would take on the phone this runs on.
    }.take(3)
    val bitmaps = urls.mapNotNull { imgUrl ->
        runCatching { downloadBytes(imgUrl) }.getOrNull()?.let { decodeSampledBitmap(it, 960, 720) }?.let { imgUrl to it }
    }
    ViewerPayload.ArticleReady(detail, bitmaps)
}

private fun decodeSampledBitmap(bytes: ByteArray, reqWidth: Int, reqHeight: Int): Bitmap? {
    return runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
        var inSample = 1
        while (opts.outHeight / inSample > reqHeight || opts.outWidth / inSample > reqWidth) {
            inSample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = inSample }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
    }.getOrNull()
}

private fun cleanOldViewerFiles(dir: File) {
    val files = dir.listFiles { f -> f.name.startsWith("viewer_") } ?: return
    val cutoff = System.currentTimeMillis() - 2L * 60L * 60L * 1000L
    if (files.size > 12) {
        files.sortedBy { it.lastModified() }
            .dropLast(10)
            .filter { it.lastModified() < cutoff }
            .forEach { it.delete() }
    }
}

private fun shareCurrentPayload(
    context: Context,
    document: InAppDocument,
    payload: ViewerPayload,
    onMessage: (String) -> Unit
) {
    runCatching {
        val file = when (payload) {
            is ViewerPayload.PdfReady -> payload.file
            is ViewerPayload.ImageReady -> payload.file
            else -> null
        }
        if (file != null && file.exists()) {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val mime = when {
                file.name.endsWith(".pdf", true) -> "application/pdf"
                file.name.endsWith(".png", true) -> "image/png"
                else -> "image/*"
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, document.title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share ${document.title}"))
        } else {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, document.title)
                putExtra(Intent.EXTRA_TEXT, "${document.title}\n${document.url}")
            }
            context.startActivity(Intent.createChooser(intent, "Share link"))
        }
    }.onFailure {
        onMessage("Could not open share dialog on this device.")
    }
}

private fun parseSheetTimeRange(raw: String): Pair<String, String>? =
    CourseTimetableEngine.parseTimeRange(raw)
