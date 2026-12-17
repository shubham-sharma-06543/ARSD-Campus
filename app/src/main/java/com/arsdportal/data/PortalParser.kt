package com.arsdportal.data

import org.jsoup.nodes.Document
import java.util.Locale

/**
 * Parses authenticated ASP.NET WebForms portal HTML into clean domain models.
 * Avoids positional assumptions and never turns invalid/decimal strings into mangled integers.
 */
object PortalParser {

    private fun clean(s: String?): String =
        (s ?: "").replace('\u00a0', ' ').replace(Regex("\\s+"), " ").trim()

    /** Strict integer parser: extracts an exact integer token or null (never turns "12.5" into 125). */
    fun strictInt(raw: String?): Int? {
        val c = clean(raw).replace(",", "")
        if (c.isEmpty() || c == "-" || c.equals("N/A", ignoreCase = true)) return null
        c.toIntOrNull()?.let { return it }
        c.toDoubleOrNull()?.let { return it.toInt() }
        val m = Regex("^-?\\d+").find(c) ?: return null
        return m.value.toIntOrNull()
    }

    /** Exact decimal mark parser preserving fractional values like 12.5. */
    fun strictDecimal(raw: String?): Double? {
        val c = clean(raw).replace(",", "")
        if (c.isEmpty() || c == "-" || c.equals("N/A", ignoreCase = true)) return null
        c.toDoubleOrNull()?.let { return it }
        val m = Regex("^-?\\d+(?:\\.\\d+)?").find(c) ?: return null
        return m.value.toDoubleOrNull()
    }

