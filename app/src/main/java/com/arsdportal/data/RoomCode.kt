package com.arsdportal.data

import java.util.Locale

/**
 * Rooms as the college's sheets print them.
 *
 * The shapes are measured, not imagined: every short alphabetic prefix followed by a number that
 * appears in a room position - a cell that also states a section or a teacher - across the sixteen
 * workbooks the app reads. Provenance for each prefix is the file count in the comment beside it.
 *
 * CD is the Commerce Department's room (6 cells, 2 files), so CD5 is that department's room 5, and
 * CL and LAB are the same kind of thing: a department or hall prefix, not a plain room number.
 */
object RoomCode {

    /**
     * The prefixes the sheets actually use, with the number of files each was found in.
     *
     * SB (2 files), NM (2), DC (1, 18 cells), IMA (1), IMI (1), CL (1), LAB (1), CD (2).
     * "NO" was found too and is deliberately absent: every "NO-6" is the tail of "Room no. 6", so
     * NO is the word "no", not a room prefix.
     */
    // Measured over the sixteen workbooks on the college's timetable page, counting every
    // hall-shaped token in every cell: CD 148, DC 98, LAB 41, CL 38, IMI 9, IMA 9, NM 6, SB 4,
    // AQM 4, RT 3, AMP 2, RM 2, and BL, which the AEC sheet prints as a bare token ("EVS Theory
    // BL AS"). The lookalikes the same sweep found are deliberately absent: GE 57, DSC 10 and
    // DSE 6 are course categories, not places, and a set that took them would strip them out of
    // paper names and print a room the student does not have.
    private val HALL_PREFIXES =
        setOf("CD", "CL", "LAB", "SB", "NM", "DC", "IMA", "IMI", "AQM", "AMP", "RM", "BL")

    /** An R or RR prefix, an optional T for tutorial, an optional hall prefix, then a number. */
    private val SHAPE = Regex(
        "^(R{1,2})?\\s*[-.]?\\s*(T)?\\s*[-.]?\\s*([A-Z]{2,3})?\\s*[-.]?\\s*(\\d{1,3}[A-Z]?)?$"
    )

    /**
     * The room a token names, in one display form, or null when the token is not a room.
     *
     * "R-T-10" reads "R-T-10"; "R-24" reads "R-24"; "RR1" reads "R-1", because the doubled R is the
     * sheet's shorthand for the room row and not part of the number; "CD5" and "R- CD5" both read
     * "CD5", since the department prefix is the room; "RT" reads "R-T", a tutorial room with no
     * number printed.
     */
    fun decode(token: String): String? {
        val t = token.trim().uppercase(Locale.US)
        if (t.isEmpty() || t.length > 9) return null
        val m = SHAPE.matchEntire(t) ?: return null
        val prefix = m.groupValues[1]
        val tutorial = m.groupValues[2]
        val hall = m.groupValues[3]
        val number = m.groupValues[4]
        // Every part is optional in the shape, so bare separators match. A room says which one.
        if (number.isEmpty() && tutorial.isEmpty()) return null
        // "RT" is a tutorial room with no number, which the real sheets print. It used to be
        // refused here, so a place the sheet stated was not read at all.
        if (hall.isEmpty() && number.isEmpty() && tutorial.isEmpty()) return null
        // A bare number is not a room: the sheets are full of standalone numbers, and reading one
        // as a room would strip it out of a paper's name and print a room the student does not have.
        if (prefix.isEmpty() && tutorial.isEmpty() && hall.isEmpty()) return null
        // A letter pair that is not a prefix the sheets use is not a hall. This is what keeps
        // "UPT" and "CNI" out, and what stops the set growing by accident.
        if (hall.isNotEmpty() && hall !in HALL_PREFIXES) return null
        val core = hall + number
        return when {
            tutorial.isNotEmpty() -> if (core.isEmpty()) "R-T" else "R-T-$core"
            hall.isNotEmpty() -> core
            else -> "R-$number"
        }
    }

    /** Whether the token names a room at all. */
    fun isRoom(token: String): Boolean = decode(token) != null
}
