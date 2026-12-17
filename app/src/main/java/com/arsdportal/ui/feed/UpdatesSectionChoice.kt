package com.arsdportal.ui.feed

import android.content.Context

/**
 * The section of Updates this phone was last left on.
 *
 * The tab's own state already remembers a section for as long as the app is running. This is for
 * the next start: a student who reads the college's notices should not be dropped back on app posts
 * every time the app opens, and a first visit should land on app posts.
 *
 * A plain preference, not the encrypted store: which half of a tab someone reads is not a fact about
 * the student, and it has to be readable before anything is signed in.
 */
internal object UpdatesSectionChoice {

    private const val PREFS = "updates_section"
    private const val KEY = "chosen"

    /** The name this phone remembers, or null when the student has never chosen a section. */
    internal fun read(context: Context): String? = runCatching {
        prefs(context).getString(KEY, null)
    }.getOrNull()

    /** The section the tab opens on: the remembered one, or the default on a first visit. */
    internal fun opening(context: Context): UpdatesSection = openingUpdatesSection(read(context))

    /** Where [opening] sits in the list the tab offers, so the hoisted index can start there. */
    internal fun startingIndex(context: Context): Int =
        updatesSections().indexOf(opening(context)).coerceAtLeast(0)

    /**
     * Keeps the section the student moved to themselves. It is written only for a section they
     * picked, never for one a "View all" card asked for, so a tap on Home does not quietly become
     * the section every future start opens on.
     */
    internal fun remember(context: Context, section: UpdatesSection) {
        runCatching {
            prefs(context).edit().putString(KEY, section.name).apply()
        }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
