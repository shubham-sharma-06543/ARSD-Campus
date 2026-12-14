package com.arsdportal.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivationGuardTest {

    /** Roughly a finger's width, in pixels, at the density the tests assume. */
    private val slop = 100f

    private fun guard() = ActivationGuard(windowMillis = 350L, slopPx = slop)

    @Test
    fun aRepeatOnTheSameSpotInsideTheWindowIsRefused() {
        val guard = guard()
        guard.notePointer(500f, 800f)
        assertTrue(guard.allow(nowMillis = 1_000L))
        guard.notePointer(510f, 805f)
        assertFalse(guard.allow(nowMillis = 1_200L))
    }

    @Test
    fun aFastTapSomewhereElseIsAlwaysAllowed() {
        val guard = guard()
        guard.notePointer(500f, 800f)
        assertTrue(guard.allow(nowMillis = 1_000L))
        // A different row, or the tab bar, within the same window: this is a deliberate tap.
        guard.notePointer(500f, 1_100f)
        assertTrue(guard.allow(nowMillis = 1_150L))
    }

    @Test
    fun theSameSpotIsAllowedOnceTheWindowHasPassed() {
        val guard = guard()
        guard.notePointer(500f, 800f)
        assertTrue(guard.allow(nowMillis = 1_000L))
        guard.notePointer(500f, 800f)
        assertTrue(guard.allow(nowMillis = 1_350L))
    }

    @Test
    fun aTapWithNoKnownPositionIsAllowed() {
        val guard = guard()
        assertTrue(guard.allow(nowMillis = 1_000L))
        assertTrue(guard.allow(nowMillis = 1_050L))
    }

    @Test
    fun aSlowSecondTapIsAlwaysAllowed() {
        val guard = guard()
        guard.notePointer(500f, 800f)
        assertTrue(guard.allow(nowMillis = 5_000L))
        guard.notePointer(500f, 800f)
        assertTrue(guard.allow(nowMillis = 5_600L))
    }

    @Test
    fun resetStartsAFreshBurst() {
        val guard = guard()
        guard.notePointer(500f, 800f)
        assertTrue(guard.allow(nowMillis = 1_000L))
        guard.notePointer(500f, 800f)
        assertFalse(guard.allow(nowMillis = 1_010L))
        guard.reset()
        guard.notePointer(500f, 800f)
        assertTrue(guard.allow(nowMillis = 1_020L))
    }
}
