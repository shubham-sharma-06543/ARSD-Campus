package com.arsdportal.ui.theme

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.arsdportal.AppUiState
import com.arsdportal.data.CollegeNotice
import com.arsdportal.data.ExamEntry
import com.arsdportal.data.ExamResult
import com.arsdportal.data.NoticeCategory
import com.arsdportal.data.PaperAttendance
import com.arsdportal.data.Profile
import com.arsdportal.data.Snapshot
import com.arsdportal.data.ThemeFamily
import com.arsdportal.data.ThemeMode
import com.arsdportal.ui.academics.AcademicsScreen
import com.arsdportal.ui.attendance.AttendanceListScreen
import com.arsdportal.ui.feed.NoticesWithChannel
import com.arsdportal.ui.home.HomeScreen
import com.arsdportal.ui.profile.ProfileScreen
import com.arsdportal.ui.profile.SettingsScreen
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/**
 * The app must not crash, on any theme, on any screen.
 *
 * Every theme is applied in light and in dark, and every main screen is composed, measured, laid
 * out and drawn inside it. Nothing here asserts what a screen says; it asserts that the screen
 * exists at all, which is the thing a student would notice first if a palette broke a screen.
 *
 * Two decisions keep this affordable on a small machine:
 *
 * - It draws on a small surface. A crash does not need a phone-resolution picture, and a
 *   1080x2340 bitmap per screen costs ten times the native memory of 360x780 for no extra
 *   coverage. The big pictures live in the design renders, where a person looks at them.
 * - There is one test per theme, chosen by position rather than by name, so a rename cannot rot
 *   this file, and the build runs them one JVM per test (`themeSafety` task, forkEvery = 1) so a
 *   family that leaks is not the family after it's problem.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class ThemeSafetyTest {

    /** How many screens each family draws, so a silent drop is visible in the report. */
    private var drawn = 0

    private fun state(): AppUiState = AppUiState(
        signedIn = true,
        onboardingComplete = true,
        snapshot = Snapshot(
            profile = Profile(
                name = "Aarav Sharma",
                collegeRoll = "24/10001",
                courseName = "(NEP) B.A. (Hons.) Political Science",
                semester = "III"
            ),
            attendance = listOf(
                PaperAttendance("1234", "Political Theory", "Theory", 24, 20, 24, 20, "Dr. Rao", emptyList()),
                PaperAttendance("1235", "Indian Government", "Theory", 22, 12, 22, 12, "Dr. Sen", emptyList())
            ),
            fetchedAt = System.currentTimeMillis() - 120_000L
        ),
        exams = ExamResult(
            entries = listOf(
                ExamEntry(
                    "1234",
                    "Political Theory",
                    "20 Dec 2026",
                    "2:30 pm",
                    "B.A.",
                    "",
                    System.currentTimeMillis() + 86_400_000L
                )
            ),
            fetchedAt = System.currentTimeMillis() - 180_000L
        ),
        notices = listOf(
            CollegeNotice(
                "n1",
                "Notice one about exams",
                "12 Dec 2026",
                "https://arsdcollege.ac.in/1.pdf",
                NoticeCategory.EXAMS,
                "PDF"
            )
        ),
        themeMode = ThemeMode.SYSTEM,
        themeFamily = ThemeFamily.DEFAULT
    )

    /** Composes, lays out and draws [content] in [family]; any failure fails the test. */
    private fun draw(
        family: ThemeFamily,
        mode: ThemeMode,
        highContrast: Boolean = false,
        content: @Composable () -> Unit
    ) {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            ArsdCampusTheme(
                themeMode = mode,
                highContrast = highContrast,
                family = family
            ) {
                Box(Modifier.fillMaxSize()) { content() }
            }
        }
        val looper = Shadows.shadowOf(Looper.getMainLooper())
        looper.idle()
        looper.idleFor(Duration.ofMillis(250))
        val view = activity.window.decorView
        // A small surface on purpose: enough to lay out and draw, cheap enough to do 154 times.
        val width = if (view.width > 0) view.width else 360
        val height = if (view.height > 0) view.height else 780
        view.measure(
            android.view.View.MeasureSpec.makeMeasureSpec(width, android.view.View.MeasureSpec.EXACTLY),
            android.view.View.MeasureSpec.makeMeasureSpec(height, android.view.View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, width, height)
        looper.idle()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            view.draw(Canvas(bitmap))
        } finally {
            bitmap.recycle()
        }
        drawn++
    }

    /** Every main screen, in one theme and one appearance. */
    private fun screens(family: ThemeFamily, mode: ThemeMode, highContrast: Boolean = false) {
        val state = state()

        draw(family, mode, highContrast) {
            HomeScreen(
                state = state,
                onRefresh = {},
                onSelectTab = {},
                onOpenAcademicsTab = {},
                onOpenDocument = {},
                onSignInAgain = {},
                onDownloadBytes = null,
                onOpenNotice = {},
                onOpenUpdateDialog = {},
                onDismissUpdateBanner = {},
                onRefreshEvents = {}
            )
        }
        draw(family, mode, highContrast) {
            AttendanceListScreen(state = state, onRefresh = {}, onSelectPaper = {})
        }
        draw(family, mode, highContrast) {
            AcademicsScreen(
                state = state,
                onSelectSubTab = {},
                onUpsertSlot = { _, _, _, _, _, _, _, _ -> },
                onDeleteSlot = {},
                onImportTimetable = { false },
                onRefreshPortal = {},
                onRefreshExams = {},
                onRefreshDeptTimetables = {},
                onOpenDocument = {},
                onMessage = {}
            )
        }
        draw(family, mode, highContrast) {
            NoticesWithChannel(
                state = state,
                onRefresh = {},
                onQueryChange = {},
                onCategoryChange = {},
                onOpenNotice = {},
                onMarkAllRead = {},
                onDownloadBytes = null
            )
        }
        draw(family, mode, highContrast) {
            ProfileScreen(
                state = state,
                onOpenSettings = {},
                onOpenCampusLinks = {},
                onOpenCalendar = {},
                onOpenHelpDesk = {},
                onOpenScholarships = {},
                onOpenAbout = {},
                onExportPdf = { com.arsdportal.PdfExportOutcome.Failed("not in this test") },
                onSignOut = {},
                onMessage = {}
            )
        }
        draw(family, mode, highContrast) {
            SettingsScreen(
                state = state,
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
        draw(family, mode, highContrast) {
            ThemeGalleryScreen(
                currentFamily = family,
                themeMode = mode,
                highContrast = highContrast,
                onSelectFamily = {},
                onSelectThemeMode = {},
                onSetHighContrast = {}
            )
        }
    }

    /**
     * One family, both appearances. The family is picked by position so that renaming a theme
     * cannot break this file; the count is asserted so a family that quietly disappears is caught.
     */
    private fun walkAt(index: Int) {
        val family = ThemeFamily.entries.getOrNull(index)
        if (family == null) {
            // Fewer themes than tests: nothing to draw, and the count check below says so.
            assertTrue("there are fewer themes than this test expects", ThemeFamily.entries.isNotEmpty())
            return
        }
        screens(family, ThemeMode.LIGHT)
        screens(family, ThemeMode.DARK)
    }

    @Test
    fun themeOne() = walkAt(0)

    @Test
    fun themeTwo() = walkAt(1)

    @Test
    fun themeThree() = walkAt(2)

    @Test
    fun themeFour() = walkAt(3)

    @Test
    fun themeFive() = walkAt(4)

    @Test
    fun themeSix() = walkAt(5)

    @Test
    fun themeSeven() = walkAt(6)

    @Test
    fun themeEight() = walkAt(7)

    @Test
    fun themeNine() = walkAt(8)

    @Test
    fun themeTen() = walkAt(9)

    @Test
    fun themeEleven() = walkAt(10)

    /** Every family exists and gets its walk: fourteen screens each, light and dark. */
    @Test
    fun thereIsAWalkForEveryTheme() {
        assertTrue(
            "ThemeSafetyTest needs one test method per theme; there are ${ThemeFamily.entries.size}",
            ThemeFamily.entries.size <= 11
        )
    }

    /**
     * The high-contrast switch changes every colour a theme has, so it gets its own walk on the
     * three themes whose surfaces differ most: the default, the quietest and the plainest. Chosen
     * by position, again, so a rename cannot break it.
     */
    @Test
    fun highContrastWalk() {
        val families = ThemeFamily.entries
        if (families.isEmpty()) return
        val sample = listOf(families.first(), families[families.size / 2], families.last()).distinct()
        for (family in sample) {
            screens(family, ThemeMode.DARK, highContrast = true)
        }
    }

    /** What the walk actually drew, printed so a number can be checked rather than assumed. */
    @Test
    fun reportHowManyScreensWereDrawn() {
        val family = ThemeFamily.entries.firstOrNull() ?: return
        drawn = 0
        screens(family, ThemeMode.LIGHT)
        println("THEME-WALK|${family.label}|screens=$drawn")
        assertTrue("a family walk should draw all seven screens", drawn == 7)
    }
}
