package com.arsdportal.ui.navigation

import com.arsdportal.AcademicsTab
import com.arsdportal.AppRoute
import com.arsdportal.PrimaryTab
import com.arsdportal.data.DocumentKind
import com.arsdportal.data.InAppDocument
import com.arsdportal.ui.profile.LegalPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The back rule, walked the way a student walks it.
 *
 * His rule (Dec 17, 10:26): on an inner screen there is no bottom navigation bar, there is a back
 * arrow at the top left, and back goes to the page he came from, not to a tab root. His example:
 * You -> Legal and policies -> one policy -> back lands on the Legal list -> back again lands on
 * You.
 *
 * These tests hold the two halves of that rule together. One half is what the screen offers (bar
 * or arrow), which every screen gets from [NavGraph.backAffordance] and [NavGraph.showsBottomBar];
 * the other is where back actually goes. A screen that shows an arrow and pops nowhere, or shows
 * the bar on an inner screen, fails here rather than on his phone.
 */
class NavGraphTest {

    private fun document(parentTab: PrimaryTab = PrimaryTab.NOTICES) = AppRoute.DocumentViewer(
        document = InAppDocument(
            title = "Notice",
            url = "https://arsdcollege.ac.in/notice.pdf",
            sourceLabel = "arsdcollege.ac.in",
            kind = DocumentKind.PDF,
            initialSearchQuery = ""
        ),
        parentTab = parentTab
    )

    private fun portal(parentTab: PrimaryTab = PrimaryTab.PROFILE) = AppRoute.WebPortal(
        title = "College portal",
        url = "https://arsdcollege.ac.in/",
        authenticatedPortal = true,
        parentTab = parentTab
    )

    /** Every screen the app can show. A route missing from here is not covered by the checks. */
    private val everyRoute: List<AppRoute> = listOf(
        AppRoute.Home,
        AppRoute.Attendance,
        AppRoute.Academics(AcademicsTab.TIMETABLE),
        AppRoute.Academics(AcademicsTab.STUDY),
        AppRoute.Notices,
        AppRoute.Profile,
        AppRoute.SubjectDetail("paper-1"),
        AppRoute.Settings,
        AppRoute.RecordDetails,
        AppRoute.Connect,
        AppRoute.YourActions,
        AppRoute.CampusHub,
        AppRoute.CampusPictures,
        AppRoute.CampusLinks,
        AppRoute.HelpDesk,
        AppRoute.Scholarships,
        AppRoute.AcademicCalendar,
        AppRoute.Societies,
        AppRoute.Legal,
        AppRoute.Terms,
        AppRoute.Privacy,
        AppRoute.Disclaimer,
        AppRoute.Permissions,
        AppRoute.About,
        AppRoute.AboutUs,
        AppRoute.Credits,
        document(),
        document(PrimaryTab.PROFILE),
        portal()
    )

    // ---- The chain he described, in his order ----

    @Test
    fun youToAPolicyLandsOnTheListThenBackOnYou() {
        // You -> Legal and policies (the list) -> one policy.
        var stack = listOf<AppRoute>(AppRoute.Profile)
        stack = NavGraph.open(stack, AppRoute.Legal)
        stack = NavGraph.open(stack, AppRoute.Privacy)
        assertEquals(
            listOf(AppRoute.Profile, AppRoute.Legal, AppRoute.Privacy),
            stack
        )

        // Back from the policy lands on the list, not on You and not on a tab root.
        stack = NavGraph.back(stack) ?: error("back from a policy has nowhere to go")
        assertEquals(AppRoute.Legal, stack.last())
        assertEquals(2, stack.size)

        // Back from the list lands on You.
        stack = NavGraph.back(stack) ?: error("back from the list has nowhere to go")
        assertEquals(listOf(AppRoute.Profile), stack)
    }

    @Test
    fun everyPolicyOnTheListBehavesTheSameWay() {
        for (page in LegalPage.entries) {
            var stack = NavGraph.open(listOf(AppRoute.Profile), AppRoute.Legal)
            stack = NavGraph.open(stack, page.route)
            assertEquals("${page.name} did not open on the list", page.route, stack.last())
            assertEquals(
                "back from ${page.name} did not land on the list",
                AppRoute.Legal,
                NavGraph.back(stack)?.last()
            )
        }
    }

    // ---- The two halves of the rule, on every screen ----

    @Test
    fun theBarAndTheWayBackAreNeverBothThereAndNeverBothMissing() {
        for (route in everyRoute) {
            val bar = NavGraph.showsBottomBar(route)
            val wayBack = NavGraph.backAffordance(route)
            assertFalse(
                "both the bottom bar and a way back on $route",
                bar && wayBack != BackAffordance.NONE
            )
            assertFalse(
                "neither the bottom bar nor a way back on $route",
                !bar && wayBack == BackAffordance.NONE
            )
        }
    }

