package com.arsdportal.ui.feed

/**
 * The sections of Updates, in the order they are offered.
 *
 * This file holds the rule and nothing that draws a screen, so the order and the section a first
 * visit opens on can be tested without Compose.
 */
enum class UpdatesSection { OWN, WEBSITE }

/**
 * Which sections Updates offers, and in which order: the app's own posts first, then the college
 * website's public notices, for every student whatever year they are in.
 *
 * App posts come first because that is the order he asked for, and because the app's own channel is
 * the one feed every student sees: the college's notices are a link out of the app, while these are
 * posts written for the app itself. The college's restricted first-year channel is not read by the
 * app and has no section here.
 *
 * The comment here used to describe a third section, a college batch channel offered only when it
 * belonged to this student and had something in it. There is no such section and no such read: the
 * app never fetches a batch channel, so the rule described a tab that could not exist.
 *
 * Read on its own so the rule can be tested without drawing the screen.
 */
internal fun updatesSections(): List<UpdatesSection> = listOf(
    UpdatesSection.OWN,
    UpdatesSection.WEBSITE
)

/**
 * The section a first visit opens on: the first one offered, which is the app's own posts.
 *
 * It is the first section rather than a name written here, so the default and the order cannot
 * drift apart: a list that puts another section first opens on that section.
 */
internal fun defaultUpdatesSection(): UpdatesSection = updatesSections().first()

/**
 * The section to open on, given the name this phone remembers the student choosing.
 *
 * A remembered choice beats the default, so a student who reads the college's notices is not put
 * back on app posts every time the app starts. A name this build no longer offers, or nothing
 * remembered at all, opens on the default: the app does not guess at a section it cannot show.
 */
internal fun openingUpdatesSection(storedName: String?): UpdatesSection {
    val stored = storedName?.let { name -> UpdatesSection.entries.firstOrNull { it.name == name } }
    return stored ?: defaultUpdatesSection()
}
