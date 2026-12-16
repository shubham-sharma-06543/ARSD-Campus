package com.arsdportal.ui.attendance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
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
import com.arsdportal.data.AttendanceRow
import com.arsdportal.data.AttendanceSortOption
import com.arsdportal.data.DataFreshness
import com.arsdportal.data.PaperAttendance
import com.arsdportal.data.PaperStatus
import com.arsdportal.data.Snapshot
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactDropdownSelector
import com.arsdportal.ui.components.DecorativeProgressBar
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PortalStatusBanners
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.StatusBanner
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.components.formatPercent
import com.arsdportal.ui.theme.LocalSemanticColors
import com.arsdportal.ui.components.TappableIconButton
import androidx.compose.ui.res.pluralStringResource
import com.arsdportal.R

@Composable
fun AttendanceListScreen(
    state: AppUiState,
    onRefresh: () -> Unit,
    onSelectPaper: (PaperAttendance) -> Unit,
    onSignInAgain: () -> Unit = {},
    // The sort and the scroll position are owned above this screen, so opening a subject and
    // coming back lands where the student left off instead of at the top of a reset list.
    sortOption: AttendanceSortOption = AttendanceSortOption.LOWEST_FIRST,
    onSortChange: (AttendanceSortOption) -> Unit = {},
    listState: LazyListState = rememberLazyListState()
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
                    // The stray "| says what the machine got, not what to do" was a note to
                    // whoever wrote this, left in the sentence a student reads.
                    body = "The college's page showed no subjects for this sign-in. Refresh once, and if it stays empty, open the portal in a browser.",
                    actionLabel = "Refresh",
                    onAction = onRefresh
                )
            }
        }
        return
    }

    var sortMenuOpen by rememberSaveable { mutableStateOf(false) }

    val shortCount = remember(snap.attendance, target) {
        snap.attendance.count { it.isShort(target) }
    }

    // There is no filter and no search: six rows do not need either, and the heading line
    // already says how many are below the target.
    val sortedPapers = remember(snap.attendance, sortOption) {
        when (sortOption) {
            AttendanceSortOption.LOWEST_FIRST -> snap.attendance.sortedWith(
                compareBy<PaperAttendance>({ !it.hasClasses }, { it.percentExact }, { it.paperName })
            )
            AttendanceSortOption.HIGHEST_FIRST -> snap.attendance.sortedWith(
                compareByDescending<PaperAttendance> { if (it.hasClasses) it.percentExact else -1.0 }
                    .thenBy { it.paperName }
            )
            AttendanceSortOption.NAME_AZ -> snap.attendance.sortedWith(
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
            state = listState,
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

        // Block 3: the heading says how many subjects and how many are below the target; the
        // sort control is the only control on this screen.
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader("Subjects", modifier = Modifier.weight(1f))
                CompactDropdownSelector(
                    activeLabel = sortOption.label,
                    options = AttendanceSortOption.entries.map { it to it.label },
                    selectedKey = sortOption,
                    onSelect = { onSortChange(it) },
                    accessibilityLabel = "Sort subjects",
                    expanded = sortMenuOpen,
                    onExpandedChange = { sortMenuOpen = it },
                    modifier = Modifier.widthIn(min = 140.dp)
                )
            }
            val subjectsText = pluralStringResource(R.plurals.subjects, snap.attendance.size, snap.attendance.size)
            val belowText = if (shortCount == 0) {
                "none below ${state.targetAttendancePercent}%"
            } else {
                "${shortCount} below ${state.targetAttendancePercent}%"
            }
            val countLine = "$subjectsText, $belowText"
            Text(
                text = countLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .semantics {
                        // The sort is in the spoken line, so changing it says what the list now
                        // is instead of leaving the reader to work it out from the rows.
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = "$countLine, ${sortOption.label}"
                    }
            )
        }

        // Block 4: one card, rows divided by the app's hairline. A card per row put a box
        // inside a box for six numbers; the line does the same work and leaves the numbers room.
        item {
            CleanSurfaceCard {
                sortedPapers.forEachIndexed { index, paper ->
                    if (index > 0) SubtleDivider()
                    AttendanceRow(
                        paper = paper,
                        targetPercent = state.targetAttendancePercent,
                        onClick = { onSelectPaper(paper) }
                    )
                }
            }
        }
        }
    }
}

/**
 * One subject in the list: the name and its number, what the number counts, and the sentence
 * that says what to do about it. One stop, one tap target, one ripple.
 */
