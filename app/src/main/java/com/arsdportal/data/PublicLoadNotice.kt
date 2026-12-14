package com.arsdportal.data

/** The public parts of the college site that the app reads on its own. */
enum class PublicSource(val plural: String) {
    Scholarships("scholarships"),
    Calendar("academic calendar entries"),
    Events("campus events"),
    HelpDesk("help desk contacts"),
    Syllabi("syllabi"),
    Societies("societies"),
    Departments("departments")
}

/**
 * What a public fetch actually did, so the screen can say which of the three facts is true
 * instead of showing an empty list with no reason.
 */
enum class PublicFetchOutcome {
    /** The site answered and the app is showing what it said. */
    Refreshed,

    /** Nothing was fetched because the saved copy is still fresh. */
    FromCache,

    /** The site answered but listed nothing, so any saved copy is what is on screen. */
    EmptyFromSite,

    /** The site could not be reached, so any saved copy is what is on screen. */
    Failed
}

enum class PublicLoadState { NothingFound, CouldNotLoad, ShowingSaved }

/**
 * The sentence a public screen shows when its list is not simply current.
 * [message] says what happened and where; [actionLabel] matches it, so a screen never invites
 * "Load societies" at a site that is down.
 */
data class PublicLoadNotice(
    val state: PublicLoadState,
    val message: String
) {
    val actionLabel: String
        get() = when (state) {
            PublicLoadState.NothingFound -> "Check again"
            PublicLoadState.CouldNotLoad, PublicLoadState.ShowingSaved -> "Try again"
        }
}

/**
 * Decides what a public screen should say, from the fetch outcome and the number of items the
 * screen is about to show. Null means the list is current and needs no explanation.
 */
fun publicLoadNotice(
    source: PublicSource,
    itemCount: Int,
    outcome: PublicFetchOutcome
): PublicLoadNotice? = when (outcome) {
    PublicFetchOutcome.Refreshed, PublicFetchOutcome.FromCache -> null
    PublicFetchOutcome.EmptyFromSite -> if (itemCount > 0) {
        PublicLoadNotice(
            PublicLoadState.ShowingSaved,
            "Showing saved ${source.plural}. arsdcollege.ac.in listed none when it was checked just now."
        )
    } else {
        PublicLoadNotice(
            PublicLoadState.NothingFound,
            "No ${source.plural} were listed on arsdcollege.ac.in just now."
        )
    }
    PublicFetchOutcome.Failed -> if (itemCount > 0) {
        PublicLoadNotice(
            PublicLoadState.ShowingSaved,
            "Showing saved ${source.plural}. They could not be refreshed from arsdcollege.ac.in."
        )
    } else {
        PublicLoadNotice(
            PublicLoadState.CouldNotLoad,
            "Could not load ${source.plural} from arsdcollege.ac.in."
        )
    }
}
