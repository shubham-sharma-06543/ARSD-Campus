package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rules a resumed download follows, checked without a network or a phone.
 *
 * These are the two places where a mistake is expensive rather than annoying: continuing from a
 * byte count that cannot belong to the file produces a broken download that fails its check at
 * the end, and retrying too eagerly on a campus network turns one bad minute into a hundred
 * requests.
 */
class UpdateDownloadTest {

    @Test
    fun aPartFileThatCannotBelongToThisReleaseStartsFromZero() {
        // Nothing downloaded yet.
        assertEquals(0L, AppUpdater.resumeStart(0L, 13_000_000L))
        assertEquals(0L, AppUpdater.resumeStart(-5L, 13_000_000L))
        // More on disk than the release says the file is.
        assertEquals(0L, AppUpdater.resumeStart(14_000_000L, 13_000_000L))
        // Bigger than this app should ever download.
        assertEquals(0L, AppUpdater.resumeStart(200_000_000L, 0L))
        // Exactly the whole file is fine: the check after it decides whether it is usable.
        assertEquals(13_000_000L, AppUpdater.resumeStart(13_000_000L, 13_000_000L))
    }

    @Test
    fun aSensiblePartFileIsContinued() {
        assertEquals(5_000_000L, AppUpdater.resumeStart(5_000_000L, 13_000_000L))
        // A release that published no size cannot rule the part out.
        assertEquals(5_000_000L, AppUpdater.resumeStart(5_000_000L, 0L))
    }

    @Test
    fun aRetryWaitsLongerEachTimeAndNeverForever() {
        assertEquals(1_000L, AppUpdater.retryDelayMillis(0))
        assertEquals(2_000L, AppUpdater.retryDelayMillis(1))
        assertEquals(4_000L, AppUpdater.retryDelayMillis(2))
        assertEquals(8_000L, AppUpdater.retryDelayMillis(3))
        assertEquals(8_000L, AppUpdater.retryDelayMillis(9))
    }

    @Test
    fun aServerThatSaysHowLongToWaitIsObeyedWhenItIsShort() {
        assertEquals(3_000L, AppUpdater.retryDelayMillis(0, retryAfterSeconds = 3L))
        // A long or nonsense answer falls back to the normal backoff.
        assertEquals(1_000L, AppUpdater.retryDelayMillis(0, retryAfterSeconds = 600L))
        assertEquals(1_000L, AppUpdater.retryDelayMillis(0, retryAfterSeconds = 0L))
    }

    @Test
    fun stoppingADownloadClosesItAndStaysStopped() {
        val token = UpdateCancelToken()
        assertFalse(token.isCancelled)
        token.cancel()
        assertTrue(token.isCancelled)
        // A second stop is harmless, and a stop before any request starts is remembered.
        token.cancel()
        assertTrue(token.isCancelled)
    }
}
