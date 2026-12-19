package com.arsdportal.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The one message a student copies when the updater misbehaves.
 *
 * It has to be readable by a person who is not a developer, it has to carry the version and the
 * steps, and it must not turn a missing part into the word "null".
 */
class UpdateDiagnosticsTest {

    private fun full() = UpdateDiagnostics.message(
        appVersion = "4.3.0",
        versionCode = 197,
        androidRelease = "14",
        androidApi = 34,
        phone = "Xiaomi M2101K6P",
        steps = "2026-12-19 15:01:02 · download-start · v4.3.0\n2026-12-19 15:02:44 · download-failed · stopped",
        lastCrash = "2026-12-19 14:00:00 · v4.3.0 (197) · IllegalStateException: stopped"
    )

    @Test
    fun theReportCarriesTheVersionThePhoneAndTheSteps() {
        val text = full()
        assertTrue(text.contains("4.3.0 (197)"))
        assertTrue(text.contains("Android 14 (API 34)"))
        assertTrue(text.contains("Xiaomi M2101K6P"))
        assertTrue(text.contains("download-start"))
        assertTrue(text.contains("Last crash"))
    }

    @Test
    fun nothingIsPrintedAsNull() {
        val text = UpdateDiagnostics.message(
            appVersion = "",
            versionCode = 0,
            androidRelease = "",
            androidApi = 0,
            phone = "",
            steps = null,
            lastCrash = null
        )
        assertFalse(text.contains("null", ignoreCase = true))
        assertTrue(text.contains("unknown"))
        assertTrue(text.contains("not recorded anything"))
    }

    @Test
    fun everyStepIsOnItsOwnLine() {
        val text = full()
        val stepLines = text.lines().filter { it.startsWith("- ") }
        assertTrue(stepLines.size >= 2)
    }
}
