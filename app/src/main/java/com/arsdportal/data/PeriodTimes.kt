package com.arsdportal.data

import java.util.Locale

/**
 * The period-to-time table a sheet states in its header.
 *
 * The sheets print the period numeral and its time in one of two shapes: inside the header cell
 * ("I\n8:30AM"), or in a row below the period numerals. The count of periods varies - the
 * Mathematics workbook has ten, its seventh-semester tab nine - so the count is read here rather
 * than assumed, and a period the header does not give a time for stays untimed instead of being
 * invented from its index.
 */
object PeriodTimes {

    /** Period label to a start and end in "HH:mm". */
    fun fromRows(rows: List<List<String>>): Map<String, Pair<String, String>> {
        val out = LinkedHashMap<String, Pair<String, String>>()
        // Shape one: the period and its time in the same cell.
        rows.forEach { row ->
            row.forEach { cell ->
                val flat = cell.replace('\n', ' ').trim()
                val m = INLINE.matchEntire(flat) ?: return@forEach
                val period = normalisePeriod(m.groupValues[1])
                val pair = parsePair(m.groupValues[2])
                if (period.isNotBlank() && pair != null && period !in out) out[period] = pair
            }
        }
        if (out.isNotEmpty()) return out
        // Shape two: a row of period numerals with the times in the row below it.
        rows.forEachIndexed { index, row ->
            val labels = row.map { normalisePeriod(it) }
            if (labels.count { it.isNotBlank() } < 2) return@forEachIndexed
            val below = rows.getOrNull(index + 1) ?: return@forEachIndexed
            labels.forEachIndexed { col, period ->
                if (period.isBlank()) return@forEachIndexed
                val pair = parsePair(below.getOrNull(col)?.trim().orEmpty())
                if (pair != null && period !in out) out[period] = pair
            }
        }
        return out
    }

    /**
     * A printed time or time range as a real 24-hour start and end.
     *
     * The header prints "8:30AM" or "8:30-9:30" or "8:30 am to 9:30 am", and nothing else reads it,
     * so it is parsed here into the same shape the rest of the reader expects. A single time ends an
     * hour later, which is the length of every period in these sheets; a range is split as printed.
     */
    fun parsePair(raw: String): Pair<String, String>? {
        val text = raw.replace('.', ':')
        val found = TIME.findAll(text).toList()
        if (found.isEmpty()) return null
        val start = to24(found[0].groupValues[1], found[0].groupValues[2], found[0].groupValues[3])
            ?: return null
        val end = if (found.size > 1) {
            to24(found[1].groupValues[1], found[1].groupValues[2], found[1].groupValues[3], after = start)
        } else {
            val startMin = minutes(start) ?: return null
            format24(startMin + 60)
        } ?: return null
        if (!isBefore(start, end)) return null
        return start to end
    }

    private val TIME = Regex("(\\d{1,2}):(\\d{2})\\s*(?:(am|pm))?", RegexOption.IGNORE_CASE)

    private fun to24(hourRaw: String, minuteRaw: String, meridiem: String, after: String? = null): String? {
        var hour = hourRaw.toIntOrNull() ?: return null
        val minute = minuteRaw.toIntOrNull() ?: return null
        if (minute !in 0..59) return null
        when (meridiem.lowercase(Locale.US)) {
            "am" -> if (hour == 12) hour = 0
            "pm" -> if (hour < 12) hour += 12
            else -> {
                // No meridiem printed: a college timetable runs from morning to evening, so a
                // start before 7 is afternoon, and an end that would fall before its start is
                // afternoon too.
                val candidate = after?.let { minutes(it) } ?: -1
                val printed = minutes("${hour.toString().padStart(2, '0')}:$minuteRaw") ?: return null
                if (after != null && hour < 12 && printed <= candidate) {
                    hour += 12
                } else if (after == null && hour in 1..6) {
                    hour += 12
                }
            }
        }
        if (hour !in 0..23) return null
        return format24(hour * 60 + minute)
    }

    private fun minutes(hhmm: String): Int? {
        val h = hhmm.substringBefore(':').toIntOrNull() ?: return null
        val m = hhmm.substringAfter(':').toIntOrNull() ?: return null
        return h * 60 + m
    }

    private fun format24(totalMinutes: Int): String =
        String.format(Locale.US, "%02d:%02d", (totalMinutes / 60) % 24, totalMinutes % 60)

    private fun isBefore(start: String, end: String): Boolean {
        val s = minutes(start) ?: return false
        val e = minutes(end) ?: return false
        return e > s
    }

    /** "I", "iv", "10" as a period label, or blank when the cell is not one. */
    fun normalisePeriod(raw: String): String {
        val t = raw.trim().uppercase(Locale.US)
        return when {
            t.matches(Regex("[IVX]{1,5}")) -> t
            t.matches(Regex("\\d{1,2}")) -> t
            else -> ""
        }
    }

    /** A header cell holding a period and a time, in either order. */
    private val INLINE = Regex("^([IVX]{1,5}|\\d{1,2})\\s+(\\d{1,2}[:.]\\d{2}\\s*(?:AM|PM)?(?:\\s*[-–]\\s*\\d{1,2}[:.]\\d{2}\\s*(?:AM|PM)?)?)$", RegexOption.IGNORE_CASE)
}
