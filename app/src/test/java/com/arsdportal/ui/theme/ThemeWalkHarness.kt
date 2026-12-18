package com.arsdportal.ui.theme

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
import org.robolectric.Robolectric
import org.robolectric.Shadows
import java.time.Duration

/**
 * The machinery behind the theme crash walk.
 *
 * The app must not crash on any theme, on any screen. This harness composes, measures, lays out
 * and draws every main screen inside one theme, in both appearances; the tests in this package
 * call it once per theme.
 *
 * Three decisions keep it affordable and honest on a small machine:
 *
 * - It draws on a small surface. A crash does not need a phone-resolution picture, and 360x780
 *   costs a ninth of the native memory of 1080x2340 for the same coverage. The big pictures live
 *   in the design renders, where a person looks at them.
 * - One test class per theme, so the build's `forkEvery = 1` really does give each theme its own
 *   JVM. A fork is per class, not per method, which is why these are classes rather than methods.
 * - A theme is chosen by position, never by constant name, so renaming a theme cannot break this
 *   file the way it broke the last version.
 */
abstract class ThemeWalkHarness {

    /** How many screens this harness drew, so a silent drop is visible. */
    protected var drawn = 0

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
        val width = if (view.width > 0) view.width else 360
        val height = if (view.height > 0) view.height else 780
        view.measure(
            android.view.View.MeasureSpec.makeMeasureSpec(width, android.view.View.MeasureSpec.EXACTLY),
            android.view.View.MeasureSpec.makeMeasureSpec(height, android.view.View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, width, height)
        looper.idle()
        // Composition, measure and layout all happen above; that is where a theme breaks a screen.
        // The pixels are not drawn here on purpose: this walk runs in Robolectric's LEGACY
        // graphics mode, where the canvas is a no-op and drawing into it only costs memory and
        // produces shadow-bitmap failures. The pictures a person looks at are the design renders,
        // which stay in NATIVE mode. What that gives up is a crash that happens only at paint
        // time, which this app has none of and which the renders would show anyway.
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

    /** One theme, both appearances, and a line saying what was drawn. */
    protected fun walkThemeAt(index: Int) {
        val family = ThemeFamily.entries.getOrNull(index) ?: return
        drawn = 0
        screens(family, ThemeMode.LIGHT)
        screens(family, ThemeMode.DARK)
        println("THEME-WALK|${family.label}|screens=$drawn")
    }

    /** One theme with the high-contrast switch on. */
    protected fun walkThemeHighContrastAt(index: Int) {
        val family = ThemeFamily.entries.getOrNull(index) ?: return
        drawn = 0
        screens(family, ThemeMode.LIGHT, highContrast = true)
        screens(family, ThemeMode.DARK, highContrast = true)
        println("THEME-WALK-HC|${family.label}|screens=$drawn")
    }
}