    /** Formats numeric marks cleanly without losing fractional parts ("12.5" stays "12.5", "25.0" -> "25"). */
    fun formatMark(value: Double): String {
        val rounded = kotlin.math.round(value * 100.0) / 100.0
        val whole = rounded.toLong()
        return if (kotlin.math.abs(rounded - whole) < 0.005) {
            whole.toString()
        } else {
            String.format(Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
        }
    }

    /** Drops accidental URL/anchor fragment codes (#...) from portal code fields. */
    fun cleanPaperCode(raw: String?): String {
        val c = clean(raw)
        if (c.startsWith("#")) return ""
        return c.substringBefore('#').trim()
    }

    private fun directRows(table: org.jsoup.nodes.Element): List<org.jsoup.nodes.Element> {
        val out = ArrayList<org.jsoup.nodes.Element>()
        table.children().forEach { child ->
            when (child.tagName().lowercase(Locale.US)) {
                "tr" -> out.add(child)
                "thead", "tbody", "tfoot" -> {
                    child.children().forEach { tr ->
                        if (tr.tagName().equals("tr", ignoreCase = true)) out.add(tr)
                    }
                }
            }
        }
        return out
    }

    private fun findDataTable(doc: Document, mustHave: String): org.jsoup.nodes.Element? {
        val candidates = doc.select("table").filter { t ->
            val rows = directRows(t)
            val thText = clean(
                rows.flatMap { tr ->
                    tr.children().asSequence().filter { it.tagName().equals("th", ignoreCase = true) }.toList()
                }.joinToString(" ") { it.text() }
            )
            thText.contains(mustHave, ignoreCase = true)
        }
        val withBody = candidates.filter { t ->
            directRows(t).any { tr -> tr.children().any { it.tagName().equals("td", ignoreCase = true) } }
        }
        return (withBody.ifEmpty { candidates }).minByOrNull { directRows(it).size }
    }

    private class RawCell(val text: String, val colspan: Int, val rowspan: Int)

    private class RawRow(val cells: List<RawCell>, val isHeader: Boolean)

    private class GridRow(val cells: List<String>, val isHeader: Boolean)

    /**
     * Reads a table into a grid, expanding colspan and rowspan once. The portal prints a grouped
     * "Marks" header over the IA and TU columns, and a single spanned header used to shift every
     * column after it, so a value landed under another column's name with no error anywhere.
     * Expanding the spans keeps header and body cells on the same column index.
     */
    private fun expandTable(table: org.jsoup.nodes.Element): List<GridRow> {
        val rawRows = ArrayList<RawRow>()
        directRows(table).forEach { tr ->
            val cells = tr.children().toList().filter {
                it.tagName().equals("td", ignoreCase = true) || it.tagName().equals("th", ignoreCase = true)
            }
            if (cells.isEmpty()) return@forEach
            val parsed = cells.map { c ->
                val span = c.attr("colspan").toIntOrNull()?.coerceIn(1, 20) ?: 1
                val down = c.attr("rowspan").toIntOrNull()?.coerceIn(1, 100) ?: 1
                RawCell(clean(c.text()), span, down)
            }
            rawRows.add(RawRow(parsed, cells.all { it.tagName().equals("th", ignoreCase = true) }))
        }
        val width = rawRows.maxOfOrNull { r -> r.cells.sumOf { it.colspan } } ?: return emptyList()
        if (width == 0) return emptyList()
        val held = HashMap<Int, Pair<String, Int>>()
        val out = ArrayList<GridRow>(rawRows.size)
        rawRows.forEach { r ->
            val row = MutableList(width) { "" }
            val carry = HashMap<Int, Pair<String, Int>>()
            var next = 0
            var col = 0
            while (col < width) {
                val spanning = held[col]
                if (spanning != null) {
                    row[col] = spanning.first
                    if (spanning.second > 1) carry[col] = spanning.first to (spanning.second - 1)
                    col++
                    continue
                }
                if (next >= r.cells.size) {
                    col++
                    continue
                }
                val c = r.cells[next]
                next++
                var placed = 0
                while (col < width && placed < c.colspan) {
                    val heldHere = held[col]
                    if (heldHere != null) {
                        row[col] = heldHere.first
                        if (heldHere.second > 1) carry[col] = heldHere.first to (heldHere.second - 1)
                        col++
                        continue
                    }
                    row[col] = c.text
                    if (c.rowspan > 1) {
                        carry[col] = c.text to (c.rowspan - 1)
                    }
                    col++
                    placed++
                }
            }
            held.clear()
            held.putAll(carry)
            out.add(GridRow(row, r.isHeader))
        }
        return out
    }

    private fun mergeHeaderRows(headerRows: List<GridRow>): List<String> {
        if (headerRows.isEmpty()) return emptyList()
        if (headerRows.size == 1) return headerRows.first().cells
        val width = headerRows.maxOf { it.cells.size }
        return (0 until width).map { col ->
            val distinctParts = headerRows.mapNotNull { r ->
                r.cells.getOrNull(col)?.takeIf { it.isNotBlank() }
            }.distinct()
            distinctParts.lastOrNull().orEmpty()
        }
    }

    /** A table read into header cells and body rows, with spans expanded. Public so a test can prove it. */
    fun tableGrid(html: String): Pair<List<String>, List<List<String>>> {
        val table = org.jsoup.Jsoup.parse(html).select("table").firstOrNull() ?: return emptyList<String>() to emptyList()
        val rows = expandTable(table)
        val header = mergeHeaderRows(rows.filter { it.isHeader })
        val body = rows.filter { !it.isHeader }.map { it.cells }
        return header to body
    }

    private fun tableData(doc: Document, mustHave: String): Pair<List<String>, List<List<String>>> {
        val table = findDataTable(doc, mustHave) ?: return emptyList<String>() to emptyList()
        val rows = expandTable(table)
        val header = mergeHeaderRows(rows.filter { it.isHeader })
        val body = rows.filter { !it.isHeader }.map { it.cells }
        return header to body
    }

    private fun isSummaryRow(vararg fields: String): Boolean {
        return fields.any { f ->
            val c = clean(f).lowercase(Locale.US)
            c == "total" || c == "grand total" || c == "sub total" || c == "subtotal"
        }
    }

    private fun indexOf(header: List<String>, vararg names: String): Int {
        names.forEach { want ->
            val i = header.indexOfFirst { clean(it).equals(want, ignoreCase = true) }
            if (i >= 0) return i
        }
        names.forEach { want ->
            val i = header.indexOfFirst { clean(it).contains(want, ignoreCase = true) }
            if (i >= 0) return i
        }
        return -1
    }

    private fun cell(row: List<String>, i: Int): String = if (i in row.indices) row[i] else ""

    /**
     * A page read that also says what it could not find.
     *
     * A required column that is not on the page used to be invisible here: indexOf returns
     * -1, cell returns "", strictInt of "" is null, and the row was written with 0. A
     * renamed heading therefore produced a paper with no classes, and the screen said "No
     * classes yet" as though that were the student's record. The names come back with the
     * rows so the caller can say which heading is missing.
     */
    data class ParseReport<T>(
        val rows: List<T>,
        val missingColumns: List<String> = emptyList(),
        val tableMissing: Boolean = false,
        /**
         * The page said it has nothing to show ("no record found"), which is an answer, not a
         * fault: no warning belongs on the screen and there is nothing more to ask it for.
         */
        val noRecord: Boolean = false,
        /**
         * The grid printed its own paper-type column. Rows from such a page are already distinct
         * by paper, type and month, so passes must be added to each other without merging: a
         * practical row legitimately shares a paper and month with a theory row.
         */
        val hasTypeColumn: Boolean = false
    )

    /**
     * The college's own figures for the whole record, printed in their own full-width rows
     * outside the results grid: "Total Lect. Delivered: 168", "Total Lect. Attended (with all
     * benefit including medical): 123", "Percent Attd. (Including Medical): 73.21".
     */
    data class CollegeTotals(val held: Int, val attended: Int, val percent: Double?)

    /**
     * The portal packs a teacher into one string: "DR. SUMIT PRASHER (PLSP), Paper Sec: A",
     * and puts a mentor's code in front of the name: "(PLIK) Dr. Indrajeet Kumar Jha". Both
     * used to be printed as they arrived, so the code was read aloud. Only the
     * name survives here.
     */
    fun facultyName(raw: String): String {
        var value = raw.trim()
        if (value.isEmpty()) return ""
        value = value.replace(Regex("(?i),\\s*paper\\s*sec[^,]*$"), "")
        value = value.replace(Regex("^\\s*\\([A-Za-z0-9 .]{1,}\\)\\s*"), "")
        value = value.replace(Regex("\\s*\\([A-Za-z0-9 .]{1,}\\)"), " ")
        return value.replace(Regex("\\s+"), " ").trim().trimEnd(',', '-', ':').trim()
    }

    /**
     * The portal prints NILL (and sometimes NIL, a dash, or nothing) to mean "this paper has no
     * section of its own". It is a value, not a blank, so comparing against it rejects every
     * legitimate teacher. Anything that means "no section" answers true here.
     */
    fun isNoSection(raw: String): Boolean {
        val value = raw.trim().uppercase(Locale.US)
        return value.isEmpty() || value == "NILL" || value == "NIL" || value == "-" || value == "NA" || value == "N/A"
    }

    /** The code the portal prints in brackets, kept separately so it is never spoken. */
    fun facultyCode(raw: String): String =
        Regex("\\(([A-Za-z0-9 .]{2,})\\)").find(raw)?.groupValues?.get(1)?.trim().orEmpty()

    /**
     * Some portal rows print the shape of a value instead of a value: the mandatory details page
     * writes DD, MM and YYYY beside its date dropdowns. Reading those as text put "DD/08/YYYY" on
     * his profile, so a placeholder is treated as no value at all and the row stays empty.
     */
    fun isPlaceholder(raw: String): Boolean {
        val v = raw.trim().uppercase(Locale.US).replace(" ", "")
        if (v.isEmpty()) return true
        if (v in setOf("NILL", "NIL", "NA", "N/A", "-", "--", "DD/MM/YYYY", "MM/YYYY", "YYYY")) return true
        // The same shape with some parts already filled in, as an earlier build wrote it:
        // "DD/08/YYYY" and "DD/08/YY" are the shape of a date, not a date, and they survived the
        // older guard because they contain digits. A placeholder token anywhere makes the whole
        // value a placeholder.
        val tokens = v.split('/', '-', '.', ' ', ':').filter { it.isNotEmpty() }
        if (tokens.any { it in setOf("DD", "MM", "YY", "YYY", "YYYY") }) return true
        // The same shape with the spaces removed, as the row reads when the dropdowns sit inside
        // it: "14DD2MM2001YYYY". Only a value that already holds a digit can be this, so a name
        // that happens to contain MM or DD is not caught by it.
        if (Regex("[0-9]").containsMatchIn(v) &&
            (v.contains("YYYY") || (v.contains("DD") && v.contains("MM")))
        ) return true
        // A value made only of the letters D, M and Y is the shape of a date, but one letter is
        // also how the portal stores a gender ("M", "F"), so the rule needs three characters
        // before it applies. The tokens above already catch "DD" and "MM" on their own.
        return v.length >= 3 && Regex("^[DMY/.-]+$").matches(v)
    }

    private fun String.withoutPlaceholder(): String = if (isPlaceholder(this)) "" else this

    /**
     * A record saved by an earlier build can still carry a value the parser now refuses, such as
     * the date of birth written as DD/MM/YYYY. Every field goes through the same guard the parser
     * uses, so a placeholder cannot survive an update and be shown as if it were a value.
     */
    fun sanitizeProfile(p: Profile): Profile = p.copy(
        collegeRoll = p.collegeRoll.withoutPlaceholder(),
        examRoll = p.examRoll.withoutPlaceholder(),
        enrolment = p.enrolment.withoutPlaceholder(),
        name = p.name.withoutPlaceholder(),
        fathersName = p.fathersName.withoutPlaceholder(),
        courseCode = p.courseCode.withoutPlaceholder(),
        courseName = p.courseName.withoutPlaceholder(),
        part = p.part.withoutPlaceholder(),
        semester = p.semester.withoutPlaceholder(),
        category = p.category.withoutPlaceholder(),
        mobile = p.mobile.withoutPlaceholder(),
        email = p.email.withoutPlaceholder(),
        address = p.address.withoutPlaceholder(),
        dateOfBirth = p.dateOfBirth.withoutPlaceholder(),
        collegeEmail = p.collegeEmail.withoutPlaceholder(),
        gender = p.gender.withoutPlaceholder(),
        admissionCategory = p.admissionCategory.withoutPlaceholder(),
        homeState = p.homeState.withoutPlaceholder(),
        nameHindi = p.nameHindi.withoutPlaceholder(),
        fatherNameHindi = p.fatherNameHindi.withoutPlaceholder(),
        motherName = p.motherName.withoutPlaceholder(),
        motherNameHindi = p.motherNameHindi.withoutPlaceholder(),
        studentMobile = p.studentMobile.withoutPlaceholder(),
        studentEmailPersonal = p.studentEmailPersonal.withoutPlaceholder(),
        fatherMobile = p.fatherMobile.withoutPlaceholder(),
        fatherEmail = p.fatherEmail.withoutPlaceholder(),
        correspondenceAddress = p.correspondenceAddress.withoutPlaceholder(),
        examType = p.examType.withoutPlaceholder()
    )

    /**
     * The marks page prints "IA & TU Confirm Status" and "IA & TU Confirm Date" in its header.
     * He was told not to press Submit Confirmation until the marks are uploaded, so these two
     * values are what tell him whether it is safe yet.
     */
    fun iaConfirmation(doc: Document): Pair<String, String> {
        fun byLabel(vararg labels: String): String {
            doc.select("tr").forEach { tr ->
                val cells = tr.select("td")
                if (cells.size >= 2) {
                    val label = clean(cells[0].text()).trimEnd(':').trim()
                    if (labels.any { label.equals(it, ignoreCase = true) }) {
                        val value = clean(cells[1].text()).trimStart(':', '-').trim()
                        if (value.isNotEmpty()) return value
                    }
                }
            }
            return ""
        }
        return byLabel("IA & TU Confirm Status", "Confirm Status", "IA Confirm Status") to
            byLabel("IA & TU Confirm Date", "Confirm Date", "IA Confirm Date")
    }

    // The mandatory details page holds the date in three dropdowns and prints the placeholder
    // letters DD, MM and YYYY beside them, so its row text reads "14 DD 2 MM 2001 YYYY". Only the
    // three selected option values are the date; the row's text is never used for it.
    private fun selectedOption(doc: Document, id: String): String {
        val select = doc.selectFirst("#$id") ?: return ""
        val option = select.selectFirst("option[selected]") ?: return ""
        return clean(option.text())
    }

    private fun dobFromSelects(doc: Document): String {
        val day = selectedOption(doc, "ddldd")
        val month = selectedOption(doc, "ddlmm")
        val year = selectedOption(doc, "ddlyy")
        if (isPlaceholder(day) || isPlaceholder(month) || isPlaceholder(year)) return ""
        val monthNumber = month.toIntOrNull()
        val monthName = if (monthNumber != null && monthNumber in 1..12) {
            listOf(
                "January", "February", "March", "April", "May", "June",
                "July", "August", "September", "October", "November", "December"
            )[monthNumber - 1]
        } else {
            month
        }
        return "$day $monthName $year"
    }

    fun profile(doc: Document): Profile {
        fun byId(id: String): String = clean(doc.selectFirst("#$id, [id$=_$id]")?.text())
        fun byLabel(vararg labels: String): String {
            doc.select("tr").forEach { tr ->
                val cells = tr.select("td")
                if (cells.size >= 2) {
                    val label = clean(cells[0].text()).trimEnd(':')
                    if (labels.any { label.equals(it, ignoreCase = true) }) {
                        val value = clean(cells[1].text()).trimStart(':', '-').trim()
                        if (value.isNotEmpty()) return value
                    }
                }
            }
            return ""
        }
        fun pick(id: String, vararg labels: String): String =
            byId(id).ifBlank { byLabel(*labels) }.let { if (isPlaceholder(it)) "" else it }

        return Profile(
            collegeRoll = pick("lblrollno", "College Rollno", "College Roll No."),
            examRoll = pick("lblexamrollno", "Exam Rollno.", "Univ. Rollno"),
            enrolment = pick("lbleno", "Enorllment No.", "Enrollment No."),
            name = pick("lblname", "Name"),
            fathersName = pick("lblfname", "Father's Name"),
            courseCode = pick("lblcoursecode", "Course Code", "Course"),
            courseName = pick("lblcoursename", "Course Name"),
            part = pick("lblpart", "Part"),
            semester = pick("lblsem", "Semester"),
            category = pick("lblcategory", "Category"),
            mobile = pick("lblmobileno", "Mobile No."),
            email = pick("lblemail", "Email Id"),
            address = pick("lbladdress_local", "Local Address", "Correspondence Address"),
            dateOfBirth = pick("lbldob", "Date of Birth", "DOB").ifBlank { dobFromSelects(doc) },
            collegeEmail = pick("lblemail_alt", "College Email", "Email Id (College)", "Alternate Email")
        )
    }

    /** Reads selectable paper-type option values from Attendance_Report_Monthly.aspx. */
    fun attendanceTypeOptions(doc: Document): List<String> {
        val options = doc.select("select#ddlpapertype option")
            .map { it.attr("value").trim() }
            .filter { it.isNotBlank() && !it.contains("select", ignoreCase = true) && it != "0" && it != "-1" }
            .distinct()
        return if (options.isNotEmpty()) options else listOf("'TE'", "'PE'", "'TU'")
    }

    /**
     * The dropdown value that asks the page for Theory and Tutorial together, when the page
     * offers one. The college's grid holds both in one table, and its own dropdown carries a
     * combined option, so one request answers both instead of two.
     */
    fun attendanceBothOption(doc: Document?): String? {
        if (doc == null) return null
        return doc.select("select#ddlpapertype option")
            .map { it.attr("value").trim() }
            .firstOrNull { v ->
                v.contains("TE", ignoreCase = true) && v.contains("TU", ignoreCase = true)
            }
    }

    /**
     * The college's own totals for the whole record, from the three spans it prints them in.
     *
     * They are bare numbers: "168", "123". Null when the page does not carry them, so the app
     * says nothing rather than inventing a total.
     *
     * `#lblpercent0` sits in the same table and looks like a percentage; it holds the page's
     * abbreviations ("TE= Theory; TU= Tutorial; PR= Practical") and is never read here. Every
     * selector below is an exact id, so no prefix match can reach it.
     */
    fun collegeAttendanceTotals(doc: Document?): CollegeTotals? {
        if (doc == null) return null
        val held = strictInt(clean(doc.selectFirst("#lbl_Tot_LD")?.text()))
        val attended = strictInt(clean(doc.selectFirst("#lbl_Tot_LA")?.text()))
        if (held == null || attended == null) return null
        return CollegeTotals(held, attended, collegeAttendancePercent(doc))
    }

    /**
     * The overall attendance percentage, from `#lbl_percentage`, which holds the label and the
     * number in one span: "Percent Attd. (Including Medical): 73.21". The number is what follows
     * the last colon, so a digit inside the label can never be read as the figure.
     */
    fun collegeAttendancePercent(doc: Document?): Double? {
        if (doc == null) return null
        val text = clean(doc.selectFirst("#lbl_percentage")?.text())
        if (text.isBlank()) return null
        val figure = text.substringAfterLast(':', text)
        val match = Regex("""(\d+(?:\.\d+)?)""").find(figure) ?: return null
        return match.groupValues[1].toDoubleOrNull()
    }

    /**
     * One paper-type pass added to what earlier passes already brought.
     *
     * Which of two things happens is decided by the page, not by the rows:
     *
     * - The grid printed a paper-type column, so its rows are distinct by paper, type and month.
     *   They are added as they are. A paper can hold theory and practical classes in the same
     *   month, and dropping one of them would lose lectures and show the wrong percentage.
     * - The grid printed no type column, so every row carries the label of the pass that asked
     *   for it and a second pass returns the same papers under a different label. Those are
     *   merged on paper and month, which is the whole of their identity.
     *
     * This used to compare a row's type with the pass's own label to decide, which is the same
     * string for a typed practical row on the practical pass: every practical row was dropped.
     */
    fun addAttendanceRows(
        existing: List<AttendanceRow>,
        report: ParseReport<AttendanceRow>
    ): List<AttendanceRow> {
        if (report.hasTypeColumn || existing.isEmpty()) return existing + report.rows
        val seen = existing.mapTo(HashSet()) { paperMonthKey(it) }
        val merged = ArrayList(existing)
        report.rows.forEach { row -> if (seen.add(paperMonthKey(row))) merged.add(row) }
        return merged
    }

    private fun paperMonthKey(row: AttendanceRow): String =
        "${row.paperCode.ifBlank { row.paperName.trim().uppercase(Locale.US) }}|" +
            row.month.trim().uppercase(Locale.US)

    fun hasNoAttendanceRecordMessage(doc: Document): Boolean {
        val msg = clean(doc.selectFirst("#lblmsg")?.text()).lowercase(Locale.US)
        return msg.contains("no record") || msg.contains("not found")
    }

    fun attendance(doc: Document, fallbackType: String = ""): List<AttendanceRow> =
        attendanceReport(doc, fallbackType).rows

    /** As [attendance], and also says which required columns the page did not have. */
    fun attendanceReport(doc: Document, fallbackType: String = ""): ParseReport<AttendanceRow> {
        if (hasNoAttendanceRecordMessage(doc)) return ParseReport(emptyList(), noRecord = true)
        val primary = tableData(doc, "LECT_HELD")
        val (header, rows) = if (primary.first.isNotEmpty()) primary else tableData(doc, "Lecture Delivered")
        if (header.isEmpty()) {
            // The table is found by its lecture heading, so a renamed heading reads here as no
            // table at all. Look for the attendance table by the one column every shape has, and
            // name the headings that are gone instead of only saying the table was missing.
            val other = tableData(doc, "PAPER_NAME")
            if (other.first.isEmpty()) return ParseReport(emptyList(), tableMissing = true)
            val gone = buildList {
                if (indexOf(other.first, "LECT_HELD", "Lecture Delivered") < 0) add("lectures held")
                if (indexOf(other.first, "LECT_ATTD", "Lecture Attended") < 0) add("lectures attended")
            }
            return ParseReport(emptyList(), gone.ifEmpty { listOf("the attendance columns") })
        }
        val iCode = indexOf(header, "Paper Code", "PAPER_ID", "Course Code")
        val iName = indexOf(header, "PAPER_NAME", "Paper Name")
        val iType = indexOf(header, "PAPER_TYPE", "Paper Type")
        val iMonth = indexOf(header, "MONTH", "Month")
        val iHeld = indexOf(header, "LECT_HELD", "Lecture Delivered")
        val iAttd = indexOf(header, "LECT_ATTD", "Lecture Attended")
        val iFinalHeld = indexOf(header, "Final Lect. Held", "Final Held")
        val iFinalAttd = indexOf(header, "Final Lect. Attended", "Final Attended")
        val iFaculty = indexOf(header, "Faculty Name", "FAC_NAME")
        val iMed = indexOf(header, "Bft. Med.")
        val iEca = indexOf(header, "Bft. ECA")
        val iSports = indexOf(header, "Bft. Sports")
        val iNcc = indexOf(header, "Bft. NCC")
        val iNss = indexOf(header, "Bft. NSS")
        val iTotalBft = indexOf(header, "Total Attd. Bft.", "Total Attd Bft", "Total Benefit")

        val missing = buildList {
            if (iHeld < 0) add("lectures held")
            if (iAttd < 0) add("lectures attended")
            if (iName < 0 && iCode < 0) add("the paper name or code")
        }

        // A row that is only a word ("Total", "Grand Total") is not a paper. The page's own
        // totals are not in this grid at all: see collegeAttendanceTotals.
        val parsed = rows.mapNotNull { r ->
            val code = cleanPaperCode(cell(r, iCode))
            val name = cell(r, iName)
            if ((code.isBlank() && name.isBlank()) || isSummaryRow(code, name)) return@mapNotNull null
            val rawHeld = strictInt(cell(r, iHeld)) ?: 0
            val rawAttended = strictInt(cell(r, iAttd)) ?: 0
            val parsedFinalHeld = strictInt(cell(r, iFinalHeld))
            val parsedFinalAttd = strictInt(cell(r, iFinalAttd))
            val finalHeld = parsedFinalHeld ?: rawHeld
            val finalAttended = if (parsedFinalHeld != null && parsedFinalAttd != null) parsedFinalAttd else rawAttended
            val type = cell(r, iType).ifBlank { fallbackType }
            AttendanceRow(
                paperCode = code,
                paperName = name,
                paperType = type,
                month = cell(r, iMonth),
                held = rawHeld,
                attended = rawAttended,
                finalHeld = finalHeld,
                finalAttended = finalAttended,
                faculty = cell(r, iFaculty),
                medical = strictInt(cell(r, iMed)) ?: 0,
                eca = strictInt(cell(r, iEca)) ?: 0,
                sports = strictInt(cell(r, iSports)) ?: 0,
                ncc = strictInt(cell(r, iNcc)) ?: 0,
                nss = strictInt(cell(r, iNss)) ?: 0,
                totalAttendedWithBenefit = strictInt(cell(r, iTotalBft)) ?: 0,
                // Whether the page printed a paper total on this row, which is a different fact
                // from the number itself: without the column the same fields hold the month's
                // own counts.
                printedTotal = parsedFinalHeld != null
            )
        }
        return ParseReport(parsed, missing, hasTypeColumn = iType >= 0)
    }

    fun groupAttendance(rows: List<AttendanceRow>): List<PaperAttendance> {
        // One row per paper, type and month. A month can arrive twice - a second faculty row, or a
        // month the college revised - and the later row carries the later state. This used to keep
        // whichever row had the higher count, which kept a month's old figure after the college had
        // revised it down.
        val deduped = LinkedHashMap<String, AttendanceRow>()
        // How many times a month arrived. A month that arrived twice was revised, and its later
        // row's final column is the correction; a month that arrived once is whatever it printed,
        // because on those pages the final column is the paper's running total and adding it to
        // the months would count every lecture again.
        val seen = HashMap<String, Int>()
        fun monthKey(row: AttendanceRow): String = listOf(
            row.paperCode.ifBlank { row.paperName.trim().uppercase(Locale.US) },
            PaperCategory.fromCode(row.paperType).name,
            row.month.trim().uppercase(Locale.US)
        ).joinToString("|")
        rows.forEach { row ->
            val key = monthKey(row)
            seen[key] = (seen[key] ?: 0) + 1
            deduped[key] = row
        }

        val byPaperAndType = LinkedHashMap<String, MutableList<AttendanceRow>>()
        deduped.values.forEach { row ->
            val key = "${row.paperCode.ifBlank { row.paperName.trim().uppercase(Locale.US) }}|${PaperCategory.fromCode(row.paperType).name}"
            byPaperAndType.getOrPut(key) { ArrayList() }.add(row)
        }

        return byPaperAndType.map { (_, list) ->
            val first = list.first()
            // A row that names itself a total is the paper's own figure, not a month, so it is
            // neither a month row nor part of the month sum.
            val labelledTotal = list.lastOrNull { isLabelledTotalRow(it) }
            val printedTotals = list.filter { it.printedTotal }
            // Which row carries the paper's latest state, in the order this parser can defend:
            //  1. a row the page itself labels as the total;
            //  2. otherwise the last row of the paper's block that printed a total, because the
            //     portal prints the paper's running total as it goes and the last one printed is
            //     the latest one;
            //  3. otherwise nothing, and the paper says so (below).
            // The highest figure the block ever printed is deliberately not used. It was, and it
            // meant a paper the college revised down kept its earlier, larger figure: a student was
            // told they had more attendance than the portal's own last number, which is the one
            // the college will act on.
            val chosenTotal: AttendanceRow? = when {
                labelledTotal != null -> labelledTotal
                printedTotals.isEmpty() -> null
                list.last().printedTotal -> list.last()
                else -> null
            }
            // Some rows printed a paper total and the last one did not: the page's shape cannot be
            // read confidently from here, so no figure is presented as the college's. The months
            // are still shown and the screen says the total could not be read.
            val unreadable = chosenTotal == null && printedTotals.isNotEmpty()
            // A row with no month is not a month when the page has months at all: it is a total
            // row, or something the grid does not label. A page with no month column keeps every
            // row, because then there is nothing to tell them apart by.
            val hasMonthColumn = list.any { it.month.isNotBlank() }
            val monthRows = if (hasMonthColumn) {
                list.filter { it.month.isNotBlank() && !isLabelledTotalRow(it) }
            } else {
                list
            }
            // A month row that printed the college's own final columns contributes that figure and
            // not also its plain one, and a row without them contributes what it printed. The
            // number a student reads is the one the college will act on, so a page that prints
            // finals for one month and not another adds each month's own best figure rather than
            // dropping either month or counting one of them twice.
            val monthHeld = monthRows.sumOf { row ->
                if ((seen[monthKey(row)] ?: 1) > 1) row.effectiveHeld else row.held
            }
            val monthAttended = monthRows.sumOf { row ->
                if ((seen[monthKey(row)] ?: 1) > 1) row.effectiveAttended else row.attended
            }
            // A total row can print its figures in the plain columns rather than in the "Final"
            // ones, so the row's own effective figures are what count.
            val paperHeld = chosenTotal?.effectiveHeld ?: 0
            val paperAttended = chosenTotal?.effectiveAttended ?: 0
            val hasPaperTotal = chosenTotal != null && paperHeld > 0
            PaperAttendance(
                paperCode = first.paperCode,
                // The portal shortens a paper name on some month rows: the same code prints
                // "HINDI OPCHARIK LEKHAN - B" in October and "HINDI OPCHARIK LEKHAN - HINDI-B"
                // in November. The longest name seen for the code is the complete one, so the
                // group is labelled with that rather than with whichever row came first.
                paperName = list.map { it.paperName.trim() }
                    .filter { it.isNotBlank() }
                    .maxByOrNull { it.length }
                    ?: first.paperName,
                paperType = first.paperType.ifBlank { PaperCategory.fromCode(first.paperType).label },
                held = monthHeld,
                attended = monthAttended,
                finalHeld = if (hasPaperTotal) paperHeld else monthHeld,
                finalAttended = if (hasPaperTotal) paperAttended else monthAttended,
                // The month rows can disagree if the paper changed hands mid semester.
                // One name is a fact; two names are a guess, so the field stays empty.
                faculty = list.map { it.faculty.trim() }.filter { it.isNotEmpty() }.distinct()
                    .singleOrNull().orEmpty(),
                months = list,
                totalIsUnreadable = unreadable
            )
        }.sortedWith(compareBy({ it.paperName }, { it.category.ordinal }))
    }

    /**
     * A row the page itself marks as a paper total rather than a month.
     *
     * A blank month is deliberately not enough. A page with no month column leaves every row
     * blank, and treating those as totals would throw the whole paper away; the words the page
     * uses are the signal.
     */
    private fun isLabelledTotalRow(row: AttendanceRow): Boolean {
        val month = clean(row.month).lowercase(Locale.US)
        return month == "total" || month == "grand total" || month == "sub total" ||
            month == "subtotal" || month == "overall" || month == "cumulative" ||
            month == "total attendance" || month == "total attd"
    }

    fun marks(doc: Document): List<MarksRow> = marksReport(doc).rows

    /** As [marks], and also says which required columns the page did not have. */
    fun marksReport(doc: Document): ParseReport<MarksRow> {
        val (header, rows) = tableData(doc, "PAPER_ID")
        if (header.isEmpty()) {
            // Same reasoning as the attendance page: the table is found by PAPER_ID, so a
            // renamed code heading would otherwise read as no marks table at all.
            val other = tableData(doc, "PAPER_NAME")
            if (other.first.isEmpty()) return ParseReport(emptyList(), tableMissing = true)
            return ParseReport(emptyList(), listOf("the paper code"))
        }
        val iCode = indexOf(header, "PAPER_ID", "Paper Code")
        val iName = indexOf(header, "PAPER_NAME", "Paper Name")
        val iMaxIa = indexOf(header, "Max IA")
        val iIa = indexOf(header, "IA Marks")
        val iMaxTu = indexOf(header, "Max TU")
        val iTu = indexOf(header, "TU Marks")
        val missing = buildList {
            if (iName < 0) add("the paper name")
            if (iIa < 0 && iTu < 0) add("the IA or TU marks")
        }
        val parsed = rows.mapNotNull { r ->
            val name = cell(r, iName)
            val code = cleanPaperCode(cell(r, iCode))
            if (name.isBlank() || isSummaryRow(code, name)) return@mapNotNull null
            MarksRow(
                paperCode = code,
                paperName = name,
                maxIa = cell(r, iMaxIa),
                ia = cell(r, iIa),
                maxTu = cell(r, iMaxTu),
                tu = cell(r, iTu)
            )
        }
        return ParseReport(parsed, missing)
    }

    /** Class test, assignment and continuous assessment parsed by column headers. */
    fun classTest(doc: Document): List<MarksRow> {
        val (header, rows) = tableData(doc, "PAPER_NAME")
        if (header.isEmpty()) return emptyList()
        val iName = indexOf(header, "PAPER_NAME", "Paper Name")
        val iCode = indexOf(header, "PAPER_ID", "PAPER_CODE", "Paper Code")
        val iMaxCt = indexOf(header, "Max CT", "Max Test", "Max Class Test", "Max CA")
        val iCt = indexOf(header, "CT Marks", "Class Test", "Test Marks", "CA Marks", "CT")
        val iMaxAss = indexOf(header, "Max Ass", "Max Assignment")
        val iAss = indexOf(header, "Assignment Marks", "Assi Marks", "Ass Marks", "Assignment", "ASSI")
        if (iName < 0) return emptyList()

        return rows.mapNotNull { r ->
            val name = cell(r, iName)
            val code = cleanPaperCode(cell(r, iCode))
            if (name.isBlank() || isSummaryRow(code, name)) return@mapNotNull null
            val fallbackCols = if (iCt < 0 && iAss < 0) {
                r.filterIndexed { idx, v -> idx > iName && v.isNotBlank() }
            } else emptyList()
            MarksRow(
                paperCode = code,
                paperName = name,
                maxClassTest = if (iMaxCt >= 0) cell(r, iMaxCt) else fallbackCols.getOrNull(0) ?: "",
                classTest = if (iCt >= 0) cell(r, iCt) else fallbackCols.getOrNull(1) ?: "",
                maxAssignment = if (iMaxAss >= 0) cell(r, iMaxAss) else fallbackCols.getOrNull(2) ?: "",
                assignment = if (iAss >= 0) cell(r, iAss) else fallbackCols.getOrNull(3) ?: ""
            )
        }
    }

    fun tentative(doc: Document): List<TentativeChoice> {
        val (header, rows) = tableData(doc, "Preference")
        if (header.isEmpty()) return emptyList()
        val iCode = indexOf(header, "Paper Code")
        val iName = indexOf(header, "Paper Name")
        val iType = indexOf(header, "Pap Type")
        val iPref = indexOf(header, "Preference")
        val iComb = indexOf(header, "Combination")
        val iPart = indexOf(header, "Part")
        val iSem = indexOf(header, "Sem")
        return rows.mapNotNull { r ->
            val name = cell(r, iName)
            val code = cell(r, iCode)
            if (name.isBlank() || isSummaryRow(code, name)) return@mapNotNull null
            TentativeChoice(
                paperCode = code,
                paperName = name,
                paperType = cell(r, iType),
                preference = cell(r, iPref),
                combination = cell(r, iComb),
                part = cell(r, iPart),
                semester = cell(r, iSem)
            )
        }
    }

    fun mentor(doc: Document): Mentor {
        fun byLabel(vararg labels: String): String {
            doc.select("tr").forEach { tr ->
                val cells = tr.select("td")
                if (cells.size >= 2) {
                    val label = clean(cells[0].text()).trimEnd(':').trim()
                    if (labels.any { label.equals(it, ignoreCase = true) }) {
                        val value = clean(cells[1].text()).trimStart(':', '-').trim()
                        if (value.isNotEmpty()) return value
                    }
                }
            }
            return ""
        }
        return Mentor(
            name = facultyName(
                clean(doc.selectFirst("#lblmentor_name, [id$=lblmentor_name]")?.text())
                    .ifBlank { byLabel("Mentor Name", "Mentor") }
            ),
            department = clean(doc.selectFirst("#lblmentor_department, [id$=lblmentor_department]")?.text())
                .ifBlank { byLabel("Department", "Mentor Department") },
            email = clean(doc.selectFirst("#lblemail, [id$=lblemail]")?.text())
                .ifBlank { byLabel("Email", "Email Id", "Mentor Email") }
        )
    }

    /**
     * The mandatory details page. It carries fields the basic details page does not: the Hindi
     * names, the mother's name, the parents' phone numbers and emails, the home state and the
     * correspondence address. Only the fields this page answers are returned, so a page that
     * refuses can never blank out what the basic details page gave.
     */
    /**
     * The gender dropdown stores a single letter. A student reads words, so the letter is spoken
     * in full and an unknown letter is shown as the portal printed it.
     */
    internal fun plainGender(raw: String): String = when (raw.trim().uppercase(Locale.US)) {
        "M" -> "Male"
        "F" -> "Female"
        "OTHER" -> "Other"
        else -> raw.trim()
    }

    /**
     * The admission category is a code on the portal. The codes below are the university's own and
     * have one meaning each; anything not listed is shown exactly as the portal prints it rather
     * than expanded into a guess.
     */
    internal fun plainCategory(raw: String): String {
        val code = raw.trim().uppercase(Locale.US)
        val words = when (code) {
            "GE" -> "General"
            "SC" -> "Scheduled Caste"
            "ST" -> "Scheduled Tribe"
            "OBC" -> "Other Backward Classes"
            "EWS" -> "Economically Weaker Section"
            "PH" -> "Physically Handicapped"
            else -> null
        }
        return if (words == null) raw.trim() else "$code ($words)"
    }

    fun mandatoryDetails(doc: Document): Profile {
        fun byLabel(vararg labels: String): String {
            doc.select("tr").forEach { tr ->
                val cells = tr.select("td")
                if (cells.size >= 2) {
                    val label = clean(cells[0].text()).trimEnd(':').trim()
                    if (labels.any { label.equals(it, ignoreCase = true) }) {
                        val value = clean(cells[1].text()).trimStart(':', '-').trim()
                        if (value.isNotEmpty() && !isPlaceholder(value)) return value
                    }
                }
            }
            return ""
        }
        fun byId(id: String): String =
            clean(doc.selectFirst("#$id")?.text()).takeIf { !isPlaceholder(it) }.orEmpty()

        /**
         * The value a form control holds, which is where this page actually keeps its facts. The
         * labels on the page are the printable version and are blank until the student submits;
         * the values live in the inputs, the textarea and the three dropdowns. Read from the live
         * page on 15 Dec 2026: txtfname, txtmname, txtmobileno, txtemail, txtemail_alt,
         * txtfmobileno, txtfemail, txtaddress_local, and the selects ddlgendar, ddlcat, ddlstate.
         */
        fun control(id: String): String {
            val el = doc.selectFirst("#$id") ?: return ""
            val raw = when (el.tagName().lowercase(Locale.US)) {
                "select" -> {
                    val options = el.select("option")
                    val chosen = options.firstOrNull { it.hasAttr("selected") } ?: options.firstOrNull()
                    chosen?.text().orEmpty()
                }
                "textarea" -> el.text().ifBlank { el.attr("value") }
                else -> el.attr("value").ifBlank { el.text() }
            }
            val cleaned = clean(raw)
            return if (isPlaceholder(cleaned)) "" else cleaned
        }

        return Profile(
            collegeRoll = byId("lblrollno").ifBlank { byLabel("College Roll No.", "College Rollno") },
            examRoll = byId("lblexamrollno").ifBlank { byLabel("Exam Roll No.", "Exam Rollno.") },
            enrolment = byId("lbleno").ifBlank { byLabel("Enrollment No.", "Enorllment No.") },
            name = byId("lblname").ifBlank { byLabel("Student Name", "Name") },
            nameHindi = control("txtname_H").ifBlank { byId("lblnamehindi").ifBlank { byLabel("Student Name in Hindi", "Student Name (Hindi)") } },
            fathersName = control("txtfname").ifBlank { byId("lblfname").ifBlank { byLabel("Father's Name", "Father Name") } },
            fatherNameHindi = control("txtfname_H").ifBlank { byId("lblfnamehindi").ifBlank { byLabel("Father's Name in Hindi", "Father Name (Hindi)") } },
            motherName = control("txtmname").ifBlank { byId("lblmname").ifBlank { byLabel("Mother's Name", "Mother Name") } },
            motherNameHindi = control("txtmname_H").ifBlank { byId("lblmnamehindi").ifBlank { byLabel("Mother's Name in Hindi", "Mother Name (Hindi)") } },
            courseCode = byId("lblcoursecode").ifBlank { byLabel("Course Code") },
            courseName = byId("lblcoursename").ifBlank { byLabel("Course Name") },
            part = byId("lblpart").ifBlank { byLabel("Part") },
            semester = byId("lblsem").ifBlank { byLabel("Semester") },
            examType = byId("lblexamtype").ifBlank { byLabel("Exam Type") },
            gender = plainGender(control("ddlgendar")).ifBlank { byId("lblgender").ifBlank { byLabel("Gender") } },
            admissionCategory = plainCategory(control("ddlcat")).ifBlank { byId("lblcategory").ifBlank { byLabel("Admission Category", "Category") } },
            homeState = control("ddlstate").ifBlank { byId("lblhomestate").ifBlank { byLabel("Home State") } },
            mobile = control("txtmobileno").ifBlank { byId("lblmobileno").ifBlank { byLabel("Student Mobile No.", "Mobile No.") } },
            studentMobile = control("txtmobileno").ifBlank { byId("lblmobileno").ifBlank { byLabel("Student Mobile No.", "Mobile No.") } },
            email = control("txtemail").ifBlank { byId("lblemail").ifBlank { byLabel("Student Email Id (Personal)", "Email Id") } },
            studentEmailPersonal = control("txtemail").ifBlank { byLabel("Student Email Id (Personal)", "Personal Email Id") },
            collegeEmail = control("txtemail_alt").ifBlank { byId("lblemail_alt").ifBlank { byLabel("Student Email Id (College)", "College Email") } },
            fatherMobile = control("txtfmobileno").ifBlank { byId("lblfmobileno").ifBlank { byLabel("Father's Mobile No.", "Father Mobile No.") } },
            fatherEmail = control("txtfemail").ifBlank { byId("lblfemail").ifBlank { byLabel("Father's Email Id", "Father Email Id") } },
            address = control("txtaddress_local").ifBlank { byId("lbladdress_local").ifBlank { byLabel("Local Address") } },
            correspondenceAddress = control("txtaddress_local").ifBlank { byId("lbladdress_corr").ifBlank { byLabel("Correspondence Address") } },
            // The mandatory row prints the letters DD, MM and YYYY between its three date
            // dropdowns, so its row text reads "14 DD 2 MM 2001 YYYY". Only the three selected
            // option values are the date; the row text is never used for it.
            dateOfBirth = dobFromSelects(doc)
        )
    }

    /** Fills the blanks on [base] from [extra] and never overwrites a value that is already there. */
    fun mergeProfile(base: Profile, extra: Profile): Profile = base.copy(
        collegeRoll = base.collegeRoll.ifBlank { extra.collegeRoll },
        examRoll = base.examRoll.ifBlank { extra.examRoll },
        enrolment = base.enrolment.ifBlank { extra.enrolment },
        name = base.name.ifBlank { extra.name },
        nameHindi = base.nameHindi.ifBlank { extra.nameHindi },
        fathersName = base.fathersName.ifBlank { extra.fathersName },
        fatherNameHindi = base.fatherNameHindi.ifBlank { extra.fatherNameHindi },
        motherName = base.motherName.ifBlank { extra.motherName },
        motherNameHindi = base.motherNameHindi.ifBlank { extra.motherNameHindi },
        courseCode = base.courseCode.ifBlank { extra.courseCode },
        courseName = base.courseName.ifBlank { extra.courseName },
        part = base.part.ifBlank { extra.part },
        semester = base.semester.ifBlank { extra.semester },
        examType = base.examType.ifBlank { extra.examType },
        gender = base.gender.ifBlank { extra.gender },
        category = base.category.ifBlank { extra.admissionCategory },
        admissionCategory = base.admissionCategory.ifBlank { extra.admissionCategory },
        homeState = base.homeState.ifBlank { extra.homeState },
        mobile = base.mobile.ifBlank { extra.mobile },
        studentMobile = base.studentMobile.ifBlank { extra.studentMobile },
        email = base.email.ifBlank { extra.email },
        studentEmailPersonal = base.studentEmailPersonal.ifBlank { extra.studentEmailPersonal },
        collegeEmail = base.collegeEmail.ifBlank { extra.collegeEmail },
        fatherMobile = base.fatherMobile.ifBlank { extra.fatherMobile },
        fatherEmail = base.fatherEmail.ifBlank { extra.fatherEmail },
        address = base.address.ifBlank { extra.address },
        correspondenceAddress = base.correspondenceAddress.ifBlank { extra.correspondenceAddress },
        dateOfBirth = base.dateOfBirth.ifBlank { extra.dateOfBirth }
    )

    fun papers(doc: Document): List<PaperDetail> {
        val (header, rows) = tableData(doc, "Course Code")
        if (header.isEmpty()) return emptyList()
        // This page carries both the programme's own code and name and the paper's, on every
        // row: "Course Code" is 22527 and "Course Name" is the programme for all seven papers.
        // The paper's own columns must win, or every card reads the same paper.
        val iCode = indexOf(header, "Paper Code", "PAPER_ID", "Course Code")
        val iName = indexOf(header, "Paper Name", "PAPER_NAME", "Course Name")
        val iType = indexOf(header, "Paper Type", "Pap Type")
        val iMaxTh = indexOf(header, "Max TH")
        val iMaxIa = indexOf(header, "MAX TH_IA", "Max IA")
        val iMaxPr = indexOf(header, "Max PR", "Max Practical")
        val iFaculty = indexOf(header, "Faculty with Paper Section", "Faculty")
        // "Class Section" is his section. "Paper Section" is the faculty's own section, which is
        // a different thing and is read separately.
        val iSection = indexOf(header, "Class Section")
        val iPaperSection = indexOf(header, "Paper Section")
        val iDiscipline = indexOf(header, "Discipline")
        return rows.mapNotNull { r ->
            val code = cleanPaperCode(cell(r, iCode))
            val name = cell(r, iName)
            if (code.isBlank() || name.isBlank() || isSummaryRow(code, name)) return@mapNotNull null
            val rawFaculty = cell(r, iFaculty)
            val teacherName = facultyName(rawFaculty)
            val paperSection = cell(r, iPaperSection)
            PaperDetail(
                paperCode = code,
                paperName = name,
                paperType = cell(r, iType),
                maxTheory = cell(r, iMaxTh),
                maxIa = cell(r, iMaxIa),
                maxPractical = cell(r, iMaxPr),
                faculty = teacherName,
                facultyCode = facultyCode(rawFaculty),
                section = cell(r, iSection),
                paperSection = paperSection,
                discipline = cell(r, iDiscipline),
                teachers = if (teacherName.isBlank()) emptyList() else listOf(
                    PaperTeacher(
                        name = teacherName,
                        section = paperSection,
                        code = facultyCode(rawFaculty)
                    )
                )
            )
        }
    }

    fun facultyDetails(doc: Document): List<PaperDetail> {
        val primary = tableData(doc, "FAC_NAME")
        val (header, rows) = if (primary.first.isNotEmpty()) primary else tableData(doc, "PAPER_NAME")
        if (header.isEmpty()) return emptyList()
        val iCode = indexOf(header, "Paper Code", "PAPER_ID", "Course Code")
        val iName = indexOf(header, "PAPER_NAME", "Paper Name", "Subject")
        val iFac = indexOf(header, "FAC_NAME", "Faculty Name", "Faculty")
        val iFacCode = indexOf(header, "FAC_CODE", "Faculty Code")
        val iSection = indexOf(header, "PAPER SECTION", "Paper Section", "Section")
        return rows.mapNotNull { r ->
            val code = cleanPaperCode(cell(r, iCode))
            val name = cell(r, iName)
            if ((code.isBlank() && name.isBlank()) || isSummaryRow(code, name)) return@mapNotNull null
            val rawFaculty = cell(r, iFac)
            PaperDetail(
                paperCode = code,
                paperName = name,
                faculty = facultyName(rawFaculty),
                facultyCode = cell(r, iFacCode).ifBlank { facultyCode(rawFaculty) },
                section = cell(r, iSection)
            )
        }
    }

    /**
     * Puts a paper's teacher on the paper, and only when the portal is unambiguous about it.
     *
     * The two pages do not describe the same set of rows. The faculty page can list a paper
     * once per section or once per teacher, and the papers page can be the only one that
     * loaded. The old version took the first row with a matching code, which can be another
     * section's teacher, and appended every row it could not match as a paper of its own,
     * which is how a paper could appear with a teacher who never taught him. Now a row is
     * used only when it names the same paper and does not contradict the section the portal
     * printed for him. Anything left over is dropped rather than shown, and if the papers
     * page itself failed there is nothing to attach a teacher to, so nothing is invented.
     */
    fun mergePapersAndFaculty(papers: List<PaperDetail>, facultyList: List<PaperDetail>): List<PaperDetail> {
        if (facultyList.isEmpty()) return papers
        if (papers.isEmpty()) return emptyList()
        return papers.map { p ->
            val matches = facultyList.filter { f -> facultyDescribesPaper(p, f) }
            // The papers page names his teacher, and the faculty page may name more than one for
            // the same paper, so all of them are kept on the one card rather than one replacing
            // the rest.
            if (p.faculty.isNotBlank() && matches.isEmpty()) return@map p
            // A paper may genuinely have more than one teacher (Digital Empowerment has two on
            // the faculty page), so both are kept inside the same card instead of one being
            // replaced by a note that two exist.
            // A row that names a teacher in its own faculty field but carries no teacher list
            // still has that teacher, so it seeds the list before the faculty page is folded in.
            val namedOnThisRow = if (p.teachers.isEmpty() && p.faculty.isNotBlank()) {
                listOf(PaperTeacher(p.faculty, p.paperSection, p.facultyCode))
            } else {
                p.teachers
            }
            val allTeachers = (namedOnThisRow + matches.map {
                PaperTeacher(
                    name = it.faculty.trim(),
                    section = it.paperSection.ifBlank { it.section },
                    code = it.facultyCode
                )
            })
                .filter { it.name.isNotBlank() }
                .distinctBy { "${it.name.uppercase(Locale.US)}|${it.code}" }
            // Identify teachers by facultyCode (case-insensitive) when coded rows exist, and never
            // compare a coded row's code against an uncoded row's display name.
            val codedKeys = matches.mapNotNull { codedTeacherKey(it) }.distinct()
            if (codedKeys.size > 1) {
                return@map p.copy(
                    teachers = allTeachers,
                    faculty = allTeachers.joinToString(", ") { it.name },
                    facultyCode = ""
                )
            }
            if (codedKeys.isEmpty()) {
                val uncodedNames = matches.map { it.faculty.trim().uppercase(Locale.US) }
                    .filter { it.isNotEmpty() }.distinct()
                if (uncodedNames.size > 1) {
                    return@map p.copy(
                        teachers = allTeachers,
                        faculty = allTeachers.joinToString(", ") { it.name },
                        facultyCode = ""
                    )
                }
            }
            val chosen = matches.firstOrNull { it.facultyCode.isNotBlank() && it.faculty.isNotBlank() }
                ?: matches.firstOrNull { it.faculty.isNotBlank() }
                ?: return@map p
            val chosenName = chosen.faculty.trim()
            if (chosenName.isEmpty()) return@map p
            p.copy(
                teachers = allTeachers,
                faculty = chosenName,
                facultyCode = chosen.facultyCode.ifBlank { p.facultyCode },
                section = p.section.ifBlank { chosen.section },
                paperSection = p.paperSection.ifBlank { chosen.paperSection }
            )
        }
    }

    /** Normalized code identity for rows that carry a staff code; null for uncoded rows. */
    private fun codedTeacherKey(row: PaperDetail): String? =
        row.facultyCode.trim().uppercase(Locale.US).ifEmpty { null }

    /** True when a faculty row is about this paper and does not point at another section. */
    private fun facultyDescribesPaper(paper: PaperDetail, row: PaperDetail): Boolean {
        val sameCode = paper.paperCode.isNotBlank() && row.paperCode.isNotBlank() &&
            row.paperCode.trim().equals(paper.paperCode.trim(), ignoreCase = true)
        val sameName = paper.paperName.isNotBlank() && row.paperName.isNotBlank() &&
            row.paperName.trim().equals(paper.paperName.trim(), ignoreCase = true)
        // The two pages print different sections: the papers page prints his class section,
        // the faculty page prints a paper section. Comparing them rejected real teachers, so
        // only the paper identity is compared here.
        return sameCode || sameName
    }

    /** Captures all student portal menu items shown on Home.aspx after sign-in. */
    fun portalLinks(doc: Document): List<PortalLink> {
        val out = LinkedHashMap<String, PortalLink>()
        doc.select("a[href]").forEach { a ->
            val rawHref = a.attr("href").trim()
            if (rawHref.isEmpty() || rawHref.startsWith("javascript:", ignoreCase = true)) return@forEach
            val normalized = when {
                rawHref.startsWith("https://arsdcollege.in/Internet/Student/", ignoreCase = true) ->
                    rawHref.substringAfter("/Internet/Student/", "")
                rawHref.startsWith("https://www.arsdcollege.in/Internet/Student/", ignoreCase = true) ->
                    rawHref.substringAfter("/Internet/Student/", "")
                rawHref.startsWith("http", ignoreCase = true) -> return@forEach
                else -> rawHref
            }.trim()
            val pathNoQuery = normalized.substringBefore('?').substringBefore('#')
            if (!pathNoQuery.endsWith(".aspx", ignoreCase = true)) return@forEach
            if (normalized.contains("logout", ignoreCase = true) || normalized.contains("login", ignoreCase = true)) return@forEach
            // The portal still lists this page but it answers 404, so offering it would be a
            // dead link the student only discovers by tapping it. This is decided by name
            // because the alternative is requesting every menu row on every sign-in. If the
            // college revives the page, remove this line; it is one line on purpose.
            if (pathNoQuery.equals("Update_Email_Id_Mobile_No.aspx", ignoreCase = true)) return@forEach
            val title = clean(a.text())
            if (title.length < 3 || title.startsWith("---") || title.contains("....")) return@forEach
            if (!out.containsKey(normalized)) out[normalized] = PortalLink(title, normalized)
        }
        return out.values.toList()
    }
}
