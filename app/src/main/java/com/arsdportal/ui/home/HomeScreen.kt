package com.arsdportal.ui.home

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arsdportal.AcademicsTab
import com.arsdportal.AppUiState
import com.arsdportal.R
import com.arsdportal.PrimaryTab
import com.arsdportal.core.counted
import com.arsdportal.data.AttendancePlanner
import com.arsdportal.data.portalStatusFacts
import com.arsdportal.data.CollegeNotice
import com.arsdportal.data.CollegeWebsiteClient
import com.arsdportal.data.DocumentKind
import com.arsdportal.data.ExamsRepository
import com.arsdportal.data.InAppDocument
import com.arsdportal.data.TimetableCodec
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.formatRelativeAge
import com.arsdportal.ui.feed.FeedSection
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PortalStatusBanners
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.RemoteThumbnailImage
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.components.UpdateBannerCard
import com.arsdportal.ui.components.formatPercent
import com.arsdportal.ui.components.formatRelativeSyncTime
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

    val firstName = snap.profile.name.trim()
        .split(Regex("\\s+"))
        .firstOrNull()
        ?.lowercase(Locale.US)
        ?.replaceFirstChar { it.uppercase(Locale.US) }
        .orEmpty()
        .ifBlank { "Student" }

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
        // The pictures that close Home, worked out once per feed rather than on every frame.
        val banners = remember(state.feed) { bannersOf(state.feed) }
        val ownChannelTitle = (state.feed?.own ?: state.feed)?.channel?.title ?: "Updates"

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

        val updAvail = state.updateState.available
        if (updAvail != null && updAvail.tagName != state.updateState.dismissedBannerTag) {
            item {
                UpdateBannerCard(
                    updateState = state.updateState,
                    onOpenDialog = onOpenUpdateDialog,
                    onDismiss = onDismissUpdateBanner
                )
            }
        }

        // Block 2: today, the largest thing on the screen. At most five lines: the label row,
        // the class that is happening or next, up to two more of today's classes, and the way to
        // the timetable. The whole card is one stop, and its one sentence is the same facts.
        item {
            val focus = focusClass
            if (focus != null) {
                val sMin = TimetableCodec.minutes(focus.start)
                val eMin = TimetableCodec.minutes(focus.end)
                val running = nowMinutes in sMin until eMin
                val trailing = when {
                    running -> "${eMin - nowMinutes} min left"
                    sMin - nowMinutes <= 60 -> "In ${sMin - nowMinutes} min"
                    else -> TimetableCodec.formatDisplay(focus.start, is24Hour)
                }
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
                        heading()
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
                            softWrap = false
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
                    modifier = Modifier.semantics(mergeDescendants = true) { heading() }
                ) {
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

        // Attendance summary hero card with animated progress ring & tonal status pill
        item {
            val hasClasses = snap.overallHeld > 0
            val isShortOverall = hasClasses && snap.overallPercentExact < target
            val targetProgress = if (hasClasses) (snap.overallPercentExact / 100.0).toFloat().coerceIn(0f, 1f) else 0f
            val animatedProgress by animateFloatAsState(
                targetValue = targetProgress,
                animationSpec = tween(durationMillis = 700),
                label = "home_attendance_ring"
            )
            CleanSurfaceCard(
                onClick = { onSelectTab(PrimaryTab.ATTENDANCE) },
                containerColor = if (isShortOverall) sem.warningContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                borderColor = if (isShortOverall) sem.warning else MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                modifier = Modifier.animateContentSize()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .clearAndSetSemantics { },
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            progress = { animatedProgress },
                            color = if (isShortOverall) sem.warning else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surface,
                            strokeWidth = 6.dp,
                            modifier = Modifier.fillMaxSize()
                        )
                        // The ring is a shape, not a second reading: the percentage is stated
                        // once, in the card's own text beside it.
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.home_overall_attendance),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(Spacing.insideCard))
                            if (hasClasses) {
                                // The pill sits beside the overall percentage, so it says what
                                // that percentage is: on track or short. A single paper below the
                                // target is named in the line under the card instead of being
                                // blamed on the total, which can be perfectly healthy.
                                val short = isShortOverall
                                Surface(
                                    shape = MaterialTheme.shapes.extraSmall,
                                    color = if (short) sem.warningContainer else sem.successContainer
                                ) {
                                    Text(
                                        text = if (short) stringResource(R.string.home_shortage) else stringResource(R.string.home_on_track),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (short) sem.warning else sem.success,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (hasClasses) formatPercent(snap.overallPercentExact) else stringResource(R.string.home_no_classes_yet),
                            style = MaterialTheme.typography.titleLarge,
                            color = if (isShortOverall) sem.warning else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (hasClasses) {
                                "${snap.overallAttended} of ${counted(snap.overallHeld, "class", "classes")} · Target ${state.targetAttendancePercent}%"
                            } else {
                                stringResource(R.string.home_attendance_empty)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (shortPapers.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    SubtleDivider()
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "${counted(shortPapers.size, "paper")} below ${state.targetAttendancePercent}%: " +
                            "${shortPapers.first().paperName} (${formatPercent(shortPapers.first().percent)})" +
                            if (shortPapers.size > 1) " and ${shortPapers.size - 1} more" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.warning
                    )
                }
            }
        }

        // What is new, in the order he asked for and each in its own block: the app's own channel
        // first, then his exams.
        // The app's own channel, or the reason it could not be read. A failed read is never drawn
        // as an empty channel: the recorded problem is what the student sees, with the way back.
        if (state.feed != null || state.feedProblem != null) {
            item {
                FeedSection(
                    feed = state.feed?.own ?: state.feed,
                    problem = state.feedProblem,
                    fetchedAt = state.feedFetchedAt,
                    loading = state.feedLoading,
                    onViewAll = { onOpenUpdates("OWN") },
                    onDownloadBytes = onDownloadBytes,
                    onRetry = onRefresh
                )
            }
        }

        // His next two exams, in one row that reads as a sentence. The Today card is about
        // today, so the exam dates live here and are not stated twice.
        if (nextExams.isNotEmpty()) {
            item {
                SectionHeader(stringResource(R.string.home_exam_section))
                // The date sheet is read every few days, not on every refresh, so the card says
                // when it was last checked: an old sheet is never mistaken for a fresh one.
                val sheetCheckedAt = state.exams?.fetchedAt ?: 0L
                if (sheetCheckedAt > 0L) {
                    Text(
                        text = "Date sheet checked ${formatRelativeAge(sheetCheckedAt)}. Confirm the dates on the DU website before you rely on them.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                CleanSurfaceCard(onClick = { onOpenAcademicsTab(AcademicsTab.EXAMS) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (nextExams.size == 1) stringResource(R.string.home_upcoming_exam) else stringResource(R.string.home_upcoming_exams),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        nextExams.forEach { exam ->
                            val days = if (exam.whenMillis > 0L) ExamsRepository.istDaysUntil(exam.whenMillis) else null
                            val date = if (exam.whenMillis > 0L) examDateFormatter.format(Date(exam.whenMillis)) else exam.dateText
                            val countdown = when {
                                days == null -> ""
                                days <= 0 -> "Today"
                                days == 1 -> "Tomorrow"
                                else -> "In $days days"
                            }
                            Text(
                                text = listOf(
                                    exam.paperName.ifBlank { "Paper ${exam.code}" },
                                    listOfNotNull(date, exam.timeText.takeIf { it.isNotBlank() }, countdown.ifBlank { null }).joinToString(", ")
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }

        // The college's channel is not shown for now. One line says so in its place, rather than
        // the section quietly disappearing and leaving a student to wonder where it went.
        item {
            CleanSurfaceCard {
                Text(
                    text = "Some features are currently restricted. They will come back once the college approves the app.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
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
                        icon = Icons.Filled.School,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        onOpenAcademicsTab(AcademicsTab.SYLLABI)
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
                        subtitle = if (myPyqCount > 0) "${counted(myPyqCount, "paper")} from past exams" else "Notes and past papers",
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

        // The exam countdown keeps its own card only when the next-up card is already answering
        // with a class, so one date is never stated twice on the same screen.
        if (upcomingExam != null && focusClass != null) {
            item {
                val dateStr = if (upcomingExam.whenMillis > 0L) examDateFormatter.format(Date(upcomingExam.whenMillis)) else upcomingExam.dateText
                val days = if (upcomingExam.whenMillis > 0L) ExamsRepository.istDaysUntil(upcomingExam.whenMillis) else null
                val countdown = when {
                    days == null -> ""
                    days <= 0 -> "Today"
                    days == 1 -> "Tomorrow"
                    else -> "In $days days"
                }
                CleanSurfaceCard(onClick = { onOpenAcademicsTab(AcademicsTab.EXAMS) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.DateRange,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Next exam",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(Spacing.tight))
                            Text(
                                text = upcomingExam.paperName.ifBlank { "Paper ${upcomingExam.code}" },
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = listOf(dateStr, upcomingExam.timeText, countdown).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // A failed events fetch is said once, in the section's own place, with a retry.
        // Shown whether or not there are events: a saved list needs the same warning as an empty one.
        val eventsNotice = state.publicNotices[com.arsdportal.data.PublicSource.Events]
        // What is still ahead is decided here, at display time, from the whole fetched list. The
        // list itself is stored untouched, so a refresh that returns only past events is still a
        // successful refresh with a real answer rather than an empty one.
        val eventsSplit = com.arsdportal.data.splitUpcomingEvents(
            state.events,
            System.currentTimeMillis()
        )
        val nothingUpcoming = com.arsdportal.data.nothingUpcomingSentence(eventsSplit)
        if (eventsNotice != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = eventsNotice.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onRefreshEvents) { Text(eventsNotice.actionLabel) }
                }
            }
        }

        // Campus news & events (live from arsdcollege.ac.in with photos)
        if (nothingUpcoming != null && eventsNotice == null) {
            item {
                SectionHeader("Campus news & events")
                CleanSurfaceCard {
                    Text(
                        text = nothingUpcoming,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = onRefreshEvents) { Text("Check again") }
                }
            }
        }
        if (eventsSplit.hasUpcoming) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader("Campus news & events", Modifier.weight(1f))
                    TextButton(onClick = { onOpenUpdates("EVENTS") }) { Text("View all") }
                }
                CleanSurfaceCard {
                    eventsSplit.upcoming.take(3).forEachIndexed { idx, ev ->
                        if (idx > 0) SubtleDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable {
                                    onOpenDocument(
                                        InAppDocument(
                                            title = ev.title,
                                            url = ev.url,
                                            sourceLabel = "ARSD Events",
                                            kind = DocumentKind.ARTICLE
                                        )
                                    )
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (ev.bannerUrl.isNotBlank() && onDownloadBytes != null) {
                                RemoteThumbnailImage(
                                    url = ev.bannerUrl,
                                    contentDescription = null,
                                    onDownloadBytes = onDownloadBytes,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(MaterialTheme.shapes.small)
                                )
                                Spacer(Modifier.width(12.dp))
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.DateRange,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = ev.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val sub = listOf(ev.dateText, ev.venue).filter { it.isNotBlank() }.joinToString(" · ")
                                if (sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // The newest circular, with a count of the rest. The full list lives in Updates.
        item {
            SectionHeader("Official notices")
            val latest = state.notices.firstOrNull { it.id in state.newNoticeIds } ?: state.notices.firstOrNull()
            if (latest == null) {
                CleanSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (state.noticesLoading) "Fetching the latest circulars..." else "No circulars saved on this phone yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { onOpenUpdates("WEBSITE") }) { Text("Open") }
                    }
                }
            } else {
                CleanSurfaceCard(onClick = { onOpenUpdates("WEBSITE") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = latest.title,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sub = listOf(latest.dateText, latest.source)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            if (sub.isNotBlank()) {
                                Spacer(Modifier.height(Spacing.tight))
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (latest.id in state.newNoticeIds) {
                            Spacer(Modifier.width(Spacing.insideCard))
                            Surface(
                                shape = MaterialTheme.shapes.extraSmall,
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = "NEW",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    val others = state.notices.size - 1
                    if (others > 0) {
                        Spacer(Modifier.height(Spacing.insideCard))
                        Text(
                            text = "$others more in Notices",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // The end of Home says what this is and which version he is running, so the screen closes
        // on something deliberate rather than on empty space.
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // The version and the plain statement that this is an independent project live
                // on About, so Home closes on something About does not already say.
                Text(
                    text = "Everything above is saved on this phone",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        // The pictures, at the very end of Home and nowhere else: a short strip, with "See all"
        // for the whole set as a list of rows. Everything above this stays as it was.
        if (banners.isNotEmpty()) {
            item {
                HomePhotoStrip(
                    banners = banners,
                    channelTitle = ownChannelTitle,
                    onDownloadBytes = onDownloadBytes
                )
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
                    softWrap = false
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
                    modifier = Modifier.size(18.dp)
                )
            } else if (painter != null) {
                Icon(
                    painter = painter,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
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
        }
    }
}
