package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Skipping a version, and saying when the app last asked.
 *
 * The bug this guards against is the one that already happened once: a remembered "Later" that
 * silenced updates for good. A skip has to belong to one release, and it has to be reversible.
 */
class UpdateStatusTest {

    @Test
    fun aSkipBelongsToOneReleaseOnly() {
        assertTrue(AppUpdater.isSkipped("v4.3.0", "v4.3.0"))
        assertTrue(AppUpdater.isSkipped("v4.3.0", " v4.3.0 "))
        // A newer release is a different one, so it is still offered.
        assertFalse(AppUpdater.isSkipped("v4.3.1", "v4.3.0"))
        // Nothing skipped means nothing is hidden.
        assertFalse(AppUpdater.isSkipped("v4.3.0", ""))
        // A release with no readable tag cannot be matched, and must not hide everything.
        assertFalse(AppUpdater.isSkipped("", ""))
    }

    @Test
    fun theCheckedLineSaysHowLongAgo() {
        val now = 1_000_000_000_000L
        assertEquals("Not checked yet", UpdateCopy.checkedAgo(now, 0L))
        assertEquals("Checked just now", UpdateCopy.checkedAgo(now, now - 20_000L))
        assertEquals("Checked 1 minute ago", UpdateCopy.checkedAgo(now, now - 60_000L))
        assertEquals("Checked 5 minutes ago", UpdateCopy.checkedAgo(now, now - 5 * 60_000L))
        assertEquals("Checked 2 hours ago", UpdateCopy.checkedAgo(now, now - 2 * 3600_000L))
        assertEquals("Checked yesterday", UpdateCopy.checkedAgo(now, now - 30 * 3600_000L))
        assertEquals("Checked 3 days ago", UpdateCopy.checkedAgo(now, now - 3 * 24 * 3600_000L))
        // A clock that went backwards must not produce "checked in the future".
        assertEquals("Not checked yet", UpdateCopy.checkedAgo(now, now + 60_000L))
    }

    @Test
    fun aSkippedVersionIsSaidSoAndCanBeFoundAgain() {
        assertTrue(UpdateCopy.skippedVersion("4.3.0").contains("4.3.0"))
        assertTrue(UpdateCopy.skippedVersion("4.3.0").contains("Tap to see it again"))
        assertTrue(UpdateCopy.skippedVersion("").contains("Tap to see it again"))
    }

    @Test
    fun theUpdateButtonSaysWhatItDoes() {
        assertEquals("Update now", UpdateCopy.BUTTON_UPDATE_NOW)
        assertEquals("Check now", UpdateCopy.BUTTON_CHECK_NOW)
        assertEquals("Skip this version", UpdateCopy.BUTTON_SKIP)
    }
}
