package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Auto theme boundaries, pinned.
 *
 * Auto is off by default and only ever decides light or dark, so the thing worth testing is
 * exactly when it flips: seven in the morning and six in the evening, Indian time, with the whole
 * night on the dark side.
 */
class DaylightThemeTest {

    @Test
    fun lightRunsFromSevenUntilSix() {
        assertTrue(DaylightTheme.isDark(6 * 60 + 59))
        assertFalse(DaylightTheme.isDark(7 * 60))
        assertFalse(DaylightTheme.isDark(12 * 60))
        assertFalse(DaylightTheme.isDark(17 * 60 + 59))
        assertTrue(DaylightTheme.isDark(18 * 60))
    }

    @Test
    fun theNightIsDarkOnBothSidesOfMidnight() {
        assertTrue(DaylightTheme.isDark(21 * 60))
        assertTrue(DaylightTheme.isDark(23 * 60 + 59))
        assertTrue(DaylightTheme.isDark(0))
        assertTrue(DaylightTheme.isDark(3 * 60))
    }

    @Test
    fun theModeMatchesTheHour() {
        assertEquals(ThemeMode.LIGHT, DaylightTheme.modeFor(9 * 60))
        assertEquals(ThemeMode.DARK, DaylightTheme.modeFor(20 * 60))
    }

    /** Auto never asks for "follow the phone": it decides, or it is not on. */
    @Test
    fun autoAlwaysAsksForLightOrDark() {
        for (minutes in 0 until 24 * 60 step 7) {
            val mode = DaylightTheme.modeFor(minutes)
            assertTrue("auto asked for $mode at $minutes", mode == ThemeMode.LIGHT || mode == ThemeMode.DARK)
        }
    }

    /** The line the picker shows says which way it went and when it will change. */
    @Test
    fun theDescriptionNamesTheNextChange() {
        assertTrue(DaylightTheme.describe(9 * 60).contains("until 6 in the evening"))
        assertTrue(DaylightTheme.describe(22 * 60).contains("until 7 in the morning"))
    }
}
