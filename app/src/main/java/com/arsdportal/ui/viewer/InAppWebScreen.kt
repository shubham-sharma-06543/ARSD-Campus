package com.arsdportal.ui.viewer

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.arsdportal.core.NetworkClient
import com.arsdportal.core.PortalHosts
import com.arsdportal.data.DocumentKind
import com.arsdportal.data.InAppDocument
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.components.openInCustomTabOrBrowser
import com.arsdportal.ui.components.TappableIconButton
import com.arsdportal.ui.theme.Spacing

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
    onMessage: (String) -> Unit,
    /**
     * The one back step this screen owns, handed to the shell so the gesture and the top bar's arrow
     * both call it. Null means there is no page to go back to, and the shell leaves the portal.
     */
    onBackStep: ((() -> Boolean)?) -> Unit = {}
) {
    val context = LocalContext.current
    val toolbarColor = MaterialTheme.colorScheme.surface.toArgb()
    var progress by remember(initialUrl) { mutableIntStateOf(0) }
    var currentUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
    var canGoBack by remember(initialUrl) { mutableStateOf(false) }
    var loadError by remember(initialUrl) { mutableStateOf<String?>(null) }
    var webViewRef by remember(initialUrl) { mutableStateOf<WebView?>(null) }

    // One back rule for this screen. It used to have three: a handler of its own that stepped back a
    // page, a shell arrow that left the portal, and an in-page arrow labelled "Back" while the top
    // bar's said "Navigate back". Now the shell's arrow and the gesture call this one step, and when
    // there is no history the step reports false and the shell leaves the portal.
    SideEffect {
        onBackStep(if (canGoBack) ({ webViewRef?.goBack(); true }) else null)
    }
    DisposableEffect(Unit) {
        onDispose { onBackStep(null) }
    }

    DisposableEffect(initialUrl) {
        onDispose {
            runCatching {
                webViewRef?.stopLoading()
                webViewRef?.removeAllViews()
                webViewRef?.destroy()
            }
            webViewRef = null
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
            // The button opens whichever browser the phone is set to use, so it does not name
            // one. Naming Chrome was a promise the app cannot keep.
            TextButton(onClick = { openInCustomTabOrBrowser(context, currentUrl, toolbarColor, onMessage) }) {
                Text("Open in browser")
            }
        }
        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.fillMaxWidth()
            )
        }
        SubtleDivider()

        // The view is only ever pointed at the college's own sites. Anything else is offered to
        // the phone's browser instead, which is the student's own choice of browser and settings.
        if (!initialUrl.startsWith("https://", ignoreCase = true) || !PortalHosts.isAllowed(initialUrl)) {
            Column(Modifier.fillMaxWidth()) {
                // The action belongs to the empty state, as it does on every other screen: drawn
                // beside it, it was the one empty state in the app with its button outside.
                EmptyOrErrorState(
                    title = "This page was not opened here",
                    body = "This page is not on the college's own secure site, so it was not opened here.",
                    actionLabel = "Open in your browser",
                    onAction = { openInCustomTabOrBrowser(context, initialUrl, toolbarColor, onMessage) }
                )
            }
            return
        }

        if (loadError != null) {
            Column(Modifier.fillMaxWidth()) {
                EmptyOrErrorState(
                    title = "Could not load page",
                    body = loadError ?: "Check your internet connection and try again.",
                    actionLabel = "Retry",
                    onAction = {
                        loadError = null
                        val existing = webViewRef
                        if (existing != null) existing.reload() else webViewRef = null
                    }
                )
                // A second way out, under the retry: the shared state carries one action, and this
                // page offers two, so the second stays where it is.
                TextButton(
                    onClick = { openInCustomTabOrBrowser(context, currentUrl, toolbarColor, onMessage) },
                    modifier = Modifier.padding(horizontal = Spacing.screen)
                ) {
                    Text("Open in your browser")
                }
            }
        }

        if (loadError == null) AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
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

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = newProgress
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        /**
                         * A server redirect never passes through shouldOverrideUrlLoading, so
                         * checking only the first URL let an https page walk the WebView onto
                         * an unencrypted address. Every page that actually loads is checked here
                         * instead, before it is left on screen.
                         */
                        private fun guardLoadedUrl(view: WebView?, url: String?): Boolean {
                            if (url.isNullOrBlank()) return true
                            if (url.equals("about:blank", ignoreCase = true)) return true
                            if (!url.startsWith("https://", ignoreCase = true)) {
                                view?.stopLoading()
                                onMessage("Stopped: the page tried to open an unsafe address.")
                                loadError = "That page tried to open an unsafe address, so it was stopped."
                                return false
                            }
                            // Off the college's own sites the view does not go, however it got
                            // there. A redirect is the way round a link check, so the page that
                            // actually loaded is the one checked.
                            if (!PortalHosts.isAllowed(url)) {
                                view?.stopLoading()
                                onMessage("That page is outside the college's site, so it was not opened here.")
                                loadError = "That page is outside the college's own site. Open it in your browser to view it."
                                return false
                            }
                            return true
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            if (!guardLoadedUrl(view, url)) return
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
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                return true
                            }
                            if (scheme != "https") {
                                onMessage("That link led to an unsafe page, so it was not opened.")
                                return true
                            }
                            if (!PortalHosts.isAllowed(urlStr)) {
                                // Not blocked: handed to the browser, where the student's own
                                // settings and address bar apply.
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
                                loadError = plainPageError(error?.description?.toString())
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
                                loadError = plainPageError(description)
                            }
                        }
                    }
                    loadUrl(initialUrl)
                    webViewRef = this
                }
            }
        )
    }
}

private fun seedPortalCookies(cm: CookieManager, serialized: String) {
    NetworkClient.parseSerializedCookies(serialized).forEach { (name, value, domain) ->
        if (PortalHosts.isCollegeCookieDomain(domain)) {
            val host = domain.trim().trimStart('.')
            cm.setCookie("https://$host", "$name=$value; Path=/; Secure")
        }
    }
    cm.flush()
}

/**
 * What a student is told when a page does not load. The WebView's own text names a network error
 * code, which is for a log, not for a person.
 */
private fun plainPageError(raw: String?): String {
    if (raw.isNullOrBlank()) return "The page could not be reached. Check your connection and try again."
    android.util.Log.w("InAppWeb", "page load failed: $raw")
    val code = raw.uppercase()
    return when {
        code.contains("ERR_INTERNET_DISCONNECTED") || code.contains("ERR_NETWORK_CHANGED") ->
            "You are offline. Connect to the internet and try again."
        code.contains("ERR_NAME_NOT_RESOLVED") || code.contains("ERR_NAME_RESOLUTION") ->
            "That address could not be found. Check your connection and try again."
        code.contains("ERR_CONNECTION_REFUSED") || code.contains("ERR_CONNECTION_RESET") ||
            code.contains("ERR_CONNECTION_CLOSED") ->
            "The college site refused the connection. Try again in a moment."
        code.contains("ERR_TIMED_OUT") ->
            "The page took too long to answer. Try again."
        else -> "The page could not be reached. Check your connection and try again."
    }
}
