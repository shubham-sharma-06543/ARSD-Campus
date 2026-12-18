package com.arsdportal.ui.attendance

import com.arsdportal.ui.theme.ArsdIcons
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arsdportal.AppUiState
import com.arsdportal.data.AttendancePlanner
import com.arsdportal.data.AttendanceSummary
import com.arsdportal.data.AttendanceSortOption
import com.arsdportal.data.DataFreshness
import com.arsdportal.data.PaperAttendance
import com.arsdportal.data.PaperCategory
import com.arsdportal.data.Snapshot
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactDropdownSelector
import com.arsdportal.ui.components.DecorativeProgressBar
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PortalStatusBanners
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.SearchBarField
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.StatusBanner
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.components.TappableIconButton
import com.arsdportal.ui.components.formatPercent
import com.arsdportal.ui.components.formatRelativeSyncTime
import com.arsdportal.ui.theme.LocalSemanticColors
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttendanceListScreen(
    state: AppUiState,
    onRefresh: () -> Unit,
    onSelectPaper: (PaperAttendance) -> Unit,
    onSignInAgain: () -> Unit = {}
) {
    val snap = state.snapshot
    val sem = LocalSemanticColors.current
    val target = state.targetAttendancePercent.toDouble()

    if (snap == null) {
        PullRefreshHost(
            isRefreshing = state.syncing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                if (state.syncing) LinearProgressIndicator(Modifier.fillMaxWidth())
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PortalStatusBanners(
                        sessionExpired = state.sessionExpired,
                        isOffline = state.isOffline,
                        syncError = state.syncError,
                        onRefresh = onRefresh,
                        onSignInAgain = onSignInAgain
                    )
                }
                EmptyOrErrorState(
                    title = if (state.syncing) "Loading attendance..." else "Attendance unavailable",
                    body = state.syncError ?: "Pull down or tap Refresh to load your attendance from the college portal.",
                    actionLabel = if (!state.syncing) "Refresh" else null,
                    onAction = onRefresh
                )
            }
        }
        return
    }

    if (snap.attendance.isEmpty()) {
        PullRefreshHost(
            isRefreshing = state.syncing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                if (state.syncing) LinearProgressIndicator(Modifier.fillMaxWidth())
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PortalStatusBanners(
                        sessionExpired = state.sessionExpired,
                        isOffline = state.isOffline,
                        syncError = state.syncError,
                        partialWarnings = visiblePartialWarnings(snap),
                        onRefresh = onRefresh,
                        onSignInAgain = onSignInAgain
                    )
                }
                EmptyOrErrorState(
                    title = "No attendance recorded yet",
                    body = "The college portal returned an empty attendance sheet for this semester.",
                    actionLabel = "Refresh",
                    onAction = onRefresh
                )
            }
        }
        return
    }

    var filter by rememberSaveable { mutableStateOf("ALL") }
    var sortOption by rememberSaveable { mutableStateOf(AttendanceSortOption.LOWEST_FIRST) }
    var query by rememberSaveable { mutableStateOf("") }
    var sortMenuOpen by rememberSaveable { mutableStateOf(false) }

    val shortCount = remember(snap.attendance, target) {
        snap.attendance.count { it.isShort(target) }
    }
    val theoryCount = remember(snap.attendance) {
        snap.attendance.count { it.category == PaperCategory.THEORY }
    }
    val practicalCount = remember(snap.attendance) {
        snap.attendance.count { it.category == PaperCategory.PRACTICAL }
    }
    val tutorialCount = remember(snap.attendance) {
        snap.attendance.count { it.category == PaperCategory.TUTORIAL }
    }

    val filterOptions = remember(
        snap.attendance.size,
        shortCount,
        theoryCount,
        practicalCount,
        tutorialCount,
        state.targetAttendancePercent
    ) {
        buildList {
            add("ALL" to "All (${snap.attendance.size})")
            add("SHORT" to "Below ${state.targetAttendancePercent}% ($shortCount)")
            if (theoryCount > 0) add("THEORY" to "Theory ($theoryCount)")
            if (practicalCount > 0) add("PRACTICAL" to "Practical ($practicalCount)")
            if (tutorialCount > 0) add("TUTORIAL" to "Tutorial ($tutorialCount)")
        }
    }

    LaunchedEffect(filterOptions, snap.attendance.size) {
        if (filterOptions.none { it.first == filter }) filter = "ALL"
        if (snap.attendance.size <= 4 && query.isNotEmpty()) query = ""
    }

    val filteredPapers = remember(snap.attendance, filter, sortOption, query, target) {
        val base = when (filter) {
            "SHORT" -> snap.attendance.filter { it.isShort(target) }
            "THEORY" -> snap.attendance.filter { it.category == PaperCategory.THEORY }
            "PRACTICAL" -> snap.attendance.filter { it.category == PaperCategory.PRACTICAL }
            "TUTORIAL" -> snap.attendance.filter { it.category == PaperCategory.TUTORIAL }
            else -> snap.attendance
        }
        val searched = if (query.isBlank()) base else {
            val q = query.trim().lowercase(Locale.US)
            base.filter {
                it.paperName.lowercase(Locale.US).contains(q) ||
                    it.faculty.lowercase(Locale.US).contains(q)
            }
        }
        when (sortOption) {
            AttendanceSortOption.LOWEST_FIRST -> searched.sortedWith(
                compareBy<PaperAttendance>({ !it.hasClasses }, { it.percentExact }, { it.paperName })
            )
            AttendanceSortOption.HIGHEST_FIRST -> searched.sortedWith(
                compareByDescending<PaperAttendance> { if (it.hasClasses) it.percentExact else -1.0 }
                    .thenBy { it.paperName }
            )
            AttendanceSortOption.NAME_AZ -> searched.sortedWith(
                compareBy({ it.paperName }, { it.category.ordinal })
            )
        }
    }

    fun cycleSort() {
        val entries = AttendanceSortOption.entries
        sortOption = entries[(entries.indexOf(sortOption) + 1) % entries.size]
    }

    PullRefreshHost(
        isRefreshing = state.syncing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (state.syncing) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            }
            if (state.sessionExpired ||
                state.isOffline ||
                state.freshness == DataFreshness.OFFLINE ||
                !state.syncError.isNullOrBlank() ||
                snap.partialWarnings.isNotEmpty()
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PortalStatusBanners(
                            sessionExpired = state.sessionExpired,
                            isOffline = state.isOffline || state.freshness == DataFreshness.OFFLINE,
                            syncError = state.syncError,
                            partialWarnings = visiblePartialWarnings(snap),
                            onRefresh = onRefresh,
                            onSignInAgain = onSignInAgain
                        )
                    }
                }
            }

            // Attendance Summary Card (per paper type, college's own figure)
            item {
                val board = remember(snap) { AttendanceSummary.board(snap) }
                val hasClasses = board.hasAnyClasses
                val isShort = hasClasses && (board.statusPercent ?: 0.0) < target
                val lowestShort = remember(snap, target) {
                    AttendancePlanner.shortPapers(snap, target).minByOrNull { it.percent }
                }
                val anyShortage = isShort || lowestShort != null

                CleanSurfaceCard(
                    containerColor = if (isShort) {
                        sem.warningContainer.copy(alpha = 0.3f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    borderColor = if (isShort) sem.warning else MaterialTheme.colorScheme.outlineVariant,
                    shadowElevation = 2.dp,
                    modifier = Modifier.semantics {
                        customActions = buildList {
                            add(
                                CustomAccessibilityAction("Refresh attendance") {
                                    onRefresh()
                                    true
                                }
                            )
                            if (shortCount > 0) {
                                add(
                                    CustomAccessibilityAction(
                                        if (filter == "SHORT") "Show all subjects"
                                        else "Show subjects below ${state.targetAttendancePercent}%"
                                    ) {
                                        filter = if (filter == "SHORT") "ALL" else "SHORT"
                                        true
                                    }
                                )
                            }
                            add(
                                CustomAccessibilityAction("Change sort order, currently ${sortOption.label}") {
                                    cycleSort()
                                    true
                                }
                            )
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Attendance",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.semantics { heading() }
                                )
                                if (hasClasses) {
                                    Surface(
                                        shape = MaterialTheme.shapes.extraSmall,
                                        color = if (anyShortage) sem.warningContainer else sem.successContainer
                                    ) {
                                        Text(
                                            text = if (anyShortage) "Shortage" else "On track",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (anyShortage) sem.warning else sem.success,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            if (hasClasses) {
                                Text(
                                    text = board.caption,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                board.lines.forEach { line ->
                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .semantics(mergeDescendants = true) {},
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = line.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                text = line.attribution,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (line.fromCollege) {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                } else {
                                                    sem.warning
                                                }
                                            )
                                        }
                                        Text(
                                            text = line.percentText,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                board.emptyLines.forEach { line ->
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${line.label}: nothing recorded yet",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (board.secondaryText.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = board.secondaryText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (board.note.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = board.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sem.warning
                                    )
                                }
                            } else {
                                Text(
                                    text = formatRelativeSyncTime(snap.fetchedAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TappableIconButton(onClick = onRefresh, enabled = !state.syncing) {
                            Icon(ArsdIcons.Refresh, contentDescription = "Refresh attendance")
                        }
                    }

                    if (hasClasses) {
                        Spacer(Modifier.height(10.dp))
                        SubtleDivider()
                        Spacer(Modifier.height(8.dp))
                        val advice = remember(snap, state.targetAttendancePercent, lowestShort) {
                            AttendanceSummary.adviceLine(snap, state.targetAttendancePercent, lowestShort)
                        }
                        Text(
                            text = advice,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = if (anyShortage) sem.warning else sem.success
                        )
                    }
                }
            }

            // Filter Pills Strip + Sort Selector (all >= 48dp touch targets, zero truncation)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // These wrap rather than scroll. At 1.5x text the third pill sat off the
                    // right edge with its word cut, and a filter a student cannot see is a filter
                    // they will not use. Wrapping keeps every one of them on screen.
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        filterOptions.forEach { (key, label) ->
                            val selected = key == filter
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .selectable(
                                        selected = selected,
                                        role = Role.Tab,
                                        onClick = { filter = key }
                                    ),
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                )
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val stackSort = LocalDensity.current.fontScale >= 1.4f || maxWidth < 330.dp
                        if (stackSort) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${filteredPapers.size} subject${if (filteredPapers.size == 1) "" else "s"}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.semantics { heading() }
                                )
                                CompactDropdownSelector(
                                    activeLabel = sortOption.label,
                                    options = AttendanceSortOption.entries.map { it to it.label },
                                    selectedKey = sortOption,
                                    onSelect = { sortOption = it },
                                    accessibilityLabel = "Sort subjects",
                                    expanded = sortMenuOpen,
                                    onExpandedChange = { sortMenuOpen = it },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${filteredPapers.size} subject${if (filteredPapers.size == 1) "" else "s"}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .semantics { heading() }
                                )
                                CompactDropdownSelector(
                                    activeLabel = sortOption.label,
                                    options = AttendanceSortOption.entries.map { it to it.label },
                                    selectedKey = sortOption,
                                    onSelect = { sortOption = it },
                                    accessibilityLabel = "Sort subjects",
                                    expanded = sortMenuOpen,
                                    onExpandedChange = { sortMenuOpen = it },
                                    modifier = Modifier.width(172.dp)
                                )
                            }
                        }
                    }

                    if (snap.attendance.size > 4) {
                        SearchBarField(
                            query = query,
                            onQueryChange = { query = it },
                            placeholder = "Search subject or teacher",
                            clearDescription = "Clear attendance search",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (filteredPapers.isEmpty()) {
                item {
                    CleanSurfaceCard {
                        EmptyOrErrorState(
                            title = "No matching subjects",
                            body = if (filter == "SHORT") {
                                "Every subject is currently at or above ${state.targetAttendancePercent}%."
                            } else {
                                "Try clearing your search or switching the filter."
                            },
                            actionLabel = if (filter != "ALL" || query.isNotEmpty()) "Reset filters" else null,
                            onAction = {
                                filter = "ALL"
                                query = ""
                            }
                        )
                    }
                }
            }

            itemsIndexed(filteredPapers, key = { idx, it -> "${it.id}|${it.paperName}|$idx" }) { _, paper ->
                val plan = AttendancePlanner.plan(paper, target)
                val isShort = paper.hasClasses && !plan.safe
                val metaLine = buildString {
                    append(paper.category.label)
                    if (paper.hasClasses) {
                        append(" · ${paper.effectiveAttended} of ${paper.effectiveHeld}")
                    } else {
                        append(" · No classes yet")
                    }
                    if (paper.totalBenefit > 0) {
                        append(" · +${paper.totalBenefit} credit")
                    }
                }
                CleanSurfaceCard(
                    onClick = { onSelectPaper(paper) },
                    borderColor = if (isShort) sem.warning else MaterialTheme.colorScheme.outlineVariant,
                    shadowElevation = 1.dp,
                    modifier = Modifier.semantics {
                        customActions = listOf(
                            CustomAccessibilityAction("Open attendance planner for ${paper.paperName}") {
                                onSelectPaper(paper)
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
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = paper.paperName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = metaLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (paper.faculty.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = paper.faculty,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier.widthIn(max = 132.dp)
                        ) {
                            Text(
                                text = if (paper.hasClasses) formatPercent(paper.percentExact) else "--",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    !paper.hasClasses -> MaterialTheme.colorScheme.onSurfaceVariant
                                    isShort -> sem.warning
                                    else -> sem.success
                                }
                            )
                            if (paper.hasClasses) {
                                Spacer(Modifier.height(2.dp))
                                Surface(
                                    shape = MaterialTheme.shapes.extraSmall,
                                    color = if (isShort) sem.warningContainer else sem.successContainer
                                ) {
                                    Text(
                                        text = if (isShort) "Need ${plan.mustAttend} more" else "Can miss ${plan.canMiss}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isShort) sem.warning else sem.success,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (paper.hasClasses) {
                        Spacer(Modifier.height(10.dp))
                        DecorativeProgressBar(
                            fraction = (paper.percentExact / 100.0).toFloat(),
                            isWarning = isShort
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SubjectDetailScreen(
    paperId: String,
    state: AppUiState,
    onOpenStudy: (String) -> Unit = {},
    onOpenSyllabus: () -> Unit = {}
) {
    val sem = LocalSemanticColors.current
    val paper = state.snapshot?.attendance?.firstOrNull { it.id == paperId }
    if (paper == null) {
        EmptyOrErrorState(
            title = "Subject not found",
            body = "This subject is not in the latest attendance record."
        )
        return
    }

    val target = state.targetAttendancePercent.toDouble()
    val plan = AttendancePlanner.plan(paper, target)
    var attendExtra by rememberSaveable(paperId) { mutableIntStateOf(0) }
    var missExtra by rememberSaveable(paperId) { mutableIntStateOf(0) }
    val projectedPercent = AttendancePlanner.project(
        attended = paper.effectiveAttended,
        held = paper.effectiveHeld,
        attendExtra = attendExtra,
        missExtra = missExtra
    )
    val projectedHeld = paper.effectiveHeld + attendExtra + missExtra
    val projectedAttended = paper.effectiveAttended + attendExtra

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        val detailWarnings = visiblePartialWarnings(state.snapshot)
        if (detailWarnings.isNotEmpty()) {
            item {
                StatusBanner(
                    message = detailWarnings.joinToString(" "),
                    isError = false
                )
            }
        }

        // Official summary card
        item {
            val isShort = paper.hasClasses && !plan.safe
            val animatedRing by animateFloatAsState(
                targetValue = if (paper.hasClasses) (paper.percentExact / 100.0).toFloat().coerceIn(0f, 1f) else 0f,
                animationSpec = tween(durationMillis = 650),
                label = "subject_detail_ring"
            )
            CleanSurfaceCard(
                borderColor = if (isShort) sem.warning else MaterialTheme.colorScheme.outlineVariant,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .animateContentSize()
                    .semantics {
                        customActions = listOf(
                            CustomAccessibilityAction("Open Notes and PYQs for ${paper.paperName}") {
                                onOpenStudy(paper.paperName)
                                true
                            },
                            CustomAccessibilityAction("Open Syllabus") {
                                onOpenSyllabus()
                                true
                            }
                        )
                    }
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clearAndSetSemantics { },
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                progress = { animatedRing },
                                color = if (isShort) sem.warning else MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                strokeWidth = 6.dp,
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = paper.paperName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.semantics { heading() }
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = listOfNotNull(
                                    paper.category.label,
                                    paper.faculty.takeIf { it.isNotBlank() }
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = if (paper.hasClasses) formatPercent(paper.percentExact) else "No classes yet",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            color = when {
                                !paper.hasClasses -> MaterialTheme.colorScheme.onSurfaceVariant
                                isShort -> sem.warning
                                else -> sem.success
                            }
                        )
                        if (paper.hasClasses) {
                            Text(
                                text = if (paper.totalBenefit > 0) {
                                    "${paper.effectiveAttended} of ${paper.effectiveHeld} classes · +${paper.totalBenefit} credit"
                                } else {
                                    "${paper.effectiveAttended} of ${paper.effectiveHeld} classes"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (paper.hasClasses) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (plan.safe) {
                                "You can miss ${plan.canMiss} more class${if (plan.canMiss == 1) "" else "es"} and stay at or above ${state.targetAttendancePercent}%."
                            } else {
                                "Attend the next ${plan.mustAttend} class${if (plan.mustAttend == 1) "" else "es"} in a row to reach ${state.targetAttendancePercent}%."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isShort) sem.warning else sem.success
                        )
                        val iaMax = state.snapshot.marks.firstOrNull { markRow ->
                            (paper.paperCode.isNotBlank() && markRow.paperCode.equals(paper.paperCode, ignoreCase = true)) ||
                                markRow.paperName.equals(paper.paperName, ignoreCase = true)
                        }?.maxIa?.trim()?.toDoubleOrNull()?.toInt()
                        val markAward = if (iaMax != null && com.arsdportal.data.AttendanceMarks.carriesAttendanceMarks(paper.category)) {
                            com.arsdportal.data.AttendanceMarks.award(paper.percentExact, iaMax)
                        } else null
                        if (markAward != null) {
                            Spacer(Modifier.height(4.dp))
                            val earnedStr = if (markAward.earned <= 0.0) {
                                "0"
                            } else {
                                String.format(Locale.US, "%.1f", markAward.earned).trimEnd('0').trimEnd('.')
                            }
                            Text(
                                text = "This counts as $earnedStr of ${markAward.outOf} IA attendance marks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onOpenStudy(paper.paperName) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = ArsdIcons.MenuBook,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Notes & PYQs", maxLines = 2, softWrap = true)
                    }
                    OutlinedButton(
                        onClick = onOpenSyllabus,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = ArsdIcons.School,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Syllabus", maxLines = 2, softWrap = true)
                    }
                }
            }
        }

        // Interactive What-If Attendance Planner
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f).padding(end = 8.dp)) {
                    SectionHeader("What-if attendance planner")
                }
                Text(
                    text = "Target ${state.targetAttendancePercent}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            CleanSurfaceCard(
                modifier = Modifier.semantics {
                    customActions = buildList {
                        add(
                            CustomAccessibilityAction("Add 1 attended class") {
                                if (attendExtra < 60) attendExtra++
                                true
                            }
                        )
                        add(
                            CustomAccessibilityAction("Add 5 attended classes") {
                                attendExtra = (attendExtra + 5).coerceAtMost(60)
                                true
                            }
                        )
                        add(
                            CustomAccessibilityAction("Add 1 missed class") {
                                if (missExtra < 60) missExtra++
                                true
                            }
                        )
                        add(
                            CustomAccessibilityAction("Add 5 missed classes") {
                                missExtra = (missExtra + 5).coerceAtMost(60)
                                true
                            }
                        )
                        if (attendExtra > 0 || missExtra > 0) {
                            add(
                                CustomAccessibilityAction("Reset projection") {
                                    attendExtra = 0
                                    missExtra = 0
                                    true
                                }
                            )
                        }
                    }
                }
            ) {
                Text(
                    text = "Try out future classes here — nothing changes on the college portal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                val largeText = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.4f
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (maxWidth < 330.dp || largeText) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            StepperColumn(
                                label = "Attend next",
                                value = attendExtra,
                                onDecrement = { if (attendExtra > 0) attendExtra-- },
                                onIncrement = { if (attendExtra < 60) attendExtra++ },
                                modifier = Modifier.fillMaxWidth()
                            )
                            StepperColumn(
                                label = "Miss next",
                                value = missExtra,
                                onDecrement = { if (missExtra > 0) missExtra-- },
                                onIncrement = { if (missExtra < 60) missExtra++ },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StepperColumn(
                                label = "Attend next",
                                value = attendExtra,
                                onDecrement = { if (attendExtra > 0) attendExtra-- },
                                onIncrement = { if (attendExtra < 60) attendExtra++ },
                                modifier = Modifier.weight(1f)
                            )
                            StepperColumn(
                                label = "Miss next",
                                value = missExtra,
                                onDecrement = { if (missExtra > 0) missExtra-- },
                                onIncrement = { if (missExtra < 60) missExtra++ },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                SubtleDivider()
                Spacer(Modifier.height(10.dp))
                val projLow = projectedHeld > 0 && projectedPercent < target
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        Modifier
                            .weight(1f)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    ) {
                        Text(
                            text = "Projected attendance",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (projectedHeld > 0) {
                                "${formatPercent(projectedPercent)} ($projectedAttended of $projectedHeld)" +
                                    if (projLow) " · below ${state.targetAttendancePercent}%" else " · on track"
                            } else "No classes",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (projLow) sem.warning else sem.success
                        )
                    }
                    if (attendExtra > 0 || missExtra > 0) {
                        TextButton(
                            onClick = { attendExtra = 0; missExtra = 0 },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Reset")
                        }
                    }
                }
            }
        }

        // Monthly breakdown
        if (paper.months.isNotEmpty()) {
            item { SectionHeader("Monthly record") }
            item {
                CleanSurfaceCard {
                    paper.months.forEachIndexed { idx, m ->
                        if (idx > 0) SubtleDivider()
                        val monthLow = m.effectiveHeld > 0 &&
                            (m.effectiveAttended * 100.0 / m.effectiveHeld) < target
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) {}
                                .padding(vertical = if (idx == 0) 0.dp else 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = m.month.ifBlank { "Month ${idx + 1}" },
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                val monthPct = if (m.effectiveHeld > 0) {
                                    formatPercent(m.effectiveAttended * 100.0 / m.effectiveHeld)
                                } else "--"
                                Text(
                                    text = "${m.effectiveAttended}/${m.effectiveHeld} ($monthPct)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = when {
                                        m.effectiveHeld <= 0 -> MaterialTheme.colorScheme.onSurfaceVariant
                                        monthLow -> sem.warning
                                        else -> sem.success
                                    }
                                )
                            }
                            if (m.effectiveHeld > 0) {
                                Spacer(Modifier.height(6.dp))
                                DecorativeProgressBar(
                                    fraction = (m.effectiveAttended.toFloat() / m.effectiveHeld.toFloat()),
                                    isWarning = monthLow
                                )
                            }
                            val benefits = buildList {
                                if (m.medical > 0) add("medical ${m.medical}")
                                if (m.eca > 0) add("extra-curricular activities ${m.eca}")
                                if (m.sports > 0) add("sports ${m.sports}")
                                if (m.ncc > 0) add("National Cadet Corps ${m.ncc}")
                                if (m.nss > 0) add("National Service Scheme ${m.nss}")
                            }
                            if (benefits.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Classes attended ${m.attended} of ${m.held} · benefit classes: ${benefits.joinToString(", ")}" +
                                        if (m.totalAttendedWithBenefit > 0) " · total with benefit ${m.totalAttendedWithBenefit}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepperColumn(
    label: String,
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDecrement,
                    enabled = value > 0,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .semantics { contentDescription = "Decrease $label" }
                ) {
                    Text("-", style = MaterialTheme.typography.titleMedium, modifier = Modifier.clearAndSetSemantics { })
                }
                Text(
                    text = value.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics {
                        contentDescription = "$label: $value classes"
                    }
                )
                OutlinedButton(
                    onClick = onIncrement,
                    enabled = value < 60,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .semantics { contentDescription = "Increase $label" }
                ) {
                    Text("+", style = MaterialTheme.typography.titleMedium, modifier = Modifier.clearAndSetSemantics { })
                }
            }
        }
    }
}

internal fun visiblePartialWarnings(snapshot: Snapshot?): List<String> =
    snapshot?.partialWarnings?.filter { it.isNotBlank() }.orEmpty()
