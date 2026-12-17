package com.arsdportal.data

import java.util.Locale

/** One paper the student is registered for, as the portal lists it. */
data class RegisteredPaper(
    val code: String,
    val name: String,
    val teachers: List<String> = emptyList()
)

/** How a cell in the college's sheet was matched to a registered paper. */
enum class MatchKind { CODE, NAME, NORMALISED_NAME, SHORT_FORM, NEAR_NAME, TEACHER }

sealed interface TimetableMatch {
    data class Resolved(val paper: RegisteredPaper, val kind: MatchKind) : TimetableMatch

    /** The cell names something this student is not registered for, or nothing at all. */
    data object Unresolved : TimetableMatch
}

/**
 * Matches the college's timetable cells to the papers the student is actually registered for.
 *
 * The sheet has no legend and its cells are written by whoever typed them: a paper code, a
 * shortened name, a full name, a teacher's name, or a mixture, with the spelling drift that comes
 * with a typed spreadsheet. Nothing here is guessed from a table of known codes, because a rule
 * written for one department's papers is wrong for the other fifteen workbooks. A cell is resolved
 * only when one of four things is true, in this order of confidence:
 *
 * 1. the cell carries a paper code that the portal lists for this student,
 * 2. the cell is exactly a registered paper's name, once case and punctuation are set aside,
 * 3. one piece of the cell is exactly a registered paper's name,
 * 4. the cell's teacher is a teacher of exactly one registered paper, allowing for the college's
 *    spelling drift ("DR. SUMIT PRASAR" for "Dr. Sumit Prasher").
 *
 * Anything else is unresolved: the caller drops the class and counts it, rather than showing a
 * raw code as if it were a paper.
 */
object TimetableMatcher {

    /** The papers the portal lists for this student, with the teachers it names for each. */
    fun registeredPapers(snapshot: Snapshot?): List<RegisteredPaper> {
        if (snapshot == null) return emptyList()
        val byKey = LinkedHashMap<String, PaperAccumulator>()
        fun add(code: String, name: String, teacher: String) {
            val trimmed = name.trim()
            if (trimmed.isBlank()) return
            val normalizedCode = CourseTimetableEngine.normalizePaperCode(code)
            // A paper is identified by its code when the portal gives one, and by its name when it
            // does not, so the same paper arriving from two pages is one entry.
            val key = normalizedCode.ifBlank { nameKey(trimmed) }
            if (key.isBlank()) return
            val acc = byKey.getOrPut(key) { PaperAccumulator(normalizedCode, trimmed) }
            if (acc.code.isBlank()) acc.code = normalizedCode
            if (teacher.isNotBlank()) acc.teachers.add(teacher.trim())
        }
        snapshot.papers.forEach { add(it.paperCode, it.paperName, it.faculty) }
        snapshot.attendance.forEach { add(it.paperCode, it.paperName, it.faculty) }
        snapshot.tentative.forEach { add(it.paperCode, it.paperName, "") }
        return byKey.values.map { RegisteredPaper(it.code, it.name, it.teachers.toList()) }
    }

