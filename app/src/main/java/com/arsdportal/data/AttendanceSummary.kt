package com.arsdportal.data

import java.util.Locale

/**
 * One paper type as the app shows it: the college's own figure for that type alone.
 *
 * Theory is not practical and neither is the other, so each keeps its own number. Nothing here
 * is added into one figure for display.
 */
data class AttendanceTypeLine(
    /** The type in the app's words: "Theory". */
    val label: String,
    /** The figure for this type, e.g. "53.91%", or empty when the type has no record. */
    val percentText: String,
    /** The app's own counts behind the type, e.g. "75 of 160 classes", when it has any. */
    val countText: String,
    /** False when the college's page had no row at all for this type. */
    val hasRows: Boolean,
    /** True when the figure is the college's own number for the type. */
    val fromCollege: Boolean
) {
    /** What this figure is, in words, with the counts when there are any. */
    val attribution: String
        get() = when {
            !hasRows -> ""
            fromCollege && countText.isBlank() -> "as the college shows it"
            fromCollege -> "as the college shows it · $countText"
            countText.isBlank() -> "added up by the app"
            else -> "added up by the app · $countText"
        }
}

/**
 * The attendance card: one figure per paper type, the college's own, plus the app's own
 * all-types sum as a clearly named second line.
 *
 * The college prints a percentage for each paper type and counts attendance with those. The app
 * used to add every type together and divide, which is a different sum: on one real record the
 * app showed 46.88% where the college shows 53.91% for Theory. Each type now stands on its own
 * with the college's figure, and the app's own sum is kept beside them so nothing is lost.
 */
data class AttendanceBoard(
    /** The types that carried a row, in the college's own order. */
    val lines: List<AttendanceTypeLine>,
    /** Types the college offered with nothing recorded for this student. Never shown as 0%. */
    val emptyLines: List<AttendanceTypeLine>,
    /** "As the college shows it", or "Added up by the app" when the college's figure is missing. */
    val caption: String,
    /** The app's own sum of every type, named. Empty when only one type has a record. */
    val secondaryText: String,
    /** Said plainly when a college figure could not be read. Empty when every one was read. */
    val note: String,
    val hasAnyClasses: Boolean,
    /** The worst college figure among the types with a record, for the shortage colour. */
    val statusPercent: Double?
)

object AttendanceSummary {

    /**
     * Two decimals, the way the college's own page prints a percentage, so the app and the
     * college stop disagreeing about 46.88 against 46.9.
     */
    fun percent(value: Double): String = String.format(Locale.US, "%.2f%%", value)

    /**
     * The paper types the app's own sum covers, in words: "Theory plus practical". Only types
     * with a recorded class are named, so the label never claims to cover an empty type.
     */
    fun ownTypesLabel(snapshot: Snapshot): String {
        val present = listOf(
            PaperCategory.THEORY,
            PaperCategory.PRACTICAL,
            PaperCategory.TUTORIAL,
            PaperCategory.OTHER
        ).filter { category -> snapshot.attendance.any { it.hasClasses && it.category == category } }
        val words = present.map { typeWord(it) }
        val joined = when {
            words.isEmpty() -> ""
            words.size == 1 -> words.first()
            else -> words.dropLast(1).joinToString(", ") + " plus " + words.last()
        }
        return joined.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
    }

    private fun typeWord(category: PaperCategory): String = when (category) {
        PaperCategory.THEORY -> "theory"
        PaperCategory.PRACTICAL -> "practical"
        PaperCategory.TUTORIAL -> "tutorial"
        PaperCategory.OTHER -> "other classes"
    }

    /**
     * The per-type figures for a record. A record saved by a build before the college's label
     * was read has no per-type list, so the types are taken from the rows themselves and every
     * figure is marked as the app's own, which is what it is.
     */
    private fun figures(snapshot: Snapshot): List<AttendanceTypeFigure> {
        if (snapshot.attendanceTypes.isNotEmpty()) return snapshot.attendanceTypes
        return listOf(
            PaperCategory.THEORY,
            PaperCategory.PRACTICAL,
            PaperCategory.TUTORIAL,
            PaperCategory.OTHER
        ).filter { category -> snapshot.attendance.any { it.hasClasses && it.category == category } }
            .map {
                AttendanceTypeFigure(
                    paperType = it.name,
                    label = it.label,
                    collegePercent = null,
                    hasRows = true
                )
            }
    }

