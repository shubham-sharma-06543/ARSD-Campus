package com.arsdportal.ui.academics

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arsdportal.AcademicsTab
import com.arsdportal.AppUiState
import com.arsdportal.data.InAppDocument
import com.arsdportal.ui.components.SubtleDivider

@Composable
fun AcademicsScreen(
    state: AppUiState,
    onSelectSubTab: (AcademicsTab) -> Unit,
    onUpsertSlot: (String?, Int, String, String, String, String, String, String) -> Unit,
    onDeleteSlot: (String) -> Unit,
    onUndoDeleteSlot: () -> Unit = {},
    onImportTimetable: (String) -> Boolean,
    onRefreshPortal: () -> Unit,
    onRefreshExams: () -> Unit,
    onRefreshDeptTimetables: () -> Unit,
    onOpenDocument: (InAppDocument) -> Unit,
    onMessage: (String) -> Unit,
    onRefreshSyllabi: () -> Unit = {},
    onOpenWebPortal: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onSignInAgain: () -> Unit = {},
    // The Study tab's two halves. Both were built; only the syllabus was ever shown, while the view
    // model fetched notes and past papers and the Home tile promised them.
    onSearchNotes: (String) -> Unit = {},
    onRefreshQBank: () -> Unit = {},
    onOpenStudyNote: (com.arsdportal.data.StudyNoteItem) -> Unit = {},
    onOpenQBankPaper: (com.arsdportal.data.QuestionPaperItem) -> Unit = {},
    // A caller can ask for one half of the Study tab - Home's Syllabus tile does - and the request
    // is honoured once, then cleared.
    studyStartSection: String? = null,
    onStudySectionConsumed: () -> Unit = {}
) {
    val allTabs = AcademicsTab.entries
    Column(modifier = Modifier.fillMaxSize()) {
        // Four destinations in a row that wraps rather than scrolls. A tab strip that scrolls
        // hides a destination off the edge at a large font setting, and a hidden destination is
        // the same as a missing one; here the fourth tab moves to a second line instead. Each tab
        // is one stop, carries the tab role and its own selected state, so the current section is
        // announced without the reader having to work it out from the colours.
        SubTabRow(
            tabs = allTabs,
            selected = state.academicsTab,
            onSelect = onSelectSubTab
        )
        SubtleDivider()

        // One sub tab at a time, for the same reason as the main screens: a crossfade composes and
        // draws the outgoing and incoming tab together, so a tap during the fade can land on the tab
        // he just left and both can be read.
        when (state.academicsTab) {
            AcademicsTab.TIMETABLE -> TimetableTab(
                state = state,
                onUpsertSlot = onUpsertSlot,
                onDeleteSlot = onDeleteSlot,
                onUndoDelete = onUndoDeleteSlot,
                onImportTimetable = onImportTimetable,
                onRefreshDeptTimetables = onRefreshDeptTimetables,
                onOpenDocument = onOpenDocument,
                onMessage = onMessage
            )
            AcademicsTab.MARKS -> MarksTab(state, onRefreshPortal, onSignInAgain)
            AcademicsTab.EXAMS -> ExamsTab(state, onRefreshExams, onOpenDocument, onOpenWebPortal)
            // Study is the syllabus, the notes and the past papers. Both halves are full screens with
            // their own scroll, so a two-way switch picks one rather than nesting one list inside the
            // other. The tab keeps one job: finding the material for a paper.
            AcademicsTab.STUDY -> StudyHome(
                state = state,
                startSection = studyStartSection,
                onSectionConsumed = onStudySectionConsumed,
                onRefreshSyllabi = onRefreshSyllabi,
                onOpenDocument = onOpenDocument,
                onOpenWebPortal = onOpenWebPortal,
                onSearchNotes = onSearchNotes,
                onRefreshQBank = onRefreshQBank,
                onOpenStudyNote = onOpenStudyNote,
                onOpenQBankPaper = onOpenQBankPaper
            )
        }
    }
}

/**
 * Study: the official syllabus on one side, the notes and past papers on the other.
 *
 * Two full screens, each with its own list, so they are switched rather than stacked. The switch is a
 * pair of buttons rather than a chip row so it reads as two destinations and not as a filter.
 */
@Composable
private fun StudyHome(
    state: AppUiState,
    startSection: String? = null,
    onSectionConsumed: () -> Unit = {},
    onRefreshSyllabi: () -> Unit,
    onOpenDocument: (InAppDocument) -> Unit,
    onOpenWebPortal: (String, String, Boolean) -> Unit,
    onSearchNotes: (String) -> Unit,
    onRefreshQBank: () -> Unit,
    onOpenStudyNote: (com.arsdportal.data.StudyNoteItem) -> Unit,
    onOpenQBankPaper: (com.arsdportal.data.QuestionPaperItem) -> Unit
) {
    var section by rememberSaveable {
        mutableStateOf(if (startSection == "syllabus") "syllabus" else "notes")
    }
    // Honoured once: the next visit opens where Study normally opens.
    LaunchedEffect(startSection) { if (startSection != null) onSectionConsumed() }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val notesSelected = section != "syllabus"
            if (notesSelected) {
                Button(onClick = { section = "notes" }, modifier = Modifier.weight(1f)) {
                    Text("Notes & past papers")
                }
            } else {
                OutlinedButton(onClick = { section = "notes" }, modifier = Modifier.weight(1f)) {
                    Text("Notes & past papers")
                }
            }
            if (!notesSelected) {
                Button(onClick = { section = "syllabus" }, modifier = Modifier.weight(1f)) {
                    Text("Syllabus")
                }
            } else {
                OutlinedButton(onClick = { section = "syllabus" }, modifier = Modifier.weight(1f)) {
                    Text("Syllabus")
                }
            }
        }
        when (section) {
            "syllabus" -> SyllabusTab(state, onRefreshSyllabi, onOpenDocument)
            else -> StudyAndPyqTab(
                state = state,
                onSearchNotes = onSearchNotes,
                onRefreshQBank = onRefreshQBank,
                onOpenStudyNote = onOpenStudyNote,
                onOpenQBankPaper = onOpenQBankPaper,
                onOpenDocument = onOpenDocument,
                onOpenWebPortal = onOpenWebPortal
            )
        }
    }
}

/**
 * The Academics sub-tabs: one row that wraps, never one that scrolls.
 *
 * Every tab is a single stop with the tab role and its own selected state. The row is a
 * selectable group, so a reader moving through it hears "tab, 2 of 4" rather than a list of
 * unrelated buttons.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubTabRow(
    tabs: List<AcademicsTab>,
    selected: AcademicsTab,
    onSelect: (AcademicsTab) -> Unit
) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup()
            .testTag("academics_sections")
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tabs.forEach { tab ->
            val isSelected = selected == tab
            // One component for both states, so tapping a section does not replace the node under
            // his finger with a different one.
            Surface(
                modifier = Modifier.selectable(
                    selected = isSelected,
                    role = Role.Tab,
                    onClick = { onSelect(tab) }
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
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    // No ellipsis at a large font setting: the label wraps inside its own tab.
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                )
            }
        }
    }
}
