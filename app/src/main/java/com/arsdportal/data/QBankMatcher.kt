package com.arsdportal.data

import java.util.Locale

/**
 * Decides whether a question bank paper is one of the student's registered papers.
 *
 * The previous version compared the first three digits of his paper code with the paper's
 * unique code, which is not a comparison at all: every paper in the university that started
 * with the same three digits counted as his, and the keyword fallback let a longer code that
 * merely ended with his through. A paper now has to be the same paper. When the page prints
 * a code, the code has to match in full; when it prints no code, the name has to match in
 * full after years and filler words are removed. Anything else is not his.
 */
object QBankMatcher {

    data class Match(
        val paperCode: String,
        val paperName: String,
        val year: String
    )

    private val yearPattern = Regex("\\b(19|20)\\d{2}\\b")
    private val filler = Regex("\\b(question|questions|paper|papers|upc|du|university|delhi|semester|sem|annual|year|exam|examination)\\b")

    fun match(item: QuestionPaperItem, papers: List<PaperDetail>): Match? {
        if (papers.isEmpty()) return null
        val year = yearPattern.find(item.title)?.value.orEmpty()
        if (item.upc.isNotBlank()) {
            val code = normalizeCode(item.upc)
            if (code.isEmpty()) return null
            val paper = papers.firstOrNull { normalizeCode(it.paperCode) == code } ?: return null
            return Match(paper.paperCode, paper.paperName, year)
        }
        val title = normalizeTitle(item.title)
        if (title.isEmpty()) return null
        val paper = papers.firstOrNull { normalizeTitle(it.paperName) == title } ?: return null
        return Match(paper.paperCode, paper.paperName, year)
    }

    /** Letters and digits only, so "2322 1011 01" and "2322101101" compare equal. */
    fun normalizeCode(raw: String): String =
        raw.filter { it.isLetterOrDigit() }.uppercase(Locale.US)

    /** A title with punctuation, years and filler words removed, for whole name comparison. */
    fun normalizeTitle(raw: String): String =
        raw.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(yearPattern, " ")
            .replace(filler, " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    /** The row a screen reader should hear: no codes, no punctuation soup. */
    @Suppress("UNUSED_PARAMETER")
    fun sentence(item: QuestionPaperItem, match: Match?): String {
        if (match == null) return "Question paper from the university question bank"
        return if (match.year.isNotBlank()) {
            "${match.year} question paper for ${match.paperName}"
        } else {
            "Question paper for ${match.paperName}"
        }
    }

    /** A question bank title without the leading code, for the second line of an unmatched row. */
    fun displayTitle(raw: String): String =
        raw.replace(Regex("^[\\s\\d\\-/:.,]+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { "Question paper" }
}
