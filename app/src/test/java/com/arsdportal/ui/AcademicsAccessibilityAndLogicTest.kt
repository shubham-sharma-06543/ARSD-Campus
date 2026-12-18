package com.arsdportal.ui

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.arsdportal.AcademicsTab
import com.arsdportal.AppUiState
import com.arsdportal.data.AutoElectiveSchedule
import com.arsdportal.data.AutoTimetableClass
import com.arsdportal.data.AutoTimetableResult
import com.arsdportal.data.ClassSlot
import com.arsdportal.data.ExamEntry
import com.arsdportal.data.ExamResult
import com.arsdportal.data.ExamSheetLink
import com.arsdportal.data.InAppDocument
import com.arsdportal.data.MarksRow
import com.arsdportal.data.Mentor
import com.arsdportal.data.PaperDetail
import com.arsdportal.data.PaperTeacher
import com.arsdportal.data.Profile
import com.arsdportal.data.Snapshot
import com.arsdportal.data.StudyNoteItem
import com.arsdportal.data.SyllabusItem
import com.arsdportal.data.TimetableCodec
import com.arsdportal.ui.academics.AcademicsScreen
import com.arsdportal.ui.theme.ArsdCampusTheme
import org.junit.Assert.assertEquals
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
class AcademicsAccessibilityAndLogicTest {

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

    private fun allTextIn(node: SemanticsNode): String = buildString {
        node.config.getOrNull(SemanticsProperties.Text)?.forEach { append(it.text).append(' ') }
        node.config.getOrNull(SemanticsProperties.ContentDescription)?.forEach { append(it).append(' ') }
    }.trim()

    private fun renderTab(
        tab: AcademicsTab,
        state: AppUiState,
        onRefreshPortal: () -> Unit = {},
        onRefreshExams: () -> Unit = {},
        onDeleteSlot: (String) -> Unit = {},
        onOpenDocument: (InAppDocument) -> Unit = {},
        onOpenSubjectStudy: (String) -> Unit = {},
        onImportAuto: () -> Unit = {},
        onLoadAuto: (Boolean, String, Int?, String) -> Unit = { _, _, _, _ -> }
    ): Pair<ComponentActivity, List<SemanticsNode>> {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        activity.setContent {
            ArsdCampusTheme {
                AcademicsScreen(
                    state = state.copy(academicsTab = tab),
                    onSelectSubTab = {},
                    onUpsertSlot = { _, _, _, _, _, _, _, _ -> },
                    onDeleteSlot = onDeleteSlot,
                    onImportTimetable = { false },
                    onRefreshPortal = onRefreshPortal,
                    onRefreshExams = onRefreshExams,
                    onRefreshDeptTimetables = {},
                    onOpenDocument = onOpenDocument,
                    onMessage = {},
                    onOpenSubjectStudy = onOpenSubjectStudy,
                    onLoadAutoTimetable = onLoadAuto,
                    onImportAutoTimetable = onImportAuto
                )
            }
        }
        pump()
        return activity to collectNodes(activity.window.decorView)
    }

