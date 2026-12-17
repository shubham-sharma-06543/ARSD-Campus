package com.arsdportal.data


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

/** What a paper's number means, in one word. */
enum class PaperStatus { SHORT, CLOSE, SAFE, NO_CLASSES }

/**
 * Pure attendance arithmetic with configurable target threshold (default 67%).
 * Never misrepresents 0 conducted classes as a shortage.
 */
object AttendancePlanner {

    /**
     * The one word a row leads with.
     *
     * Close is not a band the app invented: it means at or above the target with no room left,
     * so one more missed class puts the paper below it. Without it a paper exactly at the limit
     * said "Can miss 0 classes", which reads like a machine talking.
     */
    fun statusOf(plan: PaperPlan): PaperStatus = when {
        !plan.hasClasses -> PaperStatus.NO_CLASSES
        !plan.safe -> PaperStatus.SHORT
        plan.canMiss == 0 -> PaperStatus.CLOSE
        else -> PaperStatus.SAFE
    }

    const val DEFAULT_TARGET = 67.0

    /** A percentage in hundredths of a percent: 67% is 6700. The target has two decimals. */
    private const val HUNDRED_PERCENT_HUNDREDTHS = 10_000L

    /** The old searches stopped at 500 classes; the closed forms keep the same ceiling. */
    private const val MAX_CLASSES = 500

    /**
     * The target as an integer in hundredths of a percent, clamped to the range the app allows.
     * Rounding here is the only rounding in a comparison: everything after it is Int arithmetic.
     */
    private fun targetHundredths(targetPercent: Double): Long {
        val clamped = if (targetPercent.isNaN()) DEFAULT_TARGET else targetPercent.coerceIn(50.0, 95.0)
        return Math.round(clamped * 100.0)
    }

    /**
     * Whether a paper at [attended] of [held] is at or above [targetPercent], decided by
     * cross-multiplication on Ints: attended x 100% against target x held. A paper exactly on the
     * target counts as above it, which is what the "Close" state is built on.
     *
     * A paper with no classes is not short of anything, so it answers true.
     */
    fun meetsTarget(attended: Int, held: Int, targetPercent: Double = DEFAULT_TARGET): Boolean {
        if (held <= 0) return true
        val a = attended.coerceIn(0, held).toLong() * HUNDRED_PERCENT_HUNDREDTHS
        return a >= targetHundredths(targetPercent) * held.toLong()
    }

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
        // The percentage is a ratio of two integers. It is divided once, here, for display; every
        // decision below is made by cross-multiplication on Ints, so a paper sitting exactly on
        // the target is not decided by a rounding error in a Double.
        val pct = (safeAttended * 100.0) / held
        val target = targetHundredths(clampedTarget)
        val credited = safeAttended.toLong() * HUNDRED_PERCENT_HUNDREDTHS
        val required = target * held.toLong()
        val safe = credited >= required

        // The largest number of further misses that still leaves the paper at or above the
        // target: the whole inequality solved once, rather than a search that asks it again for
        // every class.
        val canMiss = if (safe) ((credited - required) / target).coerceAtMost(MAX_CLASSES.toLong()).toInt() else 0

        // The smallest number of further classes to attend that reaches the target. Ceiling
        // division of (target * held - credited) by (100% - target), and never zero: a paper
        // below the target needs at least one class.
        val mustAttend = if (safe) {
            0
        } else {
            val denominator = HUNDRED_PERCENT_HUNDREDTHS - target
            val numerator = required - credited
            (((numerator + denominator - 1) / denominator).coerceAtLeast(1L))
                .coerceAtMost(MAX_CLASSES.toLong()).toInt()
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
     * The last moment of the term the app is in, as the sheets name it: 31 December for the odd
     * semester, 31 May for the even one.
     *
     * The end of that day, not its midnight: the term's last day is a teaching day, and a
     * midnight end made the whole of it look like the term was already over.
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
                31,
                23,
                59,
                59
            )
            set(java.util.Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    /**
     * How many classes the timetable still holds before the term ends, or null when there is no
     * timetable to count.
     *
     * Every slot in the week is counted once per remaining occurrence. Today counts a class that
     * has not finished yet, including one that is running right now: a class already under way
     * can still be attended, and leaving it out made the last class of a day disappear.
     *
     * Null only means "cannot know", which is the empty timetable. Zero is a real answer: a term
     * with no classes left is the one case where the sentence it feeds is certainly true, so it
     * must not be hidden behind the same value as "no idea".
     */
    fun remainingClasses(
        classes: List<ClassSlot>,
        nowMillis: Long = System.currentTimeMillis()
    ): Int? {
        if (classes.isEmpty()) return null
        val end = termEnd(nowMillis)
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
                // Not finished yet, rather than not started yet.
                slots.count { TimetableCodec.minutes(it.end) > nowMinutes }
            } else {
                slots.size
            }
            day.add(java.util.Calendar.DAY_OF_MONTH, 1)
            guard++
        }
        return left
    }

    fun shortPapers(snapshot: Snapshot, targetPercent: Double = DEFAULT_TARGET): List<PaperPlan> =
        snapshot.attendance
            .filter { it.hasClasses }
            .map { plan(it, targetPercent) }
            .filter { !it.safe }
            .sortedBy { it.percent }
}
