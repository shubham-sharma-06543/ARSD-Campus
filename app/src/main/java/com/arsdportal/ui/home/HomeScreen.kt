package com.arsdportal.ui.home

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arsdportal.AcademicsTab
import com.arsdportal.AppUiState
import com.arsdportal.R
import com.arsdportal.PrimaryTab
import com.arsdportal.data.AttendancePlanner
import com.arsdportal.data.portalStatusFacts
import com.arsdportal.data.CollegeNotice
import com.arsdportal.data.CollegeWebsiteClient
import com.arsdportal.data.ExamsRepository
import com.arsdportal.data.InAppDocument
import com.arsdportal.data.TimetableCodec
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PortalStatusBanners
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.core.formatPercent
import com.arsdportal.ui.theme.LocalSemanticColors
import com.arsdportal.ui.theme.Spacing
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import com.arsdportal.ui.components.TappableIconButton

@Composable
fun HomeScreen(
    state: AppUiState,
    onRefresh: () -> Unit,
    onSelectTab: (PrimaryTab) -> Unit,
    /** Opens Updates on the section a "View all" belongs to, instead of the default section. */
    onOpenUpdates: (String) -> Unit = { onSelectTab(PrimaryTab.NOTICES) },
    onOpenAcademicsTab: (AcademicsTab) -> Unit,
    onOpenDocument: (InAppDocument) -> Unit,
    onSignInAgain: () -> Unit = {},
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)? = null,
    onOpenNotice: ((CollegeNotice) -> Unit)? = null,
    onOpenUpdateDialog: () -> Unit = {},
    onDismissUpdateBanner: () -> Unit = {},
    onRefreshEvents: () -> Unit = {}
) {
    val snap = state.snapshot
    val sem = LocalSemanticColors.current
    val context = LocalContext.current
    val is24Hour = android.text.format.DateFormat.is24HourFormat(context)
    var nowMinutes by remember {
        val c = Calendar.getInstance()
        mutableIntStateOf(c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE))
    }
    var todayIdx by remember { mutableIntStateOf(TimetableCodec.todayIndex()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            val c = Calendar.getInstance()
            nowMinutes = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
            todayIdx = TimetableCodec.todayIndex(c)
        }
    }
    val todayClasses = remember(state.classes, todayIdx) { TimetableCodec.forDay(state.classes, todayIdx) }
    val examDateFormatter = remember {
        SimpleDateFormat("EEE, d MMM yyyy", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }
    }
    val target = state.targetAttendancePercent.toDouble()
    val shortPapers = remember(snap, target) {
        if (snap != null) AttendancePlanner.shortPapers(snap, target) else emptyList()
    }
    val nextExams = remember(state.exams) {
        state.exams?.entries?.let { ExamsRepository.upcomingExams(it).take(2) }.orEmpty()
    }
    // What the Exams tile says, from the same list the Exams tab shows. It answers "when is the
    // next exam" in one line, and says plainly when no date has been published.
    val examTileSubtitle = remember(state.exams) {
        val next = state.exams?.entries?.let { ExamsRepository.upcomingExams(it).firstOrNull() }
        if (next == null) {
            "No dates yet"
        } else {
            val days = if (next.whenMillis > 0L) ExamsRepository.istDaysUntil(next.whenMillis) else null
            val date = if (next.whenMillis > 0L) examDateFormatter.format(Date(next.whenMillis)) else next.dateText
            when {
                days == null -> date
                days <= 0 -> "$date · Today"
                days == 1 -> "$date · Tomorrow"
                else -> "$date · In $days days"
            }
        }
    }
    val upcomingExam = remember(state.exams) {
        state.exams?.entries?.let { ExamsRepository.upcomingExams(it).firstOrNull() }
    }
    // The same list the past papers section shows, so the number on Home cannot disagree with
    // what he finds when he opens it.
    val myPyqCount = state.pyqPapers.size
    val mySyllabusCount = remember(state.syllabi, snap) {
        if (snap == null || state.syllabi.isEmpty()) 0 else {
            val course = snap.profile.courseName.ifBlank { snap.profile.courseCode }
            val semStr = snap.profile.semester
            val names = snap.papers.map { it.paperName }.filter { it.isNotBlank() }
            state.syllabi.count { CollegeWebsiteClient.matchSyllabusItem(it, course, semStr, names) != null }
        }
    }

    val partialWarnings = snap?.partialWarnings.orEmpty()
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
                if (state.syncing) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                EmptyOrErrorState(
                    title = if (state.syncing) (state.syncStage ?: "Syncing your records") else "No portal records loaded",
                    body = state.syncError ?: "Pull down or tap Refresh to fetch your attendance, marks, and papers.",
                    actionLabel = if (!state.syncing) "Refresh now" else null,
                    onAction = onRefresh
                )
            }
        }
        return
    }

    val nextDayPreview = rememberNextClassPreview(state.classes, todayClasses, nowMinutes, is24Hour)
    // The one thing Home answers first: what is happening now, or what is next today.
    val focusClass = todayClasses.firstOrNull {
        nowMinutes >= TimetableCodec.minutes(it.start) && nowMinutes < TimetableCodec.minutes(it.end)
    } ?: todayClasses
        .filter { TimetableCodec.minutes(it.start) > nowMinutes }
        .minByOrNull { TimetableCodec.minutes(it.start) }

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
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        state.syncStage?.let { stage ->
                            Text(
                                text = stage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

        // The header greets, and says how fresh everything below it is. Roll number, course and
        // semester belong to the You tab, so they are not repeated here.
        // Block 1: one line, who this is and the way to refresh. Everything else the old header
        // carried — the gradient, the college's name, the sync pill, the meta value — is gone.
        item {
            val name = snap.profile.name.trim().ifBlank { state.savedName.trim() }
            val greeting = if (name.isBlank()) {
                "Hi"
            } else {
                "Hi, ${name.split(Regex("\\s+")).joinToString(" ") { word ->
                    if (word == word.uppercase(Locale.US)) {
                        word.lowercase(Locale.US).replaceFirstChar { it.uppercase(Locale.US) }
                    } else {
                        word
                    }
                }}"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).semantics { heading() }
                )
                Spacer(Modifier.width(Spacing.insideCard))
                TappableIconButton(onClick = onRefresh, enabled = !state.syncing) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh college records"
                    )
                }
            }
        }

        // One decision, taken in one place, so Settings cannot say something different about the
        // same fault.
        val statusFacts = portalStatusFacts(
            sessionExpired = state.sessionExpired,
            isOffline = state.isOffline,
            freshness = state.freshness,
            syncError = state.syncError,
            partialWarnings = partialWarnings
        )
        if (statusFacts != null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PortalStatusBanners(
                        sessionExpired = statusFacts.sessionExpired,
                        isOffline = statusFacts.isOffline,
                        syncError = statusFacts.syncError,
                        partialWarnings = statusFacts.partialWarnings,
                        onRefresh = onRefresh,
                        onSignInAgain = onSignInAgain
                    )
                }
            }
        }


        item { SectionHeader(stringResource(R.string.home_today), icon = Icons.Filled.DateRange) }

        // Block 2: today, the largest thing on the screen. At most five lines: the label row,
        // the class that is happening or next, up to two more of today's classes, and the way to
        // the timetable. The whole card is one stop, and its one sentence is the same facts.
        item {
            val focus = focusClass
            if (focus != null) {
                val sMin = TimetableCodec.minutes(focus.start)
                val eMin = TimetableCodec.minutes(focus.end)
                val running = nowMinutes in sMin until eMin
                // The countdown is the number a sighted student reads first, so it is kept
                // apart from the fallback text below: the sentence reads it out, and the
                // fallback start time is already in the range and is not repeated.
                val countdown = when {
                    running -> "${eMin - nowMinutes} min left"
                    sMin - nowMinutes <= 60 -> "In ${sMin - nowMinutes} min"
                    else -> null
                }
                val trailing = countdown ?: TimetableCodec.formatDisplay(focus.start, is24Hour)
                // Today's classes after this one, in time order. A slot whose time cannot be read
                // is skipped rather than drawn with a blank time.
                val rest = todayClasses
                    .filter { TimetableCodec.minutes(it.start) > sMin }
                    .sortedBy { TimetableCodec.minutes(it.start) }
                    .take(2)
                val range = TimetableCodec.formatRange(focus, is24Hour)
                val room = focus.room.takeIf { it.isNotBlank() }
                val spoken = buildString {
                    append(if (running) "Happening now: " else "Next class: ")
                    append(focus.subject)
                    append(", ")
                    append(range)
                    if (room != null) {
                        append(", room ")
                        append(room)
                    }
                    if (countdown != null) {
                        // The same words the card draws on the right.
                        append(", ")
                        append(countdown)
                    }
                    rest.forEach { later ->
                        append(". Then ")
                        append(later.subject)
                        append(", ")
                        append(TimetableCodec.formatRange(later, is24Hour))
                    }
                    append(". Opens the timetable.")
                }
                CleanSurfaceCard(
                    onClick = { onOpenAcademicsTab(AcademicsTab.TIMETABLE) },
                    modifier = Modifier.semantics(mergeDescendants = true) {
                        // No heading(): the card is a button, and a button in the heading list is a
                        // control a reader cannot tell from a title.
                        contentDescription = spoken
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (running) stringResource(R.string.home_happening_now) else stringResource(R.string.home_next_class),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = trailing,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                            // One line that is not allowed to wrap has to say where it was cut,
                            // or a long value just stops mid-string with nothing to show it.
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(Spacing.tight))
                    Text(
                        text = androidx.compose.ui.text.buildAnnotatedString {
                            androidx.compose.ui.text.withStyle(
                                androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.SemiBold)
                            ) { append(focus.subject) }
                            append("  ")
                            androidx.compose.ui.text.withStyle(
                                androidx.compose.ui.text.SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)
                            ) {
                                append(range)
                                if (room != null) {
                                    append(" · Room ")
                                    append(room)
                                }
                            }
                        },
                        style = MaterialTheme.typography.bodyLarge
                    )
                    rest.forEach { later ->
                        Spacer(Modifier.height(Spacing.tight))
                        Text(
                            text = buildString {
                                append(TimetableCodec.formatDisplay(later.start, is24Hour))
                                append(" · ")
                                append(later.subject)
                                later.room.takeIf { it.isNotBlank() }?.let {
                                    append(" · Room ")
                                    append(it)
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(Spacing.insideCard))
                    Text(
                        text = stringResource(R.string.home_open_timetable),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                CleanSurfaceCard(
                    onClick = { onOpenAcademicsTab(AcademicsTab.TIMETABLE) },
                    modifier = Modifier.semantics(mergeDescendants = true) { }
                ) {
                    Icon(
                        imageVector = Icons.Filled.DateRange,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.height(Spacing.tight))
                    Text(
                        text = if (state.classes.isEmpty()) {
                            stringResource(R.string.home_no_timetable)
                        } else {
                            stringResource(R.string.home_nothing_left)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(Spacing.tight))
                    Text(
                        text = if (state.classes.isEmpty()) {
                            stringResource(R.string.home_add_classes_hint)
                        } else {
                            nextDayPreview ?: stringResource(R.string.home_no_classes_today)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(Spacing.insideCard))
                    Text(
                        text = if (state.classes.isEmpty()) {
                            stringResource(R.string.home_set_up_timetable)
                        } else {
                            stringResource(R.string.home_view_week)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item { SectionHeader(stringResource(R.string.home_attendance_heading), icon = Icons.Filled.CheckCircle) }

        // Block 3: attendance, three lines, no ring and no pill. The percentage is a number, not
        // a shape to read, and the plan sentence is the app's own arithmetic and says so.
        item {
            val hasClasses = snap.overallHeld > 0
            val isShortOverall = hasClasses &&
                !AttendancePlanner.meetsTarget(snap.overallAttended, snap.overallHeld, target)
            val plan = remember(snap, target) { AttendancePlanner.overallPlan(snap, target) }
            val planLine = when {
                !hasClasses -> null
                plan.safe -> "You can miss ${pluralStringResource(R.plurals.more_classes, plan.canMiss, plan.canMiss)}."
                else -> "Attend the next ${pluralStringResource(R.plurals.classes, plan.mustAttend, plan.mustAttend)} to reach ${state.targetAttendancePercent}%."
            }
            // The one case the plan cannot answer: the target is out of reach however the rest
            // of the term goes. It is said only when the timetable proves it, using every class
            // still on it as the best case. With no timetable there is nothing to prove.
            val classesLeft = remember(state.classes) { AttendancePlanner.remainingClasses(state.classes) }
            val outOfReach = hasClasses && !plan.safe && classesLeft != null &&
                AttendancePlanner.project(
                    attended = snap.overallAttended,
                    held = snap.overallHeld,
                    attendExtra = classesLeft,
                    missExtra = 0
                ) < state.targetAttendancePercent
            val outOfReachLine = if (outOfReach) {
                "Even attending every class left this semester will not reach ${state.targetAttendancePercent}%."
            } else null
            val shortLine = when {
                shortPapers.isEmpty() -> null
                shortPapers.size == 1 ->
                    "${shortPapers.first().paperName} (${formatPercent(shortPapers.first().percent)}) is below ${state.targetAttendancePercent}%"
                else ->
                    "${shortPapers.first().paperName} (${formatPercent(shortPapers.first().percent)}) and " +
                        "${pluralStringResource(R.plurals.more_papers, shortPapers.size - 1, shortPapers.size - 1)} are below ${state.targetAttendancePercent}%"
            }
            // The count is read once here because the sentence and the drawn line both use it,
            // and a plural lookup is not something to call from inside a string builder.
            val heldText = pluralStringResource(R.plurals.classes, snap.overallHeld, snap.overallHeld)
            val spoken = buildString {
                if (hasClasses) {
                    append(formatPercent(snap.overallPercentExact))
                    append(", ")
                    append(snap.overallAttended)
                    append(" of ")
                    append(heldText)
                    append(", target ")
                    append(state.targetAttendancePercent)
                    append(" percent. ")
                } else {
                    append("No classes yet. ")
                }
                planLine?.let { append(it); append(" ") }
                outOfReachLine?.let { append(it); append(" ") }
                shortLine?.let { append(it); append(" ") }
                append("Opens attendance.")
            }
            CleanSurfaceCard(
                onClick = { onSelectTab(PrimaryTab.ATTENDANCE) },
                containerColor = if (isShortOverall) sem.warningContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                borderColor = if (isShortOverall) sem.warning else MaterialTheme.colorScheme.outline,
                modifier = Modifier.semantics(mergeDescendants = true) {
                    // No heading(): this card opens the Attendance tab.
                    contentDescription = spoken
                }
            ) {
                Text(
                    text = if (hasClasses) {
                        androidx.compose.ui.text.buildAnnotatedString {
                            androidx.compose.ui.text.withStyle(
                                androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.SemiBold)
                            ) { append(formatPercent(snap.overallPercentExact)) }
                            append(" · ")
                            append(snap.overallAttended)
                            append(" of ")
                            append(heldText)
                            append(" · Target ")
                            append(state.targetAttendancePercent)
                            append("%")
                        }
                    } else {
                        androidx.compose.ui.text.buildAnnotatedString {
                            append(stringResource(R.string.home_no_classes_yet))
                        }
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (planLine != null) {
                    Spacer(Modifier.height(Spacing.tight))
                    Text(
                        text = planLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (plan.safe) sem.success else sem.warning
                    )
                }
                if (hasClasses) {
                    // A thin line under the numbers: progress to the target, in the colour the
                    // sentence uses. It replaces the ring, it is not the ring back: no circle, no
                    // animation, and the card's own sentence already says the percentage and the
                    // target, so nothing is left to be read from the line alone.
                    Spacer(Modifier.height(Spacing.tight))
                    val fraction = (snap.overallPercentExact / 100.0).toFloat().coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .height(4.dp)
                                .clip(MaterialTheme.shapes.extraSmall)
                                .background(if (isShortOverall) sem.warning else sem.success)
                        )
                    }
                }
                if (outOfReachLine != null) {
                    Spacer(Modifier.height(Spacing.tight))
                    Text(
                        text = outOfReachLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.warning
                    )
                }
                if (shortLine != null) {
                    Spacer(Modifier.height(Spacing.tight))
                    Text(
                        text = shortLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.warning
                    )
                }
            }
        }

        item { SectionHeader(stringResource(R.string.home_exam_section), icon = Icons.Filled.School) }

        // Block 4: the next exam, in one row that never disappears and is never merged, because
        // a merged row swallows the button inside it.
        item {
            val exam = upcomingExam
            val line = if (exam == null) {
                stringResource(R.string.home_no_exams)
            } else {
                val date = if (exam.whenMillis > 0L) examDateFormatter.format(Date(exam.whenMillis)) else exam.dateText
                val days = if (exam.whenMillis > 0L) ExamsRepository.istDaysUntil(exam.whenMillis) else null
                val countdown = when {
                    days == null -> ""
                    days <= 0 -> "Today"
                    days == 1 -> "Tomorrow"
                    else -> "In $days days"
                }
                listOf(
                    exam.paperName.ifBlank { "Paper ${exam.code}" },
                    date,
                    // The time the sheet prints, between the date and the countdown: without
                    // it a 9:00 AM paper and a 2:00 PM paper on the same day read the same.
                    // A sitting with no printed time is shown without one, not guessed.
                    exam.timeText.trim(),
                    countdown
                ).filter { it.isNotBlank() }.joinToString(" · ")
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (exam == null) {
                    Icon(
                        imageVector = Icons.Filled.DateRange,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { onOpenAcademicsTab(AcademicsTab.EXAMS) }) {
                    Text(stringResource(R.string.home_all_exams))
                }
            }
        }

        // Block 5: Notifications. His own channel, the newest post, and the way into the rest.
        item {
            SectionHeader(stringResource(R.string.home_notifications), icon = Icons.Filled.Notifications)
            val ownFeed = state.feed?.own ?: state.feed
            val post = ownFeed?.posts?.firstOrNull()
            CleanSurfaceCard(onClick = { onOpenUpdates("OWN") }) {
                when {
                    post == null && !state.feedProblem.isNullOrBlank() -> {
                        // A failed read says it failed, with the way back.
                        Text(
                            text = state.feedProblem.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(onClick = onRefresh) {
                            Text(stringResource(R.string.home_try_again))
                        }
                    }
                    post == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.home_nothing_posted),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    else -> {
                        Text(
                            text = post.text,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val more = (ownFeed?.posts?.size ?: 1) - 1
                        val sub = listOfNotNull(
                            post.postedAtText.takeIf { it.isNotBlank() },
                            if (more > 0) "${pluralStringResource(R.plurals.more_posts, more, more)} in Notifications" else null
                        ).joinToString(" · ")
                        if (sub.isNotBlank()) {
                            Spacer(Modifier.height(Spacing.tight))
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Block 6: Updates. The newest college circular, and the way into the rest.
        item {
            SectionHeader(stringResource(R.string.home_updates), icon = Icons.Filled.Campaign)
            val latest = state.notices.firstOrNull { it.id in state.newNoticeIds }
                ?: state.notices.firstOrNull()
            CleanSurfaceCard(onClick = { onOpenUpdates("WEBSITE") }) {
                when {
                    latest == null && !state.noticesError.isNullOrBlank() -> {
                        Text(
                            text = state.noticesError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(onClick = onRefresh) {
                            Text(stringResource(R.string.home_try_again))
                        }
                    }
                    latest == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Campaign,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.home_no_circulars),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    else -> {
                        Text(
                            text = latest.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val unread = latest.id in state.newNoticeIds
                        val more = state.notices.size - 1
                        val sub = listOfNotNull(
                            if (unread) "NEW" else null,
                            latest.dateText.takeIf { it.isNotBlank() },
                            if (more > 0) "${pluralStringResource(R.plurals.more_circulars, more, more)} in Updates" else null
                        ).joinToString(" · ")
                        if (sub.isNotBlank()) {
                            Spacer(Modifier.height(Spacing.tight))
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Balanced 2x2 quick-access strip (never truncates on compact phones)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Each pair shares one height, so a tile whose label wraps does not leave its
                // neighbour short and the strip stays even at a large text setting.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // The Timetable tile is gone: the Today card above already answers that
                    // question, and showing both was the duplicate he saw twice on one screen.
                    QuickTile(
                        title = "Exams",
                        subtitle = examTileSubtitle,
                        icon = Icons.Filled.DateRange,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        onOpenAcademicsTab(AcademicsTab.EXAMS)
                    }
                    QuickTile(
                        title = "Syllabus",
                        subtitle = if (mySyllabusCount > 0) "$mySyllabusCount for course" else "Course & subjects",
                        // A document, not the graduation cap: the cap belongs to the Exam
                        // heading now, and two tiles reading as the same mark is the thing this
                        // change is for. MenuBook is already the Notes & PYQs tile.
                        icon = Icons.Filled.Description,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        // Syllabus is not a tab of its own: the Study tab is where the syllabus,
                        // the notes and the past papers live, so the tile opens that.
                        onOpenAcademicsTab(AcademicsTab.STUDY)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickTile(
                        title = "Marks",
                        subtitle = "Internal assessment",
                        icon = Icons.Filled.CheckCircle,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        onOpenAcademicsTab(AcademicsTab.MARKS)
                    }
                    QuickTile(
                        title = "Notes & PYQs",
                        subtitle = if (myPyqCount > 0) "${pluralStringResource(R.plurals.papers, myPyqCount, myPyqCount)} from past exams" else "Notes and past papers",
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        onOpenAcademicsTab(AcademicsTab.STUDY)
                    }
                }
            }
        }

        }
    }
}

private fun rememberNextClassPreview(
    allSlots: List<com.arsdportal.data.ClassSlot>,
    todaySlots: List<com.arsdportal.data.ClassSlot>,
    nowMinutes: Int,
    is24Hour: Boolean
): String? {
    if (allSlots.isEmpty()) return null
    val allTodayDone = todaySlots.isNotEmpty() && todaySlots.all { TimetableCodec.minutes(it.end) <= nowMinutes }
    if (!allTodayDone && todaySlots.isNotEmpty()) return null

    val todayIdx = TimetableCodec.todayIndex()
    for (offset in 1..7) {
        val checkIdx = ((todayIdx - 1 + offset) % 7) + 1
        val slots = TimetableCodec.forDay(allSlots, checkIdx)
        if (slots.isNotEmpty()) {
            val first = slots.first()
            val dayLabel = if (offset == 1) "Tomorrow" else TimetableCodec.dayNames[checkIdx - 1]
            val formattedTime = TimetableCodec.formatDisplay(first.start, is24Hour)
            return "Up next ($dayLabel): ${first.subject} at $formattedTime"
        }
    }
    return null
}

/**
 * The one card that answers "what is happening now, or what is next".
 *
 * A label says which question it is answering, the title is the thing itself, one line carries the
 * time, the room and what else is left today, and the trailing text says how soon. The whole card
 * opens the screen that has the rest.
 */
@Composable
private fun NextUpCard(
    label: String,
    title: String,
    detail: String,
    trailing: String?,
    running: Boolean,
    actionLabel: String,
    onClick: () -> Unit
) {
    CleanSurfaceCard(
        onClick = onClick,
        containerColor = if (running) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        borderColor = if (running) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.outlineVariant
        }
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = MaterialTheme.shapes.extraSmall,
                color = if (running) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (running) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Spacer(Modifier.weight(1f))
            if (!trailing.isNullOrBlank()) {
                Text(
                    text = trailing,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (running) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    // "In 45 min" and "10:20 AM" are one fact each; at a large text size they
                    // were breaking in two beside the label.
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.height(Spacing.insideCard))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() }
        )
        if (detail.isNotBlank()) {
            Spacer(Modifier.height(Spacing.tight))
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(Spacing.insideCard))
        Text(
            text = actionLabel,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun QuickTile(
    title: String,
    subtitle: String,
    painter: Painter? = null,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        // A tile keeps the same height whether its label is one line or two, so the strip of
        // shortcuts stays level at any text size.
        modifier = modifier.heightIn(min = 76.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            } else if (painter != null) {
                Icon(
                    painter = painter,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

        // Block 8: an update, when there is one. One row, not merged, with its own dismiss.
        val updAvail = state.updateState.available
        if (updAvail != null && updAvail.tagName != state.updateState.dismissedBannerTag) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Update ${updAvail.tagName} · " +
                            com.arsdportal.data.AppUpdater.formatSize(updAvail.apkSizeBytes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    androidx.compose.material3.Button(onClick = onOpenUpdateDialog) {
                        Text(
                            if (state.updateState.downloadedApkPath != null) {
                                stringResource(R.string.home_install)
                            } else {
                                stringResource(R.string.home_update)
                            }
                        )
                    }
                    // No modifier here: TappableIconButton takes only onClick, enabled and
                    // content, and it is already a 48dp square inside (CommonUi.kt, its own Box
                    // is Modifier.size(48.dp)). Passing one was a compile error.
                    TappableIconButton(onClick = onDismissUpdateBanner) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.home_hide_update)
                        )
                    }
                }
            }
        }
        }
    }
}
