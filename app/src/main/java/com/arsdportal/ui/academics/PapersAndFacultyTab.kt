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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.SupervisorAccount
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arsdportal.AppUiState
import com.arsdportal.data.DataFreshness
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PortalStatusBanners
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.TappableIconButton
import com.arsdportal.ui.components.safeOpenExternalUri

@OptIn(ExperimentalLayoutApi::class)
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
                item(key = "papers_empty_banners") {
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
                item(key = "papers_empty_state") {
                    EmptyOrErrorState(
                        title = "No paper details loaded",
                        body = "Refresh to load your registered papers and faculty.",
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
                item(key = "papers_progress") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            }
            if (state.sessionExpired || state.isOffline || state.freshness == DataFreshness.OFFLINE || !state.syncError.isNullOrBlank() || snap.partialWarnings.isNotEmpty()) {
                item(key = "papers_banners") {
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
                item(key = "papers_mentor") {
                    SectionHeader("Assigned mentor")
                    CleanSurfaceCard(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.SupervisorAccount,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(
                                Modifier
                                    .weight(1f)
                                    .semantics(mergeDescendants = true) {
                                        if (snap.mentor.email.isNotBlank()) {
                                            customActions = listOf(
                                                CustomAccessibilityAction("Email mentor") {
                                                    safeOpenExternalUri(
                                                        context,
                                                        "mailto:${snap.mentor.email}",
                                                        onError = onMessage
                                                    )
                                                    true
                                                }
                                            )
                                        }
                                    }
                            ) {
                                Text(
                                    text = snap.mentor.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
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

            item(key = "papers_hdr") {
                val hdr = if (snap.papers.isNotEmpty()) "Registered papers & faculty (${snap.papers.size})" else "Registered papers & faculty"
                SectionHeader(hdr)
            }
            if (snap.papers.isEmpty()) {
                item(key = "papers_none") {
                    CleanSurfaceCard {
                        Text(
                            text = if (state.syncError != null || state.sessionExpired)
                                "Your papers could not be read just now. Pull down to try again."
                            else "No papers or faculty records were returned by the portal.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(keyedPapers, key = { it.first }) { (_, p) ->
                    CleanSurfaceCard {
                        Column(
                            Modifier.semantics(mergeDescendants = true) {
                                customActions = listOf(
                                    CustomAccessibilityAction("Open Notes & PYQs for ${p.paperName}") {
                                        onOpenSubjectStudy(p.paperName)
                                        true
                                    },
                                    CustomAccessibilityAction("Open Syllabus") {
                                        onOpenSyllabus()
                                        true
                                    }
                                )
                            }
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (p.paperCode.isNotBlank()) {
                                    Surface(
                                        shape = MaterialTheme.shapes.extraSmall,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Text(
                                            text = p.paperCode,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (p.paperType.isNotBlank()) {
                                    Surface(
                                        shape = MaterialTheme.shapes.extraSmall,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = p.paperType,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (p.section.isNotBlank()) {
                                    Surface(
                                        shape = MaterialTheme.shapes.extraSmall,
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = "Sec ${p.section}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            if (p.paperCode.isNotBlank() || p.paperType.isNotBlank() || p.section.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                            }
                            Text(
                                text = p.paperName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val marksAndDiscipline = listOfNotNull(
                                p.discipline.takeIf { it.isNotBlank() },
                                p.maxTheory.takeIf { it.isNotBlank() }?.let { "Theory $it" },
                                p.maxIa.takeIf { it.isNotBlank() }?.let { "IA $it" },
                                p.maxPractical.takeIf { it.isNotBlank() }?.let { "Practical $it" }
                            ).joinToString(" · ")
                            if (marksAndDiscipline.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = marksAndDiscipline,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            val teacherLines = p.teachers.ifEmpty {
                                listOf(com.arsdportal.data.PaperTeacher(p.faculty, p.paperSection))
                            }.filter { it.name.isNotBlank() }
                            if (teacherLines.isEmpty()) {
                                Text(
                                    text = "Faculty: Not listed",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                teacherLines.forEach { teacher ->
                                    Text(
                                        text = listOfNotNull(
                                            "Faculty: ${teacher.name}",
                                            teacher.section.takeIf { it.isNotBlank() }?.let { "paper section $it" }
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onOpenSubjectStudy(p.paperName) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Description,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Notes & PYQs")
                            }
                            OutlinedButton(
                                onClick = onOpenSyllabus,
                                modifier = Modifier.heightIn(min = 48.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Syllabus")
                            }
                        }
                    }
                }
            }
        }
    }
}
