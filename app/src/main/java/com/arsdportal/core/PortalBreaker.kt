package com.arsdportal.core

/**
 * Stops the app from hammering a portal that is already down.
 *
 * Every phone that opens the app retries a failed request a couple of times, and when the college
 * portal is down every phone does it at once: the retries add load exactly when the server has
 * least to spare. After three failures in a row the app stops asking for a couple of minutes and
 * answers from what it has, then tries again. A success clears the count.
 *
 * In memory only, per run of the app: a pause is not a fact worth remembering.
 */
object PortalBreaker {

    private const val FAILURES_BEFORE_PAUSE = 3
    const val PAUSE_MS = 2 * 60_000L

    private var failures = 0
    private var pausedUntil = 0L

    /** True while the app may still send a request. */
    @Synchronized
    fun mayTry(now: Long = System.currentTimeMillis()): Boolean = now >= pausedUntil

    @Synchronized
    fun recordSuccess() {
        failures = 0
        pausedUntil = 0L
    }

    @Synchronized
    fun recordFailure(now: Long = System.currentTimeMillis()) {
        failures++
        if (failures >= FAILURES_BEFORE_PAUSE) {
            pausedUntil = now + PAUSE_MS
            failures = 0
        }
    }

    /** How long the pause has left, in milliseconds; 0 when the app is not paused. */
    @Synchronized
    fun pausedFor(now: Long = System.currentTimeMillis()): Long =
        (pausedUntil - now).coerceAtLeast(0L)

    /** Used by sign-in and by tests: a new attempt from the student clears the pause. */
    @Synchronized
    fun reset() {
        failures = 0
        pausedUntil = 0L
    }
}
