package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The one line that says where the screen's information stands.
 *
 * These expectations follow the copy sweep: the sweep changed the sentences and did not change this
 * file, so for a while the app and its test disagreed. The sweep's wording is the newer deliberate
 * one, and it is also the wording its own PlainCopyTest enforces - the older sentences used "fetched"
 * and "certificate", two of the words that test now bans - so the sentences here are the shipped ones.
 */
class SyncStatusTextTest {

    @Test
    fun nothingFetchedSaysSoPlainly() {
        assertEquals(
            "Nothing read from the portal yet.",
            syncStatusText(0L, DataFreshness.NEVER, "9:30 AM", "15 Dec, 9:30 AM")
        )
    }

    @Test
    fun liveDataShowsTheTimeItWasFetched() {
        assertEquals(
            "Checked 9:30 AM.",
            syncStatusText(1L, DataFreshness.FRESH, "9:30 AM", "15 Dec, 9:30 AM")
        )
    }

    @Test
    fun savedDataSaysItIsSavedAndWhen() {
        val text = syncStatusText(1L, DataFreshness.CACHED, "9:30 AM", "15 Dec, 9:30 AM")
        assertEquals("Saved copy from 15 Dec, 9:30 AM.", text)
    }

    @Test
    fun aFailedFetchIsNotPresentedAsLive() {
        val text = syncStatusText(1L, DataFreshness.FAILED, "9:30 AM", "15 Dec, 9:30 AM")
        assertEquals("Saved copy from 15 Dec, 9:30 AM.", text)
    }

    @Test
    fun aCertificateProblemIsSaidPlainlyWithTheSavedTime() {
        val text = certificateStatusText("15 Dec, 9:30 AM", hasSavedData = true)
        assertEquals(
            "The app cannot confirm that the college site is genuine, so it is not reading new data until that is fixed. Showing saved data from 15 Dec, 9:30 AM.",
            text
        )
    }

    @Test
    fun aCertificateProblemWithNothingSavedDoesNotInventATime() {
        assertEquals(
            "The app cannot confirm that the college site is genuine, so it is not reading new data until that is fixed.",
            certificateStatusText("", hasSavedData = false)
        )
    }
}
