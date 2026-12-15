package com.arsdportal.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Coming to the front asks the college what is new, but not every time: a student who switches to
 * another app and back is looking at the same pages.
 */
class OpenRefreshTest {

    private val now = 1_000_000_000L

    @Test
    fun firstOpenReads() {
        assertTrue(OpenRefresh.due(lastReadAt = 0L, nowMillis = now))
    }

    @Test
    fun aQuickReturnDoesNotRead() {
        assertFalse(OpenRefresh.due(now - 60_000L, now))
        assertFalse(OpenRefresh.due(now - OpenRefresh.FLOOR_MS + 1L, now))
    }

    @Test
    fun theFloorItselfReads() {
        assertTrue(OpenRefresh.due(now - OpenRefresh.FLOOR_MS, now))
        assertTrue(OpenRefresh.due(now - 3 * 60 * 60 * 1000L, now))
    }

    @Test
    fun aClockThatWentBackwardsReadsRatherThanWaits() {
        assertTrue(OpenRefresh.due(lastReadAt = now + 60_000L, nowMillis = now))
    }
}
