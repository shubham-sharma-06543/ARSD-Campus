package com.arsdportal.core

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The pause after repeated failures, and the way out of it. */
class PortalBreakerTest {

    private val now = 1_000_000_000_000L

    @After
    fun clear() = PortalBreaker.reset()

    @Test
    fun oneOrTwoFailuresDoNotPauseTheApp() {
        PortalBreaker.reset()
        PortalBreaker.recordFailure(now)
        PortalBreaker.recordFailure(now)
        assertTrue(PortalBreaker.mayTry(now))
    }

    @Test
    fun threeFailuresInARowPauseItForTwoMinutes() {
        PortalBreaker.reset()
        repeat(3) { PortalBreaker.recordFailure(now) }
        assertFalse(PortalBreaker.mayTry(now))
        assertFalse(PortalBreaker.mayTry(now + PortalBreaker.PAUSE_MS - 1L))
        assertTrue(PortalBreaker.mayTry(now + PortalBreaker.PAUSE_MS))
    }

    @Test
    fun aSuccessClearsThePause() {
        PortalBreaker.reset()
        repeat(3) { PortalBreaker.recordFailure(now) }
        assertFalse(PortalBreaker.mayTry(now))
        PortalBreaker.recordSuccess()
        assertTrue(PortalBreaker.mayTry(now))
    }
}
