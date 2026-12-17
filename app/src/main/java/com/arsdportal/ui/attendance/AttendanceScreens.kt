package com.arsdportal.ui.attendance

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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.arsdportal.AppUiState
import com.arsdportal.core.formatOneDecimal
import com.arsdportal.core.formatTwoDecimals
import com.arsdportal.data.AttendanceMarks
import com.arsdportal.data.AttendancePlanner
import com.arsdportal.data.AttendanceRow
import com.arsdportal.data.DataFreshness
import com.arsdportal.data.PaperAttendance
import com.arsdportal.data.PaperPlan
import com.arsdportal.data.PaperStatus
import com.arsdportal.data.Snapshot
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.DecorativeProgressBar
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PortalStatusBanners
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.StatusBanner
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.core.formatPercent
import com.arsdportal.ui.theme.LocalSemanticColors
import com.arsdportal.ui.components.TappableIconButton
import androidx.compose.ui.res.pluralStringResource
import com.arsdportal.R
import com.arsdportal.ui.theme.Spacing

@Composable
fun AttendanceListScreen(
    state: AppUiState,
    onRefresh: () -> Unit,
    onSelectPaper: (PaperAttendance) -> Unit,
    onSignInAgain: () -> Unit = {},
    // The sort and the scroll position are owned above this screen, so opening a subject and
    // coming back lands where the student left off instead of at the top of a reset list.
    listState: LazyListState = rememberLazyListState(),
    /**
     * The subject open in the pane beside this list, on a screen wide enough for both. It is drawn
     * and spoken as the selected row, so the list says which of its rows the other pane belongs to.
     * On a phone nothing is open beside the list and this stays null.
     */
    selectedPaperId: String? = null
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
                    Column(Modifier.padding(horizontal = Spacing.screen)) {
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
                Column(Modifier.padding(Spacing.screen), verticalArrangement = Arrangement.spacedBy(Spacing.insideCard)) {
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

    // Section headings on this tab are a step larger and heavier than the rest of the app's, with
    // more air above them, so the blocks read as separate instead of running into each other.

    val shortCount = remember(snap.attendance, target) {
        snap.attendance.count { it.isShort(target) }
    }

    // The portal's own order, latest first, with nothing reordering it: no search, no filter, no
    // sort. A list of six papers needs none of them, and a reordering is a claim the portal never
    // made. The low-percentage line and the college-total line are statements about numbers, not
    // about order, so they stay.
    val papers = snap.attendance

    PullRefreshHost(
        isRefreshing = state.syncing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
            modifier = Modifier.fillMaxSize()
        ) {
        if (state.syncing) {
            item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        }
        if (state.sessionExpired || state.isOffline || state.freshness == DataFreshness.OFFLINE || !state.syncError.isNullOrBlank() || snap.partialWarnings.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.insideCard)) {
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
            val isShort = hasClasses &&
                !AttendancePlanner.meetsTarget(snap.overallAttended, snap.overallHeld, target)
            val overallPlan = remember(snap, target) { AttendancePlanner.overallPlan(snap, target) }
            val heldText = pluralStringResource(R.plurals.classes, snap.overallHeld, snap.overallHeld)
            // No plan sentence on a record with no classes: there are no numbers behind it.
            val planLine = if (!hasClasses) {
                "No classes recorded yet."
            } else {
                planClause(overallPlan, state.targetAttendancePercent)?.plus(".") ?: "No classes recorded yet."
            }
            // A rate needs enough classes behind it to mean anything; below that the fraction
            // stands alone rather than implying a swing of thirty points from one class.
            val showsOverallPercent = hasClasses && snap.overallHeld >= RATE_NEEDS_CLASSES
            // Said only when the timetable proves it: every class left this term, attended, still
            // falls short. With no timetable there is nothing to prove.
            val classesLeft = remember(state.classes) { AttendancePlanner.remainingClasses(state.classes) }
            // Even attending every class left still falls short: the counts, not a percentage.
            val outOfReach = hasClasses && !overallPlan.safe && classesLeft != null &&
                !AttendancePlanner.meetsTarget(
                    attended = snap.overallAttended + classesLeft,
                    held = snap.overallHeld + classesLeft,
                    targetPercent = target
                )
            val outOfReachLine = if (outOfReach) {
                "Even attending every class left this semester will not reach ${state.targetAttendancePercent}%."
            } else null
            val sourceLine = "Attended and held come from the college page. " +
                "${state.targetAttendancePercent}% is your target, set in Settings."
            // One sentence for the whole card, so a reader hears the record once instead of
            // walking four separate texts.
            val spoken = buildString {
                if (hasClasses) {
                    if (showsOverallPercent) {
                        append(formatPercent(snap.overallPercentExact))
                        append(". ")
                    }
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
                        // The percentage is the number this tab exists to show, so it is drawn
                        // at heading size and weight with the fraction under it as a caption.
                        // One Text, same words, same order: at the largest text size the two
                        // together cannot fit on one line, and a wrapped rate reads as two.
                        if (showsOverallPercent) {
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(
                                        SpanStyle(
                                            fontSize = MaterialTheme.typography.headlineMedium.fontSize,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                            color = if (isShort) sem.warning else MaterialTheme.colorScheme.onSurface
                                        )
                                    ) { append(formatPercent(snap.overallPercentExact)) }
                                    append("\n")
                                    append("${snap.overallAttended} of $heldText")
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        } else {
                            Text(
                                text = if (hasClasses) {
                                    "${snap.overallAttended} of $heldText"
                                } else {
                                    "No classes recorded yet"
                                },
                                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.height(Spacing.small))
                        Text(
                            text = planLine,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (hasClasses && !overallPlan.safe) sem.warning else MaterialTheme.colorScheme.onSurface
                        )
                        if (outOfReachLine != null) {
                            Spacer(Modifier.height(Spacing.tight))
                            Text(
                                text = outOfReachLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = sem.warning
                            )
                        }
                        // The bar is a rate drawn as a shape, so it appears on the same condition
                        // as the rate itself. A two-class record with a bar would show exactly the
                        // 50% the rule above exists to stop implying.
                        if (showsOverallPercent) {
                            Spacer(Modifier.height(Spacing.medium))
                            DecorativeProgressBar(
                                fraction = (snap.overallPercentExact / 100.0).toFloat(),
                                isWarning = isShort,
                                // The target is drawn, not only spoken: the tick is where 67%
                                // sits, so the fill either reaches it or does not.
                                targetFraction = (state.targetAttendancePercent / 100f)
                            )
                        }
                        Spacer(Modifier.height(Spacing.insideCard))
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
            SectionHeader("Subjects")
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
                    .padding(top = Spacing.hairline)
                    .semantics {
                        // The line says how many subjects and how many are below the target. It is
                        // a polite live region so a refresh that changes the count is announced,
                        // and there is no sort to name any more.
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = countLine
                    }
            )
        }

        // Block 4: one card, rows divided by the app's hairline. A card per row put a box
        // inside a box for six numbers; the line does the same work and leaves the numbers room.
        item {
            CleanSurfaceCard {
                papers.forEachIndexed { index, paper ->
                    if (index > 0) SubtleDivider()
                    AttendanceRow(
                        paper = paper,
                        targetPercent = state.targetAttendancePercent,
                        selected = selectedPaperId != null && paper.id == selectedPaperId,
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
    selected: Boolean = false,
    onClick: () -> Unit
) {
    val sem = LocalSemanticColors.current
    val plan = remember(paper, targetPercent) { AttendancePlanner.plan(paper, targetPercent.toDouble()) }
    val status = AttendancePlanner.statusOf(plan)
    val heldText = pluralStringResource(R.plurals.classes, paper.effectiveHeld, paper.effectiveHeld)
    // No percentage without a held count behind it.
    val percentText = if (paper.hasClasses) formatPercent(paper.percentExact) else null
    val countedLine = if (paper.hasClasses) {
        "${paper.category.label} · ${paper.effectiveAttended} of $heldText"
    } else {
        "${paper.category.label} · no classes held"
    }
    // No plan sentence on a paper with no classes: there is nothing to plan from. The status
    // word leads the sentence rather than sitting beside the number, so a reader hears the same
    // word a sighted student reads.
    val planLine = if (paper.hasClasses) {
        val clause = planClause(plan, targetPercent)
        val word = statusWord(status)
        if (clause != null && word != null) "$word. $clause." else null
    } else null
    val statusColor = when (status) {
        PaperStatus.SHORT, PaperStatus.CLOSE -> sem.warning
        PaperStatus.SAFE -> sem.success
        PaperStatus.NO_CLASSES -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // The row the pane beside this list belongs to. It is tinted and marked selected in
            // semantics, so the fact is on screen and in speech rather than only in colour.
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                this.selected = selected
                // Facts are separated by a full stop in speech, so a reader pauses between them.
                contentDescription = buildString {
                    append(paperHeading(paper))
                    append(". ")
                    percentText?.let { append(it); append(". ") }
                    append(countedLine)
                    append(". ")
                    planLine?.let { append(it) }
                }
            }
            .padding(vertical = Spacing.screen)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = paperHeading(paper),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).padding(end = Spacing.betweenCards)
            )
            if (percentText != null) {
                Text(
                    text = percentText,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = statusColor,
                    // One number, one line: a percentage broken across two lines reads as two.
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        Spacer(Modifier.height(Spacing.tight))
        Text(
            text = countedLine,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (planLine != null) {
            Spacer(Modifier.height(Spacing.tight))
            Text(
                text = planLine,
                style = MaterialTheme.typography.bodySmall,
                color = statusColor
            )
        }
    }
}

@Composable
fun SubjectDetailScreen(
    paperId: String,
    state: AppUiState,
    onRefresh: () -> Unit = {}
) {
    val sem = LocalSemanticColors.current
    val paper = state.snapshot?.attendanceById?.get(paperId)
    if (paper == null) {
        // A paper from an earlier read keeps its state rather than becoming a blank screen: it
        // says what happened and offers the one action that can bring it back.
        EmptyOrErrorState(
            title = "This subject is not in your record",
            body = "It was in an earlier read of the portal and is not in the newest one. Refresh to check again.",
            actionLabel = "Refresh",
            onAction = onRefresh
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
    val largeText = LocalDensity.current.fontScale >= LARGE_TEXT_SCALE

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
        modifier = Modifier.fillMaxSize()
    ) {
        val detailWarnings = visiblePartialWarnings(state.snapshot)
        if (detailWarnings.isNotEmpty()) {
            // A partial read is named above the card; the card itself never claims a total it
            // knows is partial.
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
            // No plan sentence and no percentage on a paper with no classes: there are no
            // numbers behind either.
            val planLine = if (paper.hasClasses) {
                planClause(plan, state.targetAttendancePercent)?.plus(".")
            } else null
            val classesLeft = remember(state.classes) { AttendancePlanner.remainingClasses(state.classes) }
            // A paper's remaining classes are a subset of the term's, so the timetable can prove
            // one case for a single paper: when the paper needs more classes than the whole
            // timetable has left, no arrangement of the rest of the term reaches the target.
            val outOfReach = paper.hasClasses && !plan.safe && classesLeft != null &&
                plan.mustAttend > classesLeft
            val outOfReachLine = if (outOfReach && classesLeft != null) {
                "This subject cannot reach ${state.targetAttendancePercent}% this semester: it needs " +
                    pluralStringResource(R.plurals.more_classes, plan.mustAttend, plan.mustAttend) +
                    " and the timetable has " +
                    pluralStringResource(R.plurals.classes, classesLeft, classesLeft) + " left."
            } else null
            val sourceLine = "Attended and held come from the college page. " +
                "${state.targetAttendancePercent}% is your target, set in Settings."
            // The attendance marks the paper's percentage earns, from the university's own band
            // table. It needs the paper's IA size, which the marks page prints; a paper whose
            // size is not 30 or 25 has no published band, so the card says nothing.
            val iaMax = state.snapshot?.marksFor(paper.paperCode)
                ?.maxIa?.trim()?.toDoubleOrNull()?.toInt()
            // Practical papers carry no attendance component at all, so the line is only for a
            // paper whose attendance is actually worth marks.
            val marksEligible = paper.hasClasses && AttendanceMarks.carriesAttendanceMarks(paper.category)
            val markAward = if (marksEligible) {
                iaMax?.let { AttendanceMarks.award(paper.percentExact, it) }
            } else null
            // Only the figure the app works out. The IA marks page has no attendance column at
            // all, so there is no college mark to show, and a zero or a "not uploaded" would be
            // inventing one.
            val marksLine = markAward?.let { award ->
                val outOf = award.outOf
                if (award.earned <= 0.0) {
                    "That is 0 of the $outOf attendance marks."
                } else {
                    "This is ${formatOneDecimal(award.earned)} of the $outOf attendance marks."
                }
            }
            val statusColor = when (status) {
                PaperStatus.SHORT, PaperStatus.CLOSE -> sem.warning
                PaperStatus.SAFE -> sem.success
                PaperStatus.NO_CLASSES -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val typeLine = listOfNotNull(
                paper.category.label,
                paper.faculty.takeIf { it.isNotBlank() }
            ).joinToString(" · ")
            CleanSurfaceCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {
                            contentDescription = buildString {
                                append(paperHeading(paper))
                                append(". ")
                                append(typeLine)
                                append(". ")
                                if (paper.hasClasses) {
                                    append(formatPercent(paper.percentExact))
                                    append(". ")
                                    append(fractionLine)
                                    append(". ")
                                    planLine?.let { append(it); append(" ") }
                                    marksLine?.let { append(it); append(" ") }
                                    outOfReachLine?.let { append(it); append(" ") }
                                    append(sourceLine)
                                } else {
                                    append("No classes held yet.")
                                }
                            }
                        }
                ) {
                    Text(
                        text = paperHeading(paper),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(Spacing.tight))
                    Text(
                        text = typeLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(Spacing.betweenCards))
                    if (paper.hasClasses) {
                        Text(
                            text = "${formatPercent(paper.percentExact)} · $fractionLine",
                            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor
                        )
                        Spacer(Modifier.height(Spacing.medium))
                        Text(
                            text = planLine.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = statusColor
                        )
                        if (marksLine != null) {
                            Spacer(Modifier.height(Spacing.tight))
                            Text(
                                text = marksLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (outOfReachLine != null) {
                            Spacer(Modifier.height(Spacing.tight))
                            Text(
                                text = outOfReachLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = sem.warning
                            )
                        }
                        Spacer(Modifier.height(Spacing.insideCard))
                        Text(
                            text = sourceLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "No classes held yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Block 7: every month the college returns, in its own row. The month and the fraction
        // lead; the percentage follows in quieter type, and only when there are enough classes
        // behind it for a rate to mean anything. A single month row still earns its place,
        // because the month name is the one fact the card above does not carry.
        val monthsToShow = paper.months
        val showMonths = paper.hasClasses && (
            monthsToShow.size > 1 || (monthsToShow.size == 1 && monthsToShow.first().month.isNotBlank())
            )
        if (showMonths) {
            item { SectionHeader("Monthly record") }
            if (paper.totalIsUnreadable) {
                item {
                    // The page's rows disagreed about which of them carries the paper's own total,
                    // so the figure above is the months added up and the card says so instead of
                    // passing a guess off as the college's number.
                    Text(
                        text = "The college's own total for this subject could not be read from the page, so the figure above is the months added up.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.small)
                    )
                }
            }
            item {
                CleanSurfaceCard {
                    monthsToShow.forEachIndexed { idx, m ->
                        if (idx > 0) SubtleDivider()
                        val monthName = m.month.ifBlank { "Month ${idx + 1}" }
                        val fraction = if (m.held > 0) {
                            "${m.attended} of " + pluralStringResource(R.plurals.classes, m.held, m.held)
                        } else {
                            "no classes held"
                        }
                        val percent = if (m.held >= RATE_NEEDS_CLASSES) {
                            formatPercent(m.attended * 100.0 / m.held)
                        } else null
                        val benefits = benefitPhrase(benefitCounts(listOf(m)))
                        val withBenefit = if (m.totalAttendedWithBenefit > 0) {
                            "${m.totalAttendedWithBenefit} counted with the benefit"
                        } else null
                        val spoken = buildString {
                            append(monthName)
                            append(". ")
                            append(fraction)
                            append(". ")
                            percent?.let { append(it); append(". ") }
                            benefits?.let { append(it); append(". ") }
                            withBenefit?.let { append(it); append(".") }
                        }
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) { contentDescription = spoken }
                                .padding(vertical = if (idx == 0) 0.dp else 12.dp)
                        ) {
                            if (largeText) {
                                // At large text the month keeps its own line and the numbers go
                                // under it, rather than both competing for one line.
                                Text(
                                    text = monthName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(Spacing.hairline))
                                Text(
                                    text = fraction,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            } else {
                                Text(
                                    text = "$monthName · $fraction",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (percent != null) {
                                Spacer(Modifier.height(Spacing.hairline))
                                Text(
                                    text = percent,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val extra = listOfNotNull(benefits, withBenefit).joinToString(" · ")
                            if (extra.isNotBlank()) {
                                Spacer(Modifier.height(Spacing.hairline))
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
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.insideCard)) {
                    Text(
                        text = "The college counts the lectures it held for a subject, and the ones you attended.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "The percentage is the attended count divided by the held count, as the college prints it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "It credits a few classes to a subject for medical or activity reasons. Those are added to what you attended.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    // The months and the paper total can disagree, and the screen shows both:
                    // without this line the month rows would look like they add up to more than
                    // the paper, with nothing saying why.
                    Text(
                        text = "The months can repeat a lecture the college later revised, so they may add up to more than the subject's own total. The subject total is the one it acts on.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${state.targetAttendancePercent}% is your own target, set in Settings. The college does not publish one.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Attendance marks start at 67%: 1.2 of 6 up to 70%, 2.4 up to 75%, 3.6 up to 80%, 4.8 up to 85%, and 6 above that. A 25-mark subject carries the same bands out of 5.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        // The minimum comes from the constant, so the sentence and the bands
                        // cannot drift apart.
                        text = "The university needs two thirds, ${formatTwoDecimals(AttendanceMarks.MIN_PERCENT_TO_SIT)}%, to sit the exam, so between that and 67% you can sit but score no attendance marks.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Block 9: the what-if. A plain line instead of the software disclaimer, no second
        // target readout (the target is set in Settings and named in the card above), and one
        // live region, so a tap says the new projection once. No what-if on a paper with no
        // classes: there is nothing to project from.
        if (paper.hasClasses) {
            item {
                SectionHeader("What if")
                CleanSurfaceCard {
                    Text(
                        text = "Change the numbers to see where you would land. Nothing here changes your record.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(Spacing.betweenCards))
                    if (largeText) {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.insideCard)) {
                            StepperColumn(
                                label = "Classes I attend next",
                                value = attendExtra,
                                onDecrement = { if (attendExtra > 0) attendExtra-- },
                                onIncrement = { if (attendExtra < 60) attendExtra++ },
                                modifier = Modifier.fillMaxWidth()
                            )
                            StepperColumn(
                                label = "Classes I miss next",
                                value = missExtra,
                                onDecrement = { if (missExtra > 0) missExtra-- },
                                onIncrement = { if (missExtra < 60) missExtra++ },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.betweenCards)
                        ) {
                            StepperColumn(
                                label = "Classes I attend next",
                                value = attendExtra,
                                onDecrement = { if (attendExtra > 0) attendExtra-- },
                                onIncrement = { if (attendExtra < 60) attendExtra++ },
                                modifier = Modifier.weight(1f)
                            )
                            StepperColumn(
                                label = "Classes I miss next",
                                value = missExtra,
                                onDecrement = { if (missExtra > 0) missExtra-- },
                                onIncrement = { if (missExtra < 60) missExtra++ },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(Spacing.betweenCards))
                    SubtleDivider()
                    Spacer(Modifier.height(Spacing.betweenCards))
                    val projLow = projectedHeld > 0 &&
                        !AttendancePlanner.meetsTarget(projectedAttended, projectedHeld, target)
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
                                // The colour says which way it is going; this says it in words
                                // too, and it is the only live region in the block.
                                text = projectedLine,
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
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
            .padding(Spacing.screen),
        verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards)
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
                    .padding(vertical = Spacing.small),
                verticalArrangement = Arrangement.spacedBy(Spacing.insideCard)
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
            // outlineVariant, not surfaceVariant: the surface variant measured 1.12 to 1 against
            // the background in dark mode, which is a block nobody can see.
            .background(MaterialTheme.colorScheme.outlineVariant)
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
    // A flat block, not a second card. This used to be a shapes.small surface with a 1dp border and
    // 10dp of padding inside a CleanSurfaceCard, which is shapes.medium with a 1.5dp border and 16dp
    // of padding: two corner radii and two border weights on one screen, and the inner one read as a
    // card inside a card. The dividers above and below separate it now.
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(Spacing.small))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.insideCard)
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

/**
 * Five classes is the floor for a rate. Below it a single class moves the number by tens, so the
 * fraction stands alone rather than implying a swing that has not happened. A paper's own
 * percentage is the exception: the plan sentence is computed from it, so it always shows.
 */
private const val RATE_NEEDS_CLASSES = 5

/** Above this the text is large enough that a control and a heading cannot share a line. */
private const val LARGE_TEXT_SCALE = 1.3f

/** The air above a section heading on this tab, so one block does not run into the next. */

/**
 * The clause a paper's state earns, without the full stop, or null when it has no classes.
 *
 * One builder for the list row, the subject card and the summary card, so the three cannot drift
 * into three ways of saying the same thing. The counts go through the plurals, because "Attend
 * the next 1 class" is what a numeral in front of a plural produces.
 */
@Composable
private fun planClause(plan: PaperPlan, targetPercent: Int): String? = when {
    !plan.hasClasses -> null
    !plan.safe -> pluralStringResource(
        R.plurals.attend_next, plan.mustAttend, plan.mustAttend, targetPercent.toString()
    )
    plan.canMiss == 0 -> "One more missed class puts you below $targetPercent%"
    else -> pluralStringResource(
        R.plurals.can_miss, plan.canMiss, plan.canMiss, targetPercent.toString()
    )
}

/** The one word a row leads with, so the row and the sentence agree. */
private fun statusWord(status: PaperStatus): String? = when (status) {
    PaperStatus.SHORT -> "Short"
    PaperStatus.CLOSE -> "Close"
    PaperStatus.SAFE -> "Safe"
    PaperStatus.NO_CLASSES -> null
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
        else -> kinds.keys.toList().dropLast(1).joinToString(", ") + " and " + kinds.keys.last() + " reasons"
    }
    return "including $total credited for $reasons"
}

internal fun visiblePartialWarnings(snapshot: Snapshot?): List<String> =
    snapshot?.partialWarnings?.filter { it.isNotBlank() }.orEmpty()

/**
 * The paper's name as the portal printed it, or the code it printed when the name cell came back
 * empty. A card with no heading at all left a reader with marks and no paper to attach them to.
 */
private fun paperHeading(paper: com.arsdportal.data.PaperAttendance): String =
    paper.paperName.ifBlank { if (paper.paperCode.isNotBlank()) "Subject ${paper.paperCode}" else "Subject" }
