package com.arsdportal.data

import com.arsdportal.notifications.PushRegistration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The notification path has to survive a bad network and a server that says no. These are the
 * decisions it makes, kept as plain functions so they can be tested without a phone.
 */
class PushRetryTest {

    private val minute = 60 * 1000L

    @Test
    fun aFailedAttemptWaitsLongerEachTimeAndStopsAtSixHours() {
        assertEquals(15 * minute, PushRegistration.retryDelayMillis(1))
        assertEquals(30 * minute, PushRegistration.retryDelayMillis(2))
        assertEquals(60 * minute, PushRegistration.retryDelayMillis(3))
        assertEquals(120 * minute, PushRegistration.retryDelayMillis(4))
        assertEquals(240 * minute, PushRegistration.retryDelayMillis(5))
        assertEquals(240 * minute, PushRegistration.retryDelayMillis(9))
        assertEquals(6 * 60 * minute, PushRegistration.retryDelayMillis(0))
    }

    @Test
    fun anOfflinePhoneIsNotAskedAgainInsideTheBackoff() {
        val now = 1_000_000_000L
        assertFalse(
            PushRegistration.shouldAttempt(
                token = "tok",
                lastRegisteredAt = 0L,
                lastAttemptAt = now - 5 * minute,
                now = now,
                failures = 2
            )
        )
        assertTrue(
            PushRegistration.shouldAttempt(
                token = "tok",
                lastRegisteredAt = 0L,
                lastAttemptAt = now - 31 * minute,
                now = now,
                failures = 2
            )
        )
    }

    @Test
    fun aFreshTokenIsSentAtOnceEvenIfTheLastTryFailed() {
        assertTrue(
            PushRegistration.shouldAttempt(
                token = "new-token",
                lastRegisteredAt = 0L,
                lastAttemptAt = System.currentTimeMillis(),
                now = System.currentTimeMillis(),
                registeredToken = "old-token",
                failures = 4
            )
        )
    }

    @Test
    fun aRegistrationThatWorkedIsNotRepeatedWithinADay() {
        val now = 1_000_000_000L
        assertFalse(
            PushRegistration.shouldAttempt(
                token = "tok",
                lastRegisteredAt = now - 60 * minute,
                lastAttemptAt = now - 60 * minute,
                now = now,
                registeredToken = "tok"
            )
        )
    }

    @Test
    fun noTokenMeansNothingIsSent() {
        assertFalse(
            PushRegistration.shouldAttempt(
                token = "",
                lastRegisteredAt = 0L,
                lastAttemptAt = 0L,
                now = 1L
            )
        )
    }

    @Test
    fun aRefusedTokenIsDroppedAndATemporaryFailureIsRetried() {
        assertTrue(PushRegistration.outcomeFor(200) is PushRegistration.PushOutcome.Accepted)
        assertTrue(PushRegistration.outcomeFor(204) is PushRegistration.PushOutcome.Accepted)
        assertTrue(PushRegistration.outcomeFor(400) is PushRegistration.PushOutcome.Rejected)
        assertTrue(PushRegistration.outcomeFor(422) is PushRegistration.PushOutcome.Rejected)
        assertTrue(PushRegistration.outcomeFor(500) is PushRegistration.PushOutcome.Retry)
        assertTrue(PushRegistration.outcomeFor(429) is PushRegistration.PushOutcome.Retry)
        assertTrue(PushRegistration.outcomeFor(408) is PushRegistration.PushOutcome.Retry)
    }
}
