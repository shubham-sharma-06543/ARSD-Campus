package com.arsdportal.ui

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.arsdportal.AppUiState
import com.arsdportal.data.AttendanceRow
import com.arsdportal.data.PaperAttendance
import com.arsdportal.data.Profile
import com.arsdportal.data.Snapshot
import com.arsdportal.ui.attendance.AttendanceListScreen
import com.arsdportal.ui.attendance.SubjectDetailScreen
import com.arsdportal.ui.theme.ArsdCampusTheme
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
class AttendanceAccessibilityAndLogicTest {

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

    private fun sampleState(): AppUiState = AppUiState(
        signedIn = true,
        snapshot = Snapshot(
            profile = Profile(name = "Aarav Sharma", collegeRoll = "24/10001"),
            attendance = listOf(
                PaperAttendance(
                    paperCode = "2322101101",
                    paperName = "Political Theory",
                    paperType = "Theory",
                    held = 24,
                    attended = 20,
                    finalHeld = 24,
                    finalAttended = 20,
                    faculty = "Dr. Rao",
                    months = listOf(
                        AttendanceRow("2322101101", "Political Theory", "TE", "Sep", 12, 10, 24, 20, "Dr. Rao"),
                        AttendanceRow("2322101101", "Political Theory", "TE", "Oct", 12, 10, 24, 20, "Dr. Rao")
                    )
                ),
                PaperAttendance(
                    paperCode = "",
                    paperName = "Duplicate Blank Code",
                    paperType = "Practical",
                    held = 10,
                    attended = 5,
                    finalHeld = 10,
                    finalAttended = 5,
                    faculty = "",
                    months = emptyList()
                ),
                PaperAttendance(
                    paperCode = "",
                    paperName = "Duplicate Blank Code",
                    paperType = "Practical",
                    held = 10,
                    attended = 8,
                    finalHeld = 10,
                    finalAttended = 8,
                    faculty = "",
                    months = emptyList()
                )
            ),
            fetchedAt = System.currentTimeMillis() - 60_000L
        )
    )

    @Test
    fun attendanceListHidesPaperCodeHandlesDuplicateBlankCodesAndExposesTalkBackActions() {
        var refreshed = false
        var selectedName = ""

        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            ArsdCampusTheme {
                AttendanceListScreen(
                    state = sampleState(),
                    onRefresh = { refreshed = true },
                    onSelectPaper = { selectedName = it.paperName }
                )
            }
        }
        pump()

        val nodes = collectNodes(activity.window.decorView)
        val allText = nodes
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
            .map { it.text }

        assertTrue(allText.any { it == "Political Theory" })
        assertFalse(allText.any { it.contains("2322101101") })

        val customActions = nodes.flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
        val labels = customActions.map { it.label }

        assertTrue(labels.contains("Refresh attendance"))
        assertTrue(labels.contains("Show subjects below 67%"))
        assertTrue(labels.any { it.startsWith("Change sort order") })
        assertTrue(labels.contains("Open attendance planner for Political Theory"))

        assertTrue(customActions.first { it.label == "Refresh attendance" }.action())
        assertTrue(refreshed)

        assertTrue(customActions.first { it.label == "Open attendance planner for Political Theory" }.action())
        assertTrue(selectedName == "Political Theory")
    }

    @Test
    fun subjectDetailPlannerTalkBackCustomActionsUpdateProjection() {
        var openedStudy = ""
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            ArsdCampusTheme {
                SubjectDetailScreen(
                    paperId = "2322101101|THEORY",
                    state = sampleState(),
                    onOpenStudy = { openedStudy = it }
                )
            }
        }
        pump()

        val initialNodes = collectNodes(activity.window.decorView)
        val actions = initialNodes.flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
        val labels = actions.map { it.label }
        assertTrue(labels.contains("Add 5 attended classes"))
        assertTrue(labels.contains("Add 1 missed class"))
        assertTrue(labels.contains("Open Notes and PYQs for Political Theory"))

        assertTrue(actions.first { it.label == "Add 5 attended classes" }.action())
        pump()

        val updatedNodes = collectNodes(activity.window.decorView)
        val updatedText = updatedNodes
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
            .map { it.text }
        assertTrue(updatedText.any { it.contains("25 of 29") })
        assertTrue(actions.first { it.label == "Open Notes and PYQs for Political Theory" }.action())
        assertTrue(openedStudy == "Political Theory")
    }
}
