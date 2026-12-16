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

    fun overallPlan(snapshot: Snapshot, targetPercent: Double = DEFAULT_TARGET): PaperPlan =
        calculatePlan(
            paperId = "OVERALL",
            paperName = "Overall Attendance",
            attended = snapshot.overallAttended,
            held = snapshot.overallHeld,
            targetPercent = targetPercent
        )

    /**
     * The last day of the term the app is in, as the sheets name it: July to December for the
     * odd semester, January to May for the even one.
     */
    fun termEnd(nowMillis: Long = System.currentTimeMillis()): Long {
        val zone = java.util.TimeZone.getTimeZone("Asia/Kolkata")
        val now = java.util.Calendar.getInstance(zone).apply { timeInMillis = nowMillis }
        val odd = now.get(java.util.Calendar.MONTH) + 1 >= 7
        return java.util.Calendar.getInstance(zone).apply {
            clear()
            set(
                now.get(java.util.Calendar.YEAR),
                if (odd) java.util.Calendar.DECEMBER else java.util.Calendar.MAY,
                31
            )
        }.timeInMillis
    }

    /**
     * How many classes the timetable still holds before the term ends, or null when that cannot
     * be worked out.
     *
     * Every slot in the week is counted once per remaining occurrence, and today counts for the
     * classes whose time has not passed yet. Null, not 0, when there is no timetable or the term
     * has already ended: the sentence this feeds tells the student that a target is out of
     * reach, and an empty timetable is not evidence that no classes are left.
     */
    fun remainingClasses(
        classes: List<ClassSlot>,
        nowMillis: Long = System.currentTimeMillis()
    ): Int? {
        if (classes.isEmpty()) return null
        val end = termEnd(nowMillis)
        if (end < nowMillis) return null
        val zone = java.util.TimeZone.getTimeZone("Asia/Kolkata")
        val now = java.util.Calendar.getInstance(zone).apply { timeInMillis = nowMillis }
        val nowMinutes = now.get(java.util.Calendar.HOUR_OF_DAY) * 60 + now.get(java.util.Calendar.MINUTE)
        val todayStart = java.util.Calendar.getInstance(zone).apply {
            timeInMillis = nowMillis
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val byDay = classes.groupBy { it.day }
        var left = 0
        val day = java.util.Calendar.getInstance(zone).apply { timeInMillis = todayStart }
        var guard = 0
        while (day.timeInMillis <= end && guard < 400) {
            val dow = day.get(java.util.Calendar.DAY_OF_WEEK)
            val index = if (dow == java.util.Calendar.SUNDAY) 7 else dow - 1
            val slots = byDay[index].orEmpty()
            left += if (day.timeInMillis == todayStart) {
                slots.count { TimetableCodec.minutes(it.start) > nowMinutes }
            } else {
                slots.size
            }
            day.add(java.util.Calendar.DAY_OF_MONTH, 1)
            guard++
        }
        return if (left > 0) left else null
    }

    fun shortPapers(snapshot: Snapshot, targetPercent: Double = DEFAULT_TARGET): List<PaperPlan> =
        snapshot.attendance
            .filter { it.hasClasses }
            .map { plan(it, targetPercent) }
            .filter { !it.safe }
            .sortedBy { it.percent }
}
