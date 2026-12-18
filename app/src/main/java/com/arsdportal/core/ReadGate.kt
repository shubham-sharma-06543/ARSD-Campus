package com.arsdportal.core

import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Concurrency cap for simultaneous public fetches so opening or signing in does not flood
 * shared campus Wi-Fi with parallel connections.
 */
object ReadGate {

    const val MAX_AT_ONCE = 2

    private val permits = Semaphore(MAX_AT_ONCE)

    suspend fun <T> turn(block: suspend () -> T): T = permits.withPermit { block() }
}
