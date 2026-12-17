package com.arsdportal.data

data class Profile(
    val collegeRoll: String = "",
    val examRoll: String = "",
    val enrolment: String = "",
    val name: String = "",
    val fathersName: String = "",
    val courseCode: String = "",
    val courseName: String = "",
    val part: String = "",
    val semester: String = "",
    val category: String = "",
    val mobile: String = "",
    val email: String = "",
    val address: String = "",
    val dateOfBirth: String = "",
    val collegeEmail: String = "",
    // Carried on the mandatory details page. Every one of them is shown even when it is empty
    // for one student, because another student's record may have it filled.
    val gender: String = "",
    val admissionCategory: String = "",
    val homeState: String = "",
    val nameHindi: String = "",
    val fatherNameHindi: String = "",
    val motherName: String = "",
    val motherNameHindi: String = "",
    val studentMobile: String = "",
    val studentEmailPersonal: String = "",
    val fatherMobile: String = "",
    val fatherEmail: String = "",
    val correspondenceAddress: String = "",
    val examType: String = ""
)

enum class PaperCategory(val label: String) {
    THEORY("Theory"),
    PRACTICAL("Practical"),
    TUTORIAL("Tutorial"),
    OTHER("Class");

    companion object {
        fun fromCode(raw: String): PaperCategory {
            val u = raw.trim().uppercase()
            return when {
                u.contains("PR") || u == "PE" || u.contains("PRACT") -> PRACTICAL
                u.contains("TU") || u.contains("TUT") -> TUTORIAL
                u.contains("TH") || u == "TE" || u.contains("THEORY") -> THEORY
                else -> OTHER
            }
        }
    }
}

/** One paper for one month, as the portal's monthly attendance grid reports it. */
data class AttendanceRow(
    val paperCode: String,
    val paperName: String,
    val paperType: String,
    val month: String,
    val held: Int,
    val attended: Int,
    val finalHeld: Int,
    val finalAttended: Int,
    val faculty: String,
    val medical: Int = 0,
    val eca: Int = 0,
    val sports: Int = 0,
    val ncc: Int = 0,
    val nss: Int = 0,
    /** The portal's own "Total Attd. Bft." column, kept apart from the final attended count. */
    val totalAttendedWithBenefit: Int = 0,
    /**
     * True when the page printed this row's paper-level running total ("Final Lect. Held").
     *
     * The figure alone cannot say so: on a page without those columns the parser fills the same
     * fields with the month's own counts, and grouping has to tell "the college printed a total
     * here" from "there was no total column at all".
     */
    val printedTotal: Boolean = false
) {
    val effectiveHeld: Int get() = if (finalHeld > 0) finalHeld else held
    val effectiveAttended: Int get() = if (finalHeld > 0) finalAttended else attended
    val totalBenefit: Int get() = medical + eca + sports + ncc + nss
}

/**
 * One paper, grouped from its month rows.
 *
 * [held] and [attended] are what the month rows add up to, kept for the month screen and for
 * comparison. [effectiveHeld] and [effectiveAttended] are the college's own totals when the
 * page printed them, and they are the figures the app shows and plans with: the college's
 * total wins even when it is lower than the month sum.
 */
data class PaperAttendance(
    val paperCode: String,
    val paperName: String,
    val paperType: String = "",
    val held: Int,
    val attended: Int,
    val finalHeld: Int = held,
    val finalAttended: Int = attended,
    val faculty: String,
    val months: List<AttendanceRow>,
    /**
     * True when the page's rows did not say which of them carries the paper's own total.
     *
     * The months are still shown; what is missing is the college's figure for the paper, and the
     * screen says so rather than presenting the month sum as if the college had printed it.
     */
    val totalIsUnreadable: Boolean = false
) {
    val id: String
        get() = "${paperCode.ifBlank { paperName.trim().uppercase() }}|${category.name}"

    val category: PaperCategory
        get() = PaperCategory.fromCode(paperType)

    val effectiveHeld: Int get() = if (finalHeld > 0) finalHeld else held
    val effectiveAttended: Int get() = if (finalHeld > 0) finalAttended else attended
    val totalBenefit: Int get() = months.sumOf { it.totalBenefit }
    val hasClasses: Boolean get() = effectiveHeld > 0
    val percentExact: Double
        get() = if (effectiveHeld <= 0) 0.0 else (effectiveAttended.coerceIn(0, effectiveHeld) * 100.0) / effectiveHeld

    /** Decided on the counts, not on the percentage, so a paper on the target is not short. */
    fun isShort(threshold: Double = AttendancePlanner.DEFAULT_TARGET): Boolean =
        effectiveHeld > 0 && !AttendancePlanner.meetsTarget(effectiveAttended, effectiveHeld, threshold)
}

