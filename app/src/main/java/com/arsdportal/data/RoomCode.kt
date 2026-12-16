package com.arsdportal.data

import java.util.Locale

/**
 * Rooms as the college's sheets print them.
 *
 * The same room is printed in several shapes across departments: R-T-10, R-24, R-63, RR1, RT,
 * CD5, and "R- CD5" with a space after the hyphen. They all name one thing, and a room is never
 * part of a paper's name, so both the reader and the matcher ask this object rather than each
 * carrying its own pattern.
 */
object RoomCode {

    /**
     * An R or RR prefix, an optional T for tutorial, an optional hall prefix, then a number.
     * Separators are optional and may be a hyphen, a dot or a space, because the sheets use all
     * three: "R-T-10", "R- CD5", "RR1".
     */
    private val SHAPE = Regex(
        "^(R{1,2})?\\s*[-.]?\\s*(T)?\\s*[-.]?\\s*(CD|CL|BL|LAB)?\\s*[-.]?\\s*(\\d{1,3}[A-Z]?)?$"
    )

    /**
     * The room a token names, in one display form, or null when the token is not a room.
     *
     * "R-T-10" and "R T 10" both read "R-T-10"; "R-24" reads "R-24"; "RR1" reads "R-1", because
     * the doubled R is the sheet's shorthand for the room row and not part of the number; "CD5"
     * and "R- CD5" both read "CD5", since the hall is the room; "RT" reads "R-T", a tutorial room
     * with no number printed.
     */
    fun decode(token: String): String? {
        val t = token.trim().uppercase(Locale.US)
        if (t.isEmpty() || t.length > 8) return null
        val m = SHAPE.matchEntire(t) ?: return null
        val prefix = m.groupValues[1]
        val tutorial = m.groupValues[2]
        val hall = m.groupValues[3]
        val number = m.groupValues[4]
        // Every part is optional in the shape, so a token of bare separators would match. A room
        // is a room only when it says which one: a number, or a tutorial room with none printed.
        if (number.isEmpty() && tutorial.isEmpty()) return null
        if (hall.isEmpty() && number.isEmpty()) return null
        // A bare number is not a room. The sheets are full of standalone numbers - a period index,
        // a strength, part of another code - and reading one as a room would strip it out of the
        // paper's name and print it as a room the student does not have.
        if (prefix.isEmpty() && tutorial.isEmpty() && hall.isEmpty()) return null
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
