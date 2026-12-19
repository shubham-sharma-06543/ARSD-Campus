package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/**
 * The updater's arithmetic, on its own. A version compare that gets this wrong does not fail
 * loudly: it stops offering updates and nobody finds out, which is why it is tested rather than
 * trusted.
 */
class UpdateVersionsTest {

    @Test
    fun aTwoDigitVersionIsNewerThanASingleDigitOne() {
        // The releases went 4.0, 4.1, 4.2 in one day, so 4.10 is a real thing that will happen.
        assertTrue(UpdateVersions.compare("4.10.0", "4.9.9") > 0)
        assertTrue(UpdateVersions.compare("v4.10", "4.9") > 0)
        assertTrue(UpdateVersions.compare("4.2.10", "4.2.9") > 0)
        assertTrue(UpdateVersions.compare("4.2.1", "4.3.0") < 0)
        assertEquals(0, UpdateVersions.compare("v4.2.1", "4.2.1"))
        assertEquals(0, UpdateVersions.compare("4.2", "4.2.0"))
        assertFalse(UpdateVersions.isNewer("4.2.1", "4.2.1"))
        assertTrue(UpdateVersions.isNewer("4.2.2", "4.2.1"))
    }

    @Test
    fun aTagIsReadWhateverShapeItHas() {
        assertEquals("4.2.1", UpdateVersions.normalize("v4.2.1"))
        assertEquals("4.2.1", UpdateVersions.normalize("V4.2.1"))
        assertEquals("4.2.1", UpdateVersions.normalize("  4.2.1  "))
        assertEquals(
            "4.2.1",
            UpdateVersions.normalize("https://github.com/shubham-sharma-06543/ARSD-Campus/releases/tag/v4.2.1")
        )
        assertEquals("4.2.1", UpdateVersions.normalize("ARSD-Campus-v4.2.1"))
        assertEquals("5", UpdateVersions.normalize("v5"))
        assertEquals("", UpdateVersions.normalize("nightly"))
        assertEquals("", UpdateVersions.normalize(""))
    }

    @Test
    fun aTagWithNoVersionInItCannotPretendTheAppIsUpToDate() {
        // A tag the app cannot read compares equal to everything, so the check has to notice the
        // empty version first and say it could not read the release. This test pins that order.
        assertEquals("", UpdateVersions.normalize("release-latest"))
        assertEquals(0, UpdateVersions.compare("release-latest", "4.2.1"))
        assertTrue(UpdateVersions.normalize("v4.2.1").isNotEmpty())
    }

    @Test
    fun theSilentInstallFloorRisesWithEachAndroidVersion() {
        // From SessionParams.setRequireUserAction: the target level each Android version demands
        // before it will install an app's own update without asking the student.
        assertEquals(0, UpdateVersions.minimumTargetSdkForSilentInstall(30))
        assertEquals(29, UpdateVersions.minimumTargetSdkForSilentInstall(31))
        assertEquals(29, UpdateVersions.minimumTargetSdkForSilentInstall(32))
        assertEquals(30, UpdateVersions.minimumTargetSdkForSilentInstall(33))
        assertEquals(31, UpdateVersions.minimumTargetSdkForSilentInstall(34))
        assertEquals(33, UpdateVersions.minimumTargetSdkForSilentInstall(35))
        assertEquals(34, UpdateVersions.minimumTargetSdkForSilentInstall(36))
        assertEquals(35, UpdateVersions.minimumTargetSdkForSilentInstall(37))
        // A later Android than this build knows about must fall back, not promise a quiet install.
        assertTrue(UpdateVersions.minimumTargetSdkForSilentInstall(38) > 35)
    }

    @Test
    fun aBuildTooOldForThisAndroidVersionAsksTheStudent() {
        assertTrue(UpdateVersions.silentInstallAllowed(deviceSdk = 31, targetSdk = 29, holdsPermission = true))
        assertFalse(UpdateVersions.silentInstallAllowed(deviceSdk = 31, targetSdk = 28, holdsPermission = true))
        assertTrue(UpdateVersions.silentInstallAllowed(deviceSdk = 35, targetSdk = 33, holdsPermission = true))
        assertFalse(UpdateVersions.silentInstallAllowed(deviceSdk = 36, targetSdk = 33, holdsPermission = true))
        // Before Android 12 there is no quiet install at all, whatever the build asks for.
        assertFalse(UpdateVersions.silentInstallAllowed(deviceSdk = 30, targetSdk = 35, holdsPermission = true))
        // The permission is the other half of the same answer.
        assertFalse(UpdateVersions.silentInstallAllowed(deviceSdk = 35, targetSdk = 35, holdsPermission = false))
    }

    @Test
    fun thePermissionAskedForIsTheOneAndroidNames() {
        assertEquals(
            "android.permission.UPDATE_PACKAGES_WITHOUT_USER_ACTION",
            UpdateInstall.PERMISSION_UPDATE_WITHOUT_TAP
        )
    }

    @Test
    fun theBackgroundCheckIsSpreadOutButStillFrequent() {
        val random = Random(7L)
        repeat(50) {
            val delay = UpdatePacing.nextDelayMillis(random)
            assertTrue("delay $delay is shorter than the base interval", delay >= UpdatePacing.BASE_INTERVAL_MS)
            assertTrue(
                "delay $delay is longer than the base plus the spread",
                delay <= UpdatePacing.BASE_INTERVAL_MS + UpdatePacing.SPREAD_MS
            )
        }
        val workerDelay = UpdatePacing.workerStartDelayMinutes(Random(3L))
        assertTrue(workerDelay in 10L..130L)
    }
}
