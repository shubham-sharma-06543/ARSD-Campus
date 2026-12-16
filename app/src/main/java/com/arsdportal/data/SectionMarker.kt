package com.arsdportal.data

import java.util.Locale

/**
 * Sections as the college's sheets state them.
 *
 * A section is the worst thing to guess: a sheet for the wrong section looks exactly like a sheet
 * for the right one, and the student is the only one who can tell. So a section is read only from
 * an explicit marker, and a cell that lists several sections at once claims none of them.
 */
object SectionMarker {

    /** "Sec-A", "SEC B", "SECTION-B", "Section A", as one token or two. */
    private val EXPLICIT_TOKEN = Regex("^(?:SEC|SECTION)\\.?\\s*[- ]?\\s*([A-F])$")
    private val EXPLICIT_IN_TEXT = Regex("\\b(?:SEC|SECTION)\\.?\\s*[- ]?\\s*([A-F])\\b", RegexOption.IGNORE_CASE)

    /** A semester token: "SEM 3", "3rd Sem", "III", "I-A". */
    private val SEMESTER_TOKEN = Regex(
        "^(?:SEM|SEMESTER)\\.?\\s*[- ]?\\s*(?:[IVX]{1,4}|\\d{1,2})$|" +
            "^[IVX]{1,4}$|^\\d{1,2}(?:ST|ND|RD|TH)?SEM$|^[IVX]{1,4}[-–][A-F]$|" +
            // The sheets split the semester over three tokens: "H 1st Sem A" is H, 1ST, SEM, A.
            "^\\d{1,2}(?:ST|ND|RD|TH)$|^SEM$",
        RegexOption.IGNORE_CASE
    )

    /** One section's own line inside a multi-section annotation: "A-34", "B- R-37", "D- R- CD5". */
    private val SECTION_LINE = Regex("\\b([A-F])\\s*[-–]\\s*(?=R|\\d|[A-Z]{1,3}\\d)")

    /**
     * A cell that lists several sections at once, such as
     * "(Sec: A-34, B- R-37, C- R-63, D- R- CD5)". That is an annotation about the whole semester,
     * not a class for section B, so it must never select or claim a section.
     */
    fun isMultiSectionAnnotation(text: String): Boolean {
        val lines = SECTION_LINE.findAll(text).count()
        if (lines < 2) return false
        val saysSection = Regex("\\bSEC(?:TION)?\\b", RegexOption.IGNORE_CASE).containsMatchIn(text)
        return saysSection || lines >= 3
    }

    /** The section a piece of text states, or null. Never a letter inside a word or a code. */
    fun fromText(text: String): String? {
        if (isMultiSectionAnnotation(text)) return null
        return EXPLICIT_IN_TEXT.find(text)?.groupValues?.get(1)?.uppercase(Locale.US)
    }

    /**
     * The section a sheet or block name states, or null.
     *
     * Two shapes count: an explicit marker anywhere in the name ("B.Sc(H) PH- Sec-A 1st Sem"), and
     * a single letter that follows a semester token ("I -B", "H 1st Sem A"). A letter inside a word
     * does not count, which is why the B of "B.Sc(H)" is not a section, and neither is the B of a
     * code like "DSC-B".
     */
    fun fromNameTokens(tokens: List<String>): String? {
        val upper = tokens.map { it.uppercase(Locale.US).trim() }.filter { it.isNotBlank() }
        upper.firstNotNullOfOrNull { EXPLICIT_TOKEN.matchEntire(it)?.groupValues?.get(1) }?.let { return it }
        // "SEC" and "A" split into two tokens by the name's punctuation.
        for (i in 0 until upper.size - 1) {
            if (upper[i] == "SEC" || upper[i] == "SECTION" || upper[i] == "SEC." || upper[i] == "SECTION.") {
                val next = upper[i + 1]
                if (next.length == 1 && next[0] in 'A'..'F') return next
            }
        }
        val last = upper.lastOrNull() ?: return null
        if (last.length == 1 && last[0] in 'A'..'F' &&
            upper.dropLast(1).any { SEMESTER_TOKEN.matches(it) }
        ) return last
        return null
    }
}
