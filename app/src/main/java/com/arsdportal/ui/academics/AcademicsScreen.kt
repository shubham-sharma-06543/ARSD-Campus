package com.arsdportal.ui.academics

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arsdportal.AcademicsTab
import com.arsdportal.AppUiState
import com.arsdportal.data.InAppDocument
import com.arsdportal.data.QuestionPaperItem
import com.arsdportal.data.StudyNoteItem
import com.arsdportal.ui.components.SubtleDivider

@Composable
fun AcademicsScreen(
    state: AppUiState,
    onSelectSubTab: (AcademicsTab) -> Unit,
    onUpsertSlot: (String?, Int, String, String, String, String, String, String) -> Unit,
    onDeleteSlot: (String) -> Unit,
    onImportTimetable: (String) -> Boolean,
    onRefreshPortal: () -> Unit,
    onRefreshExams: () -> Unit,
    onRefreshDeptTimetables: () -> Unit,
    onOpenDocument: (InAppDocument) -> Unit,
    onMessage: (String) -> Unit,
    onRefreshSyllabi: () -> Unit = {},
    onOpenWebPortal: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onSearchStudyNotes: (String) -> Unit = {},
    onRefreshDuQBank: () -> Unit = {},
    onOpenStudyNote: (StudyNoteItem) -> Unit = {},
    onOpenQBankPaper: (QuestionPaperItem) -> Unit = {},
    onOpenSubjectStudy: (String) -> Unit = {},
    onLoadAutoTimetable: (Boolean, String, Int?, String) -> Unit = { _, _, _, _ -> },
    onImportAutoTimetable: () -> Unit = {},
    onSignInAgain: () -> Unit = {}
) {
    val allTabs = AcademicsTab.entries
    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = allTabs.indexOf(state.academicsTab).coerceAtLeast(0),
            edgePadding = 12.dp
        ) {
            allTabs.forEach { tab ->
                Tab(
                    selected = state.academicsTab == tab,
                    onClick = { onSelectSubTab(tab) },
                    text = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }
        SubtleDivider()

        Crossfade(
            targetState = state.academicsTab,
            animationSpec = tween(durationMillis = 160),
            label = "academics_subtab_fade"
        ) { activeSubTab ->
            when (activeSubTab) {
                AcademicsTab.TIMETABLE -> TimetableTab(
                    state = state,
                    onUpsertSlot = onUpsertSlot,
                    onDeleteSlot = onDeleteSlot,
                    onImportTimetable = onImportTimetable,
                    onRefreshDeptTimetables = onRefreshDeptTimetables,
                    onOpenDocument = onOpenDocument,
                    onMessage = onMessage
                )
                AcademicsTab.AUTO_TIMETABLE -> AutoTimetableBetaTab(
                    state = state,
                    onLoad = onLoadAutoTimetable,
                    onImportToPersonal = onImportAutoTimetable,
                    onOpenDocument = onOpenDocument
                )
                AcademicsTab.MARKS -> MarksTab(state, onRefreshPortal, onSignInAgain)
                AcademicsTab.PAPERS -> PapersAndFacultyTab(
                    state = state,
                    onRefresh = onRefreshPortal,
                    onOpenSubjectStudy = onOpenSubjectStudy,
                    onOpenSyllabus = { onSelectSubTab(AcademicsTab.SYLLABI) },
                    onMessage = onMessage,
                    onSignInAgain = onSignInAgain
                )
                AcademicsTab.SYLLABI -> SyllabusTab(state, onRefreshSyllabi, onOpenDocument)
                AcademicsTab.STUDY -> StudyAndPyqTab(
                    state = state,
                    onSearchNotes = onSearchStudyNotes,
                    onRefreshQBank = onRefreshDuQBank,
                    onOpenStudyNote = onOpenStudyNote,
                    onOpenQBankPaper = onOpenQBankPaper,
                    onOpenDocument = onOpenDocument,
                    onOpenWebPortal = onOpenWebPortal
                )
                AcademicsTab.EXAMS -> ExamsTab(state, onRefreshExams, onOpenDocument, onOpenWebPortal)
            }
        }
    }
}
