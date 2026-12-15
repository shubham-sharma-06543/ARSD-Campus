package com.arsdportal.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.arsdportal.AppUiState
import com.arsdportal.PdfExportOutcome
import com.arsdportal.data.PaperAttendance
import com.arsdportal.data.Profile
import com.arsdportal.data.Snapshot
import com.arsdportal.ui.profile.AboutScreen
import com.arsdportal.ui.attendance.AttendanceListScreen
import com.arsdportal.ui.home.HomeScreen
import com.arsdportal.ui.login.LoginScreen
import com.arsdportal.ui.profile.ProfileScreen
import com.arsdportal.ui.profile.SettingsScreen
import com.arsdportal.ui.theme.ArsdCampusTheme
import org.junit.Rule
import org.junit.Test

/**
 * Pictures of the screens, drawn on the JVM, with no phone and no emulator.
 *
 * These are the app's own screens with a realistic record in them, rendered at a normal text size
 * and at a large one. They are recorded into `app/src/test/snapshots/images` and published by CI,
 * so a design change can be looked at rather than imagined.
 */
class ScreenShots {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5,
        theme = "android:Theme.Material.Light.NoActionBar",
        showSystemUi = false
    )

    private fun state(): AppUiState = AppUiState(
        signedIn = true,
        snapshot = Snapshot(
            profile = Profile(
                name = "Aarav Sharma",
                collegeRoll = "24/10001",
                examRoll = "2400100101",
                courseName = "B.A. (Hons.) Political Science",
                semester = "3",
                part = "1",
                collegeEmail = "aarav.sharma@arsd.du.ac.in",
                fathersName = "Rajesh Sharma",
                mobile = "9810000000"
            ),
            attendance = listOf(
                PaperAttendance(
                    paperCode = "1234",
                    paperName = "Political Theory",
                    paperType = "Theory",
                    held = 32,
                    attended = 28,
                    faculty = "Dr. Meera Nair",
                    months = emptyList()
                ),
                PaperAttendance(
                    paperCode = "1235",
                    paperName = "Indian Government and Politics",
                    paperType = "Theory",
                    held = 30,
                    attended = 19,
                    faculty = "Dr. A. K. Verma",
                    months = emptyList()
                ),
                PaperAttendance(
                    paperCode = "1236",
                    paperName = "Comparative Government and Politics",
                    paperType = "Theory",
                    held = 28,
                    attended = 22,
                    faculty = "Ms. Sana Qureshi",
                    months = emptyList()
                )
            ),
            fetchedAt = System.currentTimeMillis() - 4 * 60 * 1000L
        )
    )

    private fun render(name: String, fontScale: Float = 1f, content: @Composable () -> Unit) {
        paparazzi.snapshot(name = name) {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 2.75f, fontScale = fontScale)
            ) {
                ArsdCampusTheme { content() }
            }
        }
    }

    @Test
    fun homeAtNormalAndLargeText() {
        render("home-normal") {
            HomeScreen(
                state = state(),
                onRefresh = {},
                onSelectTab = {},
                onOpenAcademicsTab = {},
                onOpenDocument = {}
            )
        }
        render("home-large-text", fontScale = 2f) {
            HomeScreen(
                state = state(),
                onRefresh = {},
                onSelectTab = {},
                onOpenAcademicsTab = {},
                onOpenDocument = {}
            )
        }
    }

    @Test
    fun youAtNormalAndLargeText() {
        render("you-normal") {
            ProfileScreen(
                state = state(),
                onOpenSettings = {},
                onOpenCampusLinks = {},
                onOpenCalendar = {},
                onOpenHelpDesk = {},
                onOpenScholarships = {},
                onOpenAbout = {},
                onExportPdf = { PdfExportOutcome.NoRecord },
                onSignOut = {},
                onMessage = {}
            )
        }
        render("you-large-text", fontScale = 2f) {
            ProfileScreen(
                state = state(),
                onOpenSettings = {},
                onOpenCampusLinks = {},
                onOpenCalendar = {},
                onOpenHelpDesk = {},
                onOpenScholarships = {},
                onOpenAbout = {},
                onExportPdf = { PdfExportOutcome.NoRecord },
                onSignOut = {},
                onMessage = {}
            )
        }
    }

    @Test
    fun attendanceAtNormalAndLargeText() {
        render("attendance-normal") {
            AttendanceListScreen(state = state(), onRefresh = {}, onSelectPaper = {})
        }
        render("attendance-large-text", fontScale = 2f) {
            AttendanceListScreen(state = state(), onRefresh = {}, onSelectPaper = {})
        }
    }

    @Test
    fun aboutAtNormalAndLargeText() {
        render("about-normal") { AboutScreen(state = state()) }
        render("about-large-text", fontScale = 2f) { AboutScreen(state = state()) }
    }

    @Test
    fun settingsAtNormalAndLargeText() {
        render("settings-normal") {
            SettingsScreen(
                state = state(),
                onSetThemeMode = {},
                onSetHighContrast = {},
                onSetBiometricLock = {},
                onSetAlerts = {},
                onSetExamReminders = {},
                onSetTargetPercent = {},
                onSetRememberIdentity = {},
                onRefreshNow = {},
                onClearPublicCache = {}
            )
        }
        render("settings-large-text", fontScale = 2f) {
            SettingsScreen(
                state = state(),
                onSetThemeMode = {},
                onSetHighContrast = {},
                onSetBiometricLock = {},
                onSetAlerts = {},
                onSetExamReminders = {},
                onSetTargetPercent = {},
                onSetRememberIdentity = {},
                onRefreshNow = {},
                onClearPublicCache = {}
            )
        }
    }

    @Test
    fun signInAtNormalAndLargeText() {
        render("signin-normal") {
            LoginScreen(busy = false, stage = null, error = null, onSignIn = { _, _, _ -> }, onCancel = {})
        }
        render("signin-large-text", fontScale = 2f) {
            LoginScreen(busy = false, stage = null, error = null, onSignIn = { _, _, _ -> }, onCancel = {})
        }
    }
}