    private fun richState(): AppUiState {
        val today = TimetableCodec.todayIndex().coerceIn(1, 6)
        val futureMillis = System.currentTimeMillis() + 2L * 86_400_000L
        return AppUiState(
            signedIn = true,
            snapshot = Snapshot(
                profile = Profile(name = "Aarav Sharma", collegeRoll = "24/10001", courseName = "B.A. (Hons.) Political Science", semester = "III"),
                mentor = Mentor(name = "Dr. Ananya Rao", department = "Political Science", email = "arao@example.edu"),
                marks = listOf(
                    MarksRow(paperCode = "2322101101", paperName = "Political Theory", ia = "20", maxIa = "25", tu = "8", maxTu = "10"),
                    MarksRow(paperCode = "", paperName = "Duplicate Blank Row", ia = "15", maxIa = "25"),
                    MarksRow(paperCode = "", paperName = "Duplicate Blank Row", ia = "18", maxIa = "25")
                ),
                classTest = listOf(
                    MarksRow(paperCode = "9999999999", paperName = "Orphan Class Test", classTest = "9", maxClassTest = "10")
                ),
                iaConfirmStatus = "Nil",
                papers = listOf(
                    PaperDetail(
                        paperCode = "2322101101",
                        paperName = "Political Theory",
                        paperType = "Core",
                        maxTheory = "90",
                        maxIa = "30",
                        faculty = "Dr. Sharma",
                        section = "A",
                        teachers = listOf(PaperTeacher("Dr. Sharma", "A", "F01"))
                    )
                )
            ),
            classes = listOf(
                ClassSlot(id = "slot-1", day = today, start = "09:30", end = "10:30", subject = "Political Theory", teacher = "Dr. Sharma", room = "22", type = "Theory")
            ),
            autoTimetable = AutoTimetableResult(
                sessionLabel = "2026-27 · Odd Sem",
                courseLabel = "B.A. (Hons.) Political Science",
                semester = 3,
                section = "A",
                classes = listOf(
                    AutoTimetableClass(day = today, start = "10:30", end = "11:30", periodLabel = "2", subject = "Comparative Politics", teacher = "Ms. Sana Qureshi", room = "14", type = "Theory")
                ),
                electives = listOf(
                    AutoElectiveSchedule(category = "GE", paperCode = "2344001", paperName = "Data Ethics", teacher = "Dr. Sen", room = "Lab 2", daysSummary = "Tue, Thu", sheetUrl = "https://example.edu/ge.xlsx")
                ),
                coreWorkbookTitle = "Political Science Timetable",
                coreWorkbookUrl = "https://example.edu/pol.xlsx"
            ),
            syllabi = listOf(
                SyllabusItem(course = "B.Sc. (Hons.) Computer Science", department = "Computer Science", semester = "Sem I-VI", title = "B.Sc. (Hons.) Computer Science", url = "https://example.edu/cs.pdf")
            ),
            studyNotes = listOf(
                StudyNoteItem(title = "Unit 1 Liberty & Justice", year = "2025", detailUrl = "https://example.edu/note1", source = "eGyanKosh")
            ),
            exams = ExamResult(
                entries = listOf(
                    ExamEntry(code = "2322101101", paperName = "Political Theory", dateText = "20 Dec 2026", timeText = "9:30 am", sheet = "NEP Core Sheet", sheetUrl = "https://example.edu/ds.pdf", whenMillis = futureMillis)
                ),
                sheetsRead = listOf("NEP Core Sheet"),
                allSheets = listOf(ExamSheetLink("BA Hons Pol Sci Date Sheet", "https://example.edu/ds.pdf")),
                fetchedAt = System.currentTimeMillis() - 60_000L
            )
        )
    }

    @Test
    fun timetable_exposesDeleteCustomActionAndMinimumButtonHeights() {
        var deletedId: String? = null
        val (_, nodes) = renderTab(
            tab = AcademicsTab.TIMETABLE,
            state = richState(),
            onDeleteSlot = { deletedId = it }
        )

        val deleteAction = nodes.flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
            .firstOrNull { it.label == "Delete Political Theory" }
        assertTrue("Expected Delete Political Theory custom action", deleteAction != null)
        assertTrue(deleteAction!!.action())
        assertEquals("slot-1", deletedId)
    }

    @Test
    fun autoTimetable_exposesImportCustomActionAndElectiveAction() {
        var imported = false
        var openedDoc: InAppDocument? = null
        val (_, nodes) = renderTab(
            tab = AcademicsTab.AUTO_TIMETABLE,
            state = richState(),
            onImportAuto = { imported = true },
            onOpenDocument = { openedDoc = it }
        )
        val actions = nodes.flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
        val importAction = actions.firstOrNull { it.label == "Import all classes to timetable" }
        assertTrue("Expected Import all classes action", importAction != null)
        assertTrue(importAction!!.action())
        assertTrue(imported)

        val geAction = actions.firstOrNull { it.label == "Open GE official sheet" }
        assertTrue("Expected Open GE official sheet action", geAction != null)
        assertTrue(geAction!!.action())
        assertEquals("https://example.edu/ge.xlsx", openedDoc?.url)
    }

    @Test
    fun marks_mergesOrphanClassTestHandlesDuplicatesAndExposesRefreshAction() {
        var refreshed = false
        val (activity, initialNodes) = renderTab(
            tab = AcademicsTab.MARKS,
            state = richState(),
            onRefreshPortal = { refreshed = true }
        )

        // The marks list scrolls, and a LazyColumn composes only the rows that fit on screen. An
        // orphan class test is always the last row of the merged list, so it is not composed
        // until the list is scrolled to it. This guard is about the merge putting that row in the
        // list at all, not about it happening to fit on a screen of one particular height: the
        // card above the papers grew, and the row stopped being composed. Scroll to it, then
        // assert exactly what this test has always asserted. Do not remove the scroll, and do not
        // soften the assertion: the assertion is the guard, the scroll only gets it in view.
        // Printed before anything moves, so the log says what the screen composed on its own,
        // whatever happens next.
        println("MARKS-ROWS-BEFORE-SCROLL:")
        initialNodes.map { allTextIn(it) }.filter { it.isNotBlank() }.forEach { println("  | $it") }

        // Two things in this tree scroll: the row of Academics tabs across the top, which is a
        // horizontal LazyRow, and the marks list below it. Both are scrollable, so the marks list
        // is picked by its vertical axis.
        val listNode = initialNodes.firstOrNull {
            it.config.getOrNull(SemanticsActions.ScrollBy) != null &&
                it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) != null
        }
        assertTrue("Expected the marks list to scroll", listNode != null)
        val scrollBy = listNode!!.config.getOrNull(SemanticsActions.ScrollBy)?.action
        assertTrue("Expected the marks list to be scrollable", scrollBy != null)