    fun board(snapshot: Snapshot): AttendanceBoard {
        val all = figures(snapshot)
        val lines = all.filter { it.hasRows }.map { figure ->
            val category = PaperCategory.fromCode(figure.paperType)
            val held = snapshot.heldFor(category)
            val attended = snapshot.attendedFor(category)
            val own = if (held > 0) (attended.coerceIn(0, held) * 100.0) / held else 0.0
            AttendanceTypeLine(
                label = figure.label,
                percentText = percent(figure.collegePercent ?: own),
                countText = if (held > 0) {
                    "$attended of $held ${if (held == 1) "class" else "classes"}"
                } else {
                    ""
                },
                hasRows = true,
                fromCollege = figure.collegePercent != null
            )
        }
        val empty = all.filter { !it.hasRows }.map {
            AttendanceTypeLine(it.label, "", "", hasRows = false, fromCollege = false)
        }
        val missingCollege = lines.filter { !it.fromCollege }.map { it.label }
        val note = if (missingCollege.isEmpty()) {
            ""
        } else {
            "The college's own figure could not be read for ${missingCollege.joinToString(" and ")}, so that figure is the app's own sum."
        }
        val ownLabel = ownTypesLabel(snapshot)
        val secondary = if (lines.size > 1 && snapshot.overallHeld > 0 && ownLabel.isNotBlank()) {
            String.format(
                Locale.US,
                "%s, added up by the app: %s (%d of %d %s)",
                ownLabel,
                percent(snapshot.overallPercentExact),
                snapshot.overallAttended,
                snapshot.overallHeld,
                if (snapshot.overallHeld == 1) "class" else "classes"
            )
        } else {
            ""
        }
        val collegeFigures = lines.filter { it.fromCollege }
        return AttendanceBoard(
            lines = lines,
            emptyLines = empty,
            caption = if (collegeFigures.isNotEmpty()) "As the college shows it" else "Added up by the app",
            secondaryText = secondary,
            note = note,
            hasAnyClasses = lines.isNotEmpty(),
            statusPercent = collegeFigures.mapNotNull { line ->
                line.percentText.removeSuffix("%").toDoubleOrNull()
            }.minOrNull() ?: if (snapshot.overallHeld > 0) snapshot.overallPercentExact else null
        )
    }

    /** The app's own all-types sum in the few words a notification has room for. */
    fun ownSumShort(snapshot: Snapshot): String {
        val label = ownTypesLabel(snapshot)
        if (label.isBlank() || snapshot.overallHeld <= 0) return ""
        return "$label, added up by the app ${percent(snapshot.overallPercentExact)}"
    }

    /**
     * The one-line 67% projection. It is worked out on the app's own counts and names the figure
     * it belongs to, so it never hangs under a college percentage as if it were arithmetic on it.
     */
    fun projectionLine(snapshot: Snapshot, targetPercent: Int): String {
        if (snapshot.overallHeld <= 0) return ""
        val label = ownTypesLabel(snapshot).lowercase(Locale.US)
        val plan = AttendancePlanner.overallPlan(snapshot, targetPercent.toDouble())
        return when {
            !plan.safe ->
                "Attend the next ${plan.mustAttend} classes in a row to reach $targetPercent% on $label."
            plan.canMiss > 0 ->
                "Safe to miss ${plan.canMiss} class${if (plan.canMiss == 1) "" else "es"} above $targetPercent% on $label."
            else ->
                "Right at your $targetPercent% target on $label."
        }
    }

    /** The longer sentence under the same figure on the Attendance tab, where a student checks properly. */
    fun adviceLine(snapshot: Snapshot, targetPercent: Int, lowestShort: PaperPlan?): String {
        if (snapshot.overallHeld <= 0) return ""
        val label = ownTypesLabel(snapshot).lowercase(Locale.US)
        val plan = AttendancePlanner.overallPlan(snapshot, targetPercent.toDouble())
        return when {
            plan.safe && lowestShort != null ->
                "Safe on $label (can miss ${plan.canMiss}), but ${lowestShort.paperName} is at ${percent(lowestShort.percent)}, below $targetPercent%."
            plan.safe ->
                "On track on $label: you can safely miss ${plan.canMiss} more class${if (plan.canMiss == 1) "" else "es"}."
            lowestShort != null ->
                "Attend ${plan.mustAttend} classes in a row to reach $targetPercent% on $label. Lowest subject: ${lowestShort.paperName} (${percent(lowestShort.percent)})."
            else ->
                "Attend ${plan.mustAttend} classes in a row to reach $targetPercent% on $label."
        }
    }
}
