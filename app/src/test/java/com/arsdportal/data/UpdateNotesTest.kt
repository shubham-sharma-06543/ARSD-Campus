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

    @Test
    fun longChangelogIsCappedAndKeepsNewestTopEntries() {
        val bullets = (1..25).joinToString("\n") { idx ->
            val num = idx.toString().padStart(2, '0')
            "- **Change $num.** Valid release note entry number $num."
        }
        val notes = AppUpdater.plainNotes(bullets, "Release")
        assertEquals(AppUpdater.MAX_PLAIN_NOTES, notes.size)
        assertTrue(notes.first().contains("Change 01"))
        assertFalse(notes.any { it.contains("Change 25") })
    }

    @Test
    fun aReleaseBodyThatIsOnlyLinksNeverBecomesTheChangeList() {
        // This is what the update prompt was showing on a real phone: the generated release body
        // for a release with no pull requests is a compare link and nothing else.
        val body = """
            ## What's Changed

            **Full Changelog**: https://github.com/example/repo/compare/v1.0...v1.1
            https://github.com/example/repo/compare/v1.0...v1.1
        """.trimIndent()
        val notes = AppUpdater.plainNotes(body, "ARSD Campus v1.1", limit = null)
        assertEquals(listOf("ARSD Campus v1.1"), notes)
        notes.forEach { line ->
            assertFalse(line.contains("http"))
            assertFalse(line.contains("Full Changelog"))
        }
    }

    @Test
    fun theUpdatePromptCanAskForEveryLineInsteadOfTheFirstTen() {
        val bullets = (1..25).joinToString("\n") { idx ->
            val num = idx.toString().padStart(2, '0')
            "- **Change $num.** Valid release note entry number $num."
        }
        val all = AppUpdater.plainNotes(bullets, "Release", limit = null)
        assertEquals(25, all.size)
        assertTrue(all.any { it.contains("Change 25") })
        assertEquals(AppUpdater.MAX_PLAIN_NOTES, AppUpdater.plainNotes(bullets, "Release").size)
    }

    @Test
    fun thePromptReadsTheChangeListAsItStoodAtTheReleaseTag() {
        assertEquals(
            "https://raw.githubusercontent.com/shubham-sharma-06543/ARSD-Campus/" +
                "v2.4.15/docs/CHANGELOG.md",
            AppUpdater.changelogRawUrlForTag("v2.4.15")
        )
    }

    @Test
    fun aScrollingPromptGetsWholeSentencesInsteadOfTwoHundredCharacterCuts() {
        val longLine = "- **A long change.** " + "This sentence runs on and on. ".repeat(12)
        val cut = AppUpdater.plainNotes(longLine, "Release", limit = null)
        assertTrue(cut.first().endsWith("..."))

        val whole = AppUpdater.plainNotes(longLine, "Release", limit = null, maxLineLength = null)
        assertFalse(whole.first().endsWith("..."))
        assertTrue(whole.first().length > 250)
        assertTrue(whole.first().endsWith("This sentence runs on and on."))
    }
}
