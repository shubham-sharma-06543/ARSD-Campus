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
                val time = m.groupValues[2]
                if (period.isNotBlank() && period !in out) out[period] = time to ""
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
                val time = below.getOrNull(col)?.trim().orEmpty()
                if (time.isNotBlank() && period !in out) out[period] = time to ""
            }
        }
        return out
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
