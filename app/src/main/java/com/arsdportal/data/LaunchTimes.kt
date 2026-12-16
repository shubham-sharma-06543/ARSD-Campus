package com.arsdportal.data

import java.util.Locale

/**
 * How long the last few launches took, as the app timed them itself: from the moment the phone
 * started this app's process to the first frame it could draw.
 *
 * It is the phone's own timing, not a benchmark run on someone's desk, and it stays on the phone.
 */
object LaunchTimes {

    private const val KEEP = 5

    /** Keeps this launch, newest first, and drops the oldest so the list cannot grow. */
    fun record(store: SecureStore, millis: Long) {
        if (millis <= 0L) return
        val kept = (listOf(millis) + recent(store)).take(KEEP)
        store.launchMillis = kept.joinToString(",")
    }

    /** The launches this phone has recorded, newest first. */
    fun recent(store: SecureStore): List<Long> =
        store.launchMillis.split(',').mapNotNull { it.trim().toLongOrNull() }

    /** A duration in words: milliseconds below a second, one decimal above it. */
    fun inWords(millis: Long): String =
        if (millis < 1000L) "$millis ms" else String.format(Locale.US, "%.1f s", millis / 1000.0)

    /** The one line the diagnostics section shows, or null when nothing has been recorded yet. */
    fun line(times: List<Long>): String? {
        val newest = times.firstOrNull() ?: return null
        if (times.size == 1) return "Last launch: ${inWords(newest)}"
        val slowest = times.max()
        return "Last launch: ${inWords(newest)}. Slowest of the last ${times.size}: ${inWords(slowest)}."
    }
}
