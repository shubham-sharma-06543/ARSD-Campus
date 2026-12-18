package com.arsdportal.data

/** Earned attendance marks in Internal Assessment under DU Ordinance VIII. */
data class AttendanceMarkAward(val earned: Double, val outOf: Int)

/**
 * Computes DU attendance component marks in IA (out of 6 for 30-mark IA; out of 5 for 25-mark IA).
 * Returns null for paper sizes outside 25/30 or practical papers that carry no attendance component.
 */
object AttendanceMarks {

    fun carriesAttendanceMarks(category: PaperCategory): Boolean = when (category) {
        PaperCategory.THEORY, PaperCategory.TUTORIAL -> true
        PaperCategory.PRACTICAL, PaperCategory.OTHER -> false
    }

    const val MIN_PERCENT_TO_SIT = 66.67

    private val bands = listOf(
        85.0 to 6.0,
        80.0 to 4.8,
        75.0 to 3.6,
        70.0 to 2.4,
        67.0 to 1.2
    )

    fun outOfSix(percent: Double): Double =
        bands.firstOrNull { percent >= it.first }?.second ?: 0.0

    fun award(percent: Double, iaMax: Int): AttendanceMarkAward? = when (iaMax) {
        30 -> AttendanceMarkAward(outOfSix(percent), 6)
        25 -> AttendanceMarkAward(outOfSix(percent) * 5.0 / 6.0, 5)
        else -> null
    }
}
