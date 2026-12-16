package com.arsdportal.core

import java.util.Locale

/**
 * The semester a portal page or a college sheet prints, read the same way everywhere.
 *
 * Two functions used to read it, and they disagreed. The timetable's parser understood
 * "Semester V", "V (2026-27)" and "Part III"; the date sheet's only accepted a bare numeral
 * or a bare roman numeral, so "Semester V" read as 5 for the timetable and as nothing at all
 * for the date sheet, and the sitting was dropped without a word. There is one reader now.
 */
object SemesterText {

    /** Roman numerals I to VIII, as the portal and the college sheets print them. */
    fun roman(raw: String): Int? = when (raw.trim().uppercase(Locale.US).trimEnd('.')) {
        "I" -> 1
        "II" -> 2
        "III" -> 3
        "IV" -> 4
        "V" -> 5
        "VI" -> 6
        "VII" -> 7
        "VIII" -> 8
        else -> null
    }

    /**
     * The semester number in a string, or null when the string states none.
     *
     * Digits and roman numerals are read independently: "V (2026-27)" carries both, and the
     * year is not a semester. A year on its own ("2026-27") states no semester, which is why
     * the digit run has to fall in 1..8 to count.
     */
    fun number(raw: String): Int? {
        val v = raw.trim().uppercase(Locale.US)
        if (v.isEmpty()) return null
        v.toIntOrNull()?.let { n -> if (n in 1..8) return n }
        Regex("\\d+").find(v)?.value?.toIntOrNull()?.let { n -> if (n in 1..8) return n }
        return Regex("\\b(VIII|VII|VI|IV|V|III|II|I)\\b", RegexOption.IGNORE_CASE)
            .findAll(v)
            .mapNotNull { roman(it.value) }
            .firstOrNull { it in 1..8 }
    }

    /** The semester as the digits the date sheets print, or "" when the string states none. */
    fun arabic(raw: String): String = number(raw)?.toString().orEmpty()
}
