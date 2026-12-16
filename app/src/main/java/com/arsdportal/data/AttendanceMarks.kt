package com.arsdportal.data

/** What a paper's attendance is worth in the internal assessment, and out of how much. */
data class AttendanceMarkAward(val earned: Double, val outOf: Double)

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
        30 -> AttendanceMarkAward(outOfSix(percent), 6.0)
        25 -> AttendanceMarkAward(outOfSix(percent) * 5.0 / 6.0, 5.0)
        else -> null
    }
}
