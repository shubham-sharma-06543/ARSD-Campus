package com.arsdportal.ui.attendance

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arsdportal.AppUiState
import com.arsdportal.data.AttendancePlanner
import com.arsdportal.data.AttendanceSortOption
import com.arsdportal.data.DataFreshness
import com.arsdportal.data.PaperAttendance
import com.arsdportal.data.PaperCategory
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.DecorativeProgressBar
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.StatusBanner
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.components.formatPercent
import com.arsdportal.ui.components.formatRelativeSyncTime
import com.arsdportal.ui.theme.LocalSemanticColors
import java.util.Locale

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
            Column(Modifier.fillMaxSize()) {
                if (state.syncing) LinearProgressIndicator(Modifier.fillMaxWidth())
                EmptyOrErrorState(
                    title = "Attendance unavailable",
                    body = state.syncError ?: "Pull down or tap Refresh to download your attendance from the college portal.",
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
            Column(Modifier.fillMaxSize()) {
                if (state.syncing) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (state.sessionExpired) {
                    StatusBanner(
                        message = "Session expired — cached records shown",
                        isError = true,
                        actionLabel = "Sign in",
                        onAction = onSignInAgain,
                        modifier = Modifier.padding(16.dp)
                    )
                } else if (!state.syncError.isNullOrBlank()) {
                    StatusBanner(
                        message = state.syncError,
                        isError = true,
                        actionLabel = "Retry",
                        onAction = onRefresh,
                        modifier = Modifier.padding(16.dp)
                    )
                }
                EmptyOrErrorState(
                    title = "No attendance recorded yet",
                    body = "The college portal returned an empty attendance sheet for this session.",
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
    var filterMenuOpen by remember { mutableStateOf(false) }
    var sortMenuOpen by remember { mutableStateOf(false) }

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

    val filterOptions = remember(snap.attendance.size, shortCount, theoryCount, practicalCount, tutorialCount, state.targetAttendancePercent) {
        buildList {
            add("ALL" to "All (${snap.attendance.size})")
            add("SHORT" to "Below ${state.targetAttendancePercent}% ($shortCount)")
            if (theoryCount > 0) add("THEORY" to "Theory ($theoryCount)")
            if (practicalCount > 0) add("PRACTICAL" to "Practical ($practicalCount)")
            if (tutorialCount > 0) add("TUTORIAL" to "Tutorial ($tutorialCount)")
        }
    }
    val activeFilterLabel = filterOptions.firstOrNull { it.first == filter }?.second ?: "All (${snap.attendance.size})"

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
            base.filter { it.paperName.lowercase(Locale.US).contains(q) || it.faculty.lowercase(Locale.US).contains(q) }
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

    PullRefreshHost(
        isRefreshing = state.syncing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
        if (state.syncing) {
            item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        }
        if (state.sessionExpired) {
            item {
                StatusBanner(
                    message = "Session expired — cached records shown",
                    isError = true,
                    actionLabel = "Sign in",
                    onAction = onSignInAgain
                )
            }
        } else if (state.isOffline) {
            item { StatusBanner(message = "You are offline — showing saved attendance", isError = false) }
        } else if (state.freshness == DataFreshness.OFFLINE && !state.syncError.isNullOrBlank()) {
            item { StatusBanner(message = state.syncError, isError = false) }
        } else if (!state.syncError.isNullOrBlank()) {
            item { StatusBanner(message = state.syncError, isError = true, actionLabel = "Retry", onAction = onRefresh) }
        }

        // Overall attendance card
        item {
            val hasClasses = snap.overallHeld > 0
            val isShort = hasClasses && snap.overallPercentExact < target
            CleanSurfaceCard(
                containerColor = if (isShort) sem.warningContainer.copy(alpha = 0.3f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
                borderColor = if (isShort) sem.warning else MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        Modifier
                            .weight(1f)
                            .semantics(mergeDescendants = true) {}
                    ) {
                        Text(
                            text = "Overall attendance",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (hasClasses) formatPercent(snap.overallPercentExact) else "No classes yet",
                            style = MaterialTheme.typography.titleLarge,
                            color = if (isShort) sem.warning else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (hasClasses) {
                                "${snap.overallAttended} of ${snap.overallHeld} classes · Target ${state.targetAttendancePercent}%"
                            } else {
                                formatRelativeSyncTime(snap.fetchedAt)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onRefresh, enabled = !state.syncing) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh attendance")
                    }
                }
                if (hasClasses) {
                    Spacer(Modifier.height(10.dp))
                    DecorativeProgressBar(
                        fraction = (snap.overallPercentExact / 100.0).toFloat(),
                        isWarning = isShort
                    )
                    Spacer(Modifier.height(8.dp))
                    val overallPlan = remember(snap, target) { AttendancePlanner.overallPlan(snap, target) }
                    val bonus = remember(snap) { AttendancePlanner.rewardMarks(snap.overallPercentExact) }
                    val advice = if (overallPlan.safe) {
                        "Safe overall (can miss ${overallPlan.canMiss} lectures)"
                    } else {
                        "Attend ${overallPlan.mustAttend} consecutive lectures for ${state.targetAttendancePercent}%"
                    }
                    Text(
                        text = "$advice · IA Marks ${String.format(Locale.US, "%.1f", bonus)}/6",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isShort) sem.warning else sem.success
                    )
                    val tightestSafe = remember(snap, target) {
                        snap.attendance
                            .filter { it.hasClasses }
                            .map { it to AttendancePlanner.plan(it, target) }
                            .filter { it.second.safe }
                            .minByOrNull { it.second.canMiss }
                    }
                    if (tightestSafe != null) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Weekly buffer: ${tightestSafe.first.paperName} (can miss ${tightestSafe.second.canMiss})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Clean Filter + Sort Dropdowns + Search bar (uncluttered)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { filterMenuOpen = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = "Filter subjects: $activeFilterLabel" }
                        ) {
                            Text(
                                text = activeFilterLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = filterMenuOpen,
                            onDismissRequest = { filterMenuOpen = false }
                        ) {
                            filterOptions.forEach { (key, label) ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = label,
                                            fontWeight = if (filter == key) FontWeight.Bold else FontWeight.Normal,
                                            color = if (filter == key) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        filter = key
                                        filterMenuOpen = false
                                    }
                                )
                            }
                        }
                    }

                    Box(Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { sortMenuOpen = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = "Sort subjects: ${sortOption.label}" }
                        ) {
                            Text(
                                text = sortOption.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = sortMenuOpen,
                            onDismissRequest = { sortMenuOpen = false }
                        ) {
                            AttendanceSortOption.entries.forEach { opt ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = opt.label,
                                            fontWeight = if (sortOption == opt) FontWeight.Bold else FontWeight.Normal,
                                            color = if (sortOption == opt) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        sortOption = opt
                                        sortMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }

                if (snap.attendance.size > 4) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search subject or faculty") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                                }
                            }
                        } else null,
                        singleLine = true,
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
                            "Every recorded subject is currently at or above ${state.targetAttendancePercent}%."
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

        itemsIndexed(filteredPapers, key = { idx, it -> "${idx}_${it.id}" }) { _, paper ->
            val plan = AttendancePlanner.plan(paper, target)
            val isShort = paper.hasClasses && !plan.safe
            CleanSurfaceCard(
                onClick = { onSelectPaper(paper) },
                borderColor = if (isShort) sem.warning else MaterialTheme.colorScheme.outlineVariant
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
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        val meta = buildString {
                            append(paper.category.label)
                            if (paper.hasClasses) {
                                append(" · ${paper.effectiveAttended}/${paper.effectiveHeld}")
                            } else {
                                append(" · No lectures yet")
                            }
                            if (paper.totalBenefit > 0) {
                                append(" · +${paper.totalBenefit} credit")
                            }
                        }
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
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
                            Text(
                                text = if (isShort) "Need ${plan.mustAttend} more" else "Can miss ${plan.canMiss}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isShort) sem.warning else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (paper.hasClasses) {
                    Spacer(Modifier.height(8.dp))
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
    onChangeTarget: (Int) -> Unit,
    onOpenStudy: (String) -> Unit = {},
    onOpenSyllabus: () -> Unit = {}
) {
    val sem = LocalSemanticColors.current
    val paper = state.snapshot?.attendance?.firstOrNull { it.id == paperId }
    if (paper == null) {
        EmptyOrErrorState(
            title = "Subject not found",
            body = "This subject is no longer in the latest portal snapshot."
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

    var targetMenuOpen by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Official summary card
        item {
            val isShort = paper.hasClasses && !plan.safe
            CleanSurfaceCard(
                borderColor = if (isShort) sem.warning else MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.animateContentSize()
            ) {
                Column(modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
                    Text(
                        text = paper.paperName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = listOfNotNull(
                            paper.category.label,
                            paper.faculty.takeIf { it.isNotBlank() }
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = if (paper.hasClasses) formatPercent(paper.percentExact) else "No classes yet",
                            style = MaterialTheme.typography.titleLarge,
                            color = when {
                                !paper.hasClasses -> MaterialTheme.colorScheme.onSurfaceVariant
                                isShort -> sem.warning
                                else -> sem.success
                            }
                        )
                        if (paper.hasClasses) {
                            Text(
                                text = "${paper.effectiveAttended} of ${paper.effectiveHeld} counted",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (paper.hasClasses) {
                        Spacer(Modifier.height(8.dp))
                        DecorativeProgressBar(
                            fraction = (paper.percentExact / 100.0).toFloat(),
                            isWarning = isShort
                        )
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
                        if (paper.totalBenefit > 0 || paper.finalHeld != paper.held || paper.finalAttended != paper.attended) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Raw: ${paper.attended}/${paper.held} · Benefit lectures: ${paper.totalBenefit}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onOpenStudy(paper.paperName) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("Notes & PYQs", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onOpenSyllabus,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("Syllabus", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Interactive What-If Attendance Predictor with compact Target dropdown
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader("What-if attendance planner")
                Box {
                    TextButton(
                        onClick = { targetMenuOpen = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Target ${state.targetAttendancePercent}%")
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = targetMenuOpen,
                        onDismissRequest = { targetMenuOpen = false }
                    ) {
                        listOf(67, 75, 85).forEach { pct ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "$pct%",
                                        fontWeight = if (state.targetAttendancePercent == pct) FontWeight.Bold else FontWeight.Normal,
                                        color = if (state.targetAttendancePercent == pct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    onChangeTarget(pct)
                                    targetMenuOpen = false
                                }
                            )
                        }
                    }
                }
            }
            CleanSurfaceCard {
                Text(
                    text = "Hypothetical projection only. Does not modify official portal data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                Spacer(Modifier.height(14.dp))
                SubtleDivider()
                Spacer(Modifier.height(12.dp))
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
                                "${formatPercent(projectedPercent)} ($projectedAttended of $projectedHeld)"
                            } else "No classes",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (projLow) sem.warning else sem.success
                        )
                    }
                    if (attendExtra > 0 || missExtra > 0) {
                        TextButton(onClick = { attendExtra = 0; missExtra = 0 }) {
                            Text("Reset")
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                val reward = AttendancePlanner.rewardMarks(if (projectedHeld > 0) projectedPercent else paper.percentExact)
                Text(
                    text = "Attendance marks slab used by this app: $reward / 6.0 (67%: 1.2, 70%: 2.4, 75%: 3.6, 80%: 4.8, 85%+: 6.0). Check your handbook for the official rule.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Monthly breakdown
        if (paper.months.isNotEmpty()) {
            item { SectionHeader("Monthly record") }
            item {
                CleanSurfaceCard {
                    paper.months.forEachIndexed { idx, m ->
                        if (idx > 0) SubtleDivider()
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) {}
                                .padding(vertical = if (idx == 0) 0.dp else 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = m.month.ifBlank { "Month ${idx + 1}" },
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                val monthPct = if (m.effectiveHeld > 0) formatPercent(m.effectiveAttended * 100.0 / m.effectiveHeld) else "--"
                                Text(
                                    text = "${m.effectiveAttended}/${m.effectiveHeld} ($monthPct)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val benefits = buildList {
                                if (m.medical > 0) add("Medical +${m.medical}")
                                if (m.eca > 0) add("ECA +${m.eca}")
                                if (m.sports > 0) add("Sports +${m.sports}")
                                if (m.ncc > 0) add("NCC +${m.ncc}")
                                if (m.nss > 0) add("NSS +${m.nss}")
                            }
                            if (benefits.isNotEmpty()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "Raw: ${m.attended}/${m.held} · Benefit: ${benefits.joinToString(", ")}",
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
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.semantics { contentDescription = "Decrease $label" }
                ) {
                    Text("-", style = MaterialTheme.typography.titleMedium, modifier = Modifier.clearAndSetSemantics { })
                }
                Text(
                    text = value.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics {
                        stateDescription = "$value classes"
                        contentDescription = "$label: $value classes"
                    }
                )
                OutlinedButton(
                    onClick = onIncrement,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.semantics { contentDescription = "Increase $label" }
                ) {
                    Text("+", style = MaterialTheme.typography.titleMedium, modifier = Modifier.clearAndSetSemantics { })
                }
            }
        }
    }
}
