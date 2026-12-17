package com.arsdportal.ui.notices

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arsdportal.AppUiState
import com.arsdportal.R
import com.arsdportal.data.CollegeNotice
import com.arsdportal.data.CollegeWebsiteClient
import com.arsdportal.data.NoticeCategory
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.SearchBarField
import com.arsdportal.ui.components.StatusBanner
import com.arsdportal.ui.components.TappableIconButton
import com.arsdportal.ui.components.formatRelativeAge
import com.arsdportal.ui.theme.LocalReduceMotion
import com.arsdportal.ui.theme.Spacing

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

    // Read before the list is built: a resource lookup is composable, and the list is built inside
    // remember { }, which is not.
    val allSourcesLabel = stringResource(R.string.notices_source_all)
    val unreadLabel = stringResource(R.string.notices_source_unread)
    val arsdLabel = stringResource(R.string.notices_source_arsd)
    val duLabel = stringResource(R.string.notices_source_du)
    val sourceOptions = remember(state.notices, state.newNoticeIds, allSourcesLabel, unreadLabel, arsdLabel, duLabel) {
        buildList {
            add("ALL" to allSourcesLabel)
            if (state.newNoticeIds.isNotEmpty()) {
                add("UNREAD" to unreadLabel)
            }
            val arsdCount = state.notices.count { it.source.contains("arsdcollege", ignoreCase = true) }
            val duCount = state.notices.count { it.source.contains("exam.du", ignoreCase = true) }
            if (arsdCount > 0) add("ARSD" to arsdLabel)
            if (duCount > 0) add("DU" to duLabel)
        }
    }
    val activeSourceLabel = sourceOptions.firstOrNull { it.first == sourceFilter }?.second ?: allSourcesLabel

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
                verticalArrangement = Arrangement.spacedBy(Spacing.insideCard)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SearchBarField(
                        query = state.noticeQuery,
                        onQueryChange = onQueryChange,
                        placeholder = stringResource(R.string.notices_search_hint),
                        clearDescription = stringResource(R.string.notices_search_clear),
                        modifier = Modifier.weight(1f)
                    )
                    TappableIconButton(onClick = onRefresh, enabled = !state.noticesLoading) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.notices_refresh))
                    }
                }

                // Clean Category + Source dropdowns using the shared selector
                val categoryOptions = remember(categoryCounts, state.noticeCategory) {
                    NoticeCategory.entries.filter { cat ->
                        cat == NoticeCategory.ALL || (categoryCounts[cat] ?: 0) > 0 || state.noticeCategory == cat
                    }.map { cat -> cat to cat.label }
                }
                // Chips rather than two half-width dropdowns. A dropdown hides every choice but one
                // and cuts its value to a single line, so at a large text size the filter read
                // "Skill Enhan..." and the student could not see what he had chosen. A wrapping chip
                // row shows every choice, says which is on, and takes the width it needs.
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.small),
                    verticalArrangement = Arrangement.spacedBy(Spacing.small)
                ) {
                    sourceOptions.forEach { (key, label) ->
                        FilterChip(
                            selected = sourceFilter == key,
                            onClick = { sourceFilter = key },
                            label = { Text(label) }
                        )
                    }
                }
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.small),
                    verticalArrangement = Arrangement.spacedBy(Spacing.small)
                ) {
                    categoryOptions.forEach { (cat, label) ->
                        FilterChip(
                            selected = state.noticeCategory == cat,
                            onClick = { onCategoryChange(cat) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            if (state.isOffline && state.noticesError.isNullOrBlank()) {
                StatusBanner(
                    message = stringResource(R.string.notices_offline),
                    isError = false,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            } else if (!state.noticesError.isNullOrBlank()) {
                StatusBanner(
                    message = state.noticesError,
                    isError = state.notices.isEmpty(),
                    actionLabel = stringResource(R.string.notices_retry),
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
                        title = if (state.notices.isEmpty()) stringResource(R.string.notices_empty_title) else stringResource(R.string.notices_empty_filtered),
                        body = if (state.notices.isEmpty()) {
                            if (state.isOffline) {
                                stringResource(R.string.notices_empty_offline)
                            } else {
                                stringResource(R.string.notices_empty_first_run)
                            }
                        } else {
                            stringResource(R.string.notices_empty_filtered_body)
                        },
                        actionLabel = if (state.notices.isEmpty()) stringResource(R.string.notices_action_refresh) else stringResource(R.string.notices_action_reset),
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
                    verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val syncText = if (state.noticesFetchedAt > 0L) {
                                "${pluralStringResource(R.plurals.notices, filtered.size, filtered.size)} · Checked ${formatRelativeAge(state.noticesFetchedAt)}"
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
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        if (state.newNoticeIds.size == 1) stringResource(R.string.notices_mark_one)
                                        else stringResource(R.string.notices_mark_all, state.newNoticeIds.size)
                                    )
                                }
                            }
                        }
                    }
                    itemsIndexed(filtered, key = { index, item -> "${item.source}|${item.title}|${item.url}#$index" }) { _, notice ->
                        val isNew = notice.id in state.newNoticeIds
                        val isForCourse = remember(notice.title, courseTokens) {
                            if (courseTokens.isEmpty()) false else {
                                val norm = CollegeWebsiteClient.normalizeCourseText(notice.title)
                                courseTokens.count { norm.contains(it) } >= courseTokens.size.coerceAtMost(2)
                            }
                        }
                        CleanSurfaceCard(
                            onClick = { onOpenNotice(notice) },
                            borderColor = if (isForCourse) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            // One stop per notice: without this the title, the date and the badges
                            // were three fragments a reader had to walk through for one notice.
                            modifier = Modifier
                                // Reduced motion: the card takes its new size at once instead of
                                // growing into it, which is the same information without travel.
                                .then(
                                    if (LocalReduceMotion.current) Modifier
                                    else Modifier.animateContentSize()
                                )
                                .semantics(mergeDescendants = true) {}
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(Spacing.small),
                                    verticalArrangement = Arrangement.spacedBy(Spacing.tight),
                                    modifier = Modifier.weight(1f).padding(top = Spacing.tight)
                                ) {
                                    if (isNew) {
                                        Surface(
                                            shape = MaterialTheme.shapes.extraSmall,
                                            color = MaterialTheme.colorScheme.tertiaryContainer
                                        ) {
                                            Text(
                                                text = stringResource(R.string.notices_badge_new),
                                                style = MaterialTheme.typography.labelSmall,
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
                                                text = stringResource(R.string.notices_badge_course),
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
                                    onClick = {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "${notice.title}\n${notice.url}")
                                        }
                                        runCatching { context.startActivity(Intent.createChooser(share, "Share notice")) }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Share,
                                        contentDescription = stringResource(R.string.notices_share, notice.title),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = notice.title,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(Spacing.tight))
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
