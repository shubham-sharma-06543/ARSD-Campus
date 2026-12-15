package com.arsdportal.notifications

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PushRegistrationTest {

    private val hour = 60 * 60 * 1000L
    private val day = 24 * hour

    @Test
    fun noTokenMeansNothingToSend() {
        assertFalse(PushRegistration.shouldAttempt("", 0L, 0L, 1_000_000L))
    }

    @Test
    fun aRegistrationFromTodayIsNotRepeated() {
        assertFalse(PushRegistration.shouldAttempt("t", 10 * day, 10 * day, 10 * day + hour))
    }

    @Test
    fun aDayLaterItIsRepeated() {
        assertTrue(PushRegistration.shouldAttempt("t", 10 * day, 10 * day, 11 * day + hour))
    }

    @Test
    fun aFailureWaitsBeforeTryingAgain() {
        assertFalse(PushRegistration.shouldAttempt("t", 0L, 10 * day, 10 * day + hour))
        assertTrue(PushRegistration.shouldAttempt("t", 0L, 10 * day, 10 * day + 7 * hour))
    }

    @Test
    fun aTokenTheEndpointHasNotSeenIsSentAtOnce() {
        assertTrue(
            PushRegistration.shouldAttempt(
                token = "new",
                lastRegisteredAt = 10 * day,
                lastAttemptAt = 10 * day,
                now = 10 * day + hour,
                registeredToken = "old"
            )
        )
    }

    @Test
    fun theSameTokenAlreadyAcceptedIsNotSentAgainToday() {
        assertFalse(
            PushRegistration.shouldAttempt(
                token = "same",
                lastRegisteredAt = 10 * day,
                lastAttemptAt = 10 * day,
                now = 10 * day + hour,
                registeredToken = "same"
            )
        )
    }

    @Test
    fun aNewTokenIsSentAtOnceEvenIfTodaySucceeded() {
        assertTrue(PushRegistration.shouldAttempt("t", 10 * day, 10 * day, 10 * day + hour, force = true))
    }
}
