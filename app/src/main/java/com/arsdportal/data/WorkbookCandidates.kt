package com.arsdportal.data

import java.util.Locale

/**
 * Which workbooks a student's week is read from, and how their classes merge.
 *
 * Not every workbook where a registered paper's name appears: a class printed in the Physics
 * workbook is a Physics student's class, and the fact that its cell names Digital Empowerment does
 * not make it his. So the set is his own course workbook plus the elective workbooks that carry
 * elective classes, and nothing else.
 */
object WorkbookCandidates {

    /** The elective workbooks: GE, SEC and VAC, and AEC. */
    private val ELECTIVE_WORDS = listOf("GE", "SEC", "VAC", "AEC")

    fun isElectiveWorkbook(title: String): Boolean {
        val u = title.uppercase(Locale.US)
        return ELECTIVE_WORDS.any { w -> Regex("\\b$w\\b").containsMatchIn(u) }
    }

    fun isOwnCourseWorkbook(title: String, courseLabel: String): Boolean {
        val t = normalise(title)
        if (t.isBlank()) return false
        val course = normalise(courseLabel)
        if (course.isBlank()) return false
        // The workbook titles carry the course name and its honours/programme word, so the course's
        // own significant words are what has to appear in the title.
        val words = course.split(' ').filter { it.length >= 4 }
        if (words.isEmpty()) return false
        return words.all { t.contains(it) }
    }

    /**
     * The workbooks to read, own course first so that a class printed in two workbooks keeps the
     * one from the student's own course.
     */
    fun candidates(
        links: List<DepartmentTimetableLink>,
        courseLabel: String
    ): List<DepartmentTimetableLink> {
        val own = links.filter { isOwnCourseWorkbook(it.title, courseLabel) }
        val electives = links.filter { isElectiveWorkbook(it.title) && it !in own }
        return (own + electives).distinctBy { it.url }
    }

    /**
     * One week from several workbooks, keeping one copy of a class that appears in more than one.
     *
     * The order of [sources] is the preference: the own course workbook is passed first, so its copy
     * is the one that survives.
     */
    fun mergeWeeks(sources: List<Pair<String, List<AutoTimetableClass>>>): List<AutoTimetableClass> {
        val seen = HashSet<String>()
        val out = ArrayList<AutoTimetableClass>()
        for ((workbook, classes) in sources) {
            for (c in classes) {
                val key = "${c.day}|${c.start}|${c.end}|${c.subject.lowercase(Locale.US)}"
                if (!seen.add(key)) continue
                out.add(if (c.sourceWorkbook.isBlank()) c.copy(sourceWorkbook = workbook) else c)
            }
        }
        return out.sortedWith(compareBy({ it.day }, { ClashDetector.minutesOf(it.start) ?: 0 }))
    }

    private fun normalise(raw: String): String =
        raw.uppercase(Locale.US).replace(Regex("[^A-Z0-9]+"), " ").trim()
}