    @Test
    fun theBottomBarIsOnTheFiveTabsAndNowhereElse() {
        val withBar = everyRoute.filter { NavGraph.showsBottomBar(it) }
        assertEquals(
            listOf(
                AppRoute.Home,
                AppRoute.Attendance,
                AppRoute.Academics(AcademicsTab.TIMETABLE),
                AppRoute.Academics(AcademicsTab.STUDY),
                AppRoute.Notices,
                AppRoute.Profile
            ),
            withBar
        )
    }

    @Test
    fun everyScreenHangsFromItsOwnTab() {
        for (route in everyRoute) {
            val chain = NavGraph.chainTo(route)
            assertEquals("the chain for $route does not end on it", route, chain.last())
            val root = chain.first()
            assertTrue("the chain for $route does not start on a tab root", NavGraph.isTabRoot(root))
            assertEquals(
                "the chain for $route starts on the wrong tab",
                route.parentTab,
                root.parentTab
            )
        }
    }

    @Test
    fun everyStepInAChainIsTheParentOfTheStepAboveIt() {
        for (route in everyRoute) {
            val chain = NavGraph.chainTo(route)
            for (index in 1 until chain.size) {
                assertEquals(
                    "the page above ${chain[index]} in its chain is not its parent",
                    chain[index - 1],
                    NavGraph.parentOf(chain[index])
                )
            }
        }
    }

    @Test
    fun noScreenIsItsOwnParentAndNoChainLoops() {
        for (route in everyRoute) {
            assertTrue(
                "$route is its own parent",
                NavGraph.parentOf(route) != route
            )
            // chainTo throws if a parent chain ever loops back on itself.
            assertNotNull(NavGraph.chainTo(route))
        }
    }

    // ---- Back ----

    @Test
    fun backFromATabRootGoesHomeAndBackFromHomeLeavesTheApp() {
        for (tab in PrimaryTab.entries) {
            val root = NavGraph.tabRoot(tab)
            // Home is the app's own root, so back from it leaves the app rather than going home -
            // which is what the two assertions under this loop say. Including it here asked the
            // same route to do both things at once.
            if (root == AppRoute.Home) continue
            assertEquals(listOf(AppRoute.Home), NavGraph.back(listOf(root)))
        }
        assertNull("back on Home should leave the app", NavGraph.back(listOf(AppRoute.Home)))
        assertFalse(NavGraph.canGoBack(listOf(AppRoute.Home)))
        assertTrue(NavGraph.canGoBack(listOf(AppRoute.Notices)))
    }

    @Test
    fun backFromAnInnerScreenReturnsToThePageThatOpenedIt() {
        val stack = listOf<AppRoute>(AppRoute.Profile, AppRoute.CampusHub, AppRoute.CampusLinks)
        assertEquals(
            listOf(AppRoute.Profile, AppRoute.CampusHub),
            NavGraph.back(stack)
        )
    }

    @Test
    fun aSubjectReturnsToTheAttendanceListItWasTappedIn() {
        var stack = NavGraph.open(listOf(AppRoute.Attendance), AppRoute.SubjectDetail("paper-1"))
        assertEquals(
            listOf(AppRoute.Attendance, AppRoute.SubjectDetail("paper-1")),
            stack
        )
        stack = NavGraph.back(stack) ?: error("back from a subject has nowhere to go")
        assertEquals(listOf(AppRoute.Attendance), stack)
    }

    // ---- Taps that arrive from outside the app ----

    @Test
    fun aNotificationThatOpensAPolicyStillHasAWayBack() {
        // There is no history when a notification opens a screen, so the chain is built from the
        // route table: the tab, then the pages above the screen, then the screen.
        var stack = NavGraph.chainTo(AppRoute.Privacy)
        assertEquals(
            listOf(AppRoute.Profile, AppRoute.Legal, AppRoute.Privacy),
            stack
        )
        stack = NavGraph.back(stack) ?: error("no way back out of a policy opened by a tap")
        assertEquals(AppRoute.Legal, stack.last())
        stack = NavGraph.back(stack) ?: error("no way back out of the list")
        assertEquals(AppRoute.Profile, stack.last())
        stack = NavGraph.back(stack) ?: error("no way back out of You")
        assertEquals(listOf(AppRoute.Home), stack)
    }

    @Test
    fun aNotificationThatOpensADocumentReturnsToTheTabItBelongsTo() {
        val notice = document(PrimaryTab.NOTICES)
        var stack = NavGraph.chainTo(notice)
        assertEquals(listOf(AppRoute.Notices, notice), stack)
        stack = NavGraph.back(stack) ?: error("no way back out of a document")
        assertEquals(listOf(AppRoute.Notices), stack)

        // The college portal belongs to You, so a tap that opens it comes back to You.
        val collegePortal = portal(PrimaryTab.PROFILE)
        assertEquals(
            listOf(AppRoute.Profile, collegePortal),
            NavGraph.chainTo(collegePortal)
        )
    }

