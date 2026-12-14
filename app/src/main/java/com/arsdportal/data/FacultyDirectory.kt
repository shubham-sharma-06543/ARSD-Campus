package com.arsdportal.data

import org.jsoup.nodes.Document
import java.util.Locale

/**
 * The college's own staff list, and the rule for naming a teacher from it.
 *
 * The timetable module inside the portal carries a complete teacher list in one dropdown, which
 * is the only complete staff list anywhere: the public site has no faculty directory at all. It
 * is read from the option value, never the label, because a label can be truncated ("ROUSHAN KU"
 * against a value of "ROUSHAN KUMAR").
 *
 * The portal prints the same teacher in four places, in three casings, sometimes with a code in
 * brackets and sometimes with a paper section after a comma. One list plus one comparison gives
 * the same name everywhere, which is what the screens need.
 */
object FacultyDirectory {

    data class Teacher(val name: String, val code: String)

    /** Reads the teacher dropdown. Placeholder options are skipped, not turned into teachers. */
    fun parse(doc: Document): List<Teacher> {
        val options = doc.select("select[id$=ddlfaculty] option, select[id$=ddlFaculty] option, select[id*=ddlfaculty i] option")
        if (options.isEmpty()) return emptyList()
        val out = LinkedHashMap<String, Teacher>()
        options.forEach { option ->
            val value = option.attr("value").trim()
            val label = option.text().trim()
            if (value.isBlank() || value == "0" || value == "-1") return@forEach
            if (label.contains("select", ignoreCase = true) || value.contains("select", ignoreCase = true)) return@forEach
            val code = Regex("\\(([^)]+)\\)").find(label)?.groupValues?.get(1)?.trim().orEmpty()
            val name = if (value.isNotBlank() && !value.all { it.isDigit() }) value else stripCode(label)
            if (name.isBlank()) return@forEach
            val key = code.uppercase(Locale.US).ifBlank { name.uppercase(Locale.US) }
            if (!out.containsKey(key)) out[key] = Teacher(name = name, code = code)
        }
        return out.values.toList()
    }

    /**
     * The name to show for a teacher as some page printed them: the directory's spelling when the
     * teacher can be identified, and the page's own name otherwise. Never a code, never a section.
     */
    fun canonicalName(raw: String, teachers: List<Teacher>): String {
        val cleaned = stripCode(raw)
        if (cleaned.isBlank()) return ""
        if (teachers.isEmpty()) return cleaned
        val code = Regex("\\(([^)]+)\\)").find(raw)?.groupValues?.get(1)?.trim().orEmpty()
        if (code.isNotBlank()) {
            teachers.firstOrNull { it.code.equals(code, ignoreCase = true) }
                ?.let { return it.name }
        }
        val wanted = normalize(cleaned)
        teachers.firstOrNull { normalize(it.name) == wanted }?.let { return it.name }
        // A truncated label still has to resolve when unambiguous: "ROUSHAN KU" -> "ROUSHAN KUMAR".
        if (wanted.length >= 6) {
            val prefixMatches = teachers.filter { teacher ->
                val full = normalize(teacher.name)
                full.isNotBlank() && full.startsWith(wanted)
            }
            if (prefixMatches.size == 1) return prefixMatches.first().name
        }
        return cleaned
    }

    /** Removes a bracketed code and anything from ", Paper Sec:" onward. */
    fun stripCode(raw: String): String {
        var value = raw.trim()
        if (value.isEmpty()) return ""
        value = value.replace(Regex("(?i),\\s*paper\\s*sec[^,]*$"), "")
        value = value.replace(Regex("^\\s*\\([A-Za-z0-9 .]{2,}\\)\\s*"), "")
        value = value.replace(Regex("\\s*\\([A-Za-z0-9 .]{2,}\\)"), " ")
        return value.replace(Regex("\\s+"), " ").trim().trimEnd(',', '-', ':').trim()
    }

    private val honorifics = Regex("\\b(dr|mr|mrs|ms|prof|professor|shri|smt|sri)\\b")

    /** A name without punctuation or titles, for comparison only. Never for display. */
    private fun normalize(raw: String): String =
        raw.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(honorifics, " ")
            .replace(Regex("\\s+"), " ")
            .trim()
}
