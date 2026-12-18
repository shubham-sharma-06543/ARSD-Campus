package com.arsdportal.data

/**
 * Detects overlapping classes on the same day so conflicting slots (such as an elective and a core
 * paper landing in the same period) are surfaced clearly instead of hidden silently.
 */
object ClashDetector {

    fun minutesOf(raw: String): Int? {
        val m = Regex("^\\s*(\\d{1,2})[:.](\\d{2})\\s*$").find(raw) ?: return null
        val h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..23 || min !in 0..59) return null
        return h * 60 + min
    }

    fun overlaps(aStart: String, aEnd: String, bStart: String, bEnd: String): Boolean {
        val as1 = minutesOf(aStart) ?: return false
        val ae1 = minutesOf(aEnd) ?: return false
        val bs1 = minutesOf(bStart) ?: return false
        val be1 = minutesOf(bEnd) ?: return false
        return as1 < be1 && bs1 < ae1
    }

    /** Returns clashing subject names keyed by slot id (absent when a slot has no clashes). */
    fun clashingSlots(slots: List<ClassSlot>): Map<String, List<String>> {
        val out = HashMap<String, MutableList<String>>()
        for (i in slots.indices) {
            for (j in i + 1 until slots.size) {
                val a = slots[i]
                val b = slots[j]
                if (a.day != b.day) continue
                if (!overlaps(a.start, a.end, b.start, b.end)) continue
                out.getOrPut(a.id) { mutableListOf() }.add(b.subject)
                out.getOrPut(b.id) { mutableListOf() }.add(a.subject)
            }
        }
        return out.mapValues { (_, v) -> v.distinct() }
    }

    /** Returns clashing subject names for [AutoTimetableClass] entries keyed by their index. */
    fun clashingAutoIndices(classes: List<AutoTimetableClass>): Map<Int, List<String>> {
        val out = HashMap<Int, MutableList<String>>()
        for (i in classes.indices) {
            for (j in i + 1 until classes.size) {
                val a = classes[i]
                val b = classes[j]
                if (a.day != b.day) continue
                if (!overlaps(a.start, a.end, b.start, b.end)) continue
                if (!a.subject.equals(b.subject, ignoreCase = true)) {
                    out.getOrPut(i) { mutableListOf() }.add(b.subject)
                    out.getOrPut(j) { mutableListOf() }.add(a.subject)
                }
            }
        }
        return out.mapValues { (_, v) -> v.distinct() }
    }
}
