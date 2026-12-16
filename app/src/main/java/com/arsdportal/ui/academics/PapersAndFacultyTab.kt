package com.arsdportal.ui.academics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.arsdportal.AppUiState
import com.arsdportal.data.DataFreshness
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PortalStatusBanners
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.safeOpenExternalUri
import com.arsdportal.ui.components.TappableIconButton

@Composable
internal fun PapersAndFacultyTab(
    state: AppUiState,
    onRefresh: () -> Unit,
    onOpenSubjectStudy: (String) -> Unit,
    onOpenSyllabus: () -> Unit,
    onMessage: (String) -> Unit,
    onSignInAgain: () -> Unit = {}
) {
    val snap = state.snapshot
    val context = LocalContext.current
    if (snap == null) {
        PullRefreshHost(isRefreshing = state.syncing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PortalStatusBanners(
                            sessionExpired = state.sessionExpired,
                            isOffline = state.isOffline || state.freshness == DataFreshness.OFFLINE,
                            syncError = state.syncError,
                            onRefresh = onRefresh,
                            onSignInAgain = onSignInAgain
                        )
                    }
                }
                item {
                    EmptyOrErrorState(
                        title = "No paper details loaded",
                        body = "Tap Refresh to load your registered papers and faculty.",
                        actionLabel = "Refresh",
                        onAction = onRefresh
                    )
                }
            }
        }
        return
    }

    val keyedPapers = remember(snap.papers) {
        val seen = HashMap<String, Int>()
        snap.papers.map { p ->
            val base = "${p.paperCode}|${p.paperName}|${p.paperType}|${p.section}"
            val occ = (seen[base] ?: 0) + 1
            seen[base] = occ
            "$base#$occ" to p
        }
    }

    PullRefreshHost(isRefreshing = state.syncing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (state.syncing) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            }
            if (state.sessionExpired || state.isOffline || state.freshness == DataFreshness.OFFLINE || !state.syncError.isNullOrBlank() || snap.partialWarnings.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PortalStatusBanners(
                            sessionExpired = state.sessionExpired,
                            isOffline = state.isOffline || state.freshness == DataFreshness.OFFLINE,
                            syncError = state.syncError,
                            partialWarnings = snap.partialWarnings,
                            onRefresh = onRefresh,
                            onSignInAgain = onSignInAgain
                        )
                    }
                }
            }
            if (snap.mentor.name.isNotBlank()) {
                item {
                    SectionHeader("Assigned mentor")
                    CleanSurfaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                Modifier
                                    .weight(1f)
                                    .semantics(mergeDescendants = true) {}
                            ) {
                                Text(
                                    text = snap.mentor.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val details = listOf(snap.mentor.department, snap.mentor.email)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                if (details.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = details,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (snap.mentor.email.isNotBlank()) {
                                TappableIconButton(onClick = {
                                    safeOpenExternalUri(context, "mailto:${snap.mentor.email}", onError = onMessage)
                                }) {
                                    Icon(Icons.Filled.Email, contentDescription = "Email mentor ${snap.mentor.name}")
                                }
                            }
                        }
                    }
                }
            }

            item {
                val hdr = if (snap.papers.isNotEmpty()) "Registered papers & faculty (${snap.papers.size})" else "Registered papers & faculty"
                SectionHeader(hdr)
            }
            if (snap.papers.isEmpty()) {
                item {
                    // Two different things used to be one card with one sentence swapped: the
                    // read failing, and the portal answering with no papers. They need different
                    // words, because one is worth retrying and the other may not be.
                    val couldNotLoad = state.syncError != null ||
                        state.sessionExpired ||
                        state.isOffline ||
                        state.freshness == DataFreshness.OFFLINE ||
                        state.freshness == DataFreshness.FAILED
                    EmptyOrErrorState(
                        title = if (couldNotLoad) "Could not load" else "Nothing listed",
                        body = if (couldNotLoad) {
                            "Your papers and faculty could not be read just now. Tap Refresh to try again; what was saved before is still on the other screens."
                        } else {
                            "The portal answered, and it listed no papers for you. If you have registered this semester, tap Refresh; if it still shows nothing, the college may not have entered your papers yet."
                        },
                        actionLabel = "Refresh",
                        onAction = onRefresh
                    )
                }
            } else {
                items(keyedPapers, key = { it.first }) { (_, p) ->
                    CleanSurfaceCard {
                        Column(Modifier.semantics(mergeDescendants = true) {}) {
                            Text(
                                text = p.paperName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            // Every field the portal carries for the paper, in words rather
                            // than the portal's own short headings, and a field the portal does
                            // not carry is left out instead of being printed blank.
                            val codeMeta = listOfNotNull(
                                p.paperCode.takeIf { it.isNotBlank() }?.let { "Paper code $it" },
                                p.section.takeIf { it.isNotBlank() }?.let { "Class section $it" },
                                p.discipline.takeIf { it.isNotBlank() }?.let { "Discipline $it" }
                            ).joinToString(" · ")
                            if (codeMeta.isNotBlank()) {
                                Text(
                                    text = codeMeta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val marks = listOfNotNull(
                                p.maxTheory.takeIf { it.isNotBlank() }?.let { "Maximum theory $it" },
                                p.maxIa.takeIf { it.isNotBlank() }?.let { "Maximum internal assessment $it" },
                                p.maxPractical.takeIf { it.isNotBlank() }?.let { "Maximum practical $it" }
                            ).joinToString(" · ")
                            if (marks.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = marks,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            val teacherLines = p.teachers.ifEmpty {
                                listOf(com.arsdportal.data.PaperTeacher(p.faculty, p.paperSection))
                            }.filter { it.name.isNotBlank() }
                            if (teacherLines.isEmpty()) {
                                Text(
                                    text = "Teacher: not listed",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                teacherLines.forEach { teacher ->
                                    Text(
                                        text = listOfNotNull(
                                            "Teacher: ${teacher.name}",
                                            teacher.section.takeIf { it.isNotBlank() }?.let { "paper section $it" }
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = { onOpenSubjectStudy(p.paperName) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("Notes & PYQs")
                            }
                            TextButton(
                                onClick = onOpenSyllabus,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("Syllabus")
                            }
                        }
                    }
                }
            }
        }
    }
}
