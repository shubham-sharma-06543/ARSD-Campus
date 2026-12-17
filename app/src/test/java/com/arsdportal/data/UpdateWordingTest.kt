package com.arsdportal.data

import com.arsdportal.core.InstallIntegrity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The update flow's words, checked as words.
 *
 * Shubham's rule for this app is that a student is never shown a technical word, and the updater
 * is the one place where technical words come naturally: a file type, a hash, a permission, a
 * package. This test reads every string the flow can put in front of a student and fails on any of
 * them, so the rule survives the next change instead of depending on whoever writes it.
 *
 * It also checks the two things a sentence must do on its own: read as a whole sentence, and never
 * ask a student to give something up. Uninstalling would take their sign-in and their synced
 * record with it, so the way out of a foreign install is the updates page, not an uninstall.
 */
class UpdateWordingTest {

    /**
     * Words a student has no use for. The list is deliberately blunt: any one of them on the card
     * is a bug, whatever the sentence around it is trying to explain.
     */
    private val technical = listOf(
        "apk",
        "sha",
        "checksum",
        "hash",
        "manifest",
        "versioncode",
        "version code",
        "unknown sources",
        "package installer",
        "digest",
        "signature",
        "certificate",
        "android",
        "github",
        "installer",
        "package",
        "downgrade",
        "storage",
        "repository",
        "download page"
    )

    /** Every string the update flow holds, taken from the object itself so none is left out. */
    private fun everyString(): List<String> =
        UpdateWords::class.java.declaredFields
            .filter { it.type == String::class.java }
            .mapNotNull { field ->
                runCatching {
                    field.isAccessible = true
                    field.get(UpdateWords) as? String
                }.getOrNull()
            }

    /** The sentences built with a number in them, which the object's fields cannot hold. */
    private fun builtSentences(): List<String> = listOf(
        UpdateWords.progress(0),
        UpdateWords.progress(25),
        UpdateWords.progress(100),
        UpdateWords.notEnoughSpace("18.4 MB", "3.1 MB"),
        UpdateWords.stoppedPartWay("4.2 MB", "12.3 MB"),
        UpdateWords.finished("2.6.0"),
        UpdateWords.finished(""),
        InstallIntegrity.MESSAGE,
        manualInstallNotice(manualInstallNeeded = true, reason = null)!!
    )

    /** The short pieces that are added to the end of a longer line, such as a size. */
    private fun fragments(): List<String> = listOf(
        AppUpdater.formatSize(9177519),
        AppUpdater.formatSize(512),
        AppUpdater.formatSpeed(1572864),
        AppUpdater.formatSpeed(2048),
        AppUpdater.formatEta(3),
        AppUpdater.formatEta(180)
    )

    @Test
    fun noStringNamesAFileTypeAPermissionOrAHash() {
        val all = everyString() + builtSentences() + fragments()
        assertTrue("nothing was collected to check", all.size > 20)
        all.forEach { text ->
            technical.forEach { word ->
                assertFalse("a string names \"$word\": $text", text.lowercase().contains(word))
            }
        }
    }

    @Test
    fun everyLongStringIsAWholeSentence() {
        val prose = (everyString() + builtSentences()).filter { it.length > 60 }
        assertTrue("no prose was collected", prose.size > 10)
        prose.forEach { sentence ->
            assertTrue("not capitalised: $sentence", sentence.first().isUpperCase())
            assertTrue("no full stop: $sentence", sentence.trimEnd().endsWith("."))
        }
    }

    @Test
    fun nothingIsLeftUnfilled() {
        (everyString() + builtSentences() + fragments()).forEach { text ->
            assertTrue("empty string", text.isNotBlank())
            assertFalse("unfilled placeholder: $text", text.contains("%s") || text.contains("{}"))
            assertFalse("exception text: $text", text.contains("null"))
        }
    }

    @Test
    fun theWayOutOfAForeignInstallNeverAsksForAnUninstall() {
        val notice = manualInstallNotice(manualInstallNeeded = true, reason = null)
        assertNotNull(notice)
        assertFalse(notice!!.lowercase().contains("uninstall"))
        assertTrue(notice.lowercase().contains("updates page"))
    }

    @Test
    fun progressIsAnnouncedInWholeQuartersAndNotOnEveryPercent() {
        assertEquals(0, AppUpdater.progressQuarter(0f))
        assertEquals(0, AppUpdater.progressQuarter(0.24f))
        assertEquals(25, AppUpdater.progressQuarter(0.25f))
        assertEquals(50, AppUpdater.progressQuarter(0.5f))
        assertEquals(75, AppUpdater.progressQuarter(0.75f))
        assertEquals(100, AppUpdater.progressQuarter(0.999f))
        assertEquals(100, AppUpdater.progressQuarter(1f))
        // Out of range values are clamped rather than announced as they are.
        assertEquals(0, AppUpdater.progressQuarter(-3f))
        assertEquals(100, AppUpdater.progressQuarter(4f))
    }
}
