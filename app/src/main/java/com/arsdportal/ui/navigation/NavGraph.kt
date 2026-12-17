package com.arsdportal.ui.navigation

import com.arsdportal.AcademicsTab
import com.arsdportal.AppRoute
import com.arsdportal.PrimaryTab

/**
 * What the top bar and the bottom bar offer on a screen.
 *
 * There are only three answers, and every screen gives exactly one of them: no way back because
 * the bottom bar is there instead, an arrow, or the word "Back" where an arrow would be too small
 * a target to follow.
 */
enum class BackAffordance {
    NONE,
    ARROW,
    LABELLED_BACK
}

/**
 * Where every screen sits, and what back does from it. The whole app's navigation, in one file.
 *
 * His rule, in his words (Dec 17, 10:26): on an inner screen there is no bottom navigation bar,
 * there is a back arrow at the top left, and back goes to the page he came from, not to a tab
 * root. His example: You -> Legal and policies -> one policy -> back lands on the Legal list ->
 * back again lands on You.
 *
 * Before this file the rule was decided in AppScaffold.kt and the stack was moved by four
 * different functions in AppViewModel.kt, each with its own idea of what to keep: one replaced the
 * whole stack, one spliced from the first Academics entry, one dropped everything after the tab.
 * A screen's parent was therefore whatever its caller happened to do, and a new screen could get
 * its back behaviour wrong without anything failing.
 *
 * Now a screen's parent is declared once, in [parentOf], and everything else is derived from it:
 * the bar, the arrow, the stack after a tap, the stack after back, and the chain a notification
 * opens. [parentOf] is a `when` with no `else`, so adding a route to AppRoute and not declaring
 * its parent here is a compile error rather than a screen that traps the student.
 */
object NavGraph {

    /** How deep a chain may be before we call it a cycle. Nothing in the app comes close. */
    private const val MAX_DEPTH = 32

    /** The root of one of the five tabs. */
    fun tabRoot(tab: PrimaryTab, academicsTab: AcademicsTab = AcademicsTab.TIMETABLE): AppRoute =
        when (tab) {
            PrimaryTab.HOME -> AppRoute.Home
            PrimaryTab.ATTENDANCE -> AppRoute.Attendance
            PrimaryTab.ACADEMICS -> AppRoute.Academics(academicsTab)
            PrimaryTab.NOTICES -> AppRoute.Notices
            PrimaryTab.PROFILE -> AppRoute.Profile
        }

    /**
     * The page a screen belongs under, or null for a tab root.
     *
     * This is the page back returns to when the screen was opened cold - from a notification, a
     * widget, a deep link - because there is no history to return to then. When there is history,
     * back follows the history, which is the same thing whenever a student walked in normally:
     * the page he came from is the page that opened it.
     */
    fun parentOf(route: AppRoute): AppRoute? = when (route) {
        // The five tabs. Nothing sits above them; back from one of these goes Home, and back from
        // Home leaves the app.
        AppRoute.Home,
        AppRoute.Attendance,
        is AppRoute.Academics,
        AppRoute.Notices,
        AppRoute.Profile -> null

        // A subject opens from the Attendance list it was tapped in.
        is AppRoute.SubjectDetail -> AppRoute.Attendance

        // You's own screens: one row each, opened from You.
        AppRoute.Settings,
        AppRoute.RecordDetails,
        AppRoute.Connect,
        AppRoute.YourActions,
        AppRoute.CampusHub,
        AppRoute.AcademicCalendar,
        AppRoute.About,
        AppRoute.Legal -> AppRoute.Profile

        // The college's pages, which live under Campus rather than directly under You.
        AppRoute.CampusLinks,
        AppRoute.HelpDesk,
        AppRoute.Scholarships,
        AppRoute.Societies,
        AppRoute.CampusPictures -> AppRoute.CampusHub

        // The legal pages themselves. Their parent is the list, so a notification that opens one
        // of them puts the list and You underneath it. One branch for the whole family: a page
        // that marks itself a LegalPage cannot be given a different parent by mistake.
        is AppRoute.LegalPage -> AppRoute.Legal

        // The two pages that only About offers.
        AppRoute.AboutUs,
        AppRoute.Credits -> AppRoute.About

        // A document or a web page belongs to the tab that opened it: a notice's document to
        // Updates, the college portal to You. The route carries that tab already.
        is AppRoute.DocumentViewer -> tabRoot(route.parentTab)
        is AppRoute.WebPortal -> tabRoot(route.parentTab)
    }