    fun resolve(cellText: String, teacherText: String, registered: List<RegisteredPaper>): TimetableMatch {
        if (registered.isEmpty()) return TimetableMatch.Unresolved

        // A cell that is nothing but a registered paper's code, or nothing but its full name, is a
        // class even though it carries no place: some sheets print the code alone in its own cell.
        // Exact only, normalised for case and spacing, so a header ("PAPER CODE", "Subject") is
        // still refused and nothing fuzzy gets through the gate.
        val wholeKey = nameKey(cellText)
        if (wholeKey.length >= 4) {
            registered.filter { nameKey(it.name) == wholeKey }
                .singleOrNull()?.let { return TimetableMatch.Resolved(it, MatchKind.NAME) }
        }
        val wholeCode = CourseTimetableEngine.normalizePaperCode(cellText.trim())
        if (wholeCode.isNotEmpty() && isPaperCodeShape(wholeCode)) {
            registered.filter { CourseTimetableEngine.normalizePaperCode(it.code) == wholeCode }
                .singleOrNull()?.let { return TimetableMatch.Resolved(it, MatchKind.CODE) }
        }
        // A cell that is nothing but a paper's short form ("IIIPT", "CN") is a class the same way:
        // some sheets print the form alone in the cell, with no section and no room. One token only,
        // so a header phrase cannot reach it, and the category, period and course guard inside
        // still refuses GE, DSC-1 and III.
        if (cellText.trim().isNotEmpty() && cellText.trim().none { it.isWhitespace() }) {
            shortFormPaper(cellText, registered)?.let {
                return TimetableMatch.Resolved(it, MatchKind.SHORT_FORM)
            }
        }
        // The same for a piece of the cell: "UPT (Political Theory)" and "Hindi / Dr. Sushma Rani"
        // carry a place-less short form and the paper's own name in brackets or after a slash, and
        // the gate refused them before rule 3 could read the piece.
        chunksOf(cellText).forEach { chunk ->
            val key = nameKey(chunk)
            if (key.length >= 4) {
                registered.filter { nameKey(it.name) == key }
                    .singleOrNull()?.let { return TimetableMatch.Resolved(it, MatchKind.NORMALISED_NAME) }
            }
        }

        // A cell must look like a class before any name, code or short form can be read from it:
        // a subject token plus a place. A header, a department label or a teacher row has neither,
        // and those are exactly the cells that were being claimed. The teacher rule below is the
        // one exception, because a cell that names only a teacher is how some sheets write a class.
        if (!CellSplitter.looksLikeClass(cellText, teacherTokens(registered))) {
            val wanted = teacherKey(teacherText)
            // The key is a first initial plus the surname's consonants, so a four-letter surname
            // ("Iyer") produces a two-letter key and was refused here: the teacher rung never ran
            // for that teacher at all. What decides usability is the surname's own length.
            if (wanted.isNotEmpty() && teacherSurnameLength(teacherText) >= 4) {
                registered.filter { paper -> paper.teachers.any { teacherKey(it) == wanted } }
                    .singleOrNull()?.let { return TimetableMatch.Resolved(it, MatchKind.TEACHER) }
            }
            return TimetableMatch.Unresolved
        }

        // 1. A paper code anywhere in the cell, exact against the portal's own code.
        chunksOf(cellText).forEach { chunk ->
            val code = CourseTimetableEngine.normalizePaperCode(chunk)
            if (code.isNotEmpty() && isPaperCodeShape(code)) {
                registered.filter { CourseTimetableEngine.normalizePaperCode(it.code) == code }
                    .singleOrNull()?.let { return TimetableMatch.Resolved(it, MatchKind.CODE) }
            }
        }

        // 2. The whole cell is exactly one registered paper's name.
        val whole = nameKey(cellText)
        if (whole.length >= 4) {
            registered.filter { nameKey(it.name) == whole }
                .singleOrNull()?.let { return TimetableMatch.Resolved(it, MatchKind.NAME) }
        }

        // 3. One piece of the cell is exactly one registered paper's name.
        chunksOf(cellText).forEach { chunk ->
            val key = nameKey(chunk)
            if (key.length >= 4) {
                registered.filter { nameKey(it.name) == key }
                    .singleOrNull()?.let { return TimetableMatch.Resolved(it, MatchKind.NORMALISED_NAME) }
            }
        }

        // 4. The paper's own short form, derived from its name. This is the rule that places a
        // sheet's "UPT" without any table of codes: the derivation is the general one, so it works
        // the same for every department.
        resolveByShortForm(cellText, registered)?.let { return TimetableMatch.Resolved(it, MatchKind.SHORT_FORM) }

        // 5. A near name: the same number of significant words, every word equal but one, and that
        // one within a couple of letters. This is for the portal's own spelling drift
        // ("INSTITUTAION" for "INSTITUTION") and nothing wider: a different paper that happens to
        // share its first word is not a match.
        nearNameMatch(cellText, registered)?.let { return TimetableMatch.Resolved(it, MatchKind.NEAR_NAME) }

        // 6. The teacher. Read from the caller's separate teacher text AND from the cell itself,
        // because the sheets print the teacher inside the cell ("CNI I-A R-R-1 Prof. Anamika
        // Prasad") and a caller that passes no separate teacher left every such cell unresolved
        // even though the teacher was right there in front of it.
        val wanted = teacherKey(teacherText)
        val byTeacher = registered.filter { paper ->
            paper.teachers.any { t ->
                val k = teacherKey(t)
                k.isNotEmpty() && teacherSurnameLength(t) >= 4 &&
                    (k == wanted || cellNamesTeacher(cellText, t))
            }
        }
        if (byTeacher.size == 1) return TimetableMatch.Resolved(byTeacher.single(), MatchKind.TEACHER)
        if (byTeacher.size > 1) {
            // A teacher can teach more than one paper, and guessing between them would put the
            // wrong class on a student's timetable. The teacher is only accepted when something
            // else in the cell points at one of those papers as well.
            val narrowed = byTeacher.filter { paper ->
                nameKey(cellText).contains(nameKey(paper.name)) ||
                    resolveByShortForm(cellText, listOf(paper)) != null
            }
            if (narrowed.size == 1) return TimetableMatch.Resolved(narrowed.single(), MatchKind.TEACHER)
        }
        return TimetableMatch.Unresolved
    }

