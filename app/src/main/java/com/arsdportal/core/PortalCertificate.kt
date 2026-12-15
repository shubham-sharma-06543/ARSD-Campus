package com.arsdportal.core

import java.net.URL
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLException

/**
 * Whether the college site can still be reached over HTTPS. A certificate problem is its own
 * state: it is not being offline and it is not a wrong password, and it means nothing new can be
 * fetched until the college fixes it.
 */
enum class PortalCertificateState { OK, PROBLEM, UNKNOWN }

object PortalCertificate {

    private const val HOST = "arsdcollege.in"

    fun check(timeoutMillis: Int = 10_000): PortalCertificateState {
        var conn: HttpsURLConnection? = null
        return try {
            conn = (URL("https://$HOST/").openConnection() as HttpsURLConnection).apply {
                connectTimeout = timeoutMillis
                readTimeout = timeoutMillis
                requestMethod = "HEAD"
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "ARSD-Campus")
            }
            conn.responseCode
            PortalCertificateState.OK
        } catch (_: SSLException) {
            PortalCertificateState.PROBLEM
        } catch (_: java.security.cert.CertificateException) {
            PortalCertificateState.PROBLEM
        } catch (_: Exception) {
            // Anything else is not a certificate verdict: the network may simply be down.
            PortalCertificateState.UNKNOWN
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    /**
     * A plain-HTTP copy of a public address, used only for resources that carry no secret. The
     * caller decides what that means; this only rewrites the scheme.
     */
    fun withoutTls(url: String): String? =
        if (url.startsWith("https://", ignoreCase = true)) "http://" + url.substring(8) else null
}
