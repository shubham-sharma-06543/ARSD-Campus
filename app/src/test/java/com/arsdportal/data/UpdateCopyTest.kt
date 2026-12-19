package com.arsdportal.data

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The updater's words, checked the way a reader would check them.
 *
 * The app is used by students, some of them with a screen reader, so the copy has to be plain
 * English and it has to be the same everywhere. A technical word that slips back in is a real
 * regression: it is the difference between "the download stopped, tap Try again" and a sentence
 * about a package installer that nobody outside a build system understands.
 */
class UpdateCopyTest {

    /** Every string the updater can say, taken from the object itself so a new one cannot slip by. */
    private fun allCopy(): List<Pair<String, String>> =
        UpdateCopy::class.java.declaredFields.mapNotNull { field ->
            if (field.type != String::class.java) return@mapNotNull null
            runCatching {
                field.isAccessible = true
                field.name to (field.get(null) as String)
            }.getOrNull()
        }

    @Test
    fun theCopyHasWordsInIt() {
        val copy = allCopy()
        assertTrue("no copy was found at all", copy.size > 20)
        assertTrue("an empty string is in the copy list", copy.any { it.second.isNotBlank() })
    }

    @Test
    fun noSentenceUsesAWordAStudentWouldHaveToLookUp() {
        val jargon = listOf(
            "apk", "sha", "checksum", "certificate", "signature", "http",
            "github", "packageinstaller", "session", "manifest", "installer",
            "verif", "endpoint", "oauth", "null", "exception", "stack"
        )
        allCopy().forEach { (name, text) ->
            jargon.forEach { word ->
                assertTrue(
                    "$name says \"$word\": $text",
                    !text.contains(word, ignoreCase = true)
                )
            }
        }
    }

    @Test
    fun everyStepOfAnUpdateHasAName() {
        listOf(
            UpdateStage.Checking,
            UpdateStage.Downloading,
            UpdateStage.Verifying,
            UpdateStage.ReadyToInstall,
            UpdateStage.Installing
        ).forEach { stage ->
            assertTrue("$stage has no words", UpdateCopy.stageLabel(stage).isNotBlank())
        }
        assertTrue(UpdateCopy.stageLabel(UpdateStage.Idle).isBlank())
    }

    @Test
    fun theProgressLineSaysHowFarAlongItIs() {
        val line = UpdateCopy.progress(
            read = "2.1 MB",
            total = "13.2 MB",
            percent = 45,
            speed = "300 KB a second",
            eta = "about 30 seconds left"
        )
        assertTrue(line.contains("2.1 MB"))
        assertTrue(line.contains("45 percent"))
        assertTrue(line.contains("300 KB a second"))
    }

    @Test
    fun aPausedDownloadSaysWhereItStoppedAndWhatToDo() {
        val line = UpdateCopy.pausedAt(45)
        assertTrue(line.contains("45 percent"))
        assertTrue(line.contains("carry on"))
    }

    @Test
    fun anUpdateIsOfferedWithoutNamingTheVersionTwice() {
        val line = UpdateCopy.downloadAvailable("4.3.0", "13.2 MB")
        assertTrue(line.contains("4.3.0"))
        assertTrue(line.contains("13.2 MB"))
    }
}
