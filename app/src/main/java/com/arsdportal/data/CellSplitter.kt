package com.arsdportal.data

import java.util.Locale

/**
 * Cells that hold more than one class.
 *
 * The AEC, SEC and VAC sheets print several departments' classes in one cell, joined with "&":
 * "BSc Phy (H) Sec A EVS Practical BL SMB & BSc Maths (H) sec A S EVS Theory R 06 VN". Read whole,
 * that is one unreadable line; split blindly, a stray "&" turns one class into two half-classes.
 *
 * So a split happens only when every part independently looks like a class, meaning each carries a
 * subject token and something that reads as a room or a section. If any part fails, the cell stays
 * one entry and is left for the student to assign.
 */
object CellSplitter {

    /** The classes a cell holds: the whole cell when it cannot be split with confidence. */
    fun splitCombined(raw: String): List<String> {
        val parts = splitTopLevel(raw)
        if (parts.size <= 1) return listOf(raw)
        if (parts.any { !looksLikeClass(it) }) return listOf(raw)
        return parts
    }

    /** Split on "&" at the top level only: a "&" inside parentheses belongs to a note, not a class. */
    fun splitTopLevel(raw: String): List<String> {
        val out = ArrayList<String>()
        val sb = StringBuilder()
        var depth = 0
        for (ch in raw) {
            when {
                ch == '(' || ch == '[' -> { depth++; sb.append(ch) }
                ch == ')' || ch == ']' -> { if (depth > 0) depth--; sb.append(ch) }
                ch == '&' && depth == 0 -> { out.add(sb.toString().trim()); sb.setLength(0) }
                else -> sb.append(ch)
            }
        }
        out.add(sb.toString().trim())
        return out.filter { it.isNotBlank() }
    }

    /** A part looks like a class when it names a subject and says where, or for which section. */
    fun looksLikeClass(part: String): Boolean {
        val tokens = part.split(Regex("\\s+")).filter { it.isNotBlank() }
        val hasSubject = tokens.any { looksLikeSubjectToken(it) }
        if (!hasSubject) return false
        val hasPlace = tokens.any { RoomCode.isRoom(it) } || SectionMarker.fromText(part) != null
        return hasPlace
    }

    /** Words that describe a class without naming one. */
    private val NOT_A_SUBJECT = Regex(
        "^(?:TUTORIAL|THEORY|PRACTICAL|PRAC|TUT|LAB|SEM|SEMESTER|SEC|SECTION|GUEST|" +
            "I|II|III|IV|V|VI|VII|VIII)$",
        RegexOption.IGNORE_CASE
    )
    private val TITLE = Regex("^(?:DR|PROF|MR|MS|MRS)\\.?$", RegexOption.IGNORE_CASE)
    private val SECTION_TOKEN = Regex("^[IVX]{1,4}[-–][A-F]$", RegexOption.IGNORE_CASE)

    private fun looksLikeSubjectToken(token: String): Boolean {
        val clean = token.trim().trim(',', '.', '(', ')', '/')
        if (clean.length < 2) return false
        if (!clean.any { it.isLetter() }) return false
        if (RoomCode.isRoom(clean)) return false
        if (NOT_A_SUBJECT.matches(clean)) return false
        if (TITLE.matches(clean)) return false
        if (SECTION_TOKEN.matches(clean)) return false
        return true
    }
}
