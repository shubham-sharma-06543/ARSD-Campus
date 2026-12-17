package com.arsdportal.ui.academics

import androidx.compose.ui.unit.dp

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import com.arsdportal.AcademicsTab
import com.arsdportal.AppUiState
import com.arsdportal.data.InAppDocument
import com.arsdportal.ui.components.SectionSwitchColumn
import com.arsdportal.ui.components.SectionSwitchRow
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.theme.LocalSemanticColors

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
    onStudySectionConsumed: () -> Unit = {},
    // The Study half lives above this screen now: a document opened from it disposes it, and a
    // rememberSaveable here came back on the wrong half.
    studySection: String = "notes",
    onSelectStudySection: (String) -> Unit = {},
    /**
     * True on a screen wide enough for two panes: the four destinations stand down the side and
     * the chosen one fills the pane beside them, instead of the four of them sitting in a row
     * across the top of a wide screen with the width below them unused.
     */
    wide: Boolean = false
) {
    val allTabs = AcademicsTab.entries
    val selectedTabIndex = allTabs.indexOf(state.academicsTab).coerceAtLeast(0)
    // The same content, composed once, whichever frame draws it: the two layouts cannot show
    // different tabs because there is only one place the tab is read.
    val content: @Composable () -> Unit = {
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
                section = studySection,
                onSelectSection = onSelectStudySection,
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
    if (wide) {
        Row(modifier = Modifier.fillMaxSize()) {
            SectionSwitchColumn(
                labels = allTabs.map { it.label },
                selectedIndex = selectedTabIndex,
                onSelect = { onSelectSubTab(allTabs[it]) },
                testTag = "academics_sections",
                modifier = Modifier
                    .width(224.dp)
                    .fillMaxHeight()
            )
            // The same hairline the row uses under itself, stood on its end: one divider, one
            // colour, in both layouts.
            Box(
                Modifier
                    .fillMaxHeight()
                    .width(1.dp)
                    .background(LocalSemanticColors.current.hairline)
            )
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                content()
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            // Four destinations in a row that wraps rather than scrolls. A tab strip that scrolls
            // hides a destination off the edge at a large font setting, and a hidden destination is
            // the same as a missing one; here the fourth tab moves to a second line instead. Each tab
            // is one stop, carries the tab role and its own selected state, so the current section is
            // announced without the reader having to work it out from the colours.
            SectionSwitchRow(
                labels = allTabs.map { it.label },
                selectedIndex = selectedTabIndex,
                onSelect = { onSelectSubTab(allTabs[it]) },
                testTag = "academics_sections"
            )
            SubtleDivider()
            content()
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
    section: String = "notes",
    onSelectSection: (String) -> Unit = {},
    onRefreshSyllabi: () -> Unit,
    onOpenDocument: (InAppDocument) -> Unit,
    onOpenWebPortal: (String, String, Boolean) -> Unit,
    onSearchNotes: (String) -> Unit,
    onRefreshQBank: () -> Unit,
    onOpenStudyNote: (com.arsdportal.data.StudyNoteItem) -> Unit,
    onOpenQBankPaper: (com.arsdportal.data.QuestionPaperItem) -> Unit
) {
    // The half comes from the shell, so it survives a document opening over this screen. A request
    // from a Home tile moves the same state, once: the next visit opens where Study normally opens.
    LaunchedEffect(startSection) {
        if (startSection != null) {
            onSelectSection(startSection)
            onSectionConsumed()
        }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        SectionSwitchRow(
            labels = listOf("Notes & past papers", "Syllabus"),
            selectedIndex = if (section == "syllabus") 1 else 0,
            onSelect = { onSelectSection(if (it == 1) "syllabus" else "notes") }
        )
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
