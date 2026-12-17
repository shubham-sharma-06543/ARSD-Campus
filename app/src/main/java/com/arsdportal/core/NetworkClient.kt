package com.arsdportal.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.Charset
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.zip.GZIPInputStream

class LoginFailedException(message: String) : Exception(message)
class SessionExpiredException : Exception("Session expired")
class PortalUnavailableException(
    message: String,
    val httpCode: Int = 0,
    val finalUrl: String = ""
) : Exception(message)
class NetworkUnavailableException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * The college site's certificate could not be trusted: expired, issued for another name, or from
 * a chain the phone does not know. It is its own state, because it is neither being offline nor a
 * wrong password, and it is the one failure that must never be worked around with a plain request
 * for anything that carries a secret.
 */
class CertificateProblemException(
    message: String,
    cause: Throwable? = null,
    val transparency: Boolean = false
) : Exception(message, cause)

/**
 * True when [failure] is a certificate transparency verdict rather than any other TLS failure.
 *
 * The phone's own TLS stack reports a CT failure as a certificate exception whose message begins
 * "Certificate chain does not conform to required transparency policy", and the handshake wraps
 * that in an SSL handshake exception. So the two can be told apart, but only by walking the cause
 * chain and reading that message: CT has no exception type of its own, and a TLS stack other than
 * the phone's own may word it differently. When nothing in the chain says so, this answers false
 * and the failure is reported as a general certificate problem, which is the safe way round.
 */
fun isCertificateTransparencyFailure(failure: Throwable?): Boolean {
    var current = failure
    var depth = 0
    while (current != null && depth < 8) {
        val message = current.message.orEmpty()
        if (message.contains("transparency", ignoreCase = true) &&
            (message.contains("policy", ignoreCase = true) || message.contains("conform", ignoreCase = true))
        ) {
            return true
        }
        current = current.cause
        depth++
    }
    return false
}

/**
 * The student pressed Cancel. A blocking HttpURLConnection cannot be interrupted by
 * cancelling the coroutine, so the client carries a flag that is checked between
 * requests and after the response headers arrive, and the request gives up there.
 */
class RequestCancelledException : Exception("Request cancelled")
class DocumentTooLargeException(val maxBytes: Int, message: String) : IOException(message)
private class TransientGatewayException(val code: Int, val url: String) : IOException("Temporary HTTP $code")

data class HttpResponse(
    val code: Int,
    val finalUrl: String,
    val body: String
)

data class CookieEntry(
    val name: String,
    val value: String,
    val domain: String,
    val expiresAtMillis: Long
) {
    fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean =
        expiresAtMillis in 1 until nowMillis
}

/**
 * HTTPS-only HTTP client with host-scoped cookie handling, strict timeouts,
 * HTTP error detection, and bounded response reading.
 */
