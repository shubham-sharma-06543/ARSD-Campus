package com.arsdportal.data

import org.jsoup.Jsoup
import java.util.Locale

/**
 * Previous year papers from a source that actually has them.
 *
 * The college's own question paper page answers "no records" for every combination, and DU's
 * own repositories are gone, so the source is the Ramanujan College library, which publishes
 * papers per session, then per semester group, then per course, with one PDF per paper.
 *
 * Nothing here knows about any particular course. The student's own paper names and semester
 * come from their portal session, and the join is on the printed paper name plus the semester
 * printed in the file name. No paper codes are involved, because no working source indexes by
 * them.
 *
 * Every paper in every source is a scan with an OCR layer: the identity block reads cleanly,
 * the question text often does not. The app says that instead of pretending a search works.
 */
object PyqSource {

    const val BASE_URL = "https://library.ramanujancollege.ac.in"
    const val INDEX_URL = "$BASE_URL/question-paper/"

    data class Session(val label: String, val url: String)

    data class Course(val label: String, val url: String)

    data class Paper(
        val title: String,
        val semester: Int,
        val pdfUrl: String,
        val fileName: String
    )

    private val semesterPattern = Regex("(?i)semester[\\s_-]*(\\d{1,2})")

    /** The sessions the source publishes, in the order the page prints them. */
    fun parseSessions(html: String): List<Session> {
        val doc = Jsoup.parse(html, INDEX_URL)
        val out = LinkedHashMap<String, Session>()
        doc.select("a[href]").forEach { a ->
            val href = a.attr("href").trim()
            if (href.isEmpty() || !href.contains("question-papers/")) return@forEach
            val label = a.selectFirst("h3")?.text()?.trim().orEmpty().ifBlank { a.text().trim() }
            if (label.isEmpty()) return@forEach
            val url = absolute(href)
            out.putIfAbsent(url, Session(label, url))
        }
        return out.values.toList()
    }

    /** The courses printed on one session page, for example "POLITICAL SCIENCE (2025-2026) I,III,V,VII". */
    fun parseCourses(html: String, pageUrl: String): List<Course> {
        val doc = Jsoup.parse(html, pageUrl)
        val out = LinkedHashMap<String, Course>()
        doc.select("div.card").forEach { card ->
            val href = card.selectFirst("a[href]")?.attr("href")?.trim().orEmpty()
            val label = card.selectFirst("h3")?.text()?.trim().orEmpty()
            if (href.isEmpty() || label.isEmpty()) return@forEach
            if (!href.contains("question-paper")) return@forEach
            val url = absolute(href)
            out.putIfAbsent(url, Course(label, url))
        }
        return out.values.toList()
    }

    /** The PDFs printed on one course page. The file name carries the paper and its semester. */
    fun parsePapers(html: String, pageUrl: String): List<Paper> {
        val doc = Jsoup.parse(html, pageUrl)
        val out = LinkedHashMap<String, Paper>()
        doc.select("a[href]").forEach { a ->
            val href = a.attr("href").trim()
            if (!href.lowercase(Locale.US).contains(".pdf")) return@forEach
            val fileName = href.substringAfterLast('/')
            val parsed = parseFileName(fileName) ?: return@forEach
            val url = absolute(href)
            out.putIfAbsent(url, parsed.copy(pdfUrl = url))
        }
        return out.values.toList()
    }

    /**
     * "B.A._H_Political_Science_-_Colonialism_and_Nationalism_in_India_Semester__1st.pdf"
     * becomes "Colonialism and Nationalism in India" in semester 1.
     */
    fun parseFileName(fileName: String): Paper? {
        if (fileName.isBlank()) return null
        var text = fileName.substringBeforeLast('.').replace('_', ' ')
        text = runCatching { java.net.URLDecoder.decode(text, "UTF-8") }.getOrDefault(text)
        text = text.replace(Regex("\\s+"), " ").trim()
        val semester = semesterPattern.find(text)?.groupValues?.get(1)?.toIntOrNull()
        // Drop the course prefix the source prints before the paper name.
        val withoutCourse = text.substringAfter(" - ", text)
        val title = semesterPattern.replace(withoutCourse, " ")
            .replace(Regex("(?i)\\b(question\\s*paper|paper)\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('-', '_', '.', ',')
            .trim()
        if (title.length < 4) return null
        return Paper(title = title, semester = semester ?: 0, pdfUrl = "", fileName = fileName)
    }

    /**
     * The papers that belong to this student: the same printed paper name and the same
     * semester, or nothing. A paper that cannot be matched is dropped rather than guessed at,
     * because a wrong paper is worse than a missing one.
     */
    fun matchStudent(papers: List<Paper>, studentPaperNames: List<String>, semester: Int): List<Paper> {
        if (papers.isEmpty() || studentPaperNames.isEmpty()) return emptyList()
        val wanted = studentPaperNames.map { normalizeName(it) }.filter { it.isNotBlank() }.distinct()
        if (wanted.isEmpty()) return emptyList()
        val inSemester = if (semester > 0) papers.filter { it.semester == semester } else papers
        val exact = inSemester.filter { paper -> wanted.any { it == normalizeName(paper.title) } }
        if (exact.isNotEmpty()) return exact.distinctBy { it.pdfUrl }
        // The portal has its own misspellings, so a paper that is the same set of words in the
        // same semester still counts. Anything less than that is not his paper.
        return inSemester.filter { paper ->
            val tokens = tokensOf(paper.title)
            wanted.any { want -> overlap(want.split(' '), tokens) >= 0.8 }
        }.distinctBy { it.pdfUrl }
    }

    /** The sentence a screen reader hears for one paper. */
    fun sentence(paper: Paper): String {
        val semesterText = if (paper.semester > 0) "Semester ${paper.semester}, " else ""
        return "$semesterText${paper.title} question paper. It is a scanned copy, so text inside it may not read cleanly."
    }

    fun normalizeName(raw: String): String = tokensOf(raw)

    private fun tokensOf(raw: String): String =
        raw.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("(?i)\\b(question|papers?|semester|sem)\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun overlap(a: List<String>, b: String): Double {
        val left = a.filter { it.length > 2 }.toSet()
        if (left.isEmpty()) return 0.0
        val right = b.split(' ').filter { it.length > 2 }.toSet()
        if (right.isEmpty()) return 0.0
        return left.count { it in right }.toDouble() / left.size.toDouble()
    }

    private fun absolute(href: String): String =
        if (href.startsWith("http", ignoreCase = true)) href
        else BASE_URL + (if (href.startsWith("/")) href else "/$href")
}
