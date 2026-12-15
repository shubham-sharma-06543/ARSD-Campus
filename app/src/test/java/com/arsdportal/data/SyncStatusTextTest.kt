package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SyncStatusTextTest {

    @Test
    fun nothingFetchedSaysSoPlainly() {
        assertEquals(
            "Nothing fetched from the portal yet.",
            syncStatusText(0L, DataFreshness.NEVER, "9:30 AM", "15 Dec, 9:30 AM")
        )
    }

    @Test
    fun liveDataShowsTheTimeItWasFetched() {
        assertEquals(
            "Updated from the portal at 9:30 AM.",
            syncStatusText(1L, DataFreshness.FRESH, "9:30 AM", "15 Dec, 9:30 AM")
        )
    }

    @Test
    fun savedDataSaysItIsSavedAndWhen() {
        val text = syncStatusText(1L, DataFreshness.CACHED, "9:30 AM", "15 Dec, 9:30 AM")
        assertEquals("Showing saved data from 15 Dec, 9:30 AM. Not fetched since.", text)
    }

    @Test
    fun aFailedFetchIsNotPresentedAsLive() {
        val text = syncStatusText(1L, DataFreshness.FAILED, "9:30 AM", "15 Dec, 9:30 AM")
        assertEquals("Showing saved data from 15 Dec, 9:30 AM. Not fetched since.", text)
    }
}
