package com.arsdportal.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * The college's event list split for display: what is still ahead, and how much of the list has
 * already happened.
 *
 * The split happens here, on the way to the screen, and never inside the parser. The fetched list
 * stays whole, so a refresh that returns only past events is still a successful refresh with a
 * real answer behind it, rather than an empty list that reads as "the college listed none".
 */
data class UpcomingEvents(
    val upcoming: List<CampusEventItem>,
    val passedCount: Int,
    /** Events whose date the app could not read. They are kept, not dropped. */
    val undatedCount: Int
) {
    val hasUpcoming: Boolean get() = upcoming.isNotEmpty()
}

/**
 * Splits [events] without changing them. An event dated today counts as upcoming. An event whose
 * date cannot be read is kept in [UpcomingEvents.upcoming], because dropping it would hide
 * something that may still be ahead.
 */
fun splitUpcomingEvents(events: List<CampusEventItem>, nowMillis: Long): UpcomingEvents {
    if (events.isEmpty()) return UpcomingEvents(emptyList(), 0, 0)
    val todayStart = startOfDayMillis(nowMillis)
    val upcoming = ArrayList<CampusEventItem>(events.size)
    var passed = 0
    var undated = 0
    events.forEach { event ->
        val whenMillis = parseEventDateMillis(event.dateText)
        when {
            whenMillis == null -> {
                undated++
                upcoming.add(event)
            }
            whenMillis >= todayStart -> upcoming.add(event)
            else -> passed++
        }
    }
    return UpcomingEvents(upcoming, passed, undated)
}

/**
 * What to say when the college's list arrived but nothing in it is still ahead. Null whenever
 * there is something to show, so a section with events never carries this sentence, and null for
 * an empty list, which needs no explanation here.
 */
fun nothingUpcomingSentence(events: UpcomingEvents): String? {
    if (events.hasUpcoming || events.passedCount <= 0) return null
    return if (events.passedCount == 1) {
        "Nothing is coming up. The college's list has one event and it has already happened."
    } else {
        "Nothing is coming up. The college's list has ${events.passedCount} events and all of them have already happened."
    }
}

/**
 * Reads the date the events list prints, or null when it is not a date this app knows. Kept here
 * rather than in the parser because it decides what is shown, not what is stored.
 */
internal fun parseEventDateMillis(raw: String): Long? {
    val text = raw.trim().replace(Regex("\\s+"), " ")
    if (text.isBlank()) return null
    val ist = TimeZone.getTimeZone("Asia/Kolkata")
    val patterns = listOf(
        "d MMM yyyy", "d MMMM yyyy", "dd MMM yyyy", "dd MMMM yyyy",
        "d-MM-yyyy", "dd-MM-yyyy", "d/M/yyyy", "dd/MM/yyyy", "yyyy-MM-dd"
    )
    patterns.forEach { pattern ->
        val parsed = runCatching {
            val fmt = SimpleDateFormat(pattern, Locale.US)
            fmt.isLenient = false
            fmt.timeZone = ist
            fmt.parse(text)
        }.getOrNull()
        if (parsed != null) return parsed.time
    }
    return null
}

private fun startOfDayMillis(millis: Long): Long {
    val calendar = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata"))
    calendar.timeInMillis = millis
    calendar.set(Calendar.HOUR_OF_DAY, 0)
    calendar.set(Calendar.MINUTE, 0)
    calendar.set(Calendar.SECOND, 0)
    calendar.set(Calendar.MILLISECOND, 0)
    return calendar.timeInMillis
}
