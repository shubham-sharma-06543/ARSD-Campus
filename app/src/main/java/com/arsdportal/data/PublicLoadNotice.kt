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

    /**
     * The site answered but no list could be read from it, so any saved copy is what is on screen.
     * A page that is genuinely empty and a page whose markup changed look identical from here,
     * which is why this never claims the college listed nothing and never deletes the saved copy.
     */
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
    val outcome: PublicFetchOutcome,
    val message: String
) {
    /**
     * The action that matches the fact. It follows the outcome rather than the sentence, because
     * a saved list can be on screen either because the site was unreachable, where retrying is the
     * only thing to do, or because the site answered with nothing, where checking again is right.
     */
    val actionLabel: String
        get() = when (outcome) {
            PublicFetchOutcome.Failed -> "Try again"
            PublicFetchOutcome.EmptyFromSite -> "Check again"
            // These two never produce a notice, so this branch is unreachable in practice.
            PublicFetchOutcome.Refreshed, PublicFetchOutcome.FromCache -> "Try again"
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
            PublicFetchOutcome.EmptyFromSite,
            "Showing the saved ${source.plural}. The college's website answered, but the app could not read a list from it just now."
        )
    } else {
        PublicLoadNotice(
            PublicLoadState.NothingFound,
            PublicFetchOutcome.EmptyFromSite,
            "The college's website answered, but the app could not read a list of ${source.plural} from it just now."
        )
    }
    PublicFetchOutcome.Failed -> if (itemCount > 0) {
        PublicLoadNotice(
            PublicLoadState.ShowingSaved,
            PublicFetchOutcome.Failed,
            "Showing the saved ${source.plural}. The college's website did not answer, so they could not be refreshed."
        )
    } else {
        PublicLoadNotice(
            PublicLoadState.CouldNotLoad,
            PublicFetchOutcome.Failed,
            "Oops. The ${source.plural} could not be loaded from the college's website. Try again in a moment."
        )
    }
}

/** A public list together with what the fetch that produced it actually did. */
data class PublicFetch<T>(val items: List<T>, val outcome: PublicFetchOutcome)

/** Stores or clears the notice for one source. */
fun Map<PublicSource, PublicLoadNotice>.withNotice(
    source: PublicSource,
    notice: PublicLoadNotice?
): Map<PublicSource, PublicLoadNotice> =
    if (notice == null) this - source else this + (source to notice)

/**
 * What a public fetch that has just answered should show. Extracted so the decision can be tested
 * without a phone: a non-empty answer replaces the saved list, an answer with nothing in it keeps
 * the saved list, and a failed fetch keeps it too. Nothing here deletes a saved copy, because an
 * empty page and a page the app failed to understand look identical from here.
 */
fun <T> publicFetchDecision(
    latest: List<T>,
    cached: List<T>,
    failed: Boolean
): PublicFetch<T> = when {
    !failed && latest.isNotEmpty() -> PublicFetch(latest, PublicFetchOutcome.Refreshed)
    !failed -> PublicFetch(cached, PublicFetchOutcome.EmptyFromSite)
    else -> PublicFetch(cached, PublicFetchOutcome.Failed)
}
