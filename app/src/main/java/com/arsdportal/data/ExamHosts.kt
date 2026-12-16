package com.arsdportal.data

import java.net.URL
import java.util.Locale

/**
 * The only hosts the exam date sheet path may read from.
 *
 * The date sheets are shown to a student as his exam dates, so the address a sheet came from is part
 * of the claim. Before this list existed the index scan took any link whose address merely contained
 * "datesheet", the sheet scan took any link ending in .pdf, and the downloader followed redirects to
 * any HTTPS host - so whoever controlled the index page, or answered one redirect, could put their
 * own PDF on the screen under the university's name.
 *
 * One list, used in all three places: the index, every sheet link, and every redirect hop.
 */
internal object ExamHosts {

    /**
     * The university's exam hosts and the college's own domains, with their subdomains. Nothing
     * else is read on this path, whatever the page links to.
     */
    private val allowed = listOf(
        "exam.du.ac.in",
        "misc.exam.du.ac.in",
        "du.ac.in",
        "arsdcollege.ac.in",
        "arsdcollege.in"
    )

    /** Whether this exact host, or a subdomain of it, is one the date sheet path may read. */
    fun allowsHost(host: String): Boolean {
        val h = host.trim().lowercase(Locale.US).trimEnd('.')
        if (h.isEmpty()) return false
        return allowed.any { h == it || h.endsWith(".$it") }
    }

    /**
     * Whether this address may be read on the date sheet path: HTTPS, and one of the allowed hosts.
     * A bare http address is refused here as well as by the downloader, because a page that names
     * one is already telling us it is not the university.
     */
    fun allows(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        if (!url.startsWith("https://", ignoreCase = true)) return false
        val host = runCatching { URL(url).host }.getOrNull() ?: return false
        return allowsHost(host)
    }
}
