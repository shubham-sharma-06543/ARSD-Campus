package com.arsdportal.ui.academics

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
        // A row of buttons rather than a tab strip. A tab has a fixed height, so at a large font
        // setting its label was cut off with an ellipsis. These grow with their text, wrap onto a
        // second line when they must, and the row scrolls sideways, so no section name is lost.
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(allTabs, key = { it.name }) { tab ->
                val isSelected = state.academicsTab == tab
                val label: @Composable () -> Unit = {
                    Text(text = tab.label, maxLines = 2, softWrap = true)
                }
                if (isSelected) {
                    Button(
                        onClick = { onSelectSubTab(tab) },
                        modifier = Modifier.semantics { selected = true }
                    ) { label() }
                } else {
                    OutlinedButton(onClick = { onSelectSubTab(tab) }) { label() }
                }
            }
        }
        SubtleDivider()

        // One sub tab at a time, for the same reason as the main screens: a crossfade composes and
        // draws the outgoing and incoming tab together, so a tap during the fade can land on the tab
        // he just left and a screen reader can read both.
        run {
            val activeSubTab = state.academicsTab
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
