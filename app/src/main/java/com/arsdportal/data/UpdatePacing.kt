package com.arsdportal.data

import java.util.Random

/**
 * How often the app asks GitHub whether there is a new version, and how much the asking is
 * spread out.
 *
 * The check is cheap but not free: GitHub counts every request against a limit shared by the
 * network the phone is on, and a college Wi-Fi is one network for thousands of phones. The
 * interval is hours rather than minutes, and every phone adds its own small random delay, so a
 * hall of phones opening at nine in the morning does not arrive as one burst.
 */
object UpdatePacing {

    /** Six hours: often enough to offer an update the same day, rare enough to stay polite. */
    const val BASE_INTERVAL_MS: Long = 6L * 60L * 60L * 1000L

    /** Up to three quarters of an hour later, so phones spread themselves out. */
    const val SPREAD_MS: Long = 45L * 60L * 1000L

    /** How long until the next automatic check, with this phone's own offset. */
    fun nextDelayMillis(random: Random = Random()): Long =
        BASE_INTERVAL_MS + (random.nextDouble() * SPREAD_MS).toLong()

    /**
     * The background worker's first run, in minutes. The worker already repeats twice a day; this
     * only keeps the first run of every phone from landing on the same minute.
     */
    fun workerStartDelayMinutes(random: Random = Random()): Long =
        10L + (random.nextDouble() * 120.0).toLong()
}
