package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateNotesTest {

    @Test
    fun notesLoseMarkdownHeadingsBulletsAndLinks() {
        val changelog = """
            ## [2.3.6] - 2026-12-13 (Update flow)

            ### Fixed
            - **One system screen.** The old path opened a chooser first.
            - Rows read as a sentence.
            [Full notes](https://example.test/releases)
        """.trimIndent()
        val notes = AppUpdater.plainNotes(changelog, "Update flow")
        assertTrue(notes.isNotEmpty())
        assertTrue(notes.size <= 6)
        notes.forEach { line ->
            assertFalse(line.contains("**"))
            assertFalse(line.startsWith("#"))
            assertFalse(line.startsWith("-"))
            assertFalse(line.contains("]("))
        }
        assertTrue(notes.any { it.contains("One system screen") })
    }

    @Test
    fun emptyChangelogFallsBackToTheReleaseTitle() {
        assertEquals(listOf("Update flow"), AppUpdater.plainNotes("", "Update flow"))
    }
}
