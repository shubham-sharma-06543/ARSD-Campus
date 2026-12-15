package com.arsdportal.notifications

import org.junit.Assert.assertEquals
import org.junit.Test

class SyncLogTest {

    @Test
    fun aShortLogIsKeptWhole() {
        val lines = listOf("a", "b", "c")
        assertEquals(lines, SyncLog.trim(lines, 5))
    }

    @Test
    fun aLongLogKeepsItsNewestLines() {
        val lines = (1..10).map { "line $it" }
        assertEquals(listOf("line 8", "line 9", "line 10"), SyncLog.trim(lines, 3))
    }
}
