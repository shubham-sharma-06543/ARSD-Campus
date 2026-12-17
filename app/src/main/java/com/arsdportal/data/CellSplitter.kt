package com.arsdportal.data

import java.util.Locale

/**
 * Cells that hold more than one class.
 *
 * The AEC, SEC and VAC sheets print several departments' classes in one cell, joined with "&":
 * "BSc Phy (H) Sec A EVS Practical BL SMB & BSc Maths (H) sec A S EVS Theory R 06 VN". Read whole,
 * that is one unreadable line; split blindly, a stray "&" turns one class into two half-classes.
 *
 * So a split happens only when every part independently looks like a class, and only when the parts
 * are not the same class twice. Otherwise the cell stays one entry and is left for the student.
 */
object CellSplitter {

    /** The classes a cell holds: the whole cell when it cannot be split with confidence. */
    fun splitCombined(raw: String): List<String> {
        val parts = splitTopLevel(raw)
        if (parts.size <= 1) return listOf(raw)
        if (parts.any { !looksLikeClass(it) }) return listOf(raw)
        // Two halves that name the same subject in the same place are one class printed twice, and
        // splitting them would leave the student with a duplicate he cannot explain.
        if (parts.size == 2 && subjectOf(parts[0]) == subjectOf(parts[1]) && placeOf(parts[0]) == placeOf(parts[1])) {
            return listOf(raw)
        }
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

    /**
     * A part looks like a class when it names a subject and either says where it is or names a
     * teacher. A subject and a person is a class - some sheets write the class that way - while a
     * header, a department label or a bare teacher with no subject is not.
     */
    fun looksLikeClass(part: String, knownTeachers: Set<String> = emptySet()): Boolean {
        if (subjectOf(part) == null) return false
        if (placeOf(part) != null) return true
        return namesATeacher(part, knownTeachers)
    }

    /** Whether the part carries a teacher: a title, or a name the sheet's legend or portal lists. */
    fun namesATeacher(part: String, knownTeachers: Set<String> = emptySet()): Boolean {
        val tokens = part.split(Regex("[\\s,;/()]+")).filter { it.isNotBlank() }
        if (tokens.any { TITLE.matches(it.trim('.')) }) return true
        // A title fused to the name ("Dr.S.N.Dubey") is how the real sheets print a teacher, and
        // the title alone only matches when it stands on its own.
        if (tokens.any { TITLE_FUSED.containsMatchIn(it) }) return true
        if (knownTeachers.isEmpty()) return false
        return tokens.any { it.lowercase(Locale.US) in knownTeachers }
    }

    /**
     * What a part says its subject is, or null.
     *
     * Every subject token counts except the course prefix, which every part of an elective cell
     * carries and which therefore says nothing about whether two halves are the same class:
     * "BA_prog-I DC-1 Sanskrit" and "BA_prog-I DC-1 Programming using C++" are two papers, not one
     * printed twice.
     */
    fun subjectOf(part: String): String? {
        val all = part.split(Regex("\\s+")).filter { it.isNotBlank() }
        // The subject ends where the place begins. A room, a section or a period token is where the
        // class is held, and everything after it - a room number, a teacher's initials - is not the
        // subject. Without this cut, one class printed twice with two teachers ("... R-1 VN" and
        // "... R-1 AS") read as two different subjects and was split into two rows.
        val tokens = all.takeWhile { placeOf(it) == null }
        val subjects = tokens.filter { looksLikeSubjectToken(it) }
            .map { it.trim().trim(',', '.', '(', ')', '/').lowercase(Locale.US) }
            .filterNot { it in COURSE_WORDS }
        return subjects.takeIf { it.isNotEmpty() }?.joinToString(" ")
    }

    /** Words that describe the course a class belongs to, not the paper it teaches. */
    private val COURSE_WORDS = setOf(
        "bsc", "bscp", "bsch", "ba", "baprog", "bcom", "prog", "programme", "hons", "dc", "evs"
    )

    /**
     * Where a part says its class is: a room, a section, a semester, "Room no-6", or a named lab.
     *
     * The first three are read by the rules that already own them. The last two are the shapes the
     * elective sheets print and nothing else reads: "Room no-6 VN" and "biolab NM".
     */
    fun placeOf(part: String): String? {
        val flat = part.replace(Regex("\\s+"), " ").trim()
        for (token in flat.split(Regex("[\\s,;/]+")).filter { it.isNotBlank() }) {
            val room = RoomCode.decode(token)
            if (room != null) return "ROOM:$room"
        }
        ROOM_NO.find(flat)?.let { return "ROOM-NO:${it.groupValues[1]}" }
        // A lab whose name and the word are one token ("biolab") keeps its whole name. The
        // separated rule below captures the word before "lab", which on a fused token captured
        // "bio" and showed the student a place called BIO.
        FUSED_LAB.find(flat)?.let { return "LAB:${it.groupValues[1].uppercase(Locale.US)}" }
        NAMED_LAB.find(flat)?.let { return "LAB:${it.groupValues[1].uppercase(Locale.US)}" }
        SectionMarker.fromText(flat)?.let { return "SEC:$it" }
        // "I-A": a semester and section written as one token, which is how the core sheets mark a
        // class's section.
        flat.split(Regex("[\\s,;/]+")).firstOrNull { SECTION_TOKEN.matches(it) }
            ?.let { return "SEC:${it.substringAfter('-').substringAfter('–').uppercase(Locale.US)}" }
        SEMESTER.find(flat)?.let { return "SEM:${normaliseSemester(it.value)}" }
        return null
    }

    private val ROOM_NO = Regex("\\bROOM\\s*NO\\.?\\s*[- ]?\\s*(\\d{1,3})", RegexOption.IGNORE_CASE)
    private val NAMED_LAB = Regex("\\b([A-Za-z]{3,})\\s*lab\\b", RegexOption.IGNORE_CASE)
    private val FUSED_LAB = Regex("\\b([A-Za-z]{3,}lab)\\b", RegexOption.IGNORE_CASE)
    private val SEMESTER = Regex(
        "\\b(?:SEM|SEMESTER)\\.?\\s*[- ]?\\s*(?:[IVX]{1,4}|\\d{1,2})\\b|" +
            "\\b(?:[IVX]{1,4}|\\d{1,2}(?:ST|ND|RD|TH))\\s*SEM\\b",
        RegexOption.IGNORE_CASE
    )

    private fun normaliseSemester(raw: String): String =
        raw.uppercase(Locale.US).replace(Regex("[^A-Z0-9]+"), "").removePrefix("SEMESTER").removePrefix("SEM")

    /** Words that describe a class without naming one. */
    private val NOT_A_SUBJECT = Regex(
        "^(?:TUTORIAL|THEORY|PRACTICAL|PRAC|TUT|LAB|SEM|SEMESTER|SEC|SECTION|GUEST|" +
            "I|II|III|IV|V|VI|VII|VIII)$",
        RegexOption.IGNORE_CASE
    )
    private val TITLE = Regex("^(?:DR|PROF|MR|MS|MRS)\\.?$", RegexOption.IGNORE_CASE)
    private val TITLE_FUSED = Regex("^(?:DR|PROF|MR|MS|MRS)\\.", RegexOption.IGNORE_CASE)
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
