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
