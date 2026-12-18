package com.arsdportal.ui.viewer

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.arsdportal.core.NetworkClient
import com.arsdportal.core.RequestPolicy
import com.arsdportal.data.DocumentKind
import com.arsdportal.data.InAppDocument
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.components.openInCustomTabOrBrowser
import com.arsdportal.ui.components.TappableIconButton

/**
 * Sandboxed HTTPS-only in-app portal view for interactive forms (fee payment,
 * password change, basic details, DU Samarth / Results) so students stay inside the app.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppWebScreen(
    title: String,
    initialUrl: String,
    portalCookies: String = "",
    authenticatedPortal: Boolean = false,
    onOpenDocument: (InAppDocument) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val toolbarColor = MaterialTheme.colorScheme.surface.toArgb()
    var progress by remember(initialUrl) { mutableIntStateOf(0) }
    var currentUrl by rememberSaveable(initialUrl) { mutableStateOf(initialUrl) }
    var canGoBack by remember(initialUrl) { mutableStateOf(false) }
    var loadError by remember(initialUrl) { mutableStateOf<String?>(null) }
    var webViewFailed by remember(initialUrl) { mutableStateOf(false) }
    var webViewRef by remember(initialUrl) { mutableStateOf<WebView?>(null) }

    BackHandler(enabled = canGoBack) {
        loadError = null
        webViewRef?.goBack()
    }

    DisposableEffect(initialUrl) {
        onDispose {
            val w = webViewRef
            webViewRef = null
            if (w != null) {
                runCatching {
                    w.stopLoading()
                    (w.parent as? ViewGroup)?.removeView(w)
                    w.removeAllViews()
                    w.destroy()
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (canGoBack) {
                TappableIconButton(onClick = {
                    loadError = null
                    webViewRef?.goBack()
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back inside page")
                }
            }
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                val host = runCatching { Uri.parse(currentUrl).host.orEmpty() }.getOrDefault("")
                Text(
                    text = host.ifBlank { "Official Portal" },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (progress in 1..99) "Loading ($progress%)..." else title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TappableIconButton(onClick = {
                loadError = null
                webViewRef?.reload()
            }) {
                Icon(Icons.Filled.Refresh, contentDescription = "Reload page")
            }
            TextButton(
                onClick = { openInCustomTabOrBrowser(context, currentUrl, toolbarColor, onMessage) },
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Chrome", maxLines = 1, softWrap = false)
            }
        }
        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.fillMaxWidth()
            )
        }
        SubtleDivider()

        if (!RequestPolicy.isCollegeOrUniversityUrl(initialUrl)) {
            EmptyOrErrorState(
                title = "That page was not opened",
                body = "ARSD Campus opens only official ARSD College and University of Delhi pages inside the portal viewer."
            )
            return
        }

        Box(modifier = Modifier.fillMaxSize()) {
            if (!webViewFailed) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        val created = runCatching { WebView(ctx) }.getOrNull()
                        if (created == null) {
                            webViewFailed = true
                            loadError = "Android System WebView is unavailable on this phone. Open this page in your browser instead."
                            return@AndroidView android.view.View(ctx)
                        }
                        created.apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW

                            val cm = CookieManager.getInstance()
                            cm.setAcceptCookie(true)
                            cm.setAcceptThirdPartyCookies(this, false)
                            if (authenticatedPortal && portalCookies.isNotBlank()) {
                                seedPortalCookies(cm, portalCookies)
                            }

                            setDownloadListener { downloadUrl, _, contentDisposition, mimeType, _ ->
                                val cleanUrl = downloadUrl?.trim().orEmpty()
                                val guessedName = URLUtil.guessFileName(cleanUrl, contentDisposition, mimeType)
                                val isPdf = mimeType.equals("application/pdf", ignoreCase = true) ||
                                    guessedName.endsWith(".pdf", ignoreCase = true)
                                if (isPdf && RequestPolicy.isCollegeOrUniversityUrl(cleanUrl)) {
                                    onOpenDocument(
                                        InAppDocument(
                                            title = guessedName.substringBeforeLast('.').ifBlank { title },
                                            url = cleanUrl,
                                            kind = DocumentKind.PDF
                                        )
                                    )
                                } else if (cleanUrl.startsWith("https://", ignoreCase = true)) {
                                    openInCustomTabOrBrowser(context, cleanUrl, toolbarColor, onMessage)
                                } else {
                                    onMessage("Blocked an unencrypted download link.")
                                }
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                private fun guardLoadedUrl(view: WebView?, url: String?): Boolean {
                                    if (url.isNullOrBlank() || url.equals("about:blank", ignoreCase = true)) return true
                                    if (RequestPolicy.isCollegeOrUniversityUrl(url)) return true
                                    view?.stopLoading()
                                    onMessage("Blocked an outside or unencrypted page inside the portal viewer.")
                                    loadError = "Only official ARSD College and University of Delhi pages can load inside this viewer."
                                    return false
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    if (!guardLoadedUrl(view, url)) return
                                    loadError = null
                                    if (!url.isNullOrBlank()) {
                                        currentUrl = url
                                        val pathLower = url.substringBefore('?').lowercase()
                                        when {
                                            pathLower.endsWith(".pdf") -> {
                                                view?.stopLoading()
                                                onOpenDocument(InAppDocument(title = title, url = url, kind = DocumentKind.PDF))
                                                return
                                            }
                                            pathLower.endsWith(".xlsx") -> {
                                                view?.stopLoading()
                                                onOpenDocument(InAppDocument(title = title, url = url, kind = DocumentKind.XLSX))
                                                return
                                            }
                                            pathLower.endsWith(".jpg") || pathLower.endsWith(".jpeg") || pathLower.endsWith(".png") -> {
                                                view?.stopLoading()
                                                onOpenDocument(InAppDocument(title = title, url = url, kind = DocumentKind.IMAGE))
                                                return
                                            }
                                        }
                                    }
                                    canGoBack = view?.canGoBack() == true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    if (!guardLoadedUrl(view, url)) return
                                    if (!url.isNullOrBlank()) currentUrl = url
                                    canGoBack = view?.canGoBack() == true
                                    if (loadError == null) progress = 100
                                }

                                private fun handleUrl(urlStr: String): Boolean {
                                    val uri = runCatching { Uri.parse(urlStr) }.getOrNull() ?: return false
                                    val scheme = uri.scheme?.lowercase().orEmpty()
                                    if (scheme == "tel" || scheme == "mailto") {
                                        val action = if (scheme == "tel") Intent.ACTION_DIAL else Intent.ACTION_SENDTO
                                        runCatching { context.startActivity(Intent(action, uri)) }.onFailure {
                                            onMessage("No compatible app found to open this link.")
                                        }
                                        return true
                                    }
                                    if (scheme != "https") {
                                        onMessage(
                                            if (scheme == "http") "That link led to an unsecured page, so it was not opened."
                                            else "This link cannot be opened inside the portal viewer."
                                        )
                                        return true
                                    }
                                    if (!RequestPolicy.isCollegeOrUniversityUrl(urlStr)) {
                                        openInCustomTabOrBrowser(context, urlStr, toolbarColor, onMessage)
                                        return true
                                    }
                                    val pathLower = urlStr.substringBefore('?').lowercase()
                                    when {
                                        pathLower.endsWith(".pdf") -> {
                                            onOpenDocument(InAppDocument(title = title, url = urlStr, kind = DocumentKind.PDF))
                                            return true
                                        }
                                        pathLower.endsWith(".xlsx") -> {
                                            onOpenDocument(InAppDocument(title = title, url = urlStr, kind = DocumentKind.XLSX))
                                            return true
                                        }
                                        pathLower.endsWith(".jpg") || pathLower.endsWith(".jpeg") || pathLower.endsWith(".png") -> {
                                            onOpenDocument(InAppDocument(title = title, url = urlStr, kind = DocumentKind.IMAGE))
                                            return true
                                        }
                                    }
                                    return false
                                }

                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    val urlStr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                                        request?.url?.toString().orEmpty()
                                    } else ""
                                    return if (urlStr.isNotBlank()) handleUrl(urlStr) else false
                                }

                                @Deprecated("Required for API 21-23 WebView compatibility")
                                @Suppress("OVERRIDE_DEPRECATION")
                                override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                                    return if (!url.isNullOrBlank()) handleUrl(url) else false
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: android.webkit.WebResourceError?
                                ) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && request?.isForMainFrame == true) {
                                        loadError = error?.description?.toString()
                                            ?.takeIf { it.isNotBlank() }
                                            ?: "Portal page could not be reached."
                                    }
                                }

                                @Deprecated("Required for API 21-22 WebView compatibility")
                                @Suppress("OVERRIDE_DEPRECATION")
                                override fun onReceivedError(
                                    view: WebView?,
                                    errorCode: Int,
                                    description: String?,
                                    failingUrl: String?
                                ) {
                                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
                                        loadError = description?.takeIf { it.isNotBlank() }
                                            ?: "Portal page could not be reached."
                                    }
                                }
                            }
                            val startUrl = if (RequestPolicy.isCollegeOrUniversityUrl(currentUrl)) currentUrl else initialUrl
                            loadUrl(startUrl)
                            webViewRef = this
                        }
                    }
                )
            }

            if (loadError != null) {
                androidx.compose.material3.Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        EmptyOrErrorState(
                            title = "Could not load page",
                            body = loadError ?: "Check your internet connection and try again.",
                            actionLabel = "Retry",
                            onAction = {
                                loadError = null
                                webViewRef?.reload()
                            }
                        )
                        TextButton(
                            onClick = { openInCustomTabOrBrowser(context, currentUrl, toolbarColor, onMessage) },
                            modifier = Modifier
                                .padding(horizontal = 24.dp)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Open in Chrome tab")
                        }
                    }
                }
            }
        }
    }
}

private fun seedPortalCookies(cm: CookieManager, serialized: String) {
    NetworkClient.parseSerializedCookies(serialized).forEach { (name, value, domain) ->
        if (domain.endsWith("arsdcollege.in", ignoreCase = true)) {
            cm.setCookie("https://$domain", "$name=$value; Path=/; Secure")
        }
    }
    cm.flush()
}
