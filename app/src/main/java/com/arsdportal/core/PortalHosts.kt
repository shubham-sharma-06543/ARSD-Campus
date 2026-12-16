package com.arsdportal.core

/**
 * Which sites the in-app browser is allowed to open.
 *
 * The in-app view runs with JavaScript on and, on the signed-in pages, with the portal's own
 * cookies in it. It used to open any https page at all, so a link from a notice, or a redirect,
 * could walk it anywhere. It is now held to the college's own sites and Delhi University's; every
 * other page is handed to the phone's browser, where the student's own settings apply.
 */
object PortalHosts {

    /** A site, or any subdomain of it, that the in-app browser may stay on. */
    private val allowed = listOf(
        "arsdcollege.in",
        "arsdcollege.ac.in",
        "du.ac.in",
        "uod.ac.in"
    )

    /** The host of a URL in lower case, or "" when it cannot be read. */
    fun hostOf(url: String): String = runCatching {
        java.net.URI(url.trim()).host.orEmpty().lowercase().trimEnd('.')
    }.getOrDefault("")

    /**
     * True when [host] is one of the allowed sites or a subdomain of one.
     *
     * The check is on whole labels, so "evilarsdcollege.in" and "arsdcollege.in.example.com" are
     * both refused: a bare endsWith() would have accepted the first of those.
     */
    fun isAllowedHost(host: String): Boolean {
        val h = host.trim().lowercase().trimEnd('.')
        if (h.isEmpty()) return false
        return allowed.any { site -> h == site || h.endsWith(".$site") }
    }

    fun isAllowed(url: String): Boolean = isAllowedHost(hostOf(url))

    /**
     * True when a portal cookie may be set for [domain]. The old check was
     * endsWith("arsdcollege.in"), which accepted "evilarsdcollege.in" — a different site that
     * merely ends in the same letters — and would have handed it the portal's session.
     */
    fun isCollegeCookieDomain(domain: String): Boolean {
        val d = domain.trim().lowercase().trimStart('.').trimEnd('.')
        if (d.isEmpty()) return false
        return d == "arsdcollege.in" || d.endsWith(".arsdcollege.in") ||
            d == "arsdcollege.ac.in" || d.endsWith(".arsdcollege.ac.in")
    }
}
