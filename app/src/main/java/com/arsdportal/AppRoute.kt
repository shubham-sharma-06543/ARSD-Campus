package com.arsdportal

import com.arsdportal.data.InAppDocument

/**
 * Every place the app can go, named in one file.
 *
 * These types used to sit at the top of AppViewModel.kt, next to the state they are stored in.
 * They are here because where a screen sits, and what back does from it, is one subject, and it
 * is answered in NavGraph (ui/navigation/NavGraph.kt): this file only names the places, and every
 * one of them has a parent declared there. A route added here and not declared there does not
 * compile, which is the point.
 *
 * The package is unchanged, so nothing that already referred to AppRoute, PrimaryTab or
 * AcademicsTab had to change an import.
 */
enum class PrimaryTab(val label: String) {
    HOME("Home"),
    ATTENDANCE("Attendance"),
    ACADEMICS("Academics"),
    NOTICES("Updates"),
    PROFILE("Profile")
}

/**
 * The four destinations of the Academics tab, in the order they are shown.
 *
 * Auto and Papers & Faculty are gone as destinations: the timetable sheet now feeds Timetable
 * directly, a paper's teacher sits under that paper on Marks, and the mentor is no longer in this
 * tab. Syllabus, Notes and PYQs are one destination, Study.
 */
enum class AcademicsTab(val label: String) {
    TIMETABLE("Timetable"),
    MARKS("Marks"),
    EXAMS("Exams"),
    STUDY("Study")
}

sealed interface AppRoute {
    val parentTab: PrimaryTab
    val title: String

    /**
     * A page that belongs on the Legal and policies list.
     *
     * The marker is what makes the group page's promise true: every legal page hangs under the
     * list, so back from one returns to the list and then to You, and a page added later cannot
     * be given the wrong parent by whoever adds it. Its words live in
     * ui/profile/LegalPages.kt, which is also what the list draws, so a new page is one entry
     * there and nothing else.
     */
    sealed interface LegalPage : AppRoute

    data object Home : AppRoute {
        override val parentTab = PrimaryTab.HOME
        override val title = "Home"
    }
    data object Attendance : AppRoute {
        override val parentTab = PrimaryTab.ATTENDANCE
        override val title = "Attendance"
    }
    data class SubjectDetail(val paperId: String) : AppRoute {
        override val parentTab = PrimaryTab.ATTENDANCE
        override val title = "Subject attendance"
    }
    data class Academics(val tab: AcademicsTab = AcademicsTab.TIMETABLE) : AppRoute {
        override val parentTab = PrimaryTab.ACADEMICS
        override val title = "Academics"
    }
    data object Notices : AppRoute {
        override val parentTab = PrimaryTab.NOTICES
        override val title = "Updates"
    }
    data object Profile : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        // Short and true: a combined "Profile and papers" title truncates, and a truncated title is
        // worse than a short one. The two halves name themselves in the bar.
        override val title = "My Profile"
    }
    data object Settings : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Settings"
    }
    /** His whole record, full screen: the four groups of fields and the facts about his papers. */
    data object RecordDetails : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "My details"
    }
    /** His own links, all on one screen. */
    data object Connect : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Connect"
    }
    /** The two college portal pages that are his to fill in. */
    data object YourActions : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Your actions"
    }
    /** The college's pages: one row on the You tab, one screen here. */
    data object CampusHub : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Campus"
    }
    /** The college's pictures, reachable from the You tab. */
    data object CampusPictures : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Campus in pictures"
    }
    data object CampusLinks : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Campus services"
    }
    data object HelpDesk : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "College help desk"
    }
    data object Scholarships : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Scholarships & awards"
    }
    data object AcademicCalendar : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Academic calendar"
    }
    data object Societies : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Societies & clubs"
    }
    /**
     * Every legal page, on one list.
     *
     * His words (Dec 17, 10:25): "you tab me dekh legal links hai uskay liye ek section hee bana
     * de jaisay connect ka hai" - one row on You, like Connect, opening the list of them. The four
     * pages used to be rows on You; they are one row and one list now, and back from a page
     * returns to the list, then to You.
     */
    data object Legal : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Legal and policies"
    }
    data object Terms : LegalPage {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Terms and Conditions"
    }
    data object Privacy : LegalPage {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Privacy Policy"
    }
    data object Disclaimer : LegalPage {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Disclaimer"
    }
    data object AboutUs : LegalPage {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "About the developer"
    }
    /** The permission list, one line each. It used to be half of "Data and permissions". */
    data object Permissions : LegalPage {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Permissions"
    }
    /** How a student deletes what the app holds, and what the college keeps. */
    data object DataDeletion : LegalPage {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Data deletion"
    }
    /** What is collected and why, how long it is kept, consent, the rights, and who to write to. */
    data object Grievance : LegalPage {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Grievance and contact"
    }
    /** Every outside service the app talks to, and what each one receives. */
    data object ThirdParties : LegalPage {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Third-party services"
    }
    /** What works with a screen reader and a large font, and what does not yet. */
    data object Accessibility : LegalPage {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Accessibility statement"
    }
    /** The college's name and crest, the app being unofficial, and the licence on its code. */
    data object Copyright : LegalPage {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Copyright and trademark"
    }
    data object About : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "About ARSD Campus"
    }
    data object Credits : LegalPage {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Credits and testers"
    }
    data class DocumentViewer(
        val document: InAppDocument,
        override val parentTab: PrimaryTab = PrimaryTab.NOTICES
    ) : AppRoute {
        override val title = document.title.ifBlank { "Document viewer" }
    }
    data class WebPortal(
        override val title: String,
        val url: String,
        val authenticatedPortal: Boolean = false,
        override val parentTab: PrimaryTab = PrimaryTab.PROFILE
    ) : AppRoute
}
