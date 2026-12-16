package com.arsdportal.data

import java.util.Locale

/**
 * Teacher initials, expanded only when the portal's faculty list gives exactly one answer.
 *
 * The Physics and Chemistry sheets print "APS", "MK+BS(1)" or "GUEST" where other sheets print a
 * name. Expanding those against the faculty list is useful; guessing between two teachers with the
 * same initials is not, so an ambiguous set stays as printed.
 */
object TeacherInitials {

    private val TITLE = Regex("^(?:DR|PROF|MR|MS|MRS|SHRI|SMT)\\.?$", RegexOption.IGNORE_CASE)

    /** The initials a faculty name produces: "Dr. Sumit Prasar" gives "SP". */
    fun initialsOf(name: String): String {
        val words = name.split(' ', ',', '.')
            .map { it.trim() }
            .filter { it.isNotBlank() && !TITLE.matches(it) }
        return words.mapNotNull { w -> w.firstOrNull { it.isLetter() } }
            .joinToString("")
            .uppercase(Locale.US)
    }

    /**
     * The teacher whose initials are exactly these, or null when none or more than one is.
     * A "+" or a trailing "(1)" in the sheet's token is dropped first: "MK+BS(1)" carries two
     * initials and cannot name one teacher, so it resolves to nothing.
     */
    fun expand(initials: String, faculty: List<String>): String? {
        val key = initials.trim().uppercase(Locale.US).filter { it.isLetter() }
        if (key.length < 2) return null
        if (initials.contains('+')) return null
        val hits = faculty.map { it.trim() }.filter { it.isNotBlank() }
            .filter { initialsOf(it) == key }
            .distinct()
        return hits.singleOrNull()
    }
}