/** Internal assessment, tutorial, class test and assignment marks for one paper. */
data class MarksRow(
    val paperCode: String,
    val paperName: String,
    val maxIa: String = "",
    val ia: String = "",
    val maxTu: String = "",
    val tu: String = "",
    val classTest: String = "",
    val maxClassTest: String = "",
    val assignment: String = "",
    val maxAssignment: String = ""
)

/** One teacher of a paper, with the section that teacher marks for it. */
data class PaperTeacher(
    val name: String,
    val section: String = "",
    val code: String = ""
)

data class PaperDetail(
    val paperCode: String,
    val paperName: String,
    val paperType: String = "",
    val maxTheory: String = "",
    val maxIa: String = "",
    val maxPractical: String = "",
    val faculty: String = "",
    val facultyCode: String = "",
    /** His class section. The paper section below is the faculty's own and is a different thing. */
    val section: String = "",
    val paperSection: String = "",
    val discipline: String = "",
    /** Every teacher the portal lists for this paper, so a paper with two keeps both. */
    val teachers: List<PaperTeacher> = emptyList()
)

data class TentativeChoice(
    val paperCode: String,
    val paperName: String,
    val paperType: String,
    val preference: String,
    val combination: String,
    val part: String,
    val semester: String
)

data class Mentor(
    val name: String = "",
    val department: String = "",
    val email: String = ""
)

data class ClassSlot(
    val id: String,
    val day: Int,
    val start: String,
    val end: String,
    val subject: String,
    val teacher: String = "",
    val room: String = "",
    val type: String = "Theory",
    /**
     * The period number the sheet printed for this class, or 0 when it printed none. Ordering a day
     * uses it for a class with no time, so an untimed class sits in its period's place instead of
     * above the first class of the morning.
     */
    val periodNumber: Int = 0
)

enum class NoticeCategory(val label: String) {
    ALL("All"),
    EXAMS("Exams"),
    DU_EXAMS("DU Exams"),
    DU_RESULTS("DU Results"),
    SCHOLARSHIPS("Scholarships"),
    EVENTS("Events"),
    GENERAL("General")
}

data class CollegeNotice(
    val id: String,
    val title: String,
    val dateText: String,
    val url: String,
    val category: NoticeCategory,
    val attachmentType: String,
    val source: String = "arsdcollege.ac.in"
)

data class DepartmentTimetableLink(
    val title: String,
    val url: String
)

data class ExamEntry(
    val code: String,
    val paperName: String,
    val dateText: String,
    val timeText: String,
    val sheet: String,
    val sheetUrl: String = "",
    val whenMillis: Long = 0L,
    // The sheet printed no semester on this row and it was carried down from the block above. The
    // date is real and the code is his, but the semester came from the layout, not from the row, and
    // the screen says so.
    val semesterCarried: Boolean = false,
    // The sheet prints a different paper name for this code, so the row may not be this paper.
    val nameUnverified: Boolean = false
) {
}

data class ExamSheetLink(
    val label: String,
    val url: String
)

/**
 * Which sheet the list came from, and which version of it.
 *
 * Nothing inside these PDFs says "tentative" or "rescheduled": a reschedule arrives as a separate
 * notification PDF and as a dated filename. So the provenance has to come from outside the rows - the
 * file's own date prefix where it has one, and the print stamp the file carries - and be shown once, so
 * a stale sheet is visible rather than trusted.
 */
data class SheetVersion(
    val label: String,
    val printedOn: String = "",
    val fileDated: String = ""
)

/**
 * A paper whose sheet prints no sitting time for it. The row and the date are real, but a date with
 * no time is not a sitting he can be sent to, so it is not shown - and the reason is named on the
 * screen instead of the paper going quietly missing.
 */
