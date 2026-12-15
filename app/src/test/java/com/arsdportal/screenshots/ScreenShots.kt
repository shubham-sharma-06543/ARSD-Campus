package com.arsdportal.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import com.arsdportal.AppUiState
import com.arsdportal.PdfExportOutcome
import com.arsdportal.data.PaperAttendance
import com.arsdportal.data.Profile
import com.arsdportal.data.Snapshot
import com.arsdportal.ui.attendance.AttendanceListScreen
import com.arsdportal.ui.home.HomeScreen
import com.arsdportal.ui.login.LoginScreen
import com.arsdportal.ui.profile.AboutScreen
import com.arsdportal.ui.profile.ProfileScreen
import com.arsdportal.ui.profile.SettingsScreen
import com.arsdportal.ui.theme.ArsdCampusTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Pictures of the screens, drawn on the JVM by Robolectric, with no phone and no emulator.
 *
 * Each screen is rendered at a normal text size and at a large one, so a design change can be
 * looked at instead of imagined. CI runs these and publishes the PNGs.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenShots {

    @get:Rule
    val compose = createComposeRule()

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
        compose.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 2.75f, fontScale = fontScale)
            ) {
                ArsdCampusTheme { content() }
            }
        }
        compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    @Test
    fun home() = render("home") {
        HomeScreen(state = state(), onRefresh = {}, onSelectTab = {}, onOpenAcademicsTab = {}, onOpenDocument = {})
    }

    @Test
    fun homeLargeText() = render("home-large-text", fontScale = 2f) {
        HomeScreen(state = state(), onRefresh = {}, onSelectTab = {}, onOpenAcademicsTab = {}, onOpenDocument = {})
    }

    @Test
    fun you() = render("you") {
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

    @Test
    fun youLargeText() = render("you-large-text", fontScale = 2f) {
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

    @Test
    fun attendance() = render("attendance") {
        AttendanceListScreen(state = state(), onRefresh = {}, onSelectPaper = {})
    }

    @Test
    fun attendanceLargeText() = render("attendance-large-text", fontScale = 2f) {
        AttendanceListScreen(state = state(), onRefresh = {}, onSelectPaper = {})
    }

    @Test
    fun about() = render("about") { AboutScreen(state = state()) }

    @Test
    fun aboutLargeText() = render("about-large-text", fontScale = 2f) { AboutScreen(state = state()) }

    @Test
    fun settings() = render("settings") {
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

    @Test
    fun settingsLargeText() = render("settings-large-text", fontScale = 2f) {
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

    @Test
    fun signIn() = render("signin") {
        LoginScreen(busy = false, stage = null, error = null, onSignIn = { _, _, _ -> }, onCancel = {})
    }

    @Test
    fun signInLargeText() = render("signin-large-text", fontScale = 2f) {
        LoginScreen(busy = false, stage = null, error = null, onSignIn = { _, _, _ -> }, onCancel = {})
    }
}
