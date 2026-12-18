package com.arsdportal.data

import java.util.Calendar
import java.util.TimeZone

/**
 * The greeting on Home, in Indian time.
 *
 * Two things were wrong with the old one, and both are the kind of bug a student notices before
 * anyone else. It read the clock from the phone's own timezone, so a phone set to anything but
 * India Standard Time greeted at the wrong hour - the same student, the same moment, a different
 * greeting. And it had no night: everything from five in the evening to midnight was "good
 * evening", so a student reading at two in the morning was still being wished a good evening.
 *
 * The clock here is Asia/Kolkata, always, whatever the phone is set to, because this app is for
 * students at a college in Delhi and every other time it shows - class times, exam times, the
 * attendance day - is college time. The boundaries are the plain ones: morning from five,
 * afternoon from noon, evening from five, night from nine.
 */
object Greeting {

    /** College time. Not the phone's timezone, deliberately. */
    val INDIA: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    const val MORNING_FROM = 5 * 60
    const val AFTERNOON_FROM = 12 * 60
    const val EVENING_FROM = 17 * 60
    const val NIGHT_FROM = 21 * 60

    /** Minutes past midnight in India, for a moment in time. */
    fun minutesInIndia(epochMillis: Long): Int {
        val calendar = Calendar.getInstance(INDIA)
        calendar.timeInMillis = epochMillis
        return calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
    }

    /** Minutes past midnight in India, for now. */
    fun minutesNow(): Int = minutesInIndia(System.currentTimeMillis())

    /**
     * The greeting for a time of day, in minutes past midnight.
     *
     * A pure function so the boundaries can be pinned by a test rather than trusted: five in the
     * morning, noon, five in the evening and nine at night.
     */
    fun salutation(minutesOfDay: Int): String {
        val minutes = ((minutesOfDay % (24 * 60)) + (24 * 60)) % (24 * 60)
        return when {
            minutes < MORNING_FROM -> "Good night"
            minutes < AFTERNOON_FROM -> "Good morning"
            minutes < EVENING_FROM -> "Good afternoon"
            minutes < NIGHT_FROM -> "Good evening"
            else -> "Good night"
        }
    }

    /** The whole line: the greeting and the student's first name. */
    fun line(firstName: String, minutesOfDay: Int): String {
        val name = firstName.ifBlank { "Student" }
        return "${salutation(minutesOfDay)}, $name"
    }

    /** The line for a moment in time, worked out in Indian time. */
    fun lineAt(firstName: String, epochMillis: Long): String =
        line(firstName, minutesInIndia(epochMillis))
}
