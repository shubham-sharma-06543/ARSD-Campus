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

    @Test
    fun aTapOnTheTabBarIsNotComparedWithTheLastContentTap() {
        val guard = guard()
        // A row in the content area, where the pointer listener lives.
        guard.notePointer(500f, 800f)
        assertTrue(guard.allow(nowMillis = 1_000L))
        // The tab bar sits outside that listener, so this activation brings no position of its
        // own. It must be let through, not read as a repeat of the content tap.
        assertTrue(guard.allow(nowMillis = 1_050L))
        // And a row tap straight after the tab tap is a real one too.
        guard.notePointer(500f, 300f)
        assertTrue(guard.allow(nowMillis = 1_100L))
    }

    @Test
    fun aFingerDownIsUsedByOneActivationOnly() {
        val guard = guard()
        guard.notePointer(500f, 800f)
        assertTrue(guard.allow(nowMillis = 1_000L))
        // Same position, but no new finger-down: position unknown, so it is allowed.
        assertTrue(guard.allow(nowMillis = 1_050L))
    }

    @Test
    fun aDifferentTabStraightAfterAnotherIsAllowed() {
        // Two taps in the same place, 100 ms apart, asking for different things: the second is a
        // person changing their mind, not one gesture arriving twice.
        val guard = ActivationGuard(windowMillis = 350L, slopPx = 40f)
        guard.notePointer(100f, 200f)
        assertTrue(guard.allow(nowMillis = 1_000L, key = "tab:HOME"))
        guard.notePointer(100f, 200f)
        assertTrue(guard.allow(nowMillis = 1_100L, key = "tab:ATTENDANCE"))
    }

    @Test
    fun theSameRequestTwiceInOneGestureIsRefused() {
        val guard = ActivationGuard(windowMillis = 350L, slopPx = 40f)
        guard.notePointer(100f, 200f)
        assertTrue(guard.allow(nowMillis = 1_000L, key = "route:Settings"))
        guard.notePointer(102f, 201f)
        assertFalse(guard.allow(nowMillis = 1_100L, key = "route:Settings"))
    }
}
