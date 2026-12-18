package com.arsdportal.ui

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.arsdportal.AppUiState
import com.arsdportal.PrimaryTab
import com.arsdportal.data.AttendanceTypeFigure
import com.arsdportal.data.CollegeNotice
import com.arsdportal.data.ExamEntry
import com.arsdportal.data.ExamResult
import com.arsdportal.data.NoticeCategory
import com.arsdportal.data.PaperAttendance
import com.arsdportal.data.Profile
import com.arsdportal.data.Snapshot
import com.arsdportal.ui.components.formatClockUpdateTime
import com.arsdportal.ui.home.HomeScreen
import com.arsdportal.ui.theme.ArsdCampusTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class HomeScreenAccessibilityAndLogicTest {

    private fun collectNodes(view: android.view.View): List<SemanticsNode> {
        val result = mutableListOf<SemanticsNode>()
        fun walkViews(v: android.view.View) {
            if (v.javaClass.name.contains("AndroidComposeView")) {
                val owner = v.javaClass.getMethod("getSemanticsOwner").invoke(v)
                val root = owner.javaClass.getMethod("getRootSemanticsNode").invoke(owner) as SemanticsNode
                fun walkNode(n: SemanticsNode) {
                    result += n
                    n.children.forEach { walkNode(it) }
                }
                walkNode(root)
            }
            if (v is android.view.ViewGroup) {
                for (i in 0 until v.childCount) walkViews(v.getChildAt(i))
            }
        }
        walkViews(view)
        return result
    }

    private fun pump() {
        val looper = Shadows.shadowOf(Looper.getMainLooper())
        looper.idle()
        looper.idleFor(Duration.ofMillis(300))
        looper.idle()
    }

    @Test
    fun homeRemovesStalePlaceholdersExposesTalkBackActionsAndOpensNoticesDirectly() {
        val openedNotices = mutableListOf<String>()
        var refreshed = false
        var openedAttendance = false

        val state = AppUiState(
            signedIn = true,
            snapshot = Snapshot(
                profile = Profile(
                    name = "Aarav Sharma",
                    collegeRoll = "24/10001",
                    courseName = "(NEP) B.A. (Hons.) Political Science",
                    semester = "III"
                ),
                attendance = listOf(
                    PaperAttendance("1234", "Political Theory", "Theory", 24, 20, 24, 20, "Dr. Rao", emptyList())
                ),
                fetchedAt = System.currentTimeMillis() - 120_000L
            ),
            exams = ExamResult(
                entries = listOf(
                    ExamEntry("1234", "Political Theory", "20 Dec 2026", "2:30 pm", "B.A.", "", System.currentTimeMillis() + 86_400_000L)
                ),
                fetchedAt = System.currentTimeMillis() - 180_000L
            ),
            notices = listOf(
                CollegeNotice("n1", "Notice one about exams", "12 Dec 2026", "https://arsdcollege.ac.in/1.pdf", NoticeCategory.EXAMS, "PDF"),
                CollegeNotice("n2", "Notice two about fees", "11 Dec 2026", "https://arsdcollege.ac.in/2.pdf", NoticeCategory.GENERAL, "PDF")
            )
        )

        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            ArsdCampusTheme {
                HomeScreen(
                    state = state,
                    onRefresh = { refreshed = true },
                    onSelectTab = { if (it == PrimaryTab.ATTENDANCE) openedAttendance = true },
                    onOpenAcademicsTab = {},
                    onOpenDocument = {},
                    onOpenNotice = { openedNotices += it.title }
                )
            }
        }
        pump()

        val nodes = collectNodes(activity.window.decorView)
        val allText = nodes
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
            .map { it.text }

        // Stale placeholder and filler strings are gone
        assertFalse(allText.any { it.contains("Some features are currently restricted", ignoreCase = true) })
        assertFalse(allText.any { it.contains("Everything above is saved on this phone", ignoreCase = true) })
        assertFalse(allText.any { it.contains("checked Synced", ignoreCase = true) })

        // Actionable attendance projection and both top notices are present
        assertTrue(allText.any { it.contains("Safe to miss") })
        assertTrue(allText.any { it == "Notice one about exams" })
        assertTrue(allText.any { it == "Notice two about fees" })

        // Tapping a notice row calls onOpenNotice directly
        val noticeNode = nodes.first { node ->
            node.config.contains(SemanticsActions.OnClick) &&
                node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == "Notice one about exams" }
        }
        noticeNode.config[SemanticsActions.OnClick].action?.invoke()
        assertEquals(listOf("Notice one about exams"), openedNotices)

        // Custom TalkBack actions exist and execute cleanly
        val customActions = nodes.flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
        val labels = customActions.map { it.label }
        assertTrue(labels.contains("Refresh college records"))
        assertTrue(labels.contains("Open Attendance"))
        assertTrue(labels.contains("Open Timetable"))
        assertTrue(labels.contains("Open Attendance details"))

        assertTrue(customActions.first { it.label == "Refresh college records" }.action())
        assertTrue(refreshed)
        assertTrue(customActions.first { it.label == "Open Attendance" }.action())
        assertTrue(openedAttendance)
    }

    @Test
    fun homeDisplaysCollegeNameAvatarAndPerTypeCollegeAttendance() {
        var openedProfile = false
        val state = AppUiState(
            signedIn = true,
            snapshot = Snapshot(
                profile = Profile(
                    name = "Aarav Sharma",
                    collegeRoll = "24/10001",
                    courseName = "(NEP) B.A. (Hons.) Political Science",
                    semester = "III"
                ),
                attendance = listOf(
                    PaperAttendance("1234", "Political Theory", "TE", 24, 20, 24, 20, "Dr. Rao", emptyList()),
                    PaperAttendance("5678", "Lab Paper", "PE", 10, 6, 10, 6, "Dr. Sen", emptyList())
                ),
                attendanceTypes = listOf(
                    AttendanceTypeFigure("TE", "Theory", 53.91, hasRows = true),
                    AttendanceTypeFigure("PE", "Practical", 61.11, hasRows = true)
                ),
                fetchedAt = System.currentTimeMillis() - 60_000L
            )
        )
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            ArsdCampusTheme {
                HomeScreen(
                    state = state,
                    onRefresh = {},
                    onSelectTab = { if (it == PrimaryTab.PROFILE) openedProfile = true },
                    onOpenAcademicsTab = {},
                    onOpenDocument = {}
                )
            }
        }
        pump()

        val nodes = collectNodes(activity.window.decorView)
        val allText = nodes.flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }
        assertTrue(allText.any { it == "Atma Ram Sanatan Dharma College" })
        assertTrue(allText.any { it == "53.91%" })
        assertTrue(allText.any { it == "61.11%" })

        val avatarNode = nodes.first { node ->
            node.config.contains(SemanticsActions.OnClick) &&
                node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { it == "Open your profile" }
        }
        avatarNode.config[SemanticsActions.OnClick].action?.invoke()
        assertTrue(openedProfile)
    }

    @Test
    fun hiddenHeroRefreshExposesFreshnessDescriptionAndTriggersRefresh() {
        val syncedAt = System.currentTimeMillis() - 60_000L
        val expectedSyncedLabel = "Refresh, last updated ${formatClockUpdateTime(syncedAt)}"
        var syncedRefreshCount = 0

        val syncedActivity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        syncedActivity.setContent {
            ArsdCampusTheme {
                HomeScreen(
                    state = AppUiState(
                        signedIn = true,
                        snapshot = Snapshot(
                            profile = Profile(name = "Aarav"),
                            fetchedAt = syncedAt
                        )
                    ),
                    onRefresh = { syncedRefreshCount++ },
                    onSelectTab = {},
                    onOpenAcademicsTab = {},
                    onOpenDocument = {}
                )
            }
        }
        pump()

        val syncedNodes = collectNodes(syncedActivity.window.decorView)
        val hiddenSyncedRefresh = syncedNodes.first { node ->
            node.config.contains(SemanticsActions.OnClick) &&
                node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                    .any { it == expectedSyncedLabel }
        }
        assertFalse(
            syncedNodes.flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
                .any { it.text.startsWith("Updated ") }
        )
        hiddenSyncedRefresh.config[SemanticsActions.OnClick].action?.invoke()
        assertEquals(1, syncedRefreshCount)

        val unsyncedActivity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        unsyncedActivity.setContent {
            ArsdCampusTheme {
                HomeScreen(
                    state = AppUiState(
                        signedIn = true,
                        snapshot = Snapshot(
                            profile = Profile(name = "Aarav"),
                            fetchedAt = 0L
                        )
                    ),
                    onRefresh = {},
                    onSelectTab = {},
                    onOpenAcademicsTab = {},
                    onOpenDocument = {}
                )
            }
        }
        pump()

        val unsyncedNodes = collectNodes(unsyncedActivity.window.decorView)
        assertTrue(
            unsyncedNodes.any { node ->
                node.config.contains(SemanticsActions.OnClick) &&
                    node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                        .any { it == "Refresh, not synced yet" }
            }
        )
    }
}
