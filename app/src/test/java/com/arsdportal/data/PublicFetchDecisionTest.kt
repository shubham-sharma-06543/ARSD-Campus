package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The decision every public fetcher makes once the site has answered. These are the cases that
 * used to delete a student's saved list: an empty page and a page the app failed to understand
 * look identical from the repository, so neither may clear what was saved.
 */
class PublicFetchDecisionTest {

    private val saved = listOf("saved entry")
    private val fresh = listOf("fresh entry", "another fresh entry")

    @Test
    fun aNonEmptyAnswerReplacesTheSavedList() {
        val decision = publicFetchDecision(fresh, saved, failed = false)
        assertEquals(PublicFetchOutcome.Refreshed, decision.outcome)
        assertEquals(fresh, decision.items)
    }

    @Test
    fun anAnswerWithNothingInItKeepsTheSavedList() {
        val decision = publicFetchDecision(emptyList(), saved, failed = false)
        assertEquals(PublicFetchOutcome.EmptyFromSite, decision.outcome)
        assertEquals(saved, decision.items)
    }

    @Test
    fun aFailedFetchKeepsTheSavedList() {
        val decision = publicFetchDecision(emptyList(), saved, failed = true)
        assertEquals(PublicFetchOutcome.Failed, decision.outcome)
        assertEquals(saved, decision.items)
    }

    @Test
    fun anAnswerWithNothingInItAndNothingSavedReportsNothingFound() {
        val decision = publicFetchDecision(emptyList<String>(), emptyList<String>(), failed = false)
        assertEquals(PublicFetchOutcome.EmptyFromSite, decision.outcome)
        assertEquals(emptyList<String>(), decision.items)
    }

    @Test
    fun aFailedFetchWithNothingSavedReportsTheFailure() {
        val decision = publicFetchDecision(emptyList<String>(), emptyList<String>(), failed = true)
        assertEquals(PublicFetchOutcome.Failed, decision.outcome)
        assertEquals(emptyList<String>(), decision.items)
    }

    @Test
    fun theNoneListedSentenceIsNotUsedWhenTheAppCouldNotReadAList() {
        val notice = publicLoadNotice(PublicSource.Scholarships, 1, PublicFetchOutcome.EmptyFromSite)
        assertEquals(PublicLoadState.ShowingSaved, notice?.state)
        val text = notice?.message.orEmpty()
        assertEquals(true, text.contains("Showing the saved scholarships"))
        assertEquals(false, text.contains("listed none"))
        assertEquals(false, text.contains("No scholarships were listed"))
    }
}
