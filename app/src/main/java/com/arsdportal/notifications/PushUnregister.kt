package com.arsdportal.notifications

/**
 * The order a sign-out takes the token away in, kept apart from Firebase and from the phone's
 * storage so it can be tested: tell the server, then clear here, whatever the server said.
 *
 * A failed call must never hold up a sign-out, and the local copy must go even when the call
 * fails, because the server's own expiry is the only other thing that would catch it.
 */
internal object PushUnregister {

    /**
     * Returns true when the server took the token back. [clearLocal] and [deleteFirebaseToken]
     * run either way.
     */
    suspend fun run(
        token: String,
        send: suspend (String) -> Boolean,
        clearLocal: () -> Unit,
        deleteFirebaseToken: suspend () -> Unit
    ): Boolean {
        val accepted = if (token.isBlank()) {
            false
        } else {
            try {
                send(token)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Throwable) {
                false
            }
        }
        runCatching { clearLocal() }
        try {
            deleteFirebaseToken()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Throwable) {
            Unit
        }
        return accepted
    }
}
