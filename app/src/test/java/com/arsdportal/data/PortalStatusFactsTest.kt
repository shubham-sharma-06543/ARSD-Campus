package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Home and Settings show one banner from one decision. These tests hold that decision, so the same
 * fault cannot read differently on the two screens.
 */
class PortalStatusFactsTest {

    private fun facts(
        sessionExpired: Boolean = false,
        isOffline: Boolean = false,
        freshness: DataFreshness = DataFreshness.FRESH,
        syncError: String? = null,
        partialWarnings: List<String> = emptyList()
    ) = portalStatusFacts(sessionExpired, isOffline, freshness, syncError, partialWarnings)

    @Test
    fun nothingToReportWhenEverythingIsFresh() {
        assertNull(facts())
    }

    @Test
    fun aSavedSnapshotIsOfflineEvenWhenTheFlagIsOff() {
        val f = facts(freshness = DataFreshness.OFFLINE)
        assertNotNull(f)
        assertEquals(true, f!!.isOffline)
    }

    @Test
    fun aPartialFailureAloneStillProducesTheBanner() {
        val f = facts(partialWarnings = listOf("Attendance could not be read."))
        assertNotNull(f)
        assertEquals(listOf("Attendance could not be read."), f!!.partialWarnings)
        assertEquals(false, f.sessionExpired)
    }

    @Test
    fun blankWarningsAreNotAFact() {
        assertNull(facts(partialWarnings = listOf("", "   ")))
    }

    @Test
    fun sessionExpiredAndSyncErrorBothSurvive() {
        val f = facts(sessionExpired = true, syncError = "The portal did not answer.")
        assertNotNull(f)
        assertEquals(true, f!!.sessionExpired)
        assertEquals("The portal did not answer.", f.syncError)
    }
}
