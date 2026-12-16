package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * One line says what the app is doing, and the same words are announced as are drawn. These check
 * that a started load, a failure and a quiet app each produce the right line, and that the line
 * never claims progress when nothing is happening.
 */
class BackgroundStatusTest {

    private fun status(
        loginBusy: Boolean = false,
        syncing: Boolean = false,
        examBusy: Boolean = false,
        noticesLoading: Boolean = false,
        noticesError: String? = null,
        examProblem: String? = null
    ) = backgroundStatusText(
        loginBusy = loginBusy,
        syncing = syncing,
        examBusy = examBusy,
        noticesLoading = noticesLoading,
        studyNotesLoading = false,
        pyqLoading = false,
        syllabiLoading = false,
        calendarLoading = false,
        eventsLoading = false,
        scholarshipsLoading = false,
        helpDeskLoading = false,
        deptTimetablesLoading = false,
        autoTimetableLoading = false,
        qbankLoading = false,
        noticesError = noticesError,
        examProblem = examProblem
    )

    @Test
    fun aQuietAppSaysNothing() {
        assertNull(status())
    }

    @Test
    fun aStartedLoadSaysWhatItIsDoing() {
        assertEquals("Reading the date sheet.", status(examBusy = true))
        assertEquals("Loading notices.", status(noticesLoading = true))
        assertEquals("Updating from the portal.", status(syncing = true))
        assertEquals("Signing in.", status(loginBusy = true))
    }

    @Test
    fun aFailureIsSaidRatherThanSilence() {
        assertEquals("The college website has no notices right now.", status(noticesError = "The college website has no notices right now."))
        assertEquals("Could not read the date sheet.", status(examProblem = "Could not read the date sheet."))
    }

    @Test
    fun whatIsHappeningNowOutranksWhatFailedBefore() {
        assertEquals(
            "Loading notices.",
            status(noticesLoading = true, noticesError = "The college website has no notices right now.")
        )
    }
}