data class ExamNoTimePaper(
    val paperCode: String,
    val sheet: String
)

data class ExamResult(
    val entries: List<ExamEntry> = emptyList(),
    val missing: List<String> = emptyList(),
    // Papers whose code cannot be used to look for a date sheet at all: the portal printed
    // something that is not the shape the university prints. They are named on the screen
    // instead of being dropped without a word.
    val unusableCodes: List<String> = emptyList(),
    val sheetsRead: List<String> = emptyList(),
    val skippedSheets: List<String> = emptyList(),
    // Papers the sheets print no sitting time for. Dropped from the list - a date with no time is not
    // a sitting - and named with that reason rather than left unexplained.
    val noTimePapers: List<ExamNoTimePaper> = emptyList(),
    // Sheets that were read but whose text layer came out garbled. Their dates and codes are usable;
    // their headings are not, so the screen says so instead of pretending the sheet was clean or
    // dropping a file whose dates are intact.
    val garbledSheets: List<String> = emptyList(),
    // One entry per sheet that was read: its label and whichever version marks the file carries.
    val sheetVersions: List<SheetVersion> = emptyList(),
    // The sitting the list is for, in words - "December 2026" - so the screen can say it once.
    val seasonLabel: String = "",
    // How many rows the sheets limit to students who are not regular students here - SOL, NCWEB,
    // ex-students, reappear and improvement candidates. Counted so the screen can say once what it
    // left out instead of hiding it.
    val excludedNonRegular: Int = 0,
    val allSheets: List<ExamSheetLink> = emptyList(),
    val catalog: List<ExamEntry> = emptyList(),
    val sourceIndexUrl: String = "",
    val fetchedAt: Long = 0L,
    val problem: String = ""
)

enum class DataFreshness {
    FRESH,
    CACHED,
    OFFLINE,
    FAILED,
    NEVER
}

