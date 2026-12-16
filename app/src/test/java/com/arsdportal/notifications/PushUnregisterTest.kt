package com.arsdportal.notifications

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A sign-out must take the token off the server exactly once, and must still finish when the
 * server cannot be reached. Both halves are tested here, without a network.
 */
class PushUnregisterTest {

    @Test
    fun aSignOutSendsTheStoredTokenOnceAndThenClears() = runBlocking {
        val sent = ArrayList<String>()
        var cleared = false
        var firebaseDeleted = false

        val accepted = PushUnregister.run(
            token = "token-abc",
            send = { token -> sent.add(token); true },
            clearLocal = { cleared = true },
            deleteFirebaseToken = { firebaseDeleted = true }
        )

        assertEquals(listOf("token-abc"), sent)
        assertTrue(accepted)
        assertTrue(cleared)
        assertTrue(firebaseDeleted)
    }

    @Test
    fun aFailedUnregisterStillFinishesTheSignOut() = runBlocking {
        var cleared = false
        var firebaseDeleted = false

        val accepted = PushUnregister.run(
            token = "token-abc",
            send = { throw java.io.IOException("offline") },
            clearLocal = { cleared = true },
            deleteFirebaseToken = { firebaseDeleted = true }
        )

        assertFalse(accepted)
        assertTrue(cleared)
        assertTrue(firebaseDeleted)
    }

    @Test
    fun aServerThatRefusesStillClearsThePhone() = runBlocking {
        var cleared = false
        val accepted = PushUnregister.run(
            token = "token-abc",
            send = { false },
            clearLocal = { cleared = true },
            deleteFirebaseToken = {}
        )
        assertFalse(accepted)
        assertTrue(cleared)
    }

    @Test
    fun nothingIsSentWhenNoTokenIsStored() = runBlocking {
        val sent = ArrayList<String>()
        var cleared = false
        val accepted = PushUnregister.run(
            token = "",
            send = { token -> sent.add(token); true },
            clearLocal = { cleared = true },
            deleteFirebaseToken = {}
        )
        assertTrue(sent.isEmpty())
        assertFalse(accepted)
        assertTrue(cleared)
    }
}
