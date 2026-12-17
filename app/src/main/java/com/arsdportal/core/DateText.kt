package com.arsdportal.core

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * A date written the way he asked for it: dd/mm/yyyy, as 14/01/2001.
 *
 * The portal states a date of birth as a day, a month by name and a year ("14 January 2001"), and
 * that is what the record was printing. The date itself is not touched: only the way it is written
 * changes, and the stored value stays exactly as the portal gave it.
 *
 * A value this build cannot read is returned as it came in. Printing half a guess over a real date is
 * worse than printing the date the college wrote, and a field the portal left empty stays empty so
 * the record can say "Not given".
 *
 * The date is read and written in the college's own timezone, the same one every other date in the
 * app is printed in, so a day can never move by one on a phone set to another zone.
 */
fun formatDayMonthYear(raw: String): String {
    val text = raw.trim()
    if (text.isEmpty()) return text
    val zone = TimeZone.getTimeZone("Asia/Kolkata")
    for (pattern in DAY_MONTH_YEAR_INPUTS) {
        val reader = SimpleDateFormat(pattern, Locale.US).apply {
            isLenient = false
            timeZone = zone
        }
        val start = ParsePosition(0)
        val date = runCatching { reader.parse(text, start) }.getOrNull() ?: continue
        // The whole value has to be the date: "14 January 2001 (approx)" is not a date this app
        // can rewrite, and a partial read would print a day the record does not say.
        if (start.index != text.length) continue
        // A year written with two digits is not read at all: which century "01" means is a guess,
        // and a date of birth in year 1 is not a date this record can be showing.
        val year = java.util.GregorianCalendar(zone).apply { time = date }.get(java.util.Calendar.YEAR)
        if (year < 1900 || year > 2100) continue
        val writer = SimpleDateFormat("dd/MM/yyyy", Locale.US).apply { timeZone = zone }
        return writer.format(date)
    }
    return text
}

/**
 * The shapes a date of birth arrives in: the portal's own words first, then the numeric forms, then
 * the machine form. Nothing with a two-digit year is here: which century "01" means is a guess.
 */
private val DAY_MONTH_YEAR_INPUTS = listOf(
    "d MMMM yyyy",
    "d MMM yyyy",
    "d MMMM, yyyy",
    "d MMM, yyyy",
    "d/M/yyyy",
    "d-M-yyyy",
    "d.M.yyyy",
    "yyyy-MM-dd",
    "yyyy/MM/dd"
)