data class Snapshot(
    val profile: Profile = Profile(),
    val attendance: List<PaperAttendance> = emptyList(),
    val marks: List<MarksRow> = emptyList(),
    val papers: List<PaperDetail> = emptyList(),
    val fetchedAt: Long = 0L,
    val mentor: Mentor = Mentor(),
    val tentative: List<TentativeChoice> = emptyList(),
    val classTest: List<MarksRow> = emptyList(),
    val partialWarnings: List<String> = emptyList(),
    val portalLinks: List<PortalLink> = emptyList(),
    // The portal's own words about whether the marks have been confirmed, printed on the
    // marks page the app already downloads. It says Nil until the college confirms them.
    val iaConfirmStatus: String = "",
    val iaConfirmDate: String = ""
) {
    val overallHeld: Int get() = attendance.sumOf { it.effectiveHeld }
    val overallAttended: Int get() = attendance.sumOf { it.effectiveAttended }
    val overallPercentExact: Double
        get() = if (overallHeld <= 0) 0.0 else (overallAttended.coerceIn(0, overallHeld) * 100.0) / overallHeld

    /**
     * The record by paper id, built once per snapshot.
     *
     * Opening a subject asks for one paper by id, and the bar title asks again for the same one
     * on every recomposition. One pass into a map answers both, instead of a scan per ask.
     */
    val attendanceById: Map<String, PaperAttendance> by lazy { attendance.associateBy { it.id } }

    /**
     * The marks rows by paper code, built once per snapshot, for matching the attendance page to
     * the marks page. Codes are compared with their spaces and case removed, because the two
     * pages print them differently.
     */
    val marksByCode: Map<String, MarksRow> by lazy {
        marks.associateBy { it.paperCode.filter { c -> c.isLetterOrDigit() }.uppercase(java.util.Locale.US) }
    }

    /** The marks row for a paper code, or null when the marks page does not carry that paper. */
    fun marksFor(paperCode: String): MarksRow? {
        val key = paperCode.filter { c -> c.isLetterOrDigit() }.uppercase(java.util.Locale.US)
        return if (key.isEmpty()) null else marksByCode[key]
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

/**
 * The accent palette, named so a student can pick one without seeing it.
 *
 * Blue is the app's own palette and the default. The rest are the same kind of colour: deep enough
 * in light mode for white text on it, light enough in dark mode for the same role. None of them is
 * red, green or amber, because those three already mean error, success and warning in this app.
 */
enum class AccentPalette(val label: String) {
    BLUE("Blue"),
    INDIGO("Indigo"),
    TEAL("Teal"),
    PLUM("Plum"),
    GRAPHITE("Graphite")
}

data class PortalLink(val title: String, val path: String)

data class ScholarshipInfo(
    val name: String,
    val criteria: String,
    val course: String
)

data class HelpDeskContact(
    val stream: String,
    val officerName: String,
    val phone: String,
    val email: String
)

data class AcademicCalendarItem(
    val title: String,
    val url: String,
    val isCurrent: Boolean = false
)

data class CampusEventItem(
    val id: String,
    val title: String,
    val dateText: String,
    val timeText: String,
    val venue: String,
    val summary: String,
    val url: String,
    val bannerUrl: String = ""
)

data class ArticleDetail(
    val title: String,
    val dateText: String = "",
    val venueText: String = "",
    val imageUrl: String = "",
    val imageUrls: List<String> = emptyList(),
    val paragraphs: List<String> = emptyList(),
    val attachmentUrls: List<Pair<String, String>> = emptyList(),
    val sourceUrl: String = ""
)

enum class DocumentKind {
    AUTO,
    PDF,
    IMAGE,
    XLSX,
    ARTICLE
}

data class InAppDocument(
    val title: String,
    val url: String,
    val sourceLabel: String = "arsdcollege.ac.in",
    val kind: DocumentKind = DocumentKind.AUTO,
    val initialSearchQuery: String = ""
)

data class SyllabusItem(
    val course: String,
    val department: String,
    val semester: String,
    val title: String,
    val url: String
)

data class CollegeSocietyItem(
    val name: String,
    val category: String,
    val url: String
)

data class DepartmentInfo(
    val name: String,
    val url: String
)

data class StudyNoteItem(
    val title: String,
    val year: String,
    val detailUrl: String,
    val source: String = "eGyanKosh"
)

data class QuestionPaperItem(
    val title: String,
    val upc: String,
    val detailUrl: String
)

data class AutoTimetableClass(
    val day: Int,
    val start: String,
    val end: String,
    val periodLabel: String,
    val subject: String,
    val rawDetails: String = "",
    val teacher: String = "",
    val room: String = "",
    val type: String = "Theory",
    val isElectivePlaceholder: Boolean = false,
    /**
     * The period this class sits in, counted from the day's own cells. Carried so a class with no
     * printed time can be placed in its period rather than at the end of the day.
     */
    val periodNumber: Int = 0,
    /**
     * The workbook this class was read from. A week can be built from more than one, and the source
     * card names them so a student can tell where a row came from.
     */
    val sourceWorkbook: String = ""
)

data class AutoElectiveSchedule(
    val category: String,
    val paperCode: String,
    val paperName: String,
    val department: String = "",
    val section: String = "",
    val teacher: String = "",
    val room: String = "",
    val daysSummary: String = "",
    val slotTimeHint: String = "",
    val sheetUrl: String = ""
)

data class AutoTimetableResult(
    val sessionLabel: String = "",
    val courseLabel: String = "",
    val semester: Int = 1,
    val section: String = "",
    val availableSections: List<String> = emptyList(),
    val coreSheetName: String = "",
    val coreWorkbookTitle: String = "",
    val coreWorkbookUrl: String = "",
    val classes: List<AutoTimetableClass> = emptyList(),
    val electives: List<AutoElectiveSchedule> = emptyList(),
    val sourceSheets: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
    val problem: String = "",
    val fetchedAt: Long = 0L,
    val sourceUpdatedAt: String = "",
    val sourceSha256: String = "",
    /**
     * Sheet entries dropped because they named something this student is not registered for.
     * Counted rather than shown, so the timetable can say how many and why instead of printing a
     * code nobody can read.
     */
    val unmatchedCells: Int = 0,
    /**
     * True when the portal printed no semester and the app worked one out from the part and the
     * current term. The source card uses it to say which of the two happened, so the card can never
     * claim the semester was read when it was worked out.
     */
    val semesterWasDerived: Boolean = false
)
