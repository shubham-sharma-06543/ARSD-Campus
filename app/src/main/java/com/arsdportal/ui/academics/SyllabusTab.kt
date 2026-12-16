package com.arsdportal.ui.academics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactDropdownSelector
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.SearchBarField
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.StatusBanner
import com.arsdportal.ui.components.TappableIconButton
import com.arsdportal.ui.theme.Spacing

@Composable
internal fun SyllabusTab(
    state: AppUiState,
    onRefreshSyllabi: () -> Unit,
    onOpenDocument: (InAppDocument) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var levelFilter by rememberSaveable { mutableStateOf("ALL") }
    var levelMenuOpen by rememberSaveable { mutableStateOf(false) }
    val snap = state.snapshot
    val studentCourse = snap?.profile?.let {
        it.courseName.ifBlank { it.courseCode }
    }.orEmpty()
    val studentSem = snap?.profile?.semester?.trim().orEmpty()
    val studentPaperNames = remember(snap) {
        if (snap == null) emptyList() else {
            (snap.papers.map { it.paperName } +
                snap.attendance.map { it.paperName } +
                snap.tentative.map { it.paperName })
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
        }
    }

    val levelOptions = remember(studentCourse, studentPaperNames) {
        buildList {
            add("ALL" to "All programs")
            if (studentCourse.isNotBlank() || studentPaperNames.isNotEmpty()) {
                add("MY" to "My course & subjects")
            }
            add("UG" to "Undergraduate (UG)")
            add("PG" to "Postgraduate (PG)")
            add("UGCF" to "UGCF 2022")
        }
    }
    LaunchedEffect(levelOptions) {
        if (levelOptions.none { it.first == levelFilter }) levelFilter = "ALL"
    }
    val activeLevelLabel = levelOptions.firstOrNull { it.first == levelFilter }?.second ?: "All programs"

    val matchedMap = remember(state.syllabi, studentCourse, studentSem, studentPaperNames) {
        if (studentCourse.isBlank() && studentPaperNames.isEmpty()) emptyMap()
        else state.syllabi.mapNotNull { item ->
            CollegeWebsiteClient.matchSyllabusItem(item, studentCourse, studentSem, studentPaperNames)
                ?.let { item.url to it }
        }.toMap()
    }

    val filtered = remember(state.syllabi, query, levelFilter, matchedMap) {
        val byLevel = when (levelFilter) {
            "MY" -> state.syllabi.filter { matchedMap.containsKey(it.url) }
            "UG" -> state.syllabi.filter {
                it.url.contains("UNDERGRADUATE", true) || it.course.contains("B.", true)
            }
            "PG" -> state.syllabi.filter {
                it.url.contains("POSTGRADUATE", true) || it.course.contains("M.", true)
            }
            "UGCF" -> state.syllabi.filter {
                it.url.contains("UGCF", true) || it.department.contains("NEP", true) || it.course.contains("UGCF", true)
            }
            else -> state.syllabi
        }
        val q = query.trim()
        val matching = if (q.isEmpty()) byLevel else {
            byLevel.filter { item ->
                item.course.contains(q, true) ||
                    item.department.contains(q, true) ||
                    item.semester.contains(q, true) ||
                    (matchedMap[item.url]?.reason?.contains(q, true) == true)
            }
        }
        matching.sortedByDescending { matchedMap[it.url]?.score ?: 0 }
    }

    val recommendedItems = remember(filtered, matchedMap) {
        filtered.filter { matchedMap.containsKey(it.url) }
    }
    val otherItems = remember(filtered, matchedMap, levelFilter) {
        if (levelFilter == "MY") emptyList() else filtered.filterNot { matchedMap.containsKey(it.url) }
    }
    val defaultPdfHint = remember(studentPaperNames) {
        studentPaperNames.firstOrNull()
            ?.replace(Regex("\\([^)]*\\)"), " ")
            ?.trim()
            .orEmpty()
    }

    val notice = state.publicNotices[com.arsdportal.data.PublicSource.Syllabi]
    PullRefreshHost(isRefreshing = state.syllabiLoading, onRefresh = onRefreshSyllabi, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (state.syllabiLoading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.insideCard)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SearchBarField(
                        query = query,
                        onQueryChange = { query = it },
                        placeholder = "Filter course, subject, or semester",
                        clearDescription = "Clear syllabus search",
                        modifier = Modifier.weight(1f)
                    )
                    TappableIconButton(onClick = onRefreshSyllabi, enabled = !state.syllabiLoading) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh syllabus")
                    }
                }
                CompactDropdownSelector(
                    activeLabel = "Course: $activeLevelLabel",
                    options = levelOptions,
                    selectedKey = levelFilter,
                    onSelect = { levelFilter = it },
                    accessibilityLabel = "Syllabus program filter",
                    expanded = levelMenuOpen,
                    onExpandedChange = { levelMenuOpen = it }
                )
            }

            if (state.isOffline) {
                StatusBanner(
                    message = "You are offline — cached syllabus PDFs open normally",
                    isError = false,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
            if (filtered.isEmpty() && !state.syllabiLoading) {
                Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    EmptyOrErrorState(
                        title = if (state.syllabi.isEmpty()) {
                            notice?.let {
                                when (it.state) {
                                    com.arsdportal.data.PublicLoadState.NothingFound -> "Nothing listed"
                                    com.arsdportal.data.PublicLoadState.CouldNotLoad -> "Could not load"
                                    else -> "No syllabus loaded"
                                }
                            } ?: "No syllabus loaded"
                        } else {
                            "No matching syllabus"
                        },
                        body = if (state.syllabi.isEmpty()) {
                            notice?.message
                                ?: "Pull down or tap Refresh to fetch official UG, PG, and UGCF-2022 course syllabus PDFs from arsdcollege.ac.in."
                        } else {
                            "Try switching Program or clearing your filter."
                        },
                        actionLabel = if (state.syllabi.isEmpty()) {
                            notice?.actionLabel ?: "Load syllabus"
                        } else {
                            "Clear filter"
                        },
                        onAction = {
                            if (state.syllabi.isEmpty()) onRefreshSyllabi() else {
                                query = ""
                                levelFilter = "ALL"
                            }
                        }
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(Spacing.insideCard),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Study is Syllabus today, plus the two sections that are not built yet. They
                    // are named as upcoming in one plain sentence rather than shown as empty
                    // controls that do nothing.
                    item(key = "study_sections") {
                        CleanSurfaceCard {
                            Text(
                                text = "Syllabus is live below.",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(Spacing.small))
                            Text(
                                text = "Notes and previous year papers are coming, and will appear here when they do.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (notice != null) {
                        item(key = "syllabus_notice") {
                            com.arsdportal.ui.components.SavedListNotice(notice, onRefreshSyllabi)
                        }
                    }
                    if (recommendedItems.isNotEmpty()) {
                        item(key = "my_syllabus_hdr") {
                            SectionHeader("For your course & subjects (${recommendedItems.size})")
                        }
                        items(recommendedItems, key = { "my_${it.url}" }) { item ->
                            val match = matchedMap[item.url]
                            CleanSurfaceCard(
                                borderColor = MaterialTheme.colorScheme.primary,
                                onClick = {
                                    onOpenDocument(
                                        InAppDocument(
                                            title = item.title,
                                            url = item.url,
                                            sourceLabel = "Course Syllabus PDF",
                                            kind = DocumentKind.PDF,
                                            initialSearchQuery = defaultPdfHint
                                        )
                                    )
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.course,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f).padding(end = Spacing.insideCard)
                                    )
                                    if (match != null && match.reason.isNotBlank()) {
                                        Surface(
                                            shape = MaterialTheme.shapes.extraSmall,
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = match.reason,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(Spacing.hairline))
                                val meta = listOf(item.semester, item.department)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                Text(
                                    text = meta.ifBlank { "Open syllabus PDF" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    if (otherItems.isNotEmpty()) {
                        item(key = "syllabi_header") {
                            SectionHeader("Official ARSD & DU syllabus (${otherItems.size})")
                        }
                        items(otherItems, key = { "other_${it.url}" }) { item ->
                            CleanSurfaceCard(
                                onClick = {
                                    onOpenDocument(
                                        InAppDocument(
                                            title = item.title,
                                            url = item.url,
                                            sourceLabel = "Course Syllabus PDF",
                                            kind = DocumentKind.PDF
                                        )
                                    )
                                }
                            ) {
                                Text(
                                    text = item.course,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(Spacing.hairline))
                                val meta = listOf(item.semester, item.department)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                Text(
                                    text = meta.ifBlank { "Open syllabus PDF" },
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
}