@Composable
private fun AttendanceRow(
    paper: PaperAttendance,
    targetPercent: Int,
    onClick: () -> Unit
) {
    val sem = LocalSemanticColors.current
    val plan = remember(paper, targetPercent) { AttendancePlanner.plan(paper, targetPercent.toDouble()) }
    val status = AttendancePlanner.statusOf(plan)
    val heldText = pluralStringResource(R.plurals.classes, paper.effectiveHeld, paper.effectiveHeld)
    val percentText = if (paper.hasClasses) formatPercent(paper.percentExact) else "--"
    val countedLine = if (paper.hasClasses) {
        "${paper.category.label} · ${paper.effectiveAttended} of $heldText"
    } else {
        "${paper.category.label} · No classes yet"
    }
    // The status word leads the sentence rather than sitting beside the number: the row gains
    // nothing new to draw, and a reader hears the same word a sighted student reads.
    val planLine = when (status) {
        PaperStatus.SHORT ->
            "Short. Attend the next ${pluralStringResource(R.plurals.classes, plan.mustAttend, plan.mustAttend)} to reach $targetPercent%."
        PaperStatus.CLOSE ->
            "Close. One more missed class puts you below $targetPercent%."
        PaperStatus.SAFE ->
            "Safe. You can miss ${pluralStringResource(R.plurals.more_classes, plan.canMiss, plan.canMiss)}."
        PaperStatus.NO_CLASSES ->
            "No classes recorded for this paper yet."
    }
    val statusColor = when (status) {
        PaperStatus.SHORT -> sem.warning
        PaperStatus.CLOSE -> sem.warning
        PaperStatus.SAFE -> sem.success
        PaperStatus.NO_CLASSES -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "${paper.paperName}. $percentText. $countedLine. $planLine"
            }
            .padding(vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = paper.paperName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).padding(end = 12.dp)
            )
            Text(
                text = percentText,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = statusColor
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = countedLine,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = planLine,
            style = MaterialTheme.typography.bodySmall,
            color = statusColor
        )
    }
}

