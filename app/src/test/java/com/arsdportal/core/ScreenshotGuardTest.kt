package com.arsdportal.core

import com.arsdportal.AcademicsTab
import com.arsdportal.AppRoute
import com.arsdportal.PrimaryTab
import com.arsdportal.data.DocumentKind
import com.arsdportal.data.InAppDocument
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which screens refuse screenshots, as a fact that can be read without a phone. */
class ScreenshotGuardTest {

    @Test
    fun theRecordScreensAreProtected() {
        assertTrue(routeNeedsScreenshotProtection(AppRoute.Profile, locked = false))
        assertTrue(routeNeedsScreenshotProtection(AppRoute.Attendance, locked = false))
        assertTrue(routeNeedsScreenshotProtection(AppRoute.SubjectDetail("p1"), locked = false))
        assertTrue(routeNeedsScreenshotProtection(AppRoute.Academics(AcademicsTab.MARKS), locked = false))
        assertTrue(routeNeedsScreenshotProtection(AppRoute.Academics(AcademicsTab.PAPERS), locked = false))
    }

    @Test
    fun aPortalDocumentAndASignedInPageAreProtected() {
        val document = InAppDocument(title = "Notice", url = "https://arsdcollege.ac.in/a.pdf", kind = DocumentKind.PDF)
        assertTrue(routeNeedsScreenshotProtection(AppRoute.DocumentViewer(document), locked = false))
        assertTrue(
            routeNeedsScreenshotProtection(
                AppRoute.WebPortal(title = "Exam form", url = "https://arsdcollege.in/x", authenticatedPortal = true),
                locked = false
            )
        )
        assertFalse(
            routeNeedsScreenshotProtection(
                AppRoute.WebPortal(title = "Question bank", url = "https://misc.exam.du.ac.in/qbank/", authenticatedPortal = false),
                locked = false
            )
        )
    }

    @Test
    fun theLockScreenAndPublicScreensFollowTheRule() {
        assertTrue(routeNeedsScreenshotProtection(AppRoute.Home, locked = true))
        assertFalse(routeNeedsScreenshotProtection(AppRoute.Home, locked = false))
        assertFalse(routeNeedsScreenshotProtection(AppRoute.Notices, locked = false))
        assertFalse(routeNeedsScreenshotProtection(AppRoute.Academics(AcademicsTab.TIMETABLE), locked = false))
        assertFalse(routeNeedsScreenshotProtection(AppRoute.CampusLinks, locked = false))
    }

    @Test
    fun everyTabHasADecision() {
        // Nothing in the enum may fall through to a screen nobody thought about.
        PrimaryTab.entries.forEach { tab ->
            val route: AppRoute = when (tab) {
                PrimaryTab.HOME -> AppRoute.Home
                PrimaryTab.ATTENDANCE -> AppRoute.Attendance
                PrimaryTab.ACADEMICS -> AppRoute.Academics(AcademicsTab.TIMETABLE)
                PrimaryTab.NOTICES -> AppRoute.Notices
                PrimaryTab.PROFILE -> AppRoute.Profile
            }
            routeNeedsScreenshotProtection(route, locked = false)
        }
    }
}
