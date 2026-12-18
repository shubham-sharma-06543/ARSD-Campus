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
            val u = raw.trim().trim('\'').uppercase()
            return when {
                u.contains("PR") || u == "PE" || u.contains("PRACT") -> PRACTICAL
                u.contains("TH") || u == "TE" || u.contains("THEORY") ||
                    (u.contains("TE") && u.contains("TU")) -> THEORY
                u.contains("TU") || u.contains("TUT") -> TUTORIAL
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
    val totalAttendedWithBenefit: Int = 0
) {
    val effectiveHeld: Int get() = if (finalHeld > 0) finalHeld else held
    val effectiveAttended: Int get() = if (finalHeld > 0) finalAttended else attended
    val totalBenefit: Int get() = medical + eca + sports + ncc + nss
}

data class PaperAttendance(
    val paperCode: String,
    val paperName: String,
    val paperType: String = "",
    val held: Int,
    val attended: Int,
    val finalHeld: Int = held,
    val finalAttended: Int = attended,
    val faculty: String,
    val months: List<AttendanceRow>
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

    fun isShort(threshold: Double = AttendancePlanner.DEFAULT_TARGET): Boolean =
        effectiveHeld > 0 && percentExact < threshold
}

/**
 * One paper type on the college's attendance page, with the college's own figure for it.
 *
 * The college prints a percentage per paper type, and each one covers only that type: theory
 * is not practical and neither is the other. They are therefore kept apart, never added into
 * one number for display, because that is how the college shows them and how it counts them.
 */
data class AttendanceTypeFigure(
    /** The type as the college's own dropdown gave it, e.g. "TE". */
    val paperType: String,
    /** The same type in the app's words: "Theory". */
    val label: String,
    /** The college's percentage for this type alone, or null when its label was not readable. */
    val collegePercent: Double?,
    /** False when the college's page had no row at all for this type. */
    val hasRows: Boolean
)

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
    val type: String = "Theory"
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
    // The semester the sheet prints on this row, and whether the sheet said it at all. When it
    // did not, the app says so on screen instead of guessing that the row is his.
    val semesterText: String = "",
    val semesterUnverified: Boolean = false,
    // The sheet prints a different paper name for this code, so the row may not be this paper.
    val nameUnverified: Boolean = false
) {
    /** True when the sheet does not settle that this sitting is his. */
    // A paper printed in another script is normal, not a warning: the portal names it in English
    // and the sheet prints it in Hindi, Sanskrit, Punjabi or Urdu. Only a row the sheet genuinely
    // does not settle - no semester printed - is unsettled.
    val unsettled: Boolean get() = semesterUnverified
}

data class ExamSheetLink(
    val label: String,
    val url: String
)

data class ExamResult(
    val entries: List<ExamEntry> = emptyList(),
    val missing: List<String> = emptyList(),
    val sheetsRead: List<String> = emptyList(),
    val skippedSheets: List<String> = emptyList(),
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
    val iaConfirmDate: String = "",
    val attendanceTypes: List<AttendanceTypeFigure> = emptyList()
) {
    val overallHeld: Int get() = attendance.sumOf { it.effectiveHeld }
    val overallAttended: Int get() = attendance.sumOf { it.effectiveAttended }

    /** The app's own sum of every paper type, divided out. Not the college's figure. */
    val overallPercentExact: Double
        get() = if (overallHeld <= 0) 0.0 else (overallAttended.coerceIn(0, overallHeld) * 100.0) / overallHeld

    /** The types the college offered that actually carried a row, in the college's own order. */
    val attendanceTypesWithRows: List<AttendanceTypeFigure>
        get() = attendanceTypes.filter { it.hasRows }

    /** The app's own held count for one type, from the rows it read. */
    fun heldFor(category: PaperCategory): Int =
        attendance.filter { it.category == category }.sumOf { it.effectiveHeld }

    /** The app's own attended count for one type, from the rows it read. */
    fun attendedFor(category: PaperCategory): Int =
        attendance.filter { it.category == category }.sumOf { it.effectiveAttended }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

/**
 * A theme is a whole look, not a tint: its own palette, corner radii, type weight and surface
 * treatment. [spoken] is what a screen reader says about it, so the choice can be made without
 * seeing the swatch.
 *
 * The id is what is stored on the phone. It is written down rather than derived from the enum
 * name so a theme can be renamed in a later version without losing the student's choice.
 */
enum class ThemeFamily(
    val id: String,
    val label: String,
    val spoken: String,
    val needsWallpaper: Boolean = false
) {
    CAMPUS(
        id = "campus",
        label = "Campus",
        spoken = "Warm paper with a deep navy accent, thin outlined cards and firm corners. " +
            "The look the app has always had."
    ),
    MIDNIGHT(
        id = "midnight",
        label = "Midnight",
        spoken = "Deep ink blue with a cool silver accent, filled cards and soft corners. " +
            "Built for reading late at night."
    ),
    AURORA(
        id = "aurora",
        label = "Aurora",
        spoken = "Teal flowing into violet, generously rounded cards and lifted shadows. " +
            "The boldest of the set."
    ),
    SUNRISE(
        id = "sunrise",
        label = "Sunrise",
        spoken = "Warm amber and coral on cream, lifted cards and round corners. " +
            "Bright without glare."
    ),
    PARCHMENT(
        id = "parchment",
        label = "Parchment",
        spoken = "Warm cream paper with dark brown ink and no bright white anywhere, outlined " +
            "cards and medium-weight titles. Easier on the eyes at night than a white screen."
    ),
    DUSK(
        id = "dusk",
        label = "Dusk",
        spoken = "Soft charcoal on quiet grey surfaces that sit close together in tone, with a " +
            "muted accent. The calmest of the set; text is still checked for contrast."
    ),
    EMBER(
        id = "ember",
        label = "Ember",
        spoken = "Deep warm brown-black with an amber accent and warm off-white text. Every " +
            "colour in it is warm, so there is no blue light in the palette."
    ),
    GRAPHITE(
        id = "graphite",
        label = "Graphite",
        spoken = "Black, white and grey, sharp corners and thin rules. Quiet and plain."
    ),
    VERDANT(
        id = "verdant",
        label = "Verdant",
        spoken = "Deep forest green on moss, filled cards and even corners. Calm and grounded."
    ),
    ORCHID(
        id = "orchid",
        label = "Orchid",
        spoken = "Plum and magenta, lifted cards and very round corners. Rich and warm."
    ),
    WALLPAPER(
        id = "wallpaper",
        label = "Wallpaper",
        spoken = "Colours taken from your phone's wallpaper, so the app matches the rest of " +
            "your phone. Needs Android 12 or newer.",
        needsWallpaper = true
    );

    companion object {
        /** The theme the app has always shipped with, and the one a new install starts on. */
        val DEFAULT = CAMPUS

        /** Reads a stored id back, falling back to the default for anything unrecognised. */
        fun fromId(raw: String?): ThemeFamily =
            entries.firstOrNull { it.id == raw } ?: DEFAULT
    }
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

enum class AttendanceSortOption(val label: String) {
    // Two words, because the longer label was cut off on a narrow phone at a large font size.
    LOWEST_FIRST("Lowest %"),
    NAME_AZ("A–Z"),
    HIGHEST_FIRST("Highest % first")
}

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
    val isElectivePlaceholder: Boolean = false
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
    val sourceSha256: String = ""
)
