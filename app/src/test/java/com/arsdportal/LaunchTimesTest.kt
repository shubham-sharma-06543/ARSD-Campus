package com.arsdportal

import com.arsdportal.data.LaunchTimes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The launch line is the only place the app states a number about itself, so it has to be right:
 * a duration in words, and nothing at all when nothing has been recorded.
 */
class LaunchTimesTest {

    @Test
    fun `below a second is stated in milliseconds`() {
        assertEquals("0 ms", LaunchTimes.inWords(0))
        assertEquals("840 ms", LaunchTimes.inWords(840))
        assertEquals("999 ms", LaunchTimes.inWords(999))
    }

    @Test
    fun `a second or more is stated in seconds with one decimal`() {
        assertEquals("1.0 s", LaunchTimes.inWords(1000))
        assertEquals("1.3 s", LaunchTimes.inWords(1340))
        assertEquals("12.5 s", LaunchTimes.inWords(12_500))
    }

    @Test
    fun `no record means no line`() {
        assertNull(LaunchTimes.line(emptyList()))
    }

    @Test
    fun `one launch states itself alone`() {
        assertEquals("Last launch: 1.3 s", LaunchTimes.line(listOf(1340)))
    }

    @Test
    fun `several launches state the newest and the slowest`() {
        assertEquals(
            "Last launch: 1.3 s. Slowest of the last 3: 2.4 s.",
            LaunchTimes.line(listOf(1340, 2400, 900))
        )
    }
}
