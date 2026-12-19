package com.arsdportal.ui.academics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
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
    onOpenIaVerification: () -> Unit = {},
    onOpenResults: () -> Unit = {},
    onSignInAgain: () -> Unit = {}
) {
    val allTabs = AcademicsTab.entries
    Column(modifier = Modifier.fillMaxSize()) {
        // A row of buttons rather than a fixed height tab strip, because a tab's label is cut off
        // at a large font setting. The row scrolls to the section he is on, and every item carries
        // the tab role and its own selected state, so the current tab is announced and
        // which position it is in, whether or not it happens to be on screen.
        val sectionIndex = allTabs.indexOf(state.academicsTab).coerceAtLeast(0)
        val sectionRow = rememberLazyListState()
        LaunchedEffect(sectionIndex) {
            // Only move the row when the section he is on is not already fully in view, so tapping a
            // visible section does not slide the row under his finger.
            val info = sectionRow.layoutInfo
            val item = info.visibleItemsInfo.firstOrNull { it.index == sectionIndex }
            val fullyVisible = item != null &&
                item.offset >= info.viewportStartOffset &&
                item.offset + item.size <= info.viewportEndOffset
            if (!fullyVisible) sectionRow.animateScrollToItem(sectionIndex)
        }
        LazyRow(
            state = sectionRow,
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup()
                .testTag("academics_sections"),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(allTabs, key = { _, tab -> tab.name }) { _, tab ->
                val isSelected = state.academicsTab == tab
                // One component for both states, so tapping a section does not replace the node
                // under his finger with a different one.
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = { onSelectSubTab(tab) }
                        ),
                    shape = MaterialTheme.shapes.small,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }
        SubtleDivider()

        // One sub tab at a time, for the same reason as the main screens: a crossfade composes and
        // draws the outgoing and incoming tab together, so a tap during the fade can land on the tab
        // he just left and both can be read.
        when (state.academicsTab) {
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
            AcademicsTab.MARKS -> MarksTab(
                state = state,
                onRefresh = onRefreshPortal,
                onSignInAgain = onSignInAgain,
                onOpenWebPortal = onOpenWebPortal,
                onOpenIaVerification = onOpenIaVerification,
                onOpenResults = onOpenResults
            )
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
