package com.arsdportal.core

import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * How many reads the app has in flight at once.
 *
 * Opening the app used to start five to seven reads together — notices, events, the calendar,
 * scholarships, the channel and the student's own record. On the college's shared Wi-Fi that is
 * seven requests racing each other for the same slow link, and the first screen arrives later than
 * it would have with two. Two at a time is enough to keep the screen filling and leaves the
 * college's server alone.
 *
 * One gate for the whole app, so a second screen cannot start its own burst while the first is
 * still going.
 */
object ReadGate {

    const val MAX_AT_ONCE = 2

    private val permits = Semaphore(MAX_AT_ONCE)

    suspend fun <T> turn(block: suspend () -> T): T = permits.withPermit { block() }
}
