package com.arsdportal.screenshots

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.arsdportal.PrimaryTab
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.arsdportal.ui.navigation.BottomTabBar
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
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
import org.junit.Assume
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

    private fun state(hasPhoto: Boolean = false, hasSignature: Boolean = false): AppUiState = AppUiState(
        hasPhoto = hasPhoto,
        hasSignature = hasSignature,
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
                mobile = "0000000000"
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

    /**
     * The app as a student sees it: the screen's title in the bar at the top, the five tabs at the
     * bottom, with the tab that owns this screen selected.
     */
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun AppFrame(
        title: String,
        selected: PrimaryTab,
        back: Boolean = false,
        content: @Composable () -> Unit
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(title) },
                    navigationIcon = {
                        // A detail route has a way back on a real phone, so the picture of one has
                        // it too: the record is a detail route, and a picture without the arrow
                        // said the screen had no way out.
                        if (back) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Navigate back"
                            )
                        }
                    }
                )
            },
            // The app's own bar, not a stand-in. The stand-in that used to be here drew a
            // Material NavigationBar with one-line labels that could not wrap, so on a narrow
            // phone it cut "Attendance" and "Academics" down to eight letters. The app never did
            // that: its bar shrinks the names to 10 sp and lets them wrap onto three lines. A
            // picture of a bar the student never sees is worse than no picture at all.
            bottomBar = {
                BottomTabBar(activeTab = selected, unreadCount = 0, onSelect = {})
            }
        ) { innerPadding ->
            Box(Modifier.padding(innerPadding)) { content() }
        }
    }

    private fun render(name: String, fontScale: Float = 1f, content: @Composable () -> Unit) {
        // These renders are a design tool, not a test of the app: they draw a screen and write a
        // PNG for someone to look at. A machine that is building a release has nothing to compare
        // them against, so they are skipped unless a render run asks for them by name.
        Assume.assumeTrue(
            "Screenshot renders run only when ARSD_RENDER_SCREENS=1 is set.",
            System.getProperty("arsd.render.screens") == "1"
        )
        compose.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 3.0f, fontScale = fontScale)
            ) {
                ArsdCampusTheme { content() }
            }
        }
        compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    @Test
    fun home() = render("home") {
        AppFrame("Home", PrimaryTab.HOME) {
            HomeScreen(state = state(), onRefresh = {}, onSelectTab = {}, onOpenAcademicsTab = {}, onOpenDocument = {})
        }
    }

    @Test
    fun homeLargeText() = render("home-large-text", fontScale = 2f) {
        AppFrame("Home", PrimaryTab.HOME) {
            HomeScreen(state = state(), onRefresh = {}, onSelectTab = {}, onOpenAcademicsTab = {}, onOpenDocument = {})
        }
    }

    @Test
    fun you() = render("you") {
        AppFrame("You", PrimaryTab.PROFILE) {
        ProfileScreen(
            state = state(),
            onOpenSettings = {},
            onOpenCalendar = {},
            onExportPdf = { PdfExportOutcome.NoRecord },
            onSignOut = {},
            onMessage = {}
        )
        }
    }

    // The identity area with a photograph and a signature, so the pictures can be looked at and
    // not only compiled: a squashed face or a signature over the name is invisible to a build.
    @Test
    fun youWithPhoto() = render("you-with-photo") {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        writeSamplePicture(context, signature = false)
        writeSamplePicture(context, signature = true)
        AppFrame("You", PrimaryTab.PROFILE) {
            ProfileScreen(
                state = state(hasPhoto = true, hasSignature = true),
                onOpenSettings = {},
                onOpenCalendar = {},
                onExportPdf = { PdfExportOutcome.NoRecord },
                onSignOut = {},
                onMessage = {}
            )
        }
    }

    /**
     * A stand-in picture with a known shape, so a crop or a stretch is obvious in the render: a
     * border, both diagonals, and a filled square in the middle. Drawn pixel by pixel because a
     * unit test here compiles against the Android SDK, which has no java.awt.
     */
    private fun writeSamplePicture(context: android.content.Context, signature: Boolean) {
        val width = if (signature) 300 else 200
        val height = if (signature) 105 else 200
        val background = if (signature) 0xFFFFFFFF.toInt() else 0xFF2E5C8A.toInt()
        val ink = if (signature) 0xFF333333.toInt() else 0xFFFFFFFF.toInt()
        val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(background)
        for (x in 0 until width) {
            for (y in 0 until height) {
                val border = x < 3 || y < 3 || x >= width - 3 || y >= height - 3
                val diagonal = kotlin.math.abs(x * height - y * width) < height * 3
                val middle = if (signature) {
                    // A signature-like stroke: a thick horizontal line with two tails.
                    y in height / 2 - 4..height / 2 + 4 && x in width / 6..width * 5 / 6
                } else {
                    x in width / 4..width * 3 / 4 && y in height / 4..height * 3 / 4
                }
                if (border || diagonal || middle) bitmap.setPixel(x, y, ink)
            }
        }
        // The same sealed path the app writes on a phone, so the render shows what a student sees.
        val png = java.io.ByteArrayOutputStream()
        bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, png)
        com.arsdportal.data.ProfileImages.store(context, signature, png.toByteArray())
        bitmap.recycle()
    }

    // The record as it reads inside its window. A dialog lives in its own window, so a picture of
    // it cannot be taken from the screen's own root; the content is what has to be looked at.
    @Test
    fun record() = render("record") {
        // Inside the app's own frame, because that is what a student sees: this used to draw the
        // content on its own, so the picture had no title and no way back and read as a screen
        // with neither.
        AppFrame("Your record", PrimaryTab.PROFILE, back = true) {
            Column(Modifier.padding(20.dp)) {
                com.arsdportal.ui.profile.RecordContent(
                    sections = com.arsdportal.ui.profile.recordSections(sampleProfile())
                )
            }
        }
    }

    @Test
    fun recordLargeText() = render("record-large-text", fontScale = 2f) {
        AppFrame("Your record", PrimaryTab.PROFILE, back = true) {
            Column(Modifier.padding(20.dp)) {
                com.arsdportal.ui.profile.RecordContent(
                    sections = com.arsdportal.ui.profile.recordSections(sampleProfile())
                )
            }
        }
    }

    private fun sampleProfile() = com.arsdportal.data.Profile(
        collegeRoll = "24/10001",
        examRoll = "2400100101",
        enrolment = "24ARSDBHPS000101",
        name = "AARAV MEHTA",
        nameHindi = "आरव मेहता",
        fathersName = "MOHAN MEHTA",
        fatherNameHindi = "मोहन मेहता",
        motherName = "KAVITA MEHTA",
        motherNameHindi = "कविता मेहता",
        courseCode = "22527",
        courseName = "(NEP) B.A.(HONS.) POLITICAL SCIENCE",
        part = "I",
        semester = "I",
        examType = "CBCS_NEP",
        gender = "Male",
        admissionCategory = "SC",
        homeState = "Karnataka",
        studentMobile = "0000000000",
        studentEmailPersonal = "student@example.com",
        collegeEmail = "10001@EXAMPLE.COM",
        fatherMobile = "0000000001",
        fatherEmail = "",
        address = "FLAT 1, EXAMPLE NAGAR, SAMPLE CITY - 000000",
        correspondenceAddress = "",
        dateOfBirth = "14 Feb 2001"
    )

    @Test
    fun youLargeText() = render("you-large-text", fontScale = 2f) {
        AppFrame("You", PrimaryTab.PROFILE) {
        ProfileScreen(
            state = state(),
            onOpenSettings = {},
            onOpenCalendar = {},
            onExportPdf = { PdfExportOutcome.NoRecord },
            onSignOut = {},
            onMessage = {}
        )
        }
    }

    @Test
    fun attendance() = render("attendance") {
        AppFrame("Attendance", PrimaryTab.ATTENDANCE) {
            AttendanceListScreen(state = state(), onRefresh = {}, onSelectPaper = {})
        }
    }

    @Test
    fun attendanceLargeText() = render("attendance-large-text", fontScale = 2f) {
        AppFrame("Attendance", PrimaryTab.ATTENDANCE) {
            AttendanceListScreen(state = state(), onRefresh = {}, onSelectPaper = {})
        }
    }

    @Test
    fun about() = render("about") { AppFrame("About", PrimaryTab.PROFILE) { AboutScreen(state = state()) } }

    @Test
    fun aboutLargeText() = render("about-large-text", fontScale = 2f) { AppFrame("About", PrimaryTab.PROFILE) { AboutScreen(state = state()) } }

    @Test
    fun settings() = render("settings") {
        AppFrame("Settings", PrimaryTab.PROFILE) {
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
    fun settingsLargeText() = render("settings-large-text", fontScale = 2f) {
        AppFrame("Settings", PrimaryTab.PROFILE) {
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
    fun welcome() = render("welcome") {
        com.arsdportal.ui.onboarding.WelcomeScreen(onSignIn = {})
    }

    @Test
    fun signIn() = render("signin") {
        LoginScreen(busy = false, stage = null, error = null, onSignIn = { _, _, _ -> }, onCancel = {})
    }

    @Test
    fun signInLargeText() = render("signin-large-text", fontScale = 2f) {
        LoginScreen(busy = false, stage = null, error = null, onSignIn = { _, _, _ -> }, onCancel = {})
    }

    /** A wrong password: the words belong under the password field, not in a banner. */
    @Test
    fun signInRejected() = render("signin-rejected") {
        LoginScreen(
            busy = false,
            stage = null,
            error = "Invalid roll number, name, or password.",
            errorKind = com.arsdportal.ui.login.LoginErrorKind.REJECTED,
            savedRoll = "24/10001",
            savedName = "Aarav Sharma",
            onSignIn = { _, _, _ -> },
            onCancel = {}
        )
    }

    /** Filled in, so the pictures show whether a field keeps its name once it has text in it. */
    @Test
    fun signInFilled() = render("signin-filled") {
        LoginScreen(
            busy = false,
            stage = null,
            error = null,
            savedRoll = "24/10001",
            savedName = "Aarav Sharma",
            onSignIn = { _, _, _ -> },
            onCancel = {}
        )
    }

    // ---- The end of a list, where the bottom bar is ------------------------------------
    //
    // The top of a list always looks finished. These two scroll to the last row before the
    // picture is taken, so "does the last row clear the bar" can be answered by looking.

    private fun renderAtEnd(name: String, content: @Composable () -> Unit) {
        Assume.assumeTrue(
            "Screenshot renders run only when ARSD_RENDER_SCREENS=1 is set.",
            System.getProperty("arsd.render.screens") == "1"
        )
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 3.0f, fontScale = 1f)) {
                ArsdCampusTheme { content() }
            }
        }
        // A swipe does not move a list under Robolectric: the two "scrolled to the end" pictures
        // came out byte-identical to the ones at the top. This asks the list to scroll the way the
        // app does when it brings a row into view, and it clamps at the end like a finger would.
        val scrollables = compose.onAllNodes(hasScrollAction())
        scrollables.fetchSemanticsNodes().indices.forEach { index ->
            runCatching {
                scrollables[index].performSemanticsAction(SemanticsActions.ScrollBy) {
                    it(0f, 100_000f)
                }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    @Test
    fun youScrolledToTheEnd() = renderAtEnd("you-end") {
        AppFrame("You", PrimaryTab.PROFILE) {
            ProfileScreen(
                state = state(),
                onOpenSettings = {},
                onOpenCalendar = {},
                onExportPdf = { PdfExportOutcome.NoRecord },
                onSignOut = {},
                onMessage = {}
            )
        }
    }

    @Test
    fun settingsScrolledToTheEnd() = renderAtEnd("settings-end") {
        AppFrame("Settings", PrimaryTab.PROFILE) {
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

    // ---- Sizes that break layouts -------------------------------------------------------
    //
    // Chosen for what actually fails: the narrowest phone the app supports, a tablet width where
    // a single column stretches a line across the screen, landscape where height is the scarce
    // dimension, and the largest text the app offers on the narrow phone. The default size is
    // covered by every other case in this file.

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h640dp-xxhdpi")
    fun welcomeSmallPhone() = render("welcome-small") {
        com.arsdportal.ui.onboarding.WelcomeScreen(onSignIn = {})
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h640dp-xxhdpi")
    fun homeSmallPhone() = render("home-small") {
        AppFrame("Home", PrimaryTab.HOME) {
            HomeScreen(state = state(), onRefresh = {}, onSelectTab = {}, onOpenAcademicsTab = {}, onOpenDocument = {})
        }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h640dp-xxhdpi")
    fun attendanceSmallPhone() = render("attendance-small") {
        AppFrame("Attendance", PrimaryTab.ATTENDANCE) {
            AttendanceListScreen(state = state(), onRefresh = {}, onSelectPaper = {})
        }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h640dp-xxhdpi")
    fun settingsSmallPhone() = render("settings-small") {
        AppFrame("Settings", PrimaryTab.PROFILE) {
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
    @Config(sdk = [34], qualifiers = "w800dp-h1280dp-xxhdpi")
    fun homeTablet() = render("home-tablet") {
        AppFrame("Home", PrimaryTab.HOME) {
            HomeScreen(state = state(), onRefresh = {}, onSelectTab = {}, onOpenAcademicsTab = {}, onOpenDocument = {})
        }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h1280dp-xxhdpi")
    fun settingsTablet() = render("settings-tablet") {
        AppFrame("Settings", PrimaryTab.PROFILE) {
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
    @Config(sdk = [34], qualifiers = "w891dp-h411dp-xxhdpi")
    fun homeLandscape() = render("home-landscape") {
        AppFrame("Home", PrimaryTab.HOME) {
            HomeScreen(state = state(), onRefresh = {}, onSelectTab = {}, onOpenAcademicsTab = {}, onOpenDocument = {})
        }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h640dp-xxhdpi")
    fun welcomeSmallPhoneLargeText() = render("welcome-small-large-text", fontScale = 2f) {
        com.arsdportal.ui.onboarding.WelcomeScreen(onSignIn = {})
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h640dp-xxhdpi")
    fun homeSmallPhoneLargeText() = render("home-small-large-text", fontScale = 2f) {
        AppFrame("Home", PrimaryTab.HOME) {
            HomeScreen(state = state(), onRefresh = {}, onSelectTab = {}, onOpenAcademicsTab = {}, onOpenDocument = {})
        }
    }

    /**
     * The bottom bar on its own, at the narrowest phone width, so the five names can be read in
     * full in one picture instead of squinted at from the foot of a screen. At 10 sp with a 3-line
     * wrap this is the case that decides whether a name ever loses a letter.
     */
    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h640dp-xxhdpi")
    fun barSmallPhone() = render("bar-small") {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
            BottomTabBar(activeTab = PrimaryTab.ATTENDANCE, unreadCount = 3, onSelect = {})
        }
    }

    /** The same bar at 320 dp with the text setting at 2x, the combination that breaks first. */
    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h640dp-xxhdpi")
    fun barSmallPhoneLargeText() = render("bar-small-large-text", fontScale = 2f) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
            BottomTabBar(activeTab = PrimaryTab.ACADEMICS, unreadCount = 0, onSelect = {})
        }
    }

}
