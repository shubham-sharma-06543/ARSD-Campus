package com.arsdportal.ui.notices

import com.arsdportal.ui.theme.ArsdIcons

import android.content.Intent
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arsdportal.AppUiState
import com.arsdportal.data.CollegeNotice
import com.arsdportal.data.CollegeWebsiteClient
import com.arsdportal.data.NoticeCategory
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactDropdownSelector
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.SearchBarField
import com.arsdportal.ui.components.StatusBanner
import com.arsdportal.ui.components.formatRelativeSyncTime
import com.arsdportal.ui.components.TappableIconButton

@Composable
fun NoticesScreen(
    state: AppUiState,
    onRefresh: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (NoticeCategory) -> Unit,
    onOpenNotice: (CollegeNotice) -> Unit,
    onMarkAllRead: () -> Unit
) {
    val context = LocalContext.current
    var sourceFilter by rememberSaveable { mutableStateOf("ALL") }
    var categoryMenuOpen by rememberSaveable { mutableStateOf(false) }
    var sourceMenuOpen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.newNoticeIds) {
        if (sourceFilter == "UNREAD" && state.newNoticeIds.isEmpty()) {
            sourceFilter = "ALL"
        }
    }

    val studentCourse = state.snapshot?.profile?.let {
        it.courseName.ifBlank { it.courseCode }
    }.orEmpty()
    val courseTokens = remember(studentCourse) {
        CollegeWebsiteClient.normalizeCourseText(studentCourse)
            .split(' ')
            .filter { it.length >= 4 && it !in setOf("hons", "prog", "course") }
            .distinct()
    }

    val sourceFiltered = remember(state.notices, sourceFilter, state.newNoticeIds) {
        state.notices.filter { item ->
            when (sourceFilter) {
                "UNREAD" -> item.id in state.newNoticeIds
                "ARSD" -> item.source.contains("arsdcollege", ignoreCase = true)
                "DU" -> item.source.contains("exam.du", ignoreCase = true)
                else -> true
            }
        }
    }

    val categoryCounts = remember(sourceFiltered) {
        val counts = HashMap<NoticeCategory, Int>()
        counts[NoticeCategory.ALL] = sourceFiltered.size
        sourceFiltered.forEach { n ->
            counts[n.category] = (counts[n.category] ?: 0) + 1
        }
        counts
    }

    val sourceOptions = remember(state.notices, state.newNoticeIds) {
        buildList {
            add("ALL" to "All sources")
            if (state.newNoticeIds.isNotEmpty()) {
                add("UNREAD" to "Unread (${state.newNoticeIds.size})")
            }
            val arsdCount = state.notices.count { it.source.contains("arsdcollege", ignoreCase = true) }
            val duCount = state.notices.count { it.source.contains("exam.du", ignoreCase = true) }
            if (arsdCount > 0) add("ARSD" to "ARSD College ($arsdCount)")
            if (duCount > 0) add("DU" to "DU Exams ($duCount)")
        }
    }
    val activeSourceLabel = sourceOptions.firstOrNull { it.first == sourceFilter }?.second ?: "All sources"

    val filtered = remember(sourceFiltered, state.noticeQuery, state.noticeCategory) {
        val q = state.noticeQuery.trim()
        sourceFiltered.filter { item ->
            val catOk = state.noticeCategory == NoticeCategory.ALL || item.category == state.noticeCategory
            val qOk = q.isEmpty() ||
                item.title.contains(q, ignoreCase = true) ||
                item.dateText.contains(q, ignoreCase = true) ||
                item.category.label.contains(q, ignoreCase = true) ||
                item.source.contains(q, ignoreCase = true) ||
                item.attachmentType.contains(q, ignoreCase = true)
            catOk && qOk
        }
    }

    PullRefreshHost(
        isRefreshing = state.noticesLoading,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(Modifier.fillMaxSize()) {
            if (state.noticesLoading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SearchBarField(
                        query = state.noticeQuery,
                        onQueryChange = onQueryChange,
                        placeholder = "Search notices by title or date",
                        clearDescription = "Clear notices search",
                        modifier = Modifier.weight(1f)
                    )
                    TappableIconButton(onClick = onRefresh, enabled = !state.noticesLoading) {
                        Icon(ArsdIcons.Refresh, contentDescription = "Refresh notices")
                    }
                }

                // Clean Category + Source dropdowns using the shared selector
                val categoryOptions = remember(categoryCounts, state.noticeCategory) {
                    NoticeCategory.entries.filter { cat ->
                        cat == NoticeCategory.ALL || (categoryCounts[cat] ?: 0) > 0 || state.noticeCategory == cat
                    }.map { cat ->
                        cat to "${cat.label} (${categoryCounts[cat] ?: 0})"
                    }
                }
                val activeCatLabel = "${state.noticeCategory.label} (${categoryCounts[state.noticeCategory] ?: 0})"
                if (LocalDensity.current.fontScale >= 1.4f) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CompactDropdownSelector(
                            activeLabel = activeCatLabel,
                            options = categoryOptions,
                            selectedKey = state.noticeCategory,
                            onSelect = onCategoryChange,
                            accessibilityLabel = "Filter notices by category",
                            expanded = categoryMenuOpen,
                            onExpandedChange = { categoryMenuOpen = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                        CompactDropdownSelector(
                            activeLabel = activeSourceLabel,
                            options = sourceOptions,
                            selectedKey = sourceFilter,
                            onSelect = { sourceFilter = it },
                            accessibilityLabel = "Filter notices by source",
                            expanded = sourceMenuOpen,
                            onExpandedChange = { sourceMenuOpen = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CompactDropdownSelector(
                            activeLabel = activeCatLabel,
                            options = categoryOptions,
                            selectedKey = state.noticeCategory,
                            onSelect = onCategoryChange,
                            accessibilityLabel = "Filter notices by category",
                            expanded = categoryMenuOpen,
                            onExpandedChange = { categoryMenuOpen = it },
                            modifier = Modifier.weight(1f)
                        )
                        CompactDropdownSelector(
                            activeLabel = activeSourceLabel,
                            options = sourceOptions,
                            selectedKey = sourceFilter,
                            onSelect = { sourceFilter = it },
                            accessibilityLabel = "Filter notices by source",
                            expanded = sourceMenuOpen,
                            onExpandedChange = { sourceMenuOpen = it },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (state.isOffline && state.noticesError.isNullOrBlank()) {
                StatusBanner(
                    message = "You are offline — showing saved notices",
                    isError = false,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            } else if (!state.noticesError.isNullOrBlank()) {
                StatusBanner(
                    message = state.noticesError,
                    isError = state.notices.isEmpty(),
                    actionLabel = "Retry",
                    onAction = onRefresh,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            if (filtered.isEmpty() && !state.noticesLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    EmptyOrErrorState(
                        title = if (state.notices.isEmpty()) "No notices loaded" else "No matching notices",
                        body = if (state.notices.isEmpty()) {
                            if (state.isOffline) {
                                "You are offline and no notices are cached yet. Connect to refresh."
                            } else {
                                "Pull down or tap Refresh to fetch official college and DU notices."
                            }
                        } else {
                            "Try clearing your search or switching Category / Source."
                        },
                        actionLabel = if (state.notices.isEmpty()) "Refresh" else "Reset filters",
                        onAction = {
                            if (state.notices.isEmpty()) {
                                onRefresh()
                            } else {
                                onQueryChange("")
                                onCategoryChange(NoticeCategory.ALL)
                                sourceFilter = "ALL"
                            }
                        }
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val syncText = if (state.noticesFetchedAt > 0L) {
                                "${filtered.size} notices · ${formatRelativeSyncTime(state.noticesFetchedAt)}"
                            } else "From the college website and Delhi University notices"
                            Text(
                                text = syncText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            if (state.newNoticeIds.isNotEmpty()) {
                                TextButton(
                                    onClick = onMarkAllRead,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("Mark ${state.newNoticeIds.size} read")
                                }
                            }
                        }
                    }
                    itemsIndexed(filtered, key = { idx, it -> "${idx}_${it.source}|${it.title}|${it.url}" }) { _, notice ->
                        val isNew = notice.id in state.newNoticeIds
                        val isForCourse = remember(notice.title, courseTokens) {
                            if (courseTokens.isEmpty()) false else {
                                val norm = CollegeWebsiteClient.normalizeCourseText(notice.title)
                                courseTokens.count { norm.contains(it) } >= courseTokens.size.coerceAtMost(2)
                            }
                        }
                        val shareNotice = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "${notice.title}\n${notice.url}")
                            }
                            runCatching { context.startActivity(Intent.createChooser(share, "Share notice")) }
                                .onFailure {
                                    android.widget.Toast.makeText(
                                        context,
                                        "No app available to share this notice.",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            Unit
                        }
                        CleanSurfaceCard(
                            onClick = { onOpenNotice(notice) },
                            borderColor = when {
                                isForCourse -> MaterialTheme.colorScheme.primary
                                isNew -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                else -> MaterialTheme.colorScheme.outlineVariant
                            },
                            modifier = Modifier
                                .animateContentSize()
                                .semantics {
                                    customActions = listOf(
                                        CustomAccessibilityAction("Open notice") {
                                            onOpenNotice(notice)
                                            true
                                        },
                                        CustomAccessibilityAction("Share notice") {
                                            shareNotice()
                                            true
                                        }
                                    )
                                }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.weight(1f).padding(top = 4.dp)
                                ) {
                                    if (isNew) {
                                        Surface(
                                            shape = MaterialTheme.shapes.extraSmall,
                                            color = MaterialTheme.colorScheme.tertiaryContainer
                                        ) {
                                            Text(
                                                text = "NEW",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = MaterialTheme.shapes.extraSmall,
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                    ) {
                                        Text(
                                            text = notice.category.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (isForCourse) {
                                        Surface(
                                            shape = MaterialTheme.shapes.extraSmall,
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Text(
                                                text = "For you",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = listOf(notice.dateText, notice.attachmentType)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TappableIconButton(
                                    onClick = shareNotice
                                ) {
                                    Icon(
                                        imageVector = ArsdIcons.Share,
                                        contentDescription = "Share notice ${notice.title}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = notice.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (notice.source.contains("exam.du", true)) "DU Examination Branch" else "ARSD College",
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

