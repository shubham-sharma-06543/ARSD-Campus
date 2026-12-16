package com.arsdportal.ui.academics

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.Composable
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
    onAssignTimetableCell: (String, String) -> Unit = { _, _ -> }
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
                onMessage = onMessage,
                onAssignCell = onAssignTimetableCell
            )
            AcademicsTab.MARKS -> MarksTab(state, onRefreshPortal, onSignInAgain)
            AcademicsTab.EXAMS -> ExamsTab(state, onRefreshExams, onOpenDocument, onOpenWebPortal)
            // Study is Syllabus, Notes and PYQs in one place. Syllabus is live today; the Notes
            // and PYQs sections arrive with the Study screen.
            AcademicsTab.STUDY -> SyllabusTab(state, onRefreshSyllabi, onOpenDocument)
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