    /**
     * Whether the cell itself names this teacher. Compared on the surname's consonant skeleton, so
     * the college's own spelling drift (PRASAR for Prasher) still matches, and only on a surname of
     * four letters or more, so a short word in a paper name cannot stand in for a person.
     */
    /** The surname's own length, which is what makes a teacher key usable evidence. */
    private fun teacherSurnameLength(teacher: String): Int =
        teacher.lowercase(Locale.US).replace(Regex("[^a-z ]+"), " ")
            .trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            .lastOrNull()?.length ?: 0

    private fun cellNamesTeacher(cellText: String, teacher: String): Boolean {
        val words = teacher.lowercase(Locale.US).replace(Regex("[^a-z ]+"), " ")
            .trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val surname = words.lastOrNull() ?: return false
        if (surname.length < 4) return false
        val wanted = consonantSkeleton(surname)
        if (wanted.length < 3) return false
        return cellText.lowercase(Locale.US).split(Regex("[^a-z]+"))
            .filter { it.length >= 4 }
            .any { consonantSkeleton(it) == wanted }
    }

    /**
     * The key a student's assignment is remembered under.
     *
     * Not the whole cell: a cell carries the subject, then a section, a room and a teacher, and
     * the room and the teacher change between postings while the subject does not. So the key is
     * the leading run of words before the first token that is plainly a section, a room, a
     * teacher's title or a time, normalised. "UPT I-A R-T-10 DR. SUMIT PRASAR" and a re-posting
     * reading "UPT I-A R-T-12 DR. SUMIT PRASAR" both reduce to "upt". When the cell opens with a
     * marker there is no leading token, and the whole cell normalised is the key instead.
     */
    fun assignmentKey(cellText: String, papers: List<RegisteredPaper> = emptyList()): String {
        val forms = papers.flatMap { shortForms(it.name) }.toSet()
        val tokens = cellText.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val head = tokens.takeWhile { !isMarkerToken(it, forms) }.joinToString(" ")
        val key = nameKey(head).ifBlank { nameKey(cellText) }
        // A sheet may print the paper's short form where another prints its name. Both are the
        // same assignment, so the key is the paper's own name whenever the head is one of its
        // forms: a re-posting then cannot look like a class the student has never seen.
        if (papers.isNotEmpty()) {
            val flat = key.replace(" ", "").uppercase(Locale.US)
            papers.filter { flat in shortForms(it.name) }.singleOrNull()?.let { return it.name }
        }
        return key
    }

    /**
     * Whether a token is shaped like a paper code.
     *
     * The college's codes carry ten digits. The floor of four digits is what stops a room number
     * being read as a code: "R-T-1" splits into "T" and "1", and "1" is not a paper code.
     */
    private fun isPaperCodeShape(code: String): Boolean = code.count { it.isDigit() } >= 4

    /** A token that starts the part of a cell that is not the subject. */
    private fun isMarkerToken(token: String, paperShortForms: Set<String> = emptySet()): Boolean {
        val t = token.trim()
        if (t.isEmpty()) return true
        // A room is never part of a paper's name, whatever shape the sheet printed it in - unless
        // the token is one of the student's own papers' short forms, which outranks the room shape.
        if (RoomCode.isRoom(t) && t.uppercase(Locale.US).replace("-", "") !in paperShortForms) return true
        return t.matches(Regex("[IVX]{1,4}\\s*[-–]\\s*[A-F]", RegexOption.IGNORE_CASE)) ||  // I-A
            t.matches(Regex("SEC(?:TION)?\\.?", RegexOption.IGNORE_CASE)) ||                 // Sec
            t.matches(Regex("(?:R|RM|ROOM|LAB|CL|T)\\s*[-–]?\\s*\\d+.*", RegexOption.IGNORE_CASE)) || // R-T-10
            // "Dr." alone, and a title fused to the name the way the real sheets print it
            // ("Dr.S.N.Dubey"). Without the second shape the teacher stayed glued to the subject,
            // the head was "CGDIDRSNDUBEY" instead of "CGDI", and the paper's own short form
            // never matched: four cells of the real Political Science sheet were dropped.
            t.matches(Regex("(?:DR|PROF|MR|MS|MRS)\\.?", RegexOption.IGNORE_CASE)) ||
            t.matches(Regex("(?:DR|PROF|MR|MS|MRS)\\..+", RegexOption.IGNORE_CASE)) ||
            t.matches(Regex("\\d{1,2}[:.]\\d{2}.*")) ||                                     // 10:30
            t.startsWith("(") || t.endsWith(")")
    }