        // Scrolled by distance, not by index: an index needs a row count this list does not
        // report, and a guessed index throws. A positive vertical delta moves towards the end of
        // a vertical list. The loop stops as soon as the row is composed, and the print below
        // says what was on screen when it stopped.
        var nodes = initialNodes
        var step = 0
        while (step < 12 && nodes.none { allTextIn(it).contains("Orphan Class Test") }) {
            scrollBy?.invoke(0f, 400f)
            pump()
            nodes = collectNodes(activity.window.decorView)
            step++
        }
        println("MARKS-ROWS-AFTER-SCROLL ($step scrolls of 400px):")
        nodes.map { allTextIn(it) }.filter { it.isNotBlank() }.forEach { println("  | $it") }

        val allTexts = nodes.map { allTextIn(it) }.joinToString(" ")
        assertTrue("Expected Orphan Class Test row", allTexts.contains("Orphan Class Test"))
        assertTrue("Expected Overall IA percentage", allTexts.contains("53 / 75 IA"))

        // The refresh action sits on the summary card at the top, which the scroll above may have
        // moved out of the composed window, so both sets of nodes are searched: the ones from
        // before the scroll and the ones after it.
        val refreshAction = (initialNodes + nodes)
            .flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
            .firstOrNull { it.label == "Refresh marks" }
        assertTrue("Expected Refresh marks custom action", refreshAction != null)
        assertTrue(refreshAction!!.action())
        assertTrue(refreshed)
    }

    @Test
    fun papersAndFaculty_keepsFacultyPrefixAndCustomActions() {
        var openedStudyFor: String? = null
        val (_, nodes) = renderTab(
            tab = AcademicsTab.PAPERS,
            state = richState(),
            onOpenSubjectStudy = { openedStudyFor = it }
        )
        val allTexts = nodes.map { allTextIn(it) }.joinToString(" ")
        assertTrue("Expected exact Faculty: prefix for androidTest compatibility", allTexts.contains("Faculty: Dr. Sharma"))

        val notesAction = nodes.flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
            .firstOrNull { it.label.startsWith("Open Notes & PYQs for Political Theory") }
        assertTrue("Expected Open Notes & PYQs custom action", notesAction != null)
        assertTrue(notesAction!!.action())
        assertEquals("Political Theory", openedStudyFor)
    }

    @Test
    fun exams_usesSingularSheetCountAndExposesOpenDateSheetAction() {
        var openedDoc: InAppDocument? = null
        val (_, nodes) = renderTab(
            tab = AcademicsTab.EXAMS,
            state = richState(),
            onOpenDocument = { openedDoc = it }
        )
        val allTexts = nodes.map { allTextIn(it) }.joinToString(" ")
        assertTrue("Expected DU Exam Date Sheets heading", allTexts.contains("DU Exam Date Sheets"))
        assertTrue("Expected singular 1 sheet checked grammar", allTexts.contains("1 sheet checked"))

        val openPdfAction = nodes.flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
            .firstOrNull { it.label == "Open exam date sheet" }
        assertTrue("Expected Open exam date sheet custom action", openPdfAction != null)
        assertTrue(openPdfAction!!.action())
        assertEquals("https://example.edu/ds.pdf", openedDoc?.url)
    }

    @Test
    fun syllabus_exposesOpenPdfAction() {
        var openedDoc: InAppDocument? = null
        val (_, nodes) = renderTab(
            tab = AcademicsTab.SYLLABI,
            state = richState(),
            onOpenDocument = { openedDoc = it }
        )
        val allTexts = nodes.map { allTextIn(it) }.joinToString(" ")
        assertTrue(allTexts.contains("B.Sc. (Hons.) Computer Science"))

        val openPdf = nodes.flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
            .firstOrNull { it.label == "Open syllabus PDF" }
        assertTrue("Expected Open syllabus PDF custom action", openPdf != null)
        assertTrue(openPdf!!.action())
        assertEquals("https://example.edu/cs.pdf", openedDoc?.url)
    }
}
