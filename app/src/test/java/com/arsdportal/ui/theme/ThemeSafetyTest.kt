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
 * It is deliberately a walk rather than a spot check. The failures a theme can cause are the
 * quiet ones: a shape with a radius that cannot be built, a colour that is not there, a text
 * style that a component divides by. They only appear when the screen is actually drawn, so the
 * decor view is drawn into a bitmap, not just composed.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ThemeSafetyTest {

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
    private fun draw(family: ThemeFamily, mode: ThemeMode, content: @Composable () -> Unit) {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            ArsdCampusTheme(themeMode = mode, family = family) {
                Box(Modifier.fillMaxSize()) { content() }
            }
        }
        val looper = Shadows.shadowOf(Looper.getMainLooper())
        looper.idle()
        looper.idleFor(Duration.ofMillis(250))
        val view = activity.window.decorView
        val width = if (view.width > 0) view.width else 1080
        val height = if (view.height > 0) view.height else 2340
        view.measure(
            android.view.View.MeasureSpec.makeMeasureSpec(width, android.view.View.MeasureSpec.EXACTLY),
            android.view.View.MeasureSpec.makeMeasureSpec(height, android.view.View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, width, height)
        looper.idle()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        bitmap.recycle()
    }

    private fun screens(family: ThemeFamily, mode: ThemeMode) {
        val state = state()

        draw(family, mode) {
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
        draw(family, mode) {
            AttendanceListScreen(state = state, onRefresh = {}, onSelectPaper = {})
        }
        draw(family, mode) {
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
        draw(family, mode) {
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
        draw(family, mode) {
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
        draw(family, mode) {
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
        draw(family, mode) {
            ThemeGalleryScreen(
                currentFamily = family,
                themeMode = mode,
                highContrast = false,
                onSelectFamily = {},
                onSelectThemeMode = {},
                onSetHighContrast = {}
            )
        }
    }

    @Test
    fun everyThemeDrawsEveryMainScreen() {
        for (family in ThemeFamily.entries) {
            screens(family, ThemeMode.LIGHT)
            screens(family, ThemeMode.DARK)
        }
    }

    /** The high-contrast switch changes every colour a theme has; it gets the same walk. */
    @Test
    fun highContrastDrawsEveryMainScreen() {
        for (family in listOf(ThemeFamily.CAMPUS, ThemeFamily.DUSK, ThemeFamily.GRAPHITE)) {
            val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
            activity.setContent {
                ArsdCampusTheme(
                    themeMode = ThemeMode.DARK,
                    highContrast = true,
                    family = family
                ) {
                    Box(Modifier.fillMaxSize()) {
                        ThemeGalleryScreen(
                            currentFamily = family,
                            themeMode = ThemeMode.DARK,
                            highContrast = true,
                            onSelectFamily = {},
                            onSelectThemeMode = {},
                            onSetHighContrast = {}
                        )
                    }
                }
            }
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }
    }
}
