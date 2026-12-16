package com.arsdportal.data

/**
 * Two classes at the same time on the same day.
 *
 * The college's sheets do produce these - an elective and a core can land in the same period - and
 * the student is the one who has to sort it out with the department. So both classes are shown and
 * the pair is marked plainly, rather than one silently winning.
 */
object ClashDetector {

    /** Minutes since midnight for "HH:mm" or "H:mm", or null when the text is not a time. */
    fun minutesOf(raw: String): Int? {
        val m = Regex("^\\s*(\\d{1,2})[:.](\\d{2})\\s*$").find(raw) ?: return null
        val h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..23 || min !in 0..59) return null
        return h * 60 + min
    }

    /** Whether two time ranges share any minute. A range that ends where the other starts does not. */
    fun overlaps(aStart: String, aEnd: String, bStart: String, bEnd: String): Boolean {
        val as1 = minutesOf(aStart) ?: return false
        val ae1 = minutesOf(aEnd) ?: return false
        val bs1 = minutesOf(bStart) ?: return false
        val be1 = minutesOf(bEnd) ?: return false
        return as1 < be1 && bs1 < ae1
    }

    /**
     * For each class, the subjects it clashes with, keyed by id. A class that clashes with nothing
     * is absent from the map rather than present with an empty list.
     */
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
}
