package com.arsdportal.core

import com.arsdportal.AcademicsTab
import com.arsdportal.AppRoute

/**
 * Where the app's window refuses screenshots and stays out of the recent-apps picture.
 *
 * The student's own record is not something to leave in a screenshot or in a thumbnail that
 * another person can see over a shoulder: marks, attendance, the full record, a document opened
 * from the portal, a signed-in portal page, and the lock screen itself. Timetable, notices and the
 * college's public pages stay ordinary, because those are the screens a student may want to
 * screenshot or show someone.
 *
 * A plain function over the route, so the rule can be tested without a phone.
 */
fun routeNeedsScreenshotProtection(route: AppRoute, locked: Boolean): Boolean = when {
    locked -> true
    route is AppRoute.Profile -> true
    route is AppRoute.Attendance -> true
    route is AppRoute.SubjectDetail -> true
    route is AppRoute.Academics -> route.tab == AcademicsTab.MARKS || route.tab == AcademicsTab.PAPERS
    route is AppRoute.DocumentViewer -> true
    route is AppRoute.WebPortal -> route.authenticatedPortal
    else -> false
}
