package com.arsdportal.data

/** What a paper's attendance is worth in the internal assessment, and out of how much. */
data class AttendanceMarkAward(val earned: Double, val outOf: Int)

/**
 * The attendance marks a paper's percentage earns, from Ordinance VIII as amended by the
 * university notification CNC-II/093/1(22)/2022-23 of 10.02.2023.
 *
 * The ordinance sets the bands out of 6 marks, which is the attendance component of a 30-mark IA
 * paper. A 25-mark paper carries the same bands at the same proportion, so out of 5. A paper of
 * any other size is not covered by anything the university published, and this returns null
 * rather than a number the app would have to guess: no line is better than a wrong one.
 */
object AttendanceMarks {

    /**
     * Whether a paper's attendance is worth marks at all.
     *
     * The notification splits a 30-mark IA into 12 class test, 12 assignment and 6 attendance,
     * and a 25-mark IA into 10, 10 and 5. It puts no attendance component in practical
     * continuous assessment, so a practical paper earns none: the card would be describing marks
     * that do not exist. Theory, tutorial and the combined Theory-and-Tutorial type all carry
     * one. A paper whose type the app could not read earns no line either, because nothing is
     * known about it.
     */
    fun carriesAttendanceMarks(category: PaperCategory): Boolean = when (category) {
        PaperCategory.THEORY, PaperCategory.TUTORIAL -> true
        PaperCategory.PRACTICAL, PaperCategory.OTHER -> false
    }

    /** Two thirds, from Ordinance VII: the minimum attendance to sit the examination. */
    const val MIN_PERCENT_TO_SIT = 66.67

    /** The bands out of 6, highest first. The percentage at each step is its lower bound. */
    private val bands = listOf(
        85.0 to 6.0,
        80.0 to 4.8,
        75.0 to 3.6,
        70.0 to 2.4,
        67.0 to 1.2
    )

    /** The marks out of 6 for a percentage. Below 67 earns nothing, which is not a fault. */
    fun outOfSix(percent: Double): Double =
        bands.firstOrNull { percent >= it.first }?.second ?: 0.0

    /**
     * The award for a paper, or null when its IA size is not one the notification covers.
     * [iaMax] is the paper's maximum IA marks as the college printed them.
     */
    fun award(percent: Double, iaMax: Int): AttendanceMarkAward? = when (iaMax) {
        30 -> AttendanceMarkAward(outOfSix(percent), 6)
        25 -> AttendanceMarkAward(outOfSix(percent) * 5.0 / 6.0, 5)
        else -> null
    }

    /**
     * The attendance mark the college has already awarded, from whatever the marks page printed,
     * or null when it has not uploaded one.
     *
     * A figure outside 0 and the paper's own maximum is not an attendance mark, whatever column
     * it came from, so it is treated as no figure at all: the card stays silent rather than
     * printing a percentage or a total as if it were a mark out of six.
     */
    fun awardedByCollege(raw: String, outOf: Int): Double? {
        val value = raw.trim().toDoubleOrNull() ?: return null
        return if (value >= 0.0 && value <= outOf.toDouble()) value else null
    }
}