    /** True for the five tabs: the only screens that draw the bottom bar. */
    fun isTabRoot(route: AppRoute): Boolean = parentOf(route) == null

    /** The bottom bar is on the five tabs and nowhere else. */
    fun showsBottomBar(route: AppRoute): Boolean = isTabRoot(route)

    /**
     * The way back, and only one of the three, on every screen: the bar where the bar is, the arrow
     * where it is not, and the word "Back" on the one screen whose name is long enough that an
     * arrow alone is easy to miss.
     */
    fun backAffordance(route: AppRoute): BackAffordance = when {
        isTabRoot(route) -> BackAffordance.NONE
        route is AppRoute.SubjectDetail -> BackAffordance.LABELLED_BACK
        else -> BackAffordance.ARROW
    }

    /**
     * The stack a screen opened from outside the app starts on: every page above it, from its tab
     * root down to the screen itself.
     *
     * A notification that opens one policy therefore opens You -> Legal and policies -> the
     * policy, so back walks out the way a student would have walked in, and there is no stack he
     * cannot get out of. For a tab root this is just that one screen.
     */
    fun chainTo(route: AppRoute): List<AppRoute> {
        val chain = ArrayDeque<AppRoute>()
        var cursor: AppRoute? = route
        var depth = 0
        while (cursor != null) {
            require(depth++ < MAX_DEPTH) { "The route table loops above $route" }
            chain.addFirst(cursor)
            cursor = parentOf(cursor)
        }
        return chain.toList()
    }

    /**
     * The stack after a row or a card opens a screen: the same stack with the new screen on top.
     *
     * A route that is already the top is not pushed twice, so a second tap on the same row while
     * the first is still arriving cannot leave two copies to walk back through.
     */
    fun open(stack: List<AppRoute>, route: AppRoute): List<AppRoute> = when {
        stack.isEmpty() -> chainTo(route)
        stack.last() == route -> stack
        else -> stack + route
    }

    /** The stack after a tap in the bottom bar: the tab root, and nothing under it. */
    fun selectTab(tab: PrimaryTab, academicsTab: AcademicsTab): List<AppRoute> =
        listOf(tabRoot(tab, academicsTab))

    /**
     * The stack after a tap on one of Academics' four sub-tabs.
     *
     * They are not screens: they are four views of the one Academics screen, so switching between
     * them pushes nothing and back does not step through them. Anything opened from a sub-tab is
     * dropped, because the student is looking at the tab again, not at what he left open in it.
     */
    fun withAcademicsTab(stack: List<AppRoute>, tab: AcademicsTab): List<AppRoute> {
        val target = AppRoute.Academics(tab)
        val index = stack.indexOfLast { it is AppRoute.Academics }
        return when {
            index >= 0 -> stack.take(index) + target
            stack.isEmpty() -> listOf(target)
            else -> stack + target
        }
    }

    /**
     * The stack after a link that jumps to another tab from inside the app: Study on a paper, from
     * You or from a subject.
     *
     * The tab the student was on stays underneath, so back returns him to the page he left rather
     * than to Home. He asked for this without naming it: back returns to the page you came from.
     * The rest of that tab's history is dropped, because he is no longer in it.
     */
    fun openTabFromHere(
        stack: List<AppRoute>,
        tab: PrimaryTab,
        academicsTab: AcademicsTab
    ): List<AppRoute> {
        val target = tabRoot(tab, academicsTab)
        val origin = stack.firstOrNull() ?: return listOf(target)
        return if (origin == target) listOf(target) else listOf(origin, target)
    }

    /**
     * The stack after back, or null when back has nowhere to go and the app should close.
     *
     * A screen with a page under it returns to that page. A tab root returns to Home, which is the
     * one page every tab hangs off. Home itself has nothing above it, so back there leaves the app,
     * the way every other app on the phone behaves.
     */
    fun back(stack: List<AppRoute>): List<AppRoute>? {
        if (stack.isEmpty()) return null
        if (stack.size > 1) return stack.dropLast(1)
        return if (stack.last() == AppRoute.Home) null else listOf(AppRoute.Home)
    }

    /** Whether the system back gesture has anything to do on this stack. */
    fun canGoBack(stack: List<AppRoute>): Boolean = back(stack) != null
}