    @Test
    fun aNotificationThatOpensATabIsJustThatTab() {
        for (tab in PrimaryTab.entries) {
            val root = NavGraph.tabRoot(tab)
            assertEquals(listOf(root), NavGraph.chainTo(root))
        }
    }

    // ---- Taps inside the app ----

    @Test
    fun theSameRowTappedTwiceDoesNotStackTheScreenTwice() {
        val once = NavGraph.open(listOf(AppRoute.Profile), AppRoute.Legal)
        val twice = NavGraph.open(once, AppRoute.Legal)
        assertEquals(once, twice)
    }

    @Test
    fun aTabTapClearsEverythingUnderIt() {
        assertEquals(
            listOf(AppRoute.Notices),
            NavGraph.selectTab(PrimaryTab.NOTICES, AcademicsTab.TIMETABLE)
        )
        // Whatever was open in a tab is gone; the tab is the bottom of the stack again.
        assertEquals(listOf(AppRoute.Home), NavGraph.back(listOf(AppRoute.Notices)))
    }

    @Test
    fun switchingAnAcademicsSubTabKeepsTheTabAndDropsWhatWasOpenInIt() {
        assertEquals(
            listOf(AppRoute.Profile, AppRoute.Academics(AcademicsTab.MARKS)),
            NavGraph.withAcademicsTab(
                listOf(AppRoute.Profile, AppRoute.Academics(AcademicsTab.TIMETABLE)),
                AcademicsTab.MARKS
            )
        )
        assertEquals(
            listOf(AppRoute.Home, AppRoute.Academics(AcademicsTab.EXAMS)),
            NavGraph.withAcademicsTab(
                listOf(AppRoute.Home, AppRoute.Academics(AcademicsTab.TIMETABLE), document()),
                AcademicsTab.EXAMS
            )
        )
    }

    @Test
    fun aStudyJumpFromYouReturnsToYou() {
        // A paper's Study action from You: the tab changes, and back returns to You rather than
        // to Home. This is the one link in the app that jumps tabs from inside a screen.
        val stack = NavGraph.openTabFromHere(
            listOf(AppRoute.Profile, AppRoute.Legal, AppRoute.Privacy),
            PrimaryTab.ACADEMICS,
            AcademicsTab.STUDY
        )
        assertEquals(
            listOf(AppRoute.Profile, AppRoute.Academics(AcademicsTab.STUDY)),
            stack
        )
        assertEquals(listOf(AppRoute.Profile), NavGraph.back(stack))
    }

    @Test
    fun aStudyJumpFromHomeReturnsToHome() {
        val stack = NavGraph.openTabFromHere(
            listOf(AppRoute.Home),
            PrimaryTab.ACADEMICS,
            AcademicsTab.STUDY
        )
        assertEquals(listOf(AppRoute.Home, AppRoute.Academics(AcademicsTab.STUDY)), stack)
        assertEquals(listOf(AppRoute.Home), NavGraph.back(stack))
    }

    // ---- The list and the pages it lists ----

    @Test
    fun everyLegalPageIsOnTheListAndHangsUnderIt() {
        for (route in everyRoute) {
            if (route !is AppRoute.LegalPage) continue
            val page = LegalPage.of(route)
            assertNotNull("$route is a legal page but is not on the Legal and policies list", page)
            assertEquals(
                "$route does not hang under the Legal and policies list",
                AppRoute.Legal,
                NavGraph.parentOf(route)
            )
        }
    }

    @Test
    fun theListHasEveryPolicyOnceAndEveryOneHasWords() {
        val routes = LegalPage.entries.map { it.route }
        assertEquals("a policy is listed twice", routes.distinct().size, routes.size)
        for (page in LegalPage.entries) {
            assertTrue("${page.name} has no text", page.body().isNotBlank())
            assertTrue("${page.name} does not mark itself a legal page", page.route is AppRoute.LegalPage)
        }
        // The four pages the app had before the list existed are still the four on it.
        assertTrue(routes.containsAll(listOf(AppRoute.Privacy, AppRoute.Terms, AppRoute.Disclaimer, AppRoute.Permissions)))
    }

    @Test
    fun theLegalListIsAScreenWithAWayBackAndNoBar() {
        assertFalse(NavGraph.showsBottomBar(AppRoute.Legal))
        assertEquals(BackAffordance.ARROW, NavGraph.backAffordance(AppRoute.Legal))
        assertEquals(AppRoute.Profile, NavGraph.parentOf(AppRoute.Legal))
    }
}
