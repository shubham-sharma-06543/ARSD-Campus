package com.arsdportal.data

/**
 * Auto theme: light through the working day, dark from the evening.
 *
 * Off unless a student turns it on, and then it only decides light or dark - never which theme.
 * A student who has chosen Monsoon keeps Monsoon; auto decides whether it is Monsoon by day or
 * Monsoon by night.
 *
 * The boundaries are college time, the same clock as the greeting and the timetable, so a phone
 * set to another timezone still turns dark when it is evening in Delhi. They are the plain ones:
 * light from seven in the morning until six in the evening, dark the rest of the time, which is
 * the hour most people in Delhi turn a light on.
 */
object DaylightTheme {

    /** Light from here. */
    const val LIGHT_FROM = 7 * 60

    /** Dark from here, through the night and until [LIGHT_FROM]. */
    const val DARK_FROM = 18 * 60

    /** True when the app should be dark at this time of day. */
    fun isDark(minutesOfDay: Int): Boolean {
        val minutes = ((minutesOfDay % (24 * 60)) + (24 * 60)) % (24 * 60)
        return minutes < LIGHT_FROM || minutes >= DARK_FROM
    }

    /** The appearance auto asks for at this time of day. */
    fun modeFor(minutesOfDay: Int): ThemeMode = if (isDark(minutesOfDay)) ThemeMode.DARK else ThemeMode.LIGHT

    /** The appearance auto asks for now, in Indian time. */
    fun modeNow(): ThemeMode = modeFor(Greeting.minutesNow())

    /** What auto is doing at this moment, in words, for the screen reader and for the screen. */
    fun describe(minutesOfDay: Int): String =
        if (isDark(minutesOfDay)) "Dark now, until 7 in the morning" else "Light now, until 6 in the evening"
}
