package com.arsdportal.data

/**
 * The line that says where the information on a screen stands. It is a line on the screen rather
 * than a passing message, because a student has to be able to read it at any moment: when the
 * information was last fetched from the portal, and whether what is shown is live or saved.
 */
fun syncStatusText(
    fetchedAt: Long,
    freshness: DataFreshness,
    liveClock: String,
    savedClock: String
): String = when {
    fetchedAt <= 0L -> "Nothing fetched from the portal yet."
    freshness == DataFreshness.FRESH -> "Updated from the portal at $liveClock."
    else -> "Showing saved data from $savedClock. Not fetched since."
}

/**
 * What the line says when the college site's certificate cannot be trusted. It is a plain fact
 * with the reason new data cannot arrive, not a warning about the app.
 */
fun certificateStatusText(savedClock: String, hasSavedData: Boolean): String =
    if (hasSavedData) {
        "The college site's security certificate has a problem, so new data cannot be fetched until it is fixed. Showing saved data from $savedClock."
    } else {
        "The college site's security certificate has a problem, so new data cannot be fetched until it is fixed."
    }

/**
 * What is happening right now, in one line, from the app's own state. Every load and every failure
 * ends up here, so a student who cannot see a spinner still hears that something started, that it
 * finished, or that it failed, and the same words are on screen at the same time.
 *
 * One mechanism, not a message per screen: the line under the title is drawn on every screen and
 * announced as it changes.
 */
fun backgroundStatusText(
    loginBusy: Boolean,
    syncing: Boolean,
    examBusy: Boolean,
    noticesLoading: Boolean,
    studyNotesLoading: Boolean,
    pyqLoading: Boolean,
    syllabiLoading: Boolean,
    calendarLoading: Boolean,
    eventsLoading: Boolean,
    scholarshipsLoading: Boolean,
    helpDeskLoading: Boolean,
    deptTimetablesLoading: Boolean,
    autoTimetableLoading: Boolean,
    qbankLoading: Boolean,
    noticesError: String?,
    examProblem: String?
): String? = when {
    loginBusy -> "Signing in."
    syncing -> "Updating from the portal."
    examBusy -> "Reading the date sheet."
    noticesLoading -> "Loading notices."
    studyNotesLoading -> "Loading study notes."
    pyqLoading -> "Loading past papers."
    qbankLoading -> "Loading the question bank."
    syllabiLoading -> "Loading the syllabus."
    calendarLoading -> "Loading the academic calendar."
    eventsLoading -> "Loading campus events."
    scholarshipsLoading -> "Loading scholarships."
    helpDeskLoading -> "Loading college contacts."
    deptTimetablesLoading -> "Loading department timetables."
    autoTimetableLoading -> "Building the timetable."
    !noticesError.isNullOrBlank() -> noticesError
    !examProblem.isNullOrBlank() -> examProblem
    else -> null
}

/**
 * The one set of facts a sync fault produces, decided in one place so two screens cannot show the
 * same fault in different words. Home and Settings both read this; null means nothing to say.
 */
data class PortalStatusFacts(
    val sessionExpired: Boolean,
    val isOffline: Boolean,
    val syncError: String?,
    val partialWarnings: List<String>
)

fun portalStatusFacts(
    sessionExpired: Boolean,
    isOffline: Boolean,
    freshness: DataFreshness,
    syncError: String?,
    partialWarnings: List<String>
): PortalStatusFacts? {
    val offline = isOffline || freshness == DataFreshness.OFFLINE
    val warnings = partialWarnings.map { it.trim() }.filter { it.isNotEmpty() }
    return if (sessionExpired || offline || !syncError.isNullOrBlank() || warnings.isNotEmpty()) {
        PortalStatusFacts(sessionExpired, offline, syncError, warnings)
    } else {
        null
    }
}
