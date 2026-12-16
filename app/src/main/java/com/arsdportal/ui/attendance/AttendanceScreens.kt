package com.arsdportal.ui.attendance

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arsdportal.AppUiState
import com.arsdportal.data.AttendancePlanner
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
import com.arsdportal.ui.components.formatPercent
import com.arsdportal.ui.theme.LocalSemanticColors
import java.util.Locale
import com.arsdportal.ui.components.TappableIconButton
import androidx.compose.ui.res.pluralStringResource
import com.arsdportal.R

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
        // The first read of a session. Three grey rows say work is happening where a blank
        // screen used to; they are shapes, not numbers, so they are kept out of the reading
        // order and one polite line says it once instead.
        val firstLoad = state.syncing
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
                if (firstLoad) {
                    AttendanceSkeletonRows()
                } else {
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        PortalStatusBanners(
                            sessionExpired = state.sessionExpired,
                            isOffline = state.isOffline,
                            syncError = state.syncError,
                            onRefresh = onRefresh,
                            onSignInAgain = onSignInAgain
                        )
                    }
                    EmptyOrErrorState(
                        title = "Attendance unavailable",
                        body = state.syncError ?: "Pull down or tap Refresh to download your attendance from the college portal.",
                        actionLabel = "Refresh",
                        onAction = onRefresh
                    )
                }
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
                        partialWarnings = snap.partialWarnings,
                        onRefresh = onRefresh,
                        onSignInAgain = onSignInAgain
                    )
                }
                EmptyOrErrorState(
                    title = "No attendance recorded yet",
                    body = "The college's page showed no subjects for this sign-in. Refresh once, and if it stays empty, open the portal in a browser. | says what the machine got, not what to do",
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
    var filterMenuOpen by rememberSaveable { mutableStateOf(false) }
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
                        partialWarnings = visiblePartialWarnings(snap),
                        onRefresh = onRefresh,
                        onSignInAgain = onSignInAgain
                    )
                }
            }
        }

        // Block 2: one card for the whole record. Not tappable: there is nowhere to go from
        // the total. The numbers come from the college page; the two sentences under them are
        // the app's own arithmetic and say so.
        item {
            val hasClasses = snap.overallHeld > 0
            val isShort = hasClasses && snap.overallPercentExact < target
            val overallPlan = remember(snap, target) { AttendancePlanner.overallPlan(snap, target) }
            val heldText = pluralStringResource(R.plurals.classes, snap.overallHeld, snap.overallHeld)
            val planLine = when {
                !hasClasses -> "No classes recorded yet."
                overallPlan.safe ->
                    "You can miss ${pluralStringResource(R.plurals.more_classes, overallPlan.canMiss, overallPlan.canMiss)} and stay at or above ${state.targetAttendancePercent}%."
                else ->
                    "Attend the next ${pluralStringResource(R.plurals.classes, overallPlan.mustAttend, overallPlan.mustAttend)} to reach ${state.targetAttendancePercent}%."
            }
            // Said only when the timetable proves it: every class left this term, attended, still
            // falls short. With no timetable there is nothing to prove.
            val classesLeft = remember(state.classes) { AttendancePlanner.remainingClasses(state.classes) }
            val outOfReach = hasClasses && !overallPlan.safe && classesLeft != null &&
                AttendancePlanner.project(
                    attended = snap.overallAttended,
                    held = snap.overallHeld,
                    attendExtra = classesLeft,
                    missExtra = 0
                ) < target
            val outOfReachLine = if (outOfReach) {
                "Even attending every class left this semester will not reach ${state.targetAttendancePercent}%."
            } else null
            val sourceLine = "Attended and held come from the college page. " +
                "${state.targetAttendancePercent}% is your target, set in Settings."
            // One sentence for the whole card, so a reader hears the record once instead of
            // walking four separate texts.
            val spoken = buildString {
                if (hasClasses) {
                    append(formatPercent(snap.overallPercentExact))
                    append(". ")
                    append(snap.overallAttended)
                    append(" of ")
                    append(heldText)
                    append(". ")
                } else {
                    append("No classes recorded yet. ")
                }
                append(planLine)
                append(" ")
                outOfReachLine?.let { append(it); append(" ") }
                append(sourceLine)
            }
            CleanSurfaceCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .semantics(mergeDescendants = true) { contentDescription = spoken }
                    ) {
                        Text(
                            text = if (hasClasses) {
                                "${formatPercent(snap.overallPercentExact)} · ${snap.overallAttended} of $heldText"
                            } else {
                                "No classes recorded yet"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isShort) sem.warning else MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = planLine,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (hasClasses && !overallPlan.safe) sem.warning else MaterialTheme.colorScheme.onSurface
                        )
                        if (outOfReachLine != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = outOfReachLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = sem.warning
                            )
                        }
                        if (hasClasses) {
                            Spacer(Modifier.height(10.dp))
                            DecorativeProgressBar(
                                fraction = (snap.overallPercentExact / 100.0).toFloat(),
                                isWarning = isShort,
                                // The target is drawn, not only spoken: the tick is where 67%
                                // sits, so the fill either reaches it or does not.
                                targetFraction = (state.targetAttendancePercent / 100f)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = sourceLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TappableIconButton(onClick = onRefresh, enabled = !state.syncing) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh attendance")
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
                    CompactDropdownSelector(
                        activeLabel = activeFilterLabel,
                        options = filterOptions,
                        selectedKey = filter,
                        onSelect = { filter = it },
                        accessibilityLabel = "Filter subjects",
                        expanded = filterMenuOpen,
                        onExpandedChange = { filterMenuOpen = it },
                        modifier = Modifier.weight(1f)
                    )
                    CompactDropdownSelector(
                        activeLabel = sortOption.label,
                        options = AttendanceSortOption.entries.map { it to it.label },
                        selectedKey = sortOption,
                        onSelect = { sortOption = it },
                        accessibilityLabel = "Sort subjects",
                        expanded = sortMenuOpen,
                        onExpandedChange = { sortMenuOpen = it },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (snap.attendance.size > 4) {
                    SearchBarField(
                        query = query,
                        onQueryChange = { query = it },
                        placeholder = "Search subject or faculty",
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

        itemsIndexed(filteredPapers, key = { _, it -> "${it.id}|${it.paperName}" }) { _, paper ->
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
                        // Read once, outside the builders: a plural lookup is not something to
                        // call from inside a string builder.
                        val heldText = pluralStringResource(R.plurals.classes, paper.effectiveHeld, paper.effectiveHeld)
                        val benefitText = pluralStringResource(R.plurals.benefit_classes, paper.totalBenefit, paper.totalBenefit)
                        val meta = buildString {
                            append(paper.category.label)
                            if (paper.hasClasses) {
                                append(" · ${paper.effectiveAttended}/${paper.effectiveHeld}")
                            } else {
                                append(" · No classes yet")
                            }
                            if (paper.totalBenefit > 0) {
                                // One word on this screen: classes. These are classes credited
                                // to the paper, not lectures from another one.
                                append(" · +$benefitText")
                            }
                        }
                        val metaSpoken = buildString {
                            append(paper.category.label)
                            if (paper.hasClasses) {
                                append(", ${paper.effectiveAttended} of $heldText")
                            } else {
                                append(", no classes yet")
                            }
                            if (paper.totalBenefit > 0) {
                                append(", plus $benefitText")
                            }
                        }
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.semantics { contentDescription = metaSpoken }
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
                                text = if (isShort) "Attend ${plan.mustAttend} more" else "Can miss ${pluralStringResource(R.plurals.classes, plan.canMiss, plan.canMiss)}",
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
    onOpenStudy: (String) -> Unit = {},
    onOpenSyllabus: () -> Unit = {}
) {
    val sem = LocalSemanticColors.current
    val paper = state.snapshot?.attendance?.firstOrNull { it.id == paperId }
    if (paper == null) {
        EmptyOrErrorState(
            title = "This subject is not in your record",
            body = "It was in an earlier read of the portal and is not in the newest one. Refresh to check again."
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
                                text = if (paper.totalBenefit > 0) {
                                    // The Bft. Med./ECA/Sports/NCC/NSS columns are classes the
                                    // college credits to this paper for medical or activity
                                    // reasons. They are not another paper's lectures, and the
                                    // old wording said they were.
                                    "${paper.effectiveAttended} of ${pluralStringResource(R.plurals.classes, paper.effectiveHeld, paper.effectiveHeld)} counted, plus ${pluralStringResource(R.plurals.classes, paper.totalBenefit, paper.totalBenefit)} for attendance benefits"
                                } else {
                                    "${paper.effectiveAttended} of ${pluralStringResource(R.plurals.classes, paper.effectiveHeld, paper.effectiveHeld)} counted"
                                },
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
                                "You can miss ${pluralStringResource(R.plurals.more_classes, plan.canMiss, plan.canMiss)} and stay at or above ${state.targetAttendancePercent}%."
                            } else {
                                "Attend the next ${pluralStringResource(R.plurals.classes, plan.mustAttend, plan.mustAttend)} in a row to reach ${state.targetAttendancePercent}%."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isShort) sem.warning else sem.success
                        )
                        // The same label as the overall plan: the college publishes the marks,
                        // not the advice.
                        Text(
                            text = "Worked out by the app from your own attendance record. The college does not publish this.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                // The pair share one height, so a label that wraps does not leave the other button
                // short and the two do not look like different kinds of control.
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
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("Notes & PYQs", maxLines = 2, softWrap = true)
                    }
                    OutlinedButton(
                        onClick = onOpenSyllabus,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("Syllabus", maxLines = 2, softWrap = true)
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
                // The target is set in Settings and nowhere else, so this is a readout, not a
                // second control for the same setting.
                Text(
                    text = "Target ${state.targetAttendancePercent}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                            // The colour says which way it is going; this says it in words too, so
                            // the number is not the only thing carrying the answer.
                            text = if (projectedHeld > 0) {
                                "${formatPercent(projectedPercent)} ($projectedAttended of $projectedHeld)" +
                                    if (projLow) " · below ${state.targetAttendancePercent}%" else " · on track"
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
                                // The month's own numbers, not the paper's Final columns: the
                                // portal repeats the paper total on every month row, so
                                // effectiveHeld here printed 25 next to a line that said 8 of 10.
                                val monthPct = if (m.held > 0) formatPercent(m.attended * 100.0 / m.held) else "--"
                                Text(
                                    text = "${m.attended}/${m.held} ($monthPct)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            // The portal prints these as Bft. Med., Bft. ECA and so on. Here they
                            // are written out, because a shortened heading is not a word.
                            val benefits = buildList {
                                if (m.medical > 0) add("medical ${m.medical}")
                                if (m.eca > 0) add("extra-curricular activities ${m.eca}")
                                if (m.sports > 0) add("sports ${m.sports}")
                                if (m.ncc > 0) add("National Cadet Corps ${m.ncc}")
                                if (m.nss > 0) add("National Service Scheme ${m.nss}")
                            }
                            if (benefits.isNotEmpty()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    // Same wording rule as the paper header above: these are
                                    // attendance benefits credited to this paper, not lectures
                                    // from a different paper.
                                    text = "Classes attended ${m.attended} of ${m.held} · attendance benefits: ${benefits.joinToString(", ")}" +
                                        if (m.totalAttendedWithBenefit > 0) " · total attended with benefits ${m.totalAttendedWithBenefit}" else "",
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

/**
 * Three grey rows where the numbers will be, drawn while the first read is in flight.
 *
 * Static blocks, not a shimmer: the screen already has one progress line, and two moving things
 * on a quiet screen read as a fault. Cleared from semantics, because the shapes carry nothing a
 * reader can use; the one polite line beside them says the same thing in words.
 */
@Composable
private fun AttendanceSkeletonRows() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Loading attendance",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        )
        repeat(3) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics { }
                    .padding(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SkeletonBar(widthFraction = 0.62f, height = 18.dp)
                SkeletonBar(widthFraction = 0.38f, height = 14.dp)
            }
        }
    }
}

/** One grey block of a skeleton row. No animation: it is a place, not a signal. */
@Composable
private fun SkeletonBar(widthFraction: Float, height: androidx.compose.ui.unit.Dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .height(height)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    )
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
                        contentDescription = "$label: ${pluralStringResource(R.plurals.classes, value, value)}"
                    }
                )
                OutlinedButton(
                    onClick = onIncrement,
                    enabled = value < 60,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.semantics { contentDescription = "Increase $label" }
                ) {
                    Text("+", style = MaterialTheme.typography.titleMedium, modifier = Modifier.clearAndSetSemantics { })
                }
            }
        }
    }
}

internal fun visiblePartialWarnings(snapshot: Snapshot?): List<String> =
    snapshot?.partialWarnings?.filter { it.isNotBlank() }.orEmpty()
