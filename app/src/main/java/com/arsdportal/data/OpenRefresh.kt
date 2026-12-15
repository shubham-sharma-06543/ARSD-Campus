package com.arsdportal.data

/**
 * When the app comes to the front, the pages that read something public are read again, so the
 * screen holds what the college has published rather than what it published last time the student
 * pressed Refresh.
 *
 * One floor for the whole app: a student who switches to another app and comes back a moment later
 * is looking at the same pages, and reading them again would spend his data and the college's
 * server for nothing. The floor is the smallest gap worth a request, not a cache lifetime: the
 * saved copy is on screen throughout, and a read that fails leaves it there.
 */
object OpenRefresh {

    /**
     * The smallest gap between two reads on coming to the front. It is short because opening the
     * app now reads the student's own record as well, and a student who closes and reopens the app
     * a moment later must not sign in to the portal again.
     */
    const val FLOOR_MS = 2 * 60 * 1000L

    /**
     * True when the public pages are due to be read again. [lastReadAt] is the moment of the last
     * such read, 0 when there has never been one.
     */
    fun due(lastReadAt: Long, nowMillis: Long): Boolean {
        if (lastReadAt <= 0L) return true
        // A clock that moved backwards is not a reason to stay silent: read again rather than
        // wait out a gap that may never end.
        val age = nowMillis - lastReadAt
        return age < 0L || age >= FLOOR_MS
    }
}
