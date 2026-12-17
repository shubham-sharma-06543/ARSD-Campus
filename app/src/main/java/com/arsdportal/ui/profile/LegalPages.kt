package com.arsdportal.ui.profile

import com.arsdportal.AppRoute
import com.arsdportal.BuildConfig
import com.arsdportal.data.LegalContent

/**
 * Every legal page the app ships, in the order they are listed, in one place.
 *
 * Two things read this list and nothing else: the screen that draws a page, and the "Legal and
 * policies" group that lists them. A page added here is reachable from both without a second edit,
 * which is why the text, the title a student sees and the route live in one entry instead of three
 * places that can drift apart.
 *
 * The titles and the subtitles are the words the app already uses for these pages, so the row in
 * the list and the heading on the page cannot disagree.
 */
enum class LegalPage(
    val title: String,
    val subtitle: String,
    val route: AppRoute
) {
    DATA_DELETION(
        title = "Data deletion",
        subtitle = "How to remove what the app holds, step by step",
        route = AppRoute.DataDeletion
    ),
    GRIEVANCE(
        title = "Grievance and contact",
        subtitle = "What is collected, how long it is kept, your rights, and who to write to",
        route = AppRoute.Grievance
    ),
    PERMISSIONS(
        title = "Permissions",
        subtitle = "Every permission this app asks for, why, and what a refusal costs",
        route = AppRoute.Permissions
    ),
    THIRD_PARTIES(
        title = "Third-party services",
        subtitle = "Every outside service the app talks to, and what each one receives",
        route = AppRoute.ThirdParties
    ),
    ACCESSIBILITY(
        title = "Accessibility statement",
        subtitle = "What works, what does not yet, and how to report a problem",
        route = AppRoute.Accessibility
    ),
    COPYRIGHT(
        title = "Copyright and trademark",
        subtitle = "The college's name and crest, and what belongs to this app",
        route = AppRoute.Copyright
    ),
    PRIVACY(
        title = "Privacy Policy",
        subtitle = "What stays on your phone, what leaves it, and how to delete it",
        route = AppRoute.Privacy
    ),
    TERMS(
        title = "Terms and Conditions",
        subtitle = "What this app is, what it does not promise, and your account",
        route = AppRoute.Terms
    ),
    DISCLAIMER(
        title = "Disclaimer",
        subtitle = "Not an official college app, and where the official record is",
        route = AppRoute.Disclaimer
    ),
    ABOUT_US(
        title = "About the developer",
        subtitle = "Who made it, why, and how to reach him",
        route = AppRoute.AboutUs
    ),
    CREDITS(
        title = "Credits and testers",
        subtitle = "Who helped, and what each of them did",
        route = AppRoute.Credits
    );

    /** The page's text, from the one place the app keeps it. */
    fun body(): String = when (this) {
        DATA_DELETION -> LegalContent.dataDeletion
        GRIEVANCE -> LegalContent.grievanceAndContact
        PERMISSIONS -> LegalContent.permissions
        THIRD_PARTIES -> LegalContent.thirdPartyServices
        ACCESSIBILITY -> LegalContent.accessibilityStatement
        COPYRIGHT -> LegalContent.copyrightAndTrademark
        PRIVACY -> LegalContent.privacyPolicy
        TERMS -> LegalContent.termsOfUse
        DISCLAIMER -> LegalContent.disclaimerAndPurpose
        // The build line belongs to this page and nowhere else: it answers "which copy is this".
        ABOUT_US -> LegalContent.aboutUs + "\nVersion " + BuildConfig.VERSION_NAME +
            ", build " + BuildConfig.VERSION_CODE + ".\n"
        CREDITS -> LegalContent.credits
    }

    companion object {
        /** The page this route draws, or null when the route is not a legal page. */
        fun of(route: AppRoute): LegalPage? = entries.firstOrNull { it.route == route }
    }
}
