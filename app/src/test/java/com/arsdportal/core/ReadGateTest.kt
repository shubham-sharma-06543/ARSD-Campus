package com.arsdportal.core

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

/** The gate really does hold the app to two reads at a time. */
class ReadGateTest {

    @Test
    fun noMoreThanTwoReadsRunAtOnce() = runBlocking {
        val inFlight = AtomicInteger(0)
        val peak = AtomicInteger(0)
        val jobs = (1..8).map {
            async {
                ReadGate.turn {
                    val running = inFlight.incrementAndGet()
                    peak.updateAndGet { p -> maxOf(p, running) }
                    delay(20)
                    inFlight.decrementAndGet()
                }
            }
        }
        jobs.awaitAll()
        assertTrue("peak was ${peak.get()}", peak.get() <= ReadGate.MAX_AT_ONCE)
    }
}
