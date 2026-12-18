package com.arsdportal.ui.academics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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

@OptIn(ExperimentalLayoutApi::class)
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
                    modifier = Modifier.weight(1f),
                    onSubmit = { onSearchNotes(query) }
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { onSearchNotes(query) },
                    enabled = !state.studyNotesLoading,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Find")
                }
            }

            if (paperNames.isNotEmpty()) {
                var subjectMenuOpen by rememberSaveable { mutableStateOf(false) }
                val cleanQuery = remember(query) {
                    query.replace(Regex("\\([^)]*\\)"), " ").replace(Regex("\\s+"), " ").trim()
                }
                val subjectOptions = remember(paperNames) {
                    paperNames.map { subject ->
                        val clean = subject.replace(Regex("\\([^)]*\\)"), " ").replace(Regex("\\s+"), " ").trim()
                        clean to subject
                    }
                }
                val activeMatch = subjectOptions.firstOrNull {
                    it.first.equals(cleanQuery, ignoreCase = true) ||
                        it.second.equals(query, ignoreCase = true)
                }
                CompactDropdownSelector(
                    activeLabel = activeMatch?.second ?: "My subjects (${paperNames.size})",
                    options = subjectOptions,
                    selectedKey = activeMatch?.first ?: cleanQuery,
                    onSelect = { cleanSubject ->
                        query = cleanSubject
                        onSearchNotes(cleanSubject)
                    },
                    accessibilityLabel = "Choose registered subject for study notes",
                    expanded = subjectMenuOpen,
                    onExpandedChange = { subjectMenuOpen = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )
                Spacer(Modifier.height(6.dp))
            }
            if (state.isOffline) {
                StatusBanner(
                    message = "You are offline — saved PDFs still open, while search needs internet",
                    isError = false,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (state.pyqPapers.isNotEmpty()) {
                    item(key = "pyq_hdr") {
                        SectionHeader("Past papers for your subjects (${state.pyqPapers.size})")
                    }
                    itemsIndexed(state.pyqPapers, key = { idx, paper -> "pyq_${idx}_${paper.pdfUrl}" }) { _, paper ->
                        val openPaper = {
                            onOpenDocument(
                                InAppDocument(
                                    title = paper.title,
                                    url = paper.pdfUrl,
                                    kind = DocumentKind.PDF
                                )
                            )
                        }
                        CleanSurfaceCard(
                            modifier = Modifier
                                .heightIn(min = 56.dp)
                                .semantics(mergeDescendants = true) {
                                    customActions = listOf(
                                        CustomAccessibilityAction("Open past paper PDF") {
                                            openPaper()
                                            true
                                        }
                                    )
                                },
                            onClick = openPaper
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.PictureAsPdf,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = PyqSource.sentence(paper),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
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
                        CleanSurfaceCard {
                            Text(
                                text = "Looking for past papers matching your subjects.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (state.qbankItems.isNotEmpty()) {
                    item(key = "qbank_hdr") {
                        SectionHeader("DU Question Bank matches (${state.qbankItems.size})")
                    }
                    itemsIndexed(state.qbankItems, key = { idx, it -> "qb_${idx}_${it.detailUrl}" }) { _, qb ->
                        CleanSurfaceCard(
                            modifier = Modifier
                                .heightIn(min = 56.dp)
                                .semantics(mergeDescendants = true) {
                                    customActions = listOf(
                                        CustomAccessibilityAction("Open question bank PDF") {
                                            onOpenQBankPaper(qb)
                                            true
                                        }
                                    )
                                },
                            onClick = { onOpenQBankPaper(qb) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.Description,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = qb.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "DU Official Question Bank PDF",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item(key = "qbank_search_row") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onOpenWebPortal("DU Official Question Bank", CollegeWebsiteClient.DU_QBANK_URL, false)
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Browse DU QBank")
                        }
                        OutlinedButton(
                            onClick = {
                                onOpenWebPortal("ARSD Question Papers", CollegeWebsiteClient.QUESTION_PAPERS_URL, false)
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("ARSD PYQs")
                        }
                    }
                }

                item(key = "notes_hdr") {
                    SectionHeader("Open study notes & units (${state.studyNotes.size})")
                }
                if (state.studyNotes.isEmpty() && !state.studyNotesLoading) {
                    item(key = "notes_empty") {
                        EmptyOrErrorState(
                            title = "No study notes loaded yet",
                            body = "Choose a subject above or search any topic to open study material in the app.",
                            // A Search button with an empty box would do nothing when tapped.
                            actionLabel = if (query.isBlank()) null else "Search notes",
                            onAction = if (query.isBlank()) null else {
                                { onSearchNotes(query) }
                            }
                        )
                    }
                } else {
                    itemsIndexed(state.studyNotes, key = { idx, it -> "note_${idx}_${it.detailUrl}" }) { _, note ->
                        CleanSurfaceCard(
                            modifier = Modifier
                                .heightIn(min = 56.dp)
                                .semantics(mergeDescendants = true) {
                                    customActions = listOf(
                                        CustomAccessibilityAction("Open study note PDF") {
                                            onOpenStudyNote(note)
                                            true
                                        }
                                    )
                                },
                            onClick = { onOpenStudyNote(note) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = note.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    val sub = listOf(note.source, note.year)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · ")
                                    Text(
                                        text = if (sub.isNotBlank()) "$sub · Open PDF" else "Open PDF",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
