package com.arsdportal.core

import java.net.URL
import java.util.Locale

/**
 * Where a request that carries the student's details may go, and how far it may be followed.
 *
 * The login is a form post holding the roll number, the name and the password. Two things could
 * carry that body somewhere it must never go: the form's own action address, which is read out of
 * the college's login page, and a redirect that keeps the method, which is what a 307 or a 308
 * does. Both are decided here, so the rule is one place and can be tested without a network.
 */
object RequestPolicy {

    /** Hosts permitted for in-app portal views and university date sheets (HTTPS required). */
    private val institutionalHosts = listOf("arsdcollege.ac.in", "arsdcollege.in", "du.ac.in", "uod.ac.in")

    /** True when [url] is HTTPS and hosted on an official ARSD or DU domain/subdomain. */
    fun isCollegeOrUniversityUrl(url: String): Boolean {
        if (!url.startsWith("https://", ignoreCase = true)) return false
        val host = hostOf(url) ?: return false
        return institutionalHosts.any { h -> host == h || host.endsWith(".$h") }
    }

    /** The only hosts that may ever receive a form post holding a password. */
    private val credentialHosts = listOf("arsdcollege.ac.in", "arsdcollege.in")

    /** True for the college's own domains and their subdomains. */
    fun isCredentialHost(host: String): Boolean {
        val h = host.lowercase(Locale.US)
        return credentialHosts.any { h == it || h.endsWith(".$it") }
    }

    /**
     * The host of a URL, or null when the URL is malformed or contains userinfo (`@`),
     * backslashes (`\`), or whitespace/control characters that cause parser differentials.
     */
    fun hostOf(url: String): String? {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.any { it.isWhitespace() || it.code < 0x20 || it == '\\' }) return null
        val authorityAndRest = trimmed.substringAfter("://", "")
        val authority = authorityAndRest.substringBefore('/').substringBefore('?').substringBefore('#')
        if (authority.contains('@')) return null
        return runCatching {
            val parsed = URL(trimmed)
            if (!parsed.userInfo.isNullOrEmpty()) return@runCatching null
            parsed.host?.lowercase(Locale.US)?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    /**
     * Whether a form post holding the student's details may be sent to this address: HTTPS, and
     * one of the college's own hosts. Anything else is refused before the body is written.
     */
    fun maySendCredentialsTo(url: String): Boolean {
        if (!url.startsWith("https://", ignoreCase = true)) return false
        val host = hostOf(url) ?: return false
        return isCredentialHost(host)
    }

    /**
     * Whether a redirect may be followed.
     *
     * A request carrying a body is only followed when it stays on the host it started on. A
     * different host is refused, whatever the status code says: a 307 or a 308 would otherwise
     * re-send the password to whoever answered. A plain GET may follow a redirect to any HTTPS
     * address, which is how the app reads the college's own links out to the rest of the web.
     */
    fun mayFollowRedirect(initialUrl: String, nextUrl: String, carriesBody: Boolean): Boolean {
        if (!nextUrl.startsWith("https://", ignoreCase = true)) return false
        if (!carriesBody) return true
        val from = hostOf(initialUrl) ?: return false
        val to = hostOf(nextUrl) ?: return false
        return from == to && isCredentialHost(to)
    }
}
