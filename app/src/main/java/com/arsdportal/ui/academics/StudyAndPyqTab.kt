package com.arsdportal.ui.academics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arsdportal.AppUiState
import com.arsdportal.data.CollegeWebsiteClient
import com.arsdportal.data.DocumentKind
import com.arsdportal.data.InAppDocument
import com.arsdportal.data.PyqSource
import com.arsdportal.data.QuestionPaperItem
import com.arsdportal.data.StudyNoteItem
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactDropdownSelector
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.SearchBarField
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.StatusBanner
import com.arsdportal.ui.theme.Spacing

@Composable
internal fun StudyAndPyqTab(
    state: AppUiState,
    onSearchNotes: (String) -> Unit,
    onRefreshQBank: () -> Unit,
    onOpenStudyNote: (StudyNoteItem) -> Unit,
    onOpenQBankPaper: (QuestionPaperItem) -> Unit,
    onOpenDocument: (InAppDocument) -> Unit,
    onOpenWebPortal: (String, String, Boolean) -> Unit
) {
    var query by rememberSaveable(state.studyQuery) { mutableStateOf(state.studyQuery) }
    val snap = state.snapshot
    val paperNames = remember(snap) {
        if (snap == null) emptyList() else {
            (snap.papers.map { it.paperName } + snap.attendance.map { it.paperName })
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .take(8)
        }
    }

    PullRefreshHost(
        isRefreshing = state.studyNotesLoading || state.qbankLoading,
        onRefresh = {
            onSearchNotes(query)
            onRefreshQBank()
        },
        modifier = Modifier.fillMaxSize()
    ) {
        Column(Modifier.fillMaxSize()) {
            if (state.studyNotesLoading || state.qbankLoading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SearchBarField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search topic or subject notes",
                    clearDescription = "Clear notes search",
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(Spacing.small))
                Button(onClick = { onSearchNotes(query) }, enabled = !state.studyNotesLoading) {
                    Text("Find")
                }
            }

            if (paperNames.isNotEmpty()) {
                var subjectMenuOpen by rememberSaveable { mutableStateOf(false) }
                val activeSub = paperNames.firstOrNull { it.equals(query, ignoreCase = true) }
                val subjectOptions = remember(paperNames) {
                    paperNames.map { subject ->
                        val clean = subject.replace(Regex("\\([^)]*\\)"), " ").replace(Regex("\\s+"), " ").trim()
                        clean to subject
                    }
                }
                CompactDropdownSelector(
                    activeLabel = activeSub ?: "My subjects (${paperNames.size})",
                    options = subjectOptions,
                    selectedKey = query,
                    onSelect = { cleanSubject ->
                        query = cleanSubject
                        onSearchNotes(cleanSubject)
                    },
                    accessibilityLabel = "Choose registered subject for study notes",
                    expanded = subjectMenuOpen,
                    onExpandedChange = { subjectMenuOpen = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.screen)
                )
                Spacer(Modifier.height(Spacing.small))
            }
            if (state.isOffline) {
                StatusBanner(
                    message = "You are offline — cached PDFs open normally, search needs internet",
                    isError = false,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.insideCard),
                modifier = Modifier.fillMaxSize()
            ) {
                if (state.pyqPapers.isNotEmpty()) {
                    item(key = "pyq_hdr") {
                        SectionHeader("Past papers for your subjects (${state.pyqPapers.size})")
                    }
                    itemsIndexed(state.pyqPapers, key = { index, paper -> "pyq_${paper.pdfUrl}#$index" }) { _, paper ->
                        CleanSurfaceCard(
                            onClick = {
                                onOpenDocument(
                                    InAppDocument(
                                        title = paper.title,
                                        url = paper.pdfUrl,
                                        kind = DocumentKind.PDF
                                    )
                                )
                            }
                        ) {
                            Text(
                                text = PyqSource.sentence(paper),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                if (state.pyqMessage != null) {
                    item(key = "pyq_message") {
                        EmptyOrErrorState(
                            title = "Past papers",
                            body = state.pyqMessage
                        )
                    }
                }
                if (state.pyqLoading && state.pyqPapers.isEmpty()) {
                    item(key = "pyq_loading") {
                        Text(
                            text = "Looking for past papers for your course.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (state.qbankItems.isNotEmpty()) {
                    item(key = "qbank_hdr") {
                        SectionHeader("DU Question Bank matches (${state.qbankItems.size})")
                    }
                    itemsIndexed(state.qbankItems, key = { index, item -> "qb_${item.detailUrl}#$index" }) { _, qb ->
                        CleanSurfaceCard(onClick = { onOpenQBankPaper(qb) }) {
                            Text(
                                text = qb.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Question bank paper on the DU site",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                item(key = "qbank_search_row") {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.insideCard)) {
                        OutlinedButton(onClick = {
                            onOpenWebPortal("DU Official Question Bank", CollegeWebsiteClient.DU_QBANK_URL, false)
                        }) {
                            Text("Browse the DU question bank")
                        }
                        OutlinedButton(onClick = {
                            onOpenWebPortal("ARSD Question Papers", CollegeWebsiteClient.QUESTION_PAPERS_URL, false)
                        }) {
                            Text("ARSD question papers")
                        }
                    }
                }

                item(key = "notes_hdr") {
                    SectionHeader("Open study notes & units (${state.studyNotes.size})")
                }
                if (state.studyNotes.isEmpty() && !state.studyNotesLoading) {
                    item(key = "notes_empty") {
                        val failure = state.studyNotesError
                        if (!failure.isNullOrBlank()) {
                            // The search failed, so the screen says that and offers the retry. It
                            // used to say "No study notes loaded yet", which blamed the notes.
                            EmptyOrErrorState(
                                title = "Study notes could not be loaded",
                                body = failure,
                                actionLabel = "Try again",
                                onAction = { onSearchNotes(state.studyQuery) }
                            )
                        } else {
                            EmptyOrErrorState(
                                title = "No study notes loaded yet",
                                body = "Tap one of your subjects above or search a topic to open free PDF study units inside the app.",
                                // A Search button with an empty box would do nothing when tapped.
                                actionLabel = if (query.isBlank()) null else "Search notes",
                                onAction = if (query.isBlank()) null else {
                                    { onSearchNotes(query) }
                                }
                            )
                        }
                    }
                } else {
                    itemsIndexed(state.studyNotes, key = { index, item -> "note_${item.detailUrl}#$index" }) { _, note ->
                        CleanSurfaceCard(onClick = { onOpenStudyNote(note) }) {
                            Text(
                                text = note.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(Spacing.hairline))
                            Text(
                                text = listOf(note.source, note.year).filter { it.isNotBlank() }.joinToString(" · ") + " · opens as a PDF here",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