@Composable
fun SubjectDetailScreen(
    paperId: String,
    state: AppUiState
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
        // Block 6: the subject in one card. Everything the college gives for this paper that a
        // student acts on, in sentences: the number, the fraction behind it, what to do about it,
        // and where the numbers come from. The study links live in their own tab.
        item {
            val status = AttendancePlanner.statusOf(plan)
            val isShort = paper.hasClasses && !plan.safe
            val heldText = pluralStringResource(R.plurals.classes, paper.effectiveHeld, paper.effectiveHeld)
            val benefitLine = benefitPhrase(paper)
            val fractionLine = buildString {
                append(paper.effectiveAttended)
                append(" of ")
                append(heldText)
                benefitLine?.let { append(", "); append(it) }
            }
            val planLine = when (status) {
                PaperStatus.SHORT ->
                    "Short. Attend the next ${pluralStringResource(R.plurals.classes, plan.mustAttend, plan.mustAttend)} to reach ${state.targetAttendancePercent}%."
                PaperStatus.CLOSE ->
                    "Close. One more missed class puts you below ${state.targetAttendancePercent}%."
                PaperStatus.SAFE ->
                    "Safe. You can miss ${pluralStringResource(R.plurals.more_classes, plan.canMiss, plan.canMiss)}."
                PaperStatus.NO_CLASSES ->
                    "No classes recorded for this paper yet."
            }
            val paperLeft = remember(paper.paperName, state.classes) {
                AttendancePlanner.remainingClassesFor(paper.paperName, state.classes)
            }
            val outOfReach = paper.hasClasses && !plan.safe && paperLeft != null &&
                AttendancePlanner.project(
                    attended = paper.effectiveAttended,
                    held = paper.effectiveHeld,
                    attendExtra = paperLeft,
                    missExtra = 0
                ) < target
            val outOfReachLine = if (outOfReach) {
                "Even attending every class left this semester will not reach ${state.targetAttendancePercent}%."
            } else null
            val sourceLine = "Attended and held come from the college page. " +
                "${state.targetAttendancePercent}% is your target, set in Settings."
            val statusColor = if (isShort) sem.warning else sem.success
            CleanSurfaceCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {
                            contentDescription = buildString {
                                append(paper.paperName)
                                append(". ")
                                append(paper.category.label)
                                if (paper.faculty.isNotBlank()) {
                                    append(", ")
                                    append(paper.faculty)
                                }
                                append(". ")
                                if (paper.hasClasses) {
                                    append(formatPercent(paper.percentExact))
                                    append(". ")
                                }
                                append(fractionLine)
                                append(". ")
                                append(planLine)
                                append(" ")
                                outOfReachLine?.let { append(it); append(" ") }
                                append(sourceLine)
                            }
                        }
                ) {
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
                    Text(
                        text = if (paper.hasClasses) {
                            "${formatPercent(paper.percentExact)} · $fractionLine"
                        } else {
                            "No classes yet"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (paper.hasClasses) statusColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (paper.hasClasses) {
                        Spacer(Modifier.height(10.dp))
                        DecorativeProgressBar(
                            fraction = (paper.percentExact / 100.0).toFloat(),
                            isWarning = isShort,
                            targetFraction = (state.targetAttendancePercent / 100f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = planLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (paper.hasClasses) statusColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (outOfReachLine != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = outOfReachLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = sem.warning
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = sourceLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Block 7: every month the college returns, in its own row. The fraction leads and the
        // percentage follows in quieter type: a month with two classes can read 50% and mean
        // nothing, so the count of classes has to be the first thing read.
        if (paper.months.isNotEmpty()) {
            item { SectionHeader("Monthly record") }
            item {
                CleanSurfaceCard {
                    paper.months.forEachIndexed { idx, m ->
                        if (idx > 0) SubtleDivider()
                        val fraction = "${m.attended} of " +
                            pluralStringResource(R.plurals.classes, m.held, m.held)
                        val percent = if (m.held > 0) formatPercent(m.attended * 100.0 / m.held) else ""
                        val benefits = benefitPhrase(benefitCounts(listOf(m)))
                        val withBenefit = if (m.totalAttendedWithBenefit > 0) {
                            "${m.totalAttendedWithBenefit} counted with the benefit"
                        } else null
                        val spoken = buildString {
                            append(m.month.ifBlank { "Month ${idx + 1}" })
                            append(". ")
                            append(fraction)
                            append(". ")
                            if (percent.isNotBlank()) { append(percent); append(". ") }
                            benefits?.let { append(it); append(". ") }
                            withBenefit?.let { append(it); append(".") }
                        }
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) { contentDescription = spoken }
                                .padding(vertical = if (idx == 0) 0.dp else 12.dp)
                        ) {
                            Text(
                                text = m.month.ifBlank { "Month ${idx + 1}" },
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = fraction,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (percent.isNotBlank()) {
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = percent,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            val extra = listOfNotNull(benefits, withBenefit).joinToString(" · ")
                            if (extra.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = extra,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
        // Block 8: how the college counts, once, in four lines. Not a table and not a
        // footnote: the two numbers on this screen mean what this says they mean.
        item {
            SectionHeader("How the college counts")
            CleanSurfaceCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "The college counts the lectures it held for a paper, and the ones you attended.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "The percentage is the attended count divided by the held count, as the college prints it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "It credits a few classes to a paper for medical or activity reasons. Those are added to what you attended.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${state.targetAttendancePercent}% is your own target, set in Settings. The college does not publish one.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Block 9: the what-if. A plain line instead of the software disclaimer, no second
        // target readout (the target is set in Settings and named in the card above), and one
        // live region, so a tap says the new projection once.
        item {
            SectionHeader("What if")
            CleanSurfaceCard {
                Text(
                    text = "Try a number. Nothing here changes your record.",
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
                val projectedLine = if (projectedHeld > 0) {
                    "${formatPercent(projectedPercent)} ($projectedAttended of $projectedHeld)" +
                        if (projLow) " · below ${state.targetAttendancePercent}%" else " · on track"
                } else {
                    "No classes"
                }
                val projectedSpoken = if (projectedHeld > 0) {
                    "Projected ${formatPercent(projectedPercent)}, $projectedAttended of $projectedHeld, " +
                        if (projLow) "below ${state.targetAttendancePercent} percent." else "on track."
                } else {
                    "No classes."
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Projected attendance",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            // The colour says which way it is going; this says it in words too,
                            // and it is the only live region in the block.
                            text = projectedLine,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (projLow) sem.warning else sem.success,
                            modifier = Modifier.semantics {
                                liveRegion = LiveRegionMode.Polite
                                contentDescription = projectedSpoken
                            }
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
                // Read before the modifier: a resource lookup is composable, and the lambda
                // inside semantics { } is not.
                val valueText = "$label: " + pluralStringResource(R.plurals.classes, value, value)
                Text(
                    text = value.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { contentDescription = valueText }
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

/**
 * "including 2 credited for medical reasons", or null when the college credited nothing.
 *
 * The words name the columns the college actually printed, so a sports credit never reads as a
 * medical one. It is one clause after the fraction, and only when there is something to credit.
 */
private fun benefitPhrase(paper: PaperAttendance): String? =
    benefitPhrase(benefitCounts(paper.months))

/** The benefit columns the college printed, by name, summed over the rows given. */
private fun benefitCounts(rows: List<AttendanceRow>): Map<String, Int> {
    val kinds = LinkedHashMap<String, Int>()
    fun add(name: String, value: Int) {
        if (value > 0) kinds[name] = (kinds[name] ?: 0) + value
    }
    rows.forEach { m ->
        add("medical", m.medical)
        add("extra-curricular", m.eca)
        add("sports", m.sports)
        add("National Cadet Corps", m.ncc)
        add("National Service Scheme", m.nss)
    }
    return kinds
}

private fun benefitPhrase(kinds: Map<String, Int>): String? {
    val total = kinds.values.sum()
    if (total <= 0) return null
    val reasons = when (kinds.size) {
        1 -> "${kinds.keys.first()} reasons"
        else -> kinds.keys.dropLast(1).joinToString(", ") + " and " + kinds.keys.last() + " reasons"
    }
    return "including $total credited for $reasons"
}

internal fun visiblePartialWarnings(snapshot: Snapshot?): List<String> =
    snapshot?.partialWarnings?.filter { it.isNotBlank() }.orEmpty()
