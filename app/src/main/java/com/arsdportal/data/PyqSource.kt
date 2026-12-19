package com.arsdportal.data

import org.jsoup.Jsoup
import java.net.URLDecoder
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

    // "Semester  1st" has to lose the ordinal suffix too, or the title ends in "st".
    private val semesterPattern = Regex("(?i)semester[\\s_-]*(\\d{1,2})(?:st|nd|rd|th)?")

    /** The sessions the source publishes, in the order the page prints them. */
    fun parseSessions(html: String): List<Session> {
        val doc = Jsoup.parse(html, INDEX_URL)
        val out = LinkedHashMap<String, Session>()
        doc.select("a[href]").forEach { a ->
            val href = a.attr("href").trim()
            if (href.isEmpty() || !href.contains("question-papers/")) return@forEach
            val label = a.selectFirst("h3")?.text()?.trim().orEmpty().ifBlank { a.text().trim() }
            if (label.isEmpty()) return@forEach
            val url = absolute(href, INDEX_URL) ?: return@forEach
            if (!out.containsKey(url)) out[url] = Session(label, url)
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
            val url = absolute(href, pageUrl) ?: return@forEach
            if (!out.containsKey(url)) out[url] = Course(label, url)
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
            val url = absolute(href, pageUrl) ?: return@forEach
            if (!out.containsKey(url)) out[url] = parsed.copy(pdfUrl = url)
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
        text = runCatching { URLDecoder.decode(text.replace("+", "%2B"), "UTF-8") }.getOrDefault(text)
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
        val matched = LinkedHashMap<String, Paper>()
        for (want in wanted) {
            val exact = inSemester.filter { normalizeName(it.title) == want }
            if (exact.isNotEmpty()) {
                exact.forEach { matched.getOrPut(it.pdfUrl) { it } }
            } else {
                val wTokens = want.split(' ')
                inSemester.filter { paper ->
                    val pTokens = tokensOf(paper.title).split(' ')
                    overlap(wTokens, pTokens) >= 0.8 && overlap(pTokens, wTokens) >= 0.75
                }.forEach { matched.getOrPut(it.pdfUrl) { it } }
            }
        }
        return matched.values.toList()
    }

    /**
     * Picks the source's course branch for a student's own course name.
     *
     * The two sides print the same course differently: the portal says "B.A. (Hons.) Political
     * Science" and the source says "POLITICAL SCIENCE (2025-2026) I,III,V,VII". So the words
     * are compared, with the two abbreviations that actually differ expanded, and the source's
     * branch has to be fully covered by the student's own course name. Nothing is listed per
     * course here: a B.Com student matches B COM H by the same rule that a Political Science
     * student matches POLITICAL SCIENCE.
     */
    fun matchCourse(courses: List<Course>, studentCourseName: String): Course? {
        if (courses.isEmpty()) return null
        val studentTokens = courseTokens(studentCourseName)
        if (studentTokens.isEmpty()) return null
        return courses
            .map { course -> course to courseTokens(course.label) }
            .filter { (_, tokens) -> tokens.isNotEmpty() && studentTokens.containsAll(tokens) }
            .maxByOrNull { (_, tokens) -> tokens.size }
            ?.first
    }

    private val sessionYears = Regex("\\(\\s*\\d{4}\\s*[-\u2013]\\s*\\d{4}\\s*\\)")
    private val romanSemester = Regex("^(i|ii|iii|iv|v|vi|vii|viii)$")

    /** Words that carry meaning in a course name, with the usual abbreviations expanded. */
    fun courseTokens(raw: String): Set<String> {
        // A session printed in brackets is not part of the course name, but "(Hons.)" is.
        val head = sessionYears.replace(raw, " ")
        return head.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(' ')
            .filter { it.isNotBlank() }
            .filterNot { it.matches(Regex("\\d+")) }
            .filterNot { romanSemester.matches(it) }
            .flatMap { word ->
                when (word) {
                    "ba" -> listOf("b", "a")
                    "bcom" -> listOf("b", "com")
                    "bsc" -> listOf("b", "sc")
                    "bba" -> listOf("b", "b", "a")
                    "bms" -> listOf("b", "m", "s")
                    "bvoc" -> listOf("b", "voc")
                    "ma" -> listOf("m", "a")
                    "msc" -> listOf("m", "sc")
                    "mcom" -> listOf("m", "com")
                    "hons", "honours", "hon" -> listOf("h")
                    "prog", "program", "programme" -> listOf("p")
                    else -> listOf(word)
                }
            }
            .filter { it.length > 0 }
            .toSet()
    }

    /** The sentence read aloud for one paper. */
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

    private fun overlap(a: List<String>, b: List<String>): Double {
        val left = a.filter { it.length > 2 }.toSet()
        if (left.isEmpty()) return 0.0
        val right = b.filter { it.length > 2 }.toSet()
        if (right.isEmpty()) return 0.0
        return left.count { it in right }.toDouble() / left.size.toDouble()
    }

    /**
     * The list is cached as plain lines so a second visit is instant and a failed fetch never
     * empties the screen. Tabs separate the fields; a paper title has no tabs in it.
     */
    fun encodeCache(papers: List<Paper>): String =
        papers.joinToString("\n") { paper ->
            listOf(paper.title, paper.semester.toString(), paper.pdfUrl, paper.fileName)
                .joinToString("\t")
        }

    fun decodeCache(raw: String): List<Paper> {
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence().mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size < 4) return@mapNotNull null
            val semester = parts[1].toIntOrNull() ?: 0
            if (parts[2].isBlank()) return@mapNotNull null
            Paper(title = parts[0], semester = semester, pdfUrl = parts[2], fileName = parts[3])
        }.toList()
    }

    private fun absolute(href: String, baseUrl: String): String? =
        CollegeWebsiteClient.resolveSafeHttps(baseUrl, href)
}
