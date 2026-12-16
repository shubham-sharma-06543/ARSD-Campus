package com.arsdportal.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The update-check budget, as arithmetic that can be read without a network. */
class UpdateCheckPolicyTest {

    private val now = 1_000_000_000_000L

    @Test
    fun anAutomaticCheckWaitsSixHours() {
        assertTrue(UpdateCheckPolicy.automaticDue(lastCheckAt = 0L, now = now))
        assertFalse(UpdateCheckPolicy.automaticDue(now - 60 * 60 * 1000L, now))
        assertFalse(UpdateCheckPolicy.automaticDue(now - 5 * 60 * 60 * 1000L, now))
        assertTrue(UpdateCheckPolicy.automaticDue(now - 6 * 60 * 60 * 1000L, now))
    }

    @Test
    fun aManualTapWaitsFiveMinutes() {
        assertTrue(UpdateCheckPolicy.manualDue(lastCheckAt = 0L, now = now))
        assertFalse(UpdateCheckPolicy.manualDue(now - 60_000L, now))
        assertTrue(UpdateCheckPolicy.manualDue(now - 5 * 60_000L, now))
    }

    @Test
    fun aRateLimitPutsTheChecksToSleepForAnHour() {
        val until = UpdateCheckPolicy.cooldownUntil(now)
        assertTrue(UpdateCheckPolicy.inCooldown(until, now + 1L))
        assertTrue(UpdateCheckPolicy.inCooldown(until, now + 59 * 60_000L))
        assertFalse(UpdateCheckPolicy.inCooldown(until, until))
    }
}