class NetworkClient(
    private val approvedCookieHosts: Set<String> = DEFAULT_PORTAL_HOSTS
) {

    private val cookieJar = LinkedHashMap<String, CookieEntry>()

    @Volatile
    private var cancelRequested = false

    /** Called before a user initiated operation so an earlier cancel does not leak into it. */
    fun beginOperation() {
        cancelRequested = false
    }

    /** Called when the student cancels: the request in flight stops at its next check. */
    fun cancelOperation() {
        cancelRequested = true
    }

    private fun ensureNotCancelled() {
        if (cancelRequested) throw RequestCancelledException()
    }

    /** One TLS verdict, said the same way whichever request met it. */
    private fun certificateProblem(failure: Throwable): CertificateProblemException =
        CertificateProblemException(
            "The college site's certificate has a problem.",
            failure,
            isCertificateTransparencyFailure(failure)
        )

    @Synchronized
    fun clearCookies() {
        cookieJar.clear()
    }

    @Synchronized
    fun hasSessionCookie(): Boolean {
        purgeExpired()
        return cookieJar.values.any { it.name.contains("ASP.NET_SessionId", ignoreCase = true) }
    }

    @Synchronized
    fun serializeCookies(): String {
        purgeExpired()
        return cookieJar.values.joinToString(";") {
            "${enc(it.name)}=${enc(it.value)}|${it.domain}|${it.expiresAtMillis}"
        }
    }

    @Synchronized
    fun restoreCookies(raw: String) {
        cookieJar.clear()
        if (raw.isBlank()) return
        val now = System.currentTimeMillis()
        raw.split(';').forEach { part ->
            val trimmed = part.trim()
            if (trimmed.isEmpty()) return@forEach
            val nv = trimmed.substringBefore('|')
            val nameRaw = nv.substringBefore('=').trim()
            val valueRaw = nv.substringAfter('=', "").trim()
            val name = runCatching { URLDecoder.decode(nameRaw, "UTF-8") }.getOrDefault(nameRaw)
            val value = runCatching { URLDecoder.decode(valueRaw, "UTF-8") }.getOrDefault(valueRaw)
            val meta = trimmed.substringAfter('|', "")
            val domain = meta.substringBefore('|', "arsdcollege.in").lowercase(Locale.US)
            val exp = meta.substringAfter('|', "0").toLongOrNull() ?: 0L
            if (name.isNotBlank() && isApprovedHost(domain) && (exp == 0L || exp > now)) {
                cookieJar[cookieKey(domain, name)] = CookieEntry(name, value, domain, exp)
            }
        }
    }

    private fun sleepCancellable(totalMs: Long) {
        var remaining = totalMs
        while (remaining > 0L) {
            ensureNotCancelled()
            val slice = remaining.coerceAtMost(50L)
            Thread.sleep(slice)
            remaining -= slice
        }
        ensureNotCancelled()
    }

    /**
     * [hostGuard] is the caller's own allowlist, applied to the address and to every redirect hop
     * after it. The date sheet path passes one so that a page or a redirect cannot move the read to
     * a host the caller never agreed to. Left null, the client behaves as before.
     */
    fun get(
        url: String,
        referer: String? = null,
        retries: Int = 2,
        hostGuard: ((String) -> Boolean)? = null
    ): HttpResponse {
        requireHttps(url)
        requireAllowed(url, hostGuard)
        // While the portal is down the app stops asking for a couple of minutes rather than
        // adding its retries to everyone else's.
        // Only the college's own hosts are counted: this client also reads GitHub, and three
        // failed GitHub reads must not tell a student the college portal is unavailable.
        val countsForBreaker = isCollegeHost(RequestPolicy.hostOf(url).orEmpty())
        if (countsForBreaker && !PortalBreaker.mayTry()) {
            throw PortalUnavailableException(PlainLanguage.portalUnavailable(503), 503, url)
        }
        var lastErr: IOException? = null
        for (attempt in 0..retries) {
            try {
                val response = executeRequest("GET", url, null, referer, forceClose = attempt > 0, hostGuard = hostGuard)
                if (countsForBreaker) PortalBreaker.recordSuccess()
                return response
            } catch (e: javax.net.ssl.SSLException) {
                throw certificateProblem(e)
            } catch (e: java.security.cert.CertificateException) {
                throw certificateProblem(e)
            } catch (e: IOException) {
                lastErr = e
                if (attempt < retries) {
                    sleepCancellable(400L * (attempt + 1))
                }
            }
        }
        // One logical request that ran out of retries is one failure, not one per attempt.
        if (countsForBreaker) PortalBreaker.recordFailure()
        if (lastErr is TransientGatewayException) {
            throw PortalUnavailableException(PlainLanguage.portalUnavailable(lastErr.code), lastErr.code, lastErr.url)
        }
        throw NetworkUnavailableException(PlainLanguage.NO_CONNECTION, lastErr)
    }

    fun postForm(
        url: String,
        params: List<Pair<String, String>>,
        referer: String,
        retries: Int = 1,
        hostGuard: ((String) -> Boolean)? = null
    ): HttpResponse {
        requireHttps(url)
        // The same allowlist get() takes, applied to the address and to every redirect hop: a
        // form post is where the student's details are, so a hop off the college's hosts has to
        // be stopped here and not only where the address was built.
        requireAllowed(url, hostGuard)
        // The body holds the student's password. It is only ever written to the college's own
        // hosts, whatever address the form on the page happened to name.
        if (!RequestPolicy.maySendCredentialsTo(url)) {
            throw PortalUnavailableException("Blocked: your details would have been sent to another site.")
        }
        // A sign-in is the student asking again, so it is not held back by the pause; it only
        // does not add to it either way.
        val encoded = params.joinToString("&") { enc(it.first) + "=" + enc(it.second) }
        var lastErr: IOException? = null
        for (attempt in 0..retries) {
            try {
                return executeRequest(
                    "POST", url, encoded, referer,
                    forceClose = attempt > 0, hostGuard = hostGuard
                )
            } catch (e: javax.net.ssl.SSLException) {
                throw certificateProblem(e)
            } catch (e: TransientGatewayException) {
                lastErr = e
                if (attempt < retries) {
                    sleepCancellable(450L * (attempt + 1))
                }
            } catch (e: java.net.ConnectException) {
                lastErr = e
                if (attempt < retries) {
                    sleepCancellable(450L * (attempt + 1))
                }
            } catch (e: IOException) {
                // Avoid re-submitting POST forms on read timeouts or mid-stream failures.
                lastErr = e
                break
            }
        }
        if (lastErr is TransientGatewayException) {
            throw PortalUnavailableException(PlainLanguage.portalUnavailable(lastErr.code), lastErr.code, lastErr.url)
        }
        throw NetworkUnavailableException(PlainLanguage.NO_CONNECTION, lastErr)
    }


    private fun isCollegeHost(host: String): Boolean =
        host == "arsdcollege.ac.in" || host.endsWith(".arsdcollege.ac.in") ||
            host == "arsdcollege.in" || host.endsWith(".arsdcollege.in") ||
            host == "du.ac.in" || host.endsWith(".du.ac.in")

    fun getBytes(
        url: String,
        maxBytes: Int,
        readTimeoutMs: Int = 45_000,
        retries: Int = 2,
        hostGuard: ((String) -> Boolean)? = null
    ): ByteArray? {
        requireHttps(url)
        requireAllowed(url, hostGuard)
        val countsForBreaker = isCollegeHost(RequestPolicy.hostOf(url).orEmpty())
        if (countsForBreaker && !PortalBreaker.mayTry()) return null
        for (attempt in 0..retries) {
            ensureNotCancelled()
            val result = runCatching {
                downloadBytesAttempt(url, maxBytes, readTimeoutMs, forceClose = attempt > 0, hostGuard = hostGuard)
            }
            val bytes = result.getOrNull()
            if (bytes != null) {
                if (countsForBreaker) PortalBreaker.recordSuccess()
                return bytes
            }
            val err = result.exceptionOrNull()
            if (err is RequestCancelledException || err is DocumentTooLargeException) throw err
            // A certificate the phone will not accept will not improve on a second try, and the
            // student has to be told which failure it was. It is raised here rather than turned
            // into the null that every caller reads as "there is no such file".
            val tlsFailure = err as? javax.net.ssl.SSLException
                ?: err as? java.security.cert.CertificateException
            if (tlsFailure != null) throw certificateProblem(tlsFailure)
            // Don't waste retries on permanent 404/403 HTTP client errors.
            if (err is PortalUnavailableException && err.httpCode in 400..499 && err.httpCode != 429) {
                return null
            }
            if (attempt < retries) {
                sleepCancellable(450L * (attempt + 1))
            }
        }
        if (countsForBreaker) PortalBreaker.recordFailure()
        return null
    }

    private fun downloadBytesAttempt(
        url: String,
        maxBytes: Int,
        readTimeoutMs: Int,
        forceClose: Boolean,
        hostGuard: ((String) -> Boolean)? = null
    ): ByteArray? {
        var currentUrl = url
        for (hop in 0..4) {
            ensureNotCancelled()
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = readTimeoutMs
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept-Encoding", "gzip")
                if (forceClose) setRequestProperty("Connection", "close")
            }
            try {
                val code = conn.responseCode
                ensureNotCancelled()
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location") ?: return null
                    currentUrl = resolveHttpsRedirect(currentUrl, loc) ?: return null
                    // Every hop is checked, not just the first: a redirect is the easiest way to
                    // move a read onto a host the caller never allowed.
                    if (hostGuard != null && !hostGuard(currentUrl)) return null
                    continue
                }
                if (code == 429 || code in 502..504) {
                    throw TransientGatewayException(code, currentUrl)
                }
                if (code !in 200..299) {
                    throw PortalUnavailableException(PlainLanguage.portalUnavailable(code), code, currentUrl)
                }
                val contentLen = conn.getHeaderField("Content-Length")?.trim()?.toLongOrNull() ?: -1L
                if (contentLen > maxBytes) {
                    val mb = maxBytes / (1024 * 1024)
                    throw DocumentTooLargeException(
                        maxBytes,
                        "This document is larger than the $mb MB in-app viewer limit."
                    )
                }
                val rawStream = conn.inputStream
                val stream = if (conn.contentEncoding?.contains("gzip", ignoreCase = true) == true) {
                    GZIPInputStream(rawStream)
                } else rawStream
                val out = ByteArrayOutputStream()
                stream.use { input ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        ensureNotCancelled()
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        if (out.size() > maxBytes) {
                            val mb = maxBytes / (1024 * 1024)
                            throw DocumentTooLargeException(
                                maxBytes,
                                "This document is larger than the $mb MB in-app viewer limit."
                            )
                        }
                    }
                }
                return out.toByteArray()
            } finally {
                conn.disconnect()
            }
        }
        return null
    }

    private fun executeRequest(
        method: String,
        url: String,
        formBody: String?,
        referer: String?,
        forceClose: Boolean = false,
        hostGuard: ((String) -> Boolean)? = null
    ): HttpResponse {
        var currentUrl = url
        var currentMethod = method
        var currentBody = formBody
        val initialHost = runCatching { URL(url).host.lowercase(Locale.US) }.getOrDefault("")

        for (hop in 0..5) {
            ensureNotCancelled()
            requireHttps(currentUrl)
            val parsedUrl = URL(currentUrl)
            val host = parsedUrl.host.lowercase(Locale.US)
            val conn = (parsedUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = currentMethod
                connectTimeout = 15_000
                readTimeout = if (currentMethod == "POST") 30_000 else 25_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "text/html,application/xhtml+xml")
                setRequestProperty("Accept-Encoding", "gzip")
                if (forceClose) setRequestProperty("Connection", "close")
                if (referer != null && host == initialHost) setRequestProperty("Referer", referer)
                if (isApprovedHost(host)) {
                    val hdr = cookieHeaderFor(host)
                    if (hdr.isNotEmpty()) setRequestProperty("Cookie", hdr)
                }
                if (currentMethod == "POST" && currentBody != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                    setRequestProperty("Origin", "https://$host")
                }
            }
            try {
                if (currentMethod == "POST" && currentBody != null) {
                    OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(currentBody) }
                }
                val code = conn.responseCode
                ensureNotCancelled()
                if (isApprovedHost(host)) {
                    storeCookies(conn, host)
                }
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location")
                        ?: throw PortalUnavailableException("Portal redirect had no destination.", code, currentUrl)
                    val next = resolveHttpsRedirect(currentUrl, loc)
                        ?: throw PortalUnavailableException(
                "The college's page tried to send the app to an insecure address, so it was stopped.",
                code,
                currentUrl
            )
                    // A caller's allowlist applies to every hop too: a redirect must not move a
                    // read onto a host that caller never agreed to.
                    if (hostGuard != null && !hostGuard(next)) {
                        throw PortalUnavailableException(
                            "The page tried to send the app to another site, so it was stopped.",
                            code,
                            currentUrl
                        )
                    }
                    // A 307 or a 308 keeps the method and the body, so a redirect to another host
                    // would post the password there. That hop is refused, not followed.
                    if (!RequestPolicy.mayFollowRedirect(url, next, currentBody != null)) {
                        throw PortalUnavailableException(
                            "Blocked a redirect that would have sent your details to another site.",
                            code,
                            currentUrl
                        )
                    }
                    currentUrl = next
                    if (code == 301 || code == 302 || code == 303) {
                        currentMethod = "GET"
                        currentBody = null
                    }
                    continue
                }
                if (code == 429 || code in 502..504) {
                    throw TransientGatewayException(code, currentUrl)
                }
                if (code >= 400) {
                    throw PortalUnavailableException(PlainLanguage.portalUnavailable(code), code, currentUrl)
                }
                val rawStream: InputStream? = conn.inputStream
                val decodedStream = if (
                    rawStream != null &&
                    conn.contentEncoding?.contains("gzip", ignoreCase = true) == true
                ) {
                    GZIPInputStream(rawStream)
                } else {
                    rawStream
                }
                val charset = parseCharset(conn.contentType)
                val body = decodedStream?.use { readBoundedText(it, charset, MAX_HTML_BYTES) } ?: ""
                return HttpResponse(code, currentUrl, body)
            } finally {
                conn.disconnect()
            }
        }
        throw PortalUnavailableException("Too many redirects from server.")
    }

    @Synchronized
    private fun cookieHeaderFor(host: String): String {
        purgeExpired()
        return cookieJar.values
            .filter { host == it.domain || host.endsWith("." + it.domain) || it.domain == "arsdcollege.in" && host == "www.arsdcollege.in" || it.domain == "www.arsdcollege.in" && host == "arsdcollege.in" }
            .joinToString("; ") { "${it.name}=${it.value}" }
    }

    @Synchronized
    private fun storeCookies(conn: HttpURLConnection, host: String) {
        val headers = conn.headerFields ?: return
        for ((key, values) in headers) {
            if (key == null || !key.equals("Set-Cookie", ignoreCase = true) || values == null) continue
            for (raw in values) {
                val parts = raw.split(';')
                val first = parts.firstOrNull() ?: continue
                val name = first.substringBefore('=').trim()
                val value = first.substringAfter('=', "").trim()
                if (name.isBlank()) continue
                var domain = host
                var expires = 0L
                for (attr in parts.drop(1)) {
                    val k = attr.substringBefore('=').trim().lowercase(Locale.US)
                    val v = attr.substringAfter('=', "").trim()
                    when (k) {
                        "domain" -> if (v.isNotBlank()) domain = v.trimStart('.').lowercase(Locale.US)
                        "max-age" -> v.toLongOrNull()?.let { sec ->
                            val now = System.currentTimeMillis()
                            expires = when {
                                sec <= 0 -> 1L
                                sec >= 315_360_000L -> 0L // 10+ years -> avoid overflow
                                else -> now + sec * 1000L
                            }
                        }
                        "expires" -> parseHttpDate(v)?.let { expires = it }
                    }
                }
                if (!isApprovedHost(domain)) continue
                val ck = cookieKey(domain, name)
                if (expires in 1 until System.currentTimeMillis()) {
                    cookieJar.remove(ck)
                } else {
                    cookieJar[ck] = CookieEntry(name, value, domain, expires)
                }
            }
        }
    }

    private fun purgeExpired() {
        val now = System.currentTimeMillis()
        val it = cookieJar.entries.iterator()
        while (it.hasNext()) {
            if (it.next().value.isExpired(now)) it.remove()
        }
    }

    private fun isApprovedHost(host: String): Boolean {
        val h = host.lowercase(Locale.US)
        return approvedCookieHosts.any { h == it || h.endsWith(".$it") }
    }

    private fun cookieKey(domain: String, name: String): String = "$domain|$name"

    private fun requireAllowed(url: String, hostGuard: ((String) -> Boolean)?) {
        if (hostGuard != null && !hostGuard(url)) {
            throw PortalUnavailableException(
                "The app stopped a request to a site it does not read from. Try again, and if it keeps happening, sign in again."
            )
        }
    }

    private fun requireHttps(url: String) {
        if (!url.startsWith("https://", ignoreCase = true)) {
            throw PortalUnavailableException(
                "The app stopped an insecure request before it was sent. Try again, and if it keeps happening, sign in again."
            )
        }
    }

    private fun resolveHttpsRedirect(base: String, location: String): String? {
        val resolved = runCatching { URL(URL(base), location).toString() }.getOrNull() ?: return null
        if (resolved.startsWith("https://", ignoreCase = true)) return resolved
        val host = runCatching { URL(resolved).host.lowercase(Locale.US) }.getOrNull() ?: return null
        // Upgrade same-host IIS/proxy HTTP redirects on approved ARSD domains to HTTPS. The
        // scheme is cut by length, not by removePrefix: the check above ignores case, so a
        // "Http://..." location would otherwise keep its scheme and become "https://Http://...".
        return if (resolved.startsWith("http://", ignoreCase = true) && isApprovedHost(host)) {
            "https://" + resolved.substring("http://".length)
        } else null
    }

    private fun parseHttpDate(raw: String): Long? {
        val formats = listOf(
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "EEE, dd-MMM-yyyy HH:mm:ss zzz",
            "EEE, dd-MMM-yy HH:mm:ss zzz"
        )
        for (pattern in formats) {
            val fmt = SimpleDateFormat(pattern, Locale.US).apply { timeZone = TimeZone.getTimeZone("GMT") }
            val parsed = runCatching { fmt.parse(raw)?.time }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    private fun parseCharset(contentType: String?): Charset {
        if (contentType.isNullOrBlank()) return Charsets.UTF_8
        val match = Regex("charset=([A-Za-z0-9._-]+)", RegexOption.IGNORE_CASE).find(contentType)
        val raw = match?.groupValues?.get(1)?.trim() ?: return Charsets.UTF_8
        return runCatching { Charset.forName(raw) }.getOrDefault(Charsets.UTF_8)
    }

    private fun readBoundedText(stream: InputStream, charset: Charset, maxBytes: Int): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (out.size() < maxBytes) {
            ensureNotCancelled()
            val allowed = (maxBytes - out.size()).coerceAtMost(buf.size)
            val n = stream.read(buf, 0, allowed)
            if (n <= 0) break
            out.write(buf, 0, n)
        }
        return String(out.toByteArray(), charset)
    }

    companion object {
        private const val MAX_HTML_BYTES = 4_000_000
        val DEFAULT_PORTAL_HOSTS = setOf("arsdcollege.in", "www.arsdcollege.in")
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"

        fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

        fun parseSerializedCookies(raw: String): List<Triple<String, String, String>> {
            if (raw.isBlank()) return emptyList()
            return raw.split(';').mapNotNull { entry ->
                val parts = entry.split('|')
                if (parts.isEmpty()) return@mapNotNull null
                val nv = parts[0]
                val eq = nv.indexOf('=')
                if (eq <= 0) return@mapNotNull null
                val name = runCatching { URLDecoder.decode(nv.substring(0, eq), "UTF-8") }
                    .getOrElse { nv.substring(0, eq) }.trim()
                val value = runCatching { URLDecoder.decode(nv.substring(eq + 1), "UTF-8") }
                    .getOrElse { nv.substring(eq + 1) }.trim()
                if (name.isBlank()) return@mapNotNull null
                val domain = (parts.getOrNull(1)?.trim()?.trimStart('.')?.ifBlank { null }) ?: "arsdcollege.in"
                Triple(name, value, domain)
            }
        }

        @Suppress("DEPRECATION")
        fun isOnline(context: Context): Boolean {
            return runCatching {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                    ?: return true
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    val net = cm.activeNetwork ?: return false
                    val caps = cm.getNetworkCapabilities(net) ?: return false
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                } else {
                    cm.activeNetworkInfo?.isConnected == true
                }
            }.getOrDefault(true)
        }
    }
}
