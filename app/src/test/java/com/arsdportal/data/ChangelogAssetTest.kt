package com.arsdportal.data

import com.arsdportal.BuildConfig
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The change list ships inside the app, so these tests are what stop it going quietly empty.
 * They read the copy the build puts in assets, which is generated from docs/CHANGELOG.md.
 */
class ChangelogAssetTest {

    private fun asset(): File {
        val candidates = listOf(
            File("src/main/assets/changelog.md"),
            File("../app/src/main/assets/changelog.md"),
            File("app/src/main/assets/changelog.md")
        )
        return candidates.firstOrNull { it.exists() } ?: candidates.first()
    }

    @Test
    fun theShippedListHasNotesForTheRunningVersion() {
        val file = asset()
        assertTrue("the change list asset is missing at ${file.absolutePath}", file.exists())
        val sections = ChangelogNotes.parse(file.readText())
        assertTrue("the change list asset has no versions in it", sections.isNotEmpty())
        val running = sections.firstOrNull { it.first == BuildConfig.VERSION_NAME }
        assertTrue(
            "no shipped notes for ${BuildConfig.VERSION_NAME}; the update screen would show nothing",
            running != null
        )
        val lines = AppUpdater.plainNotes(running!!.second, "")
        assertTrue("the notes for ${BuildConfig.VERSION_NAME} are empty", lines.isNotEmpty())
    }

    @Test
    fun everyVersionInTheShippedListReadsAsPlainLines() {
        val sections = ChangelogNotes.parse(asset().readText())
        sections.forEach { (version, body) ->
            val lines = AppUpdater.plainNotes(body, "")
            assertTrue("no readable notes for $version", lines.isNotEmpty())
            lines.forEach { line ->
                assertTrue("markdown left in $version: $line", !line.contains("**") && !line.startsWith("#"))
            }
        }
    }
}
