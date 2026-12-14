package com.arsdportal.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivationGuardTest {

    @Test
    fun theFirstTapOfABurstGoesThroughAndTheNextOneDoesNot() {
        val guard = ActivationGuard(windowMillis = 450L)
        assertTrue(guard.allow(nowMillis = 1_000L))
        assertFalse(guard.allow(nowMillis = 1_000L))
        assertFalse(guard.allow(nowMillis = 1_100L))
        assertFalse(guard.allow(nowMillis = 1_449L))
        assertTrue(guard.allow(nowMillis = 1_450L))
    }

    @Test
    fun aSlowSecondTapIsAlwaysAllowed() {
        val guard = ActivationGuard(windowMillis = 450L)
        assertTrue(guard.allow(nowMillis = 5_000L))
        assertTrue(guard.allow(nowMillis = 5_600L))
        assertTrue(guard.allow(nowMillis = 6_200L))
    }

    @Test
    fun resetStartsAFreshBurst() {
        val guard = ActivationGuard(windowMillis = 450L)
        assertTrue(guard.allow(nowMillis = 1_000L))
        assertFalse(guard.allow(nowMillis = 1_010L))
        guard.reset()
        assertTrue(guard.allow(nowMillis = 1_020L))
    }
}