    /**
     * The short forms a paper's own name produces, in the way the college writes them on a sheet.
     *
     * The first letters of the significant words ("Understanding Political Theory" gives UPT), the
     * first letters including stop words, the first two letters of each significant word, and the
     * first three letters of the whole name. Nothing here is a table of known papers: every form
     * comes from the name the portal prints.
     */
    fun shortForms(name: String): Set<String> {
        val words = name.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9 ]+"), " ")
            .split(' ')
            .filter { it.isNotBlank() }
        if (words.isEmpty()) return emptySet()
        val significant = words.filter { it !in STOP_WORDS }
        if (significant.isEmpty()) return emptySet()
        val forms = LinkedHashSet<String>()
        forms.add(significant.map { it.first() }.joinToString(""))
        forms.add(words.map { it.first() }.joinToString(""))
        forms.add(significant.map { it.take(2) }.joinToString(""))
        forms.add(words.joinToString("").take(3))
        return forms.map { it.uppercase(Locale.US) }.filter { it.length >= 2 }.toSet()
    }

    /**
     * A paper matched by its own short form, or null.
     *
     * The cell's leading token is compared against every registered paper's forms, in either
     * direction, because a sheet may print a truncation of the form as well as the form. Two
     * papers producing a matching form means no answer: the app does not choose between them.
     * Category codes (DSC, SEC, VAC, GE, AEC and their numbered forms) are not paper short forms
     * and are never matched this way.
     */
    fun resolveByShortForm(cellText: String, registered: List<RegisteredPaper>): RegisteredPaper? {
        // Only a cell shaped like a class can carry a paper. A header, a department label or a
        // teacher row has no section and no room, and those are exactly the cells that used to be
        // claimed by a short form.
        if (!CellSplitter.looksLikeClass(cellText)) return null
        return shortFormPaper(cellText, registered)
    }

    /**
     * The paper whose derived short form the cell's head is, or null.
     *
     * Separate from the class-shape gate because a cell can be nothing but the form itself: some
     * sheets print "IIIPT" or "CN" alone in the cell, with no section and no room, and that is a
     * class the same way a bare paper code is.
     */
    private fun shortFormPaper(cellText: String, registered: List<RegisteredPaper>): RegisteredPaper? {
        val head = assignmentKey(cellText).uppercase(Locale.US).replace(" ", "")
        if (head.length < 2) return null
        // A head that names a course, a category or a period can never name a paper, however well
        // its letters fit a derived form. One rule for all three, in one place.
        if (NOT_A_PAPER_HEAD.matches(head)) return null
        // The sheets print the derived form itself - UPT, IIIPT, CNI - so the match is the exact
        // token and nothing else. A truncation direction let "COMMERCE" claim COM and
        // "Understanding Intenational Relations" claim UND, which is a different paper.
        val hits = registered.filter { paper -> head in shortForms(paper.name) }
        return hits.singleOrNull()
    }

    /**
     * How many letters a near name may differ by in the one word that differs.
     *
     * Two, because the portal's drift is a doubled letter or a transposition ("INSTITUTAION",
     * "PRASAR" for "PRASHAR"). It is small on purpose: this rule is for one mistyped word in an
     * otherwise identical name, not for deciding that two papers with similar words are the same.
     */
    private const val NEAR_NAME_MAX_EDITS = 2

    /** A registered paper whose name differs from the cell's by one word, or null. */
    fun nearNameMatch(cellText: String, registered: List<RegisteredPaper>): RegisteredPaper? {
        // The subject part of the cell, not the whole cell: a room, a section and a period are
        // printed after the name, and counting them as words made every real cell look like a
        // name of a different length from the paper's, so the rung never fired on a real sheet.
        val cellWords = nameKey(assignmentKey(cellText)).split(' ').filter { it.isNotBlank() }
        if (cellWords.size < 3) return null
        val hits = registered.filter { paper ->
            val words = nameKey(paper.name).split(' ').filter { it.isNotBlank() }
            if (words.size != cellWords.size) return@filter false
            var differing = 0
            for (i in words.indices) {
                if (words[i] == cellWords[i]) continue
                if (editDistance(words[i], cellWords[i]) > NEAR_NAME_MAX_EDITS) return@filter false
                differing++
                if (differing > 1) return@filter false
            }
            differing == 1
        }
        return hits.singleOrNull()
    }

    /**
     * The words a registered paper's teachers are known by, so a cell that names a subject and a
     * person counts as a class even when it prints no room and no section.
     */
    private fun teacherTokens(registered: List<RegisteredPaper>): Set<String> =
        registered.flatMap { it.teachers }
            .flatMap { it.split(' ', ',', '.') }
            .map { it.trim().lowercase(Locale.US) }
            .filter { it.length >= 4 }
            .toSet()

    /** Levenshtein distance, small enough here that the plain table is the cheapest way. */
    private fun editDistance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var previous = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in 1..a.length) {
            current[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + cost)
            }
            val swap = previous
            previous = current
            current = swap
        }
        return previous[b.length]
    }

    private val STOP_WORDS = setOf(
        "and", "in", "of", "the", "a", "an", "to", "for", "on", "with", "at", "by", "from"
    )

    /**
     * Heads that can never name a paper.
     *
     * Three kinds, and one rule: a category code (GE, SEC, VAC, AEC, DSC, DSE and their numbered
     * forms), a course word (COM, BSC, BCOM, BA, PROG, ECO, HONS and the like), and a period
     * numeral (I through VIII, which is printed in every workbook). Each of them fits some derived
     * form by its letters and none of them is a paper: "III" claimed a paper whose form begins III,
     * and "COM" claimed Communication in Everyday Life in every B.Com cell.
     */
    private val NOT_A_PAPER_HEAD = Regex(
        "(?:GE|SEC|VAC|AEC|DSC|DSE)\\d*" +
            "|(?:COM|BSC|BSCP|BSCH|BCOM|BA|BAPROG|PROG|PROGRAMME|ECO|ECON|HONS|DC)" +
            "|[IVXLC]+"
    )

    /** The pieces of a cell that could name one thing: split on the separators the sheets use. */
    private fun chunksOf(raw: String): List<String> =
        raw.split('/', ',', '\n', '|', '·', '(', ')', '-', ';')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    /**
     * A paper name with case, punctuation and spacing set aside, so "Political Theory" and
     * "POLITICAL  THEORY." compare equal. Words that carry no identity are dropped; words that do,
     * such as Theory and Practical, are kept, because they tell two papers apart.
     */
    fun nameKey(raw: String): String {
        val words = raw.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
            .split(' ')
            .filter { it.isNotBlank() }
        if (words.isEmpty()) return ""
        // A trailing numeral is normally filler, but it is the one thing that separates two papers
        // with the same name: "Political Theory I" and "Political Theory II" reduce to the same key
        // without it, and then both look like matches and the rule refuses both.
        val last = words.last()
        val keepTrailingNumeral = last in NAME_FILLER && last !in PLAIN_FILLER
        return words.filterIndexed { i, w ->
            w !in NAME_FILLER || (keepTrailingNumeral && i == words.lastIndex)
        }.joinToString(" ")
    }

    private val NAME_FILLER = setOf(
        "paper", "papers", "the", "of", "and", "for", "sem", "semester",
        "i", "ii", "iii", "iv", "v", "vi", "vii", "viii"
    )

    /** Filler that is never a distinguishing numeral, so it is always dropped. */
    private val PLAIN_FILLER = setOf("paper", "papers", "the", "of", "and", "for", "sem", "semester")

    /**
     * A teacher's name reduced to the part that survives the college's spelling: the first letter
     * and the consonants of the surname, with the letter pairs that transliteration swaps
     * collapsed first. "Dr. Sumit Prasher" and "DR. SUMIT PRASAR" both reduce to "sprsr".
     */
    fun teacherKey(raw: String): String {
        val cleaned = raw.lowercase(Locale.US)
            .replace(Regex("\\b(dr|prof|mr|ms|mrs|shri|smt)\\.?\\b"), " ")
            .replace(Regex("[^a-z ]+"), " ")
            .trim()
        if (cleaned.isEmpty()) return ""
        val words = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return ""
        val surname = words.last()
        val first = words.firstOrNull()?.firstOrNull() ?: return ""
        return (first.toString() + consonantSkeleton(surname)).take(12)
    }

    private fun consonantSkeleton(word: String): String {
        val collapsed = word
            .replace("sh", "s")
            .replace("ph", "f")
            .replace("th", "t")
            .replace("ch", "c")
            .replace("kh", "k")
            .replace("gh", "g")
            .replace("w", "v")
            .replace("z", "j")
            .replace("y", "i")
            .replace("ee", "i")
            .replace("aa", "a")
        return collapsed.filter { it.isLetter() && it !in "aeiou" }
    }
}

/** One paper while the registered list is being built: its code, its name and who teaches it. */
private class PaperAccumulator(var code: String, val name: String) {
    val teachers: MutableSet<String> = LinkedHashSet()
}
