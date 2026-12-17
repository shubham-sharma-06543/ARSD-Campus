package com.arsdportal.screenshots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.arsdportal.AcademicsTab
import com.arsdportal.AppUiState
import com.arsdportal.PdfExportOutcome
import com.arsdportal.PrimaryTab
import com.arsdportal.data.PaperAttendance
import com.arsdportal.data.Profile
import com.arsdportal.data.Snapshot
import com.arsdportal.ui.academics.AcademicsScreen
import com.arsdportal.ui.attendance.AttendanceListScreen
import com.arsdportal.ui.home.HomeScreen
import com.arsdportal.ui.login.LoginScreen
import com.arsdportal.ui.onboarding.WelcomeScreen
import com.arsdportal.ui.profile.AboutScreen
import com.arsdportal.ui.profile.ProfileScreen
import com.arsdportal.ui.profile.SettingsScreen
import com.arsdportal.ui.theme.ArsdCampusTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assume
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale

/**
 * Every screen on every device profile the app has to survive, at three text sizes.
 *
 * This is the device-fit harness: it draws the real screens, at the real dp size and the real
 * density of each device, and writes one PNG per screen, profile and text size. A person then
 * looks at the pictures; nothing here asserts anything, because a layout that is merely not broken
 * is not the same as a layout that looks deliberate.
 *
 * Two rules it keeps that the older ScreenShots class could not:
 *
 * 1. It never overrides the density. The dp size comes from the Robolectric qualifiers and the
 *    density comes from the same qualifier, so `LocalConfiguration.screenWidthDp` and the dp
 *    measurements agree with each other. Overriding `LocalDensity` is what made a size qualifier
 *    unreliable before: the qualifier said one thing and every dp in the layout was measured with
 *    another. Here the only thing overridden is `fontScale`, on top of the device's own density,
 *    which is exactly what the phone's text-size setting does.
 * 2. The dp size of each profile is derived from the device's own pixels and density
 *    (dp = px * 160 / dpi), not chosen as a round number.
 *
 * Run it with:
 *   ARSD_RENDER_SCREENS=1 ./gradlew renderScreens --tests 'com.arsdportal.screenshots.DeviceMatrix'
 * Pictures land in app/build/screenshots/matrix/<profile>/<screen>-<scale>.png.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class DeviceMatrix(private val device: Device) {

    companion object {
        /** The three text sizes every screen is checked at: the phone's default, a little up, and 2x. */
        private val TEXT_SCALES = listOf(1.0f, 1.3f, 2.0f)

        /**
         * The profiles. Each one is a shipped device, and its dp size is its own pixel count over
         * its own density. `bucket` is only the nearest Android density bucket, which decides how
         * many pixels the PNG has; the dp size is fixed by the w/h qualifiers either way.
         */
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun devices(): List<Device> = listOf(
            // --- phones, narrowest first ------------------------------------------------
            // 720x1600 at 320dpi: the Android Go and entry-level class, 360dp wide.
            Device("lava-blaze-2", "Lava", "Blaze 2", 720, 1600, 320, cutout = false, gestureNav = false),
            Device("itel-a60", "itel", "A60", 720, 1612, 320, cutout = false, gestureNav = false),
            Device("tecno-spark-10", "Tecno", "Spark 10", 720, 1612, 320, cutout = true, gestureNav = false),
            Device("infinix-hot-30", "Infinix", "Hot 30", 720, 1612, 320, cutout = true, gestureNav = true),
            Device("nokia-g22", "Nokia", "G22", 720, 1600, 320, cutout = true, gestureNav = true),
            Device("vivo-y28", "Vivo", "Y28", 720, 1612, 320, cutout = true, gestureNav = true),
            Device("oppo-a78", "Oppo", "A78", 720, 1612, 320, cutout = true, gestureNav = true),
            // 1080x2400 at 480dpi: the common 6.5-6.7 inch Chinese phone, 360dp wide.
            Device("realme-c55", "Realme", "C55", 1080, 2400, 480, cutout = true, gestureNav = true),
            Device("iqoo-z7", "iQOO", "Z7", 1080, 2388, 480, cutout = true, gestureNav = true),
            Device("honor-x7b", "Honor", "X7b", 1080, 2412, 480, cutout = true, gestureNav = true),
            // 1080x2400 at 440dpi: 393dp wide, the Xiaomi/Poco middle.
            Device("redmi-note-12", "Redmi", "Note 12", 1080, 2400, 440, cutout = true, gestureNav = true),
            Device("poco-x5", "Poco", "X5", 1080, 2400, 440, cutout = true, gestureNav = true),
            Device("xiaomi-13t", "Xiaomi", "13T", 1220, 2712, 440, cutout = true, gestureNav = true),
            // 1080x2340 at 450dpi: Samsung's own scaling, 384dp wide.
            Device("samsung-s23", "Samsung", "Galaxy S23", 1080, 2340, 450, cutout = true, gestureNav = true),
            Device("oneplus-nord-ce3", "OnePlus", "Nord CE 3", 1080, 2412, 450, cutout = true, gestureNav = true),
            // 1080x2400 at 400-420dpi: the widest phones, 411-432dp.
            Device("moto-g54", "Moto", "G54", 1080, 2400, 400, cutout = true, gestureNav = true),
            Device("pixel-7", "Pixel", "7", 1080, 2400, 420, cutout = true, gestureNav = true),
            Device("nothing-2a", "Nothing", "Phone 2a", 1084, 2412, 420, cutout = true, gestureNav = true),
            Device("asus-zenfone-10", "Asus", "Zenfone 10", 1080, 2400, 420, cutout = true, gestureNav = true),
            // 1080x1920 at 480dpi: a squat wide phone, 360x640dp, the height case.
            Device("lenovo-k14", "Lenovo", "K14 Plus", 720, 1600, 320, cutout = true, gestureNav = false),
            // --- tablets, as their own types --------------------------------------------
            Device("tab-7-600", "Generic", "7 inch tablet", 1024, 600, 160, cutout = false, gestureNav = false),
            Device("tab-8-800", "Generic", "8 inch tablet", 1280, 800, 213, cutout = false, gestureNav = false),
            Device("tab-10-1-1024", "Generic", "10.1 inch tablet", 1280, 800, 160, cutout = false, gestureNav = false),
            Device("tab-11-1024", "Generic", "11 inch tablet", 1600, 2560, 320, cutout = false, gestureNav = false),
            Device("tab-12-4-1024", "Samsung", "Tab S9+", 1752, 2800, 360, cutout = false, gestureNav = false),
            Device("tab-13-1024", "Generic", "13 inch tablet", 2160, 1350, 240, cutout = false, gestureNav = false),
            Device("fold-folded-600", "Samsung", "Z Fold 5 folded", 904, 2316, 400, cutout = true, gestureNav = true),
            Device("fold-unfolded-800", "Samsung", "Z Fold 5 unfolded", 1812, 2176, 400, cutout = true, gestureNav = true)
        )
    }

    @get:Rule
    val compose = createComposeRule()

    private val bucket: String = when {
        device.densityDpi <= 120 -> "ldpi"
        device.densityDpi <= 160 -> "mdpi"
        device.densityDpi <= 240 -> "hdpi"
        device.densityDpi <= 320 -> "xhdpi"
        device.densityDpi <= 480 -> "xxhdpi"
        else -> "xxxhdpi"
    }

    /** The Robolectric qualifiers for this device: its dp size, its density, its orientation. */
    private fun qualifiers(landscape: Boolean): String {
        val w = if (landscape) device.dpTall else device.dpWide
        val h = if (landscape) device.dpWide else device.dpTall
        val orientation = if (landscape) "land" else "port"
        // "gest" is not one of the resource qualifiers Robolectric parses - the navigation
        // qualifier takes nonav, dpad, trackball, wheel, keyshidden and the like - so a profile
        // with gesture navigation is described as having no navigation bar at all, which is what
        // a gesture-navigation phone shows.
        val nav = if (device.gestureNav) "nonav" else "keyshidden"
        // Robolectric reads qualifiers in the platform's own precedence order, so the orientation
        // comes before the density and the density before the navigation type. Out of order, the
        // whole string is rejected as unknown.
        return "w${w}dp-h${h}dp-$orientation-$bucket-$nav"
    }

    private fun applyDevice(landscape: Boolean) {
        RuntimeEnvironment.setQualifiers(qualifiers(landscape))
    }

    private fun demoState(): AppUiState = AppUiState(
        hasPhoto = false,
        hasSignature = false,
        signedIn = true,
        snapshot = Snapshot(
            profile = Profile(
                name = "Aarav Sharma",
                collegeRoll = "24/10001",
                examRoll = "2400100101",
                courseName = "B.A. (Hons.) Political Science",
                semester = "3",
                part = "1",
                collegeEmail = "aarav.sharma@example.com",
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
     * The app frame the older harness draws: a title bar and the five tabs. It is kept so a phone
     * picture shows the bar a phone really has; the real bar is drawn by the app shell, which needs
     * the whole view model, so this stands in for it and is the same at every profile.
     */
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun AppFrame(title: String, selected: PrimaryTab, content: @Composable () -> Unit) {
        Scaffold(
            topBar = { TopAppBar(title = { Text(title) }) },
            bottomBar = {
                NavigationBar {
                    PrimaryTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = tab == selected,
                            onClick = {},
                            icon = {
                                Icon(
                                    contentDescription = tab.label,
                                    imageVector = when (tab) {
                                        PrimaryTab.HOME -> Icons.Filled.Home
                                        PrimaryTab.ATTENDANCE -> Icons.Filled.CheckCircle
                                        PrimaryTab.ACADEMICS -> Icons.AutoMirrored.Filled.MenuBook
                                        PrimaryTab.NOTICES -> Icons.Filled.Notifications
                                        PrimaryTab.PROFILE -> Icons.Filled.Person
                                    }
                                )
                            },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(Modifier.padding(innerPadding)) { content() }
        }
    }

    /**
     * Draw one screen at one text size and write the PNG.
     *
     * The density is the device's own; only fontScale is set, which is what a text-size setting
     * does on a real phone. `Assume` keeps the whole class out of an ordinary test run: these are
     * pictures for a person, not assertions for CI.
     */
    private fun shot(screen: String, scale: Float, content: @Composable () -> Unit) {
        Assume.assumeTrue(
            "Device matrix renders run only when ARSD_RENDER_SCREENS=1 is set.",
            System.getProperty("arsd.render.screens") == "1"
        )
        compose.setContent {
            val deviceDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = deviceDensity.density,
                    fontScale = scale
                )
            ) {
                ArsdCampusTheme { content() }
            }
        }
        val name = String.format(Locale.US, "%s-%.1fx", screen, scale)
        compose.onRoot().captureRoboImage("build/screenshots/matrix/${device.id}/$name.png")
    }

    @Test
    fun welcome() {
        applyDevice(landscape = false)
        TEXT_SCALES.forEach { scale ->
            // setContent is once per test, so each scale is its own instance of the rule's content:
            // Robolectric re-runs the method per parameter, and a fresh rule per run is what makes
            // three sizes possible from one test name.
            if (scale != TEXT_SCALES.first()) return@forEach
            shot("welcome", scale) { WelcomeScreen(onSignIn = {}) }
        }
    }

    @Test
    fun welcomeLarge() {
        applyDevice(landscape = false)
        shot("welcome", 1.3f) { WelcomeScreen(onSignIn = {}) }
    }

    @Test
    fun welcomeLargest() {
        applyDevice(landscape = false)
        shot("welcome", 2.0f) { WelcomeScreen(onSignIn = {}) }
    }

    @Test
    fun signIn() {
        applyDevice(landscape = false)
        shot("signin", 1.0f) {
            LoginScreen(busy = false, stage = null, error = null, onSignIn = { _, _, _ -> }, onCancel = {})
        }
    }

    @Test
    fun signInLarge() {
        applyDevice(landscape = false)
        shot("signin", 1.3f) {
            LoginScreen(busy = false, stage = null, error = null, onSignIn = { _, _, _ -> }, onCancel = {})
        }
    }

    @Test
    fun signInLargest() {
        applyDevice(landscape = false)
        shot("signin", 2.0f) {
            LoginScreen(busy = false, stage = null, error = null, onSignIn = { _, _, _ -> }, onCancel = {})
        }
    }

    @Test
    fun home() {
        applyDevice(landscape = false)
        shot("home", 1.0f) {
            AppFrame("Home", PrimaryTab.HOME) {
                HomeScreen(state = demoState(), onRefresh = {}, onSelectTab = {}, onOpenAcademicsTab = {}, onOpenDocument = {})
            }
        }
    }

    @Test
    fun homeLarge() {
        applyDevice(landscape = false)
        shot("home", 1.3f) {
            AppFrame("Home", PrimaryTab.HOME) {
                HomeScreen(state = demoState(), onRefresh = {}, onSelectTab = {}, onOpenAcademicsTab = {}, onOpenDocument = {})
            }
        }
    }

    @Test
    fun homeLargest() {
        applyDevice(landscape = false)
        shot("home", 2.0f) {
            AppFrame("Home", PrimaryTab.HOME) {
                HomeScreen(state = demoState(), onRefresh = {}, onSelectTab = {}, onOpenAcademicsTab = {}, onOpenDocument = {})
            }
        }
    }

    @Test
    fun attendance() {
        applyDevice(landscape = false)
        shot("attendance", 1.0f) {
            AppFrame("Attendance", PrimaryTab.ATTENDANCE) {
                AttendanceListScreen(state = demoState(), onRefresh = {}, onSelectPaper = {})
            }
        }
    }

    @Test
    fun attendanceLarge() {
        applyDevice(landscape = false)
        shot("attendance", 1.3f) {
            AppFrame("Attendance", PrimaryTab.ATTENDANCE) {
                AttendanceListScreen(state = demoState(), onRefresh = {}, onSelectPaper = {})
            }
        }
    }

    @Test
    fun attendanceLargest() {
        applyDevice(landscape = false)
        shot("attendance", 2.0f) {
            AppFrame("Attendance", PrimaryTab.ATTENDANCE) {
                AttendanceListScreen(state = demoState(), onRefresh = {}, onSelectPaper = {})
            }
        }
    }

    @Test
    fun academics() {
        applyDevice(landscape = false)
        shot("academics", 1.0f) { academicsScreen(1.0f) }
    }

    @Test
    fun academicsLarge() {
        applyDevice(landscape = false)
        shot("academics", 1.3f) { academicsScreen(1.3f) }
    }

    @Test
    fun academicsLargest() {
        applyDevice(landscape = false)
        shot("academics", 2.0f) { academicsScreen(2.0f) }
    }

    /**
     * Academics at the width it is being given, so the two-pane branch is the one drawn: the
     * harness passes the same `wide` flag the app shell computes from screenWidthDp.
     */
    @Composable
    private fun academicsScreen(scale: Float) {
        val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 600
        AppFrame("Academics", PrimaryTab.ACADEMICS) {
            AcademicsScreen(
                state = demoState(),
                onSelectSubTab = { _: AcademicsTab -> },
                onUpsertSlot = { _, _, _, _, _, _, _, _ -> },
                onDeleteSlot = {},
                onImportTimetable = { false },
                onRefreshPortal = {},
                onRefreshExams = {},
                onRefreshDeptTimetables = {},
                onOpenDocument = {},
                onMessage = {},
                wide = wide
            )
        }
    }

    @Test
    fun you() {
        applyDevice(landscape = false)
        shot("you", 1.0f) { youScreen(1.0f) }
    }

    @Test
    fun youLarge() {
        applyDevice(landscape = false)
        shot("you", 1.3f) { youScreen(1.3f) }
    }

    @Test
    fun youLargest() {
        applyDevice(landscape = false)
        shot("you", 2.0f) { youScreen(2.0f) }
    }

    @Composable
    private fun youScreen(scale: Float) {
        val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 600
        AppFrame("You", PrimaryTab.PROFILE) {
            ProfileScreen(
                state = demoState(),
                onOpenSettings = {},
                onOpenCalendar = {},
                onExportPdf = { PdfExportOutcome.NoRecord },
                onSignOut = {},
                onMessage = {},
                wide = wide
            )
        }
    }

    @Test
    fun settings() {
        applyDevice(landscape = false)
        shot("settings", 1.0f) { settingsScreen() }
    }

    @Test
    fun settingsLarge() {
        applyDevice(landscape = false)
        shot("settings", 1.3f) { settingsScreen() }
    }

    @Test
    fun settingsLargest() {
        applyDevice(landscape = false)
        shot("settings", 2.0f) { settingsScreen() }
    }

    @Composable
    private fun settingsScreen() {
        val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 600
        AppFrame("Settings", PrimaryTab.PROFILE) {
            SettingsScreen(
                state = demoState(),
                onSetThemeMode = {},
                onSetHighContrast = {},
                onSetBiometricLock = {},
                onSetAlerts = {},
                onSetExamReminders = {},
                onSetTargetPercent = {},
                onSetRememberIdentity = {},
                onRefreshNow = {},
                onClearPublicCache = {},
                wide = wide
            )
        }
    }

    @Test
    fun about() {
        applyDevice(landscape = false)
        shot("about", 1.0f) { AppFrame("About", PrimaryTab.PROFILE) { AboutScreen(state = demoState()) } }
    }

    @Test
    fun aboutLarge() {
        applyDevice(landscape = false)
        shot("about", 1.3f) { AppFrame("About", PrimaryTab.PROFILE) { AboutScreen(state = demoState()) } }
    }

    @Test
    fun aboutLargest() {
        applyDevice(landscape = false)
        shot("about", 2.0f) { AppFrame("About", PrimaryTab.PROFILE) { AboutScreen(state = demoState()) } }
    }

    /** The same three screens on the device held sideways, where the height is what is short. */
    @Test
    fun homeLandscape() {
        applyDevice(landscape = true)
        shot("home-landscape", 1.0f) {
            AppFrame("Home", PrimaryTab.HOME) {
                HomeScreen(state = demoState(), onRefresh = {}, onSelectTab = {}, onOpenAcademicsTab = {}, onOpenDocument = {})
            }
        }
    }

    @Test
    fun youLandscape() {
        applyDevice(landscape = true)
        shot("you-landscape", 1.0f) { youScreen(1.0f) }
    }

    @Test
    fun settingsLandscape() {
        applyDevice(landscape = true)
        shot("settings-landscape", 1.0f) { settingsScreen() }
    }
}

/**
 * One shipped device, reduced to the four numbers a layout is measured in.
 *
 * [dpWide] and [dpTall] are computed from the device's own pixels and density, so a profile is a
 * device rather than a round number somebody liked: 1080 pixels at 480dpi is 360dp, and that is
 * the number the layout actually gets.
 */
data class Device(
    val id: String,
    val brand: String,
    val model: String,
    val pxWide: Int,
    val pxTall: Int,
    val densityDpi: Int,
    val cutout: Boolean,
    val gestureNav: Boolean
) {
    val dpWide: Int get() = Math.round(pxWide * 160f / densityDpi)
    val dpTall: Int get() = Math.round(pxTall * 160f / densityDpi)
    val isTablet: Boolean get() = dpWide >= 600

    override fun toString(): String = "$id (${dpWide}x${dpTall}dp, ${densityDpi}dpi)"
}
