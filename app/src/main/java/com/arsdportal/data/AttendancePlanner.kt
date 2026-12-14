package com.arsdportal.data

import kotlin.math.ceil

data class PaperPlan(
    val paperId: String,
    val paperName: String,
    val held: Int,
    val attended: Int,
    val percent: Double,
    val targetPercent: Double,
    val hasClasses: Boolean,
    val canMiss: Int,
    val mustAttend: Int,
    val safe: Boolean
)

/**
 * Pure attendance arithmetic with configurable target threshold (default 67%).
 * Never misrepresents 0 conducted classes as a shortage.
 */
object AttendancePlanner {

    const val DEFAULT_TARGET = 67.0

    fun plan(paper: PaperAttendance, targetPercent: Double = DEFAULT_TARGET): PaperPlan {
        return calculatePlan(
            paperId = paper.id,
            paperName = paper.paperName,
            attended = paper.effectiveAttended,
            held = paper.effectiveHeld,
            targetPercent = targetPercent
        )
    }

    fun calculatePlan(
        paperId: String,
        paperName: String,
        attended: Int,
        held: Int,
        targetPercent: Double = DEFAULT_TARGET
    ): PaperPlan {
        val clampedTarget = if (targetPercent.isNaN()) DEFAULT_TARGET else targetPercent.coerceIn(50.0, 95.0)
        if (held <= 0) {
            return PaperPlan(
                paperId = paperId,
                paperName = paperName,
                held = 0,
                attended = 0,
                percent = 0.0,
                targetPercent = clampedTarget,
                hasClasses = false,
                canMiss = 0,
                mustAttend = 0,
                safe = true
            )
        }
        val safeAttended = attended.coerceIn(0, held)
        val pct = (safeAttended * 100.0) / held
        val safe = pct >= clampedTarget

        var canMiss = 0
        if (safe) {
            while (canMiss < 500 && (safeAttended * 100.0) / (held + canMiss + 1) >= clampedTarget) {
                canMiss++
            }
        }

        var mustAttend = 0
        if (!safe) {
            val denom = 100.0 - clampedTarget
            val estimate = if (denom > 0.0) {
                ceil((clampedTarget * held - 100.0 * safeAttended) / denom).toInt().coerceAtLeast(1)
            } else 0
            mustAttend = estimate
            while (mustAttend > 0 && ((safeAttended + mustAttend - 1) * 100.0) / (held + mustAttend - 1) >= clampedTarget) {
                mustAttend--
            }
            while (((safeAttended + mustAttend) * 100.0) / (held + mustAttend) < clampedTarget && mustAttend < 500) {
                mustAttend++
            }
        }

        return PaperPlan(
            paperId = paperId,
            paperName = paperName,
            held = held,
            attended = safeAttended,
            percent = pct,
            targetPercent = clampedTarget,
            hasClasses = true,
            canMiss = canMiss,
            mustAttend = mustAttend,
            safe = safe
        )
    }

    fun project(attended: Int, held: Int, attendExtra: Int, missExtra: Int): Double {
        val nextHeld = held.coerceAtLeast(0) + attendExtra.coerceAtLeast(0) + missExtra.coerceAtLeast(0)
        if (nextHeld <= 0) return 0.0
        val nextAttended = (attended.coerceIn(0, held.coerceAtLeast(0)) + attendExtra.coerceAtLeast(0)).coerceAtMost(nextHeld)
        return (nextAttended * 100.0) / nextHeld
    }

    /** DU / ARSD internal assessment attendance reward slab (out of 6 marks). */
    fun rewardMarks(percent: Double): Double = when {
        percent >= 85.0 -> 6.0
        percent >= 80.0 -> 4.8
        percent >= 75.0 -> 3.6
        percent >= 70.0 -> 2.4
        percent >= 67.0 -> 1.2
        else -> 0.0
    }

    fun overallPlan(snapshot: Snapshot, targetPercent: Double = DEFAULT_TARGET): PaperPlan =
        calculatePlan(
            paperId = "OVERALL",
            paperName = "Overall Attendance",
            attended = snapshot.overallAttended,
            held = snapshot.overallHeld,
            targetPercent = targetPercent
        )

    fun shortPapers(snapshot: Snapshot, targetPercent: Double = DEFAULT_TARGET): List<PaperPlan> =
        snapshot.attendance
            .filter { it.hasClasses }
            .map { plan(it, targetPercent) }
            .filter { !it.safe }
            .sortedBy { it.percent }
}
