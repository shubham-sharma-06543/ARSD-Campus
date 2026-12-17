package com.arsdportal.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * When attendance alerts are allowed to run, and what the background check is scheduled for.
 *
 * The bug this covers: the switch defaulted to on and the background check signed in to the portal
 * twice a day for a student who was never asked. Attendance alerts now need the one question to have
 * been answered, and the answer to be yes.
 */
class AttendanceAlertsConsentTest {

    @Test
    fun aStudentWhoWasNeverAskedIsNotCheckedInTheBackground() {
        assertFalse(ArsdAlerts.attendanceAlertsRun(asked = false, switchedOn = true))
        assertFalse(ArsdAlerts.attendanceAlertsRun(asked = false, switchedOn = false))
    }

    @Test
    fun theAnswerIsWhatRuns() {
        assertTrue(ArsdAlerts.attendanceAlertsRun(asked = true, switchedOn = true))
        // Asked and said no: nothing runs, and Settings says so.
        assertFalse(ArsdAlerts.attendanceAlertsRun(asked = true, switchedOn = false))
    }

    @Test
    fun aStudentWhoSaidNoHasNothingScheduledForAlerts() {
        // Saying no leaves the worker unscheduled rather than scheduled and silenced.
        assertEquals(null, ArsdSyncWorker.intervalMinutes(recordSyncMinutes = 0, shortageAlerts = false, examReminders = false))
    }

    @Test
    fun sayingYesSchedulesTheTwiceADayCheck() {
        assertEquals(
            ArsdSyncWorker.ALERT_CHECK_MINUTES,
            ArsdSyncWorker.intervalMinutes(recordSyncMinutes = 0, shortageAlerts = true, examReminders = false)
        )
    }
}
