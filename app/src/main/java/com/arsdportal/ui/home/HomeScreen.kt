package com.arsdportal.ui.home

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.arsdportal.AcademicsTab
import com.arsdportal.AppUiState
import com.arsdportal.PrimaryTab
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.arsdportal.data.AttendancePlanner
import com.arsdportal.data.AttendanceSummary
import com.arsdportal.data.CampusEventItem
import com.arsdportal.data.CollegeNotice
import com.arsdportal.data.CollegeWebsiteClient
import com.arsdportal.data.DocumentKind
import com.arsdportal.data.ExamsRepository
import com.arsdportal.data.Greeting
import com.arsdportal.data.InAppDocument
import com.arsdportal.data.TimetableCodec
import com.arsdportal.data.nothingUpcomingSentence
import com.arsdportal.data.portalStatusFacts
import com.arsdportal.data.splitUpcomingEvents
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PortalStatusBanners
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.RemoteThumbnailImage
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.components.UpdateBannerCard
import com.arsdportal.ui.components.formatClockUpdateTime
import com.arsdportal.ui.components.formatPercent
import com.arsdportal.ui.components.formatRelativeSyncTime
import com.arsdportal.ui.feed.FeedSection
import com.arsdportal.ui.profile.rememberProfileBitmap
import com.arsdportal.ui.theme.HeroPattern
import com.arsdportal.ui.theme.LocalArsdTheme
import com.arsdportal.ui.theme.motionMillis
import com.arsdportal.ui.theme.LocalSemanticColors
import com.arsdportal.ui.theme.Spacing
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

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
    onRefreshEvents: () -> Unit = {},
    onMessage: (String) -> Unit = {}
) {
    val snap = state.snapshot
    val sem = LocalSemanticColors.current
    // The header card's own colours come from the theme, not from alpha over the accent, so a
    // new palette cannot quietly push the words on it below a readable contrast.
    val hero = LocalArsdTheme.current.hero
    val context = LocalContext.current
    val is24Hour = android.text.format.DateFormat.is24HourFormat(context)
    var showAllEventsDialog by rememberSaveable { mutableStateOf(false) }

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
    val examBadgeDayFormatter = remember {
        SimpleDateFormat("d", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }
    }
    val examBadgeMonthFormatter = remember {
        SimpleDateFormat("MMM", Locale.US).apply {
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
    val examTileSubtitle = remember(state.exams) {
        val next = state.exams?.entries?.let { ExamsRepository.upcomingExams(it).firstOrNull() }
        if (next == null) {
            "Date sheets"
        } else {
            val days = if (next.whenMillis > 0L) ExamsRepository.istDaysUntil(next.whenMillis) else null
            val shortDate = if (next.whenMillis > 0L) {
                SimpleDateFormat("d MMM", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("Asia/Kolkata")
                }.format(Date(next.whenMillis))
            } else next.dateText
            when {
                days == null -> shortDate
                days <= 0 -> "$shortDate · Today"
                days == 1 -> "$shortDate · Tomorrow"
                else -> "$shortDate · ${days}d"
            }
        }
    }
    val myPyqCount = state.pyqPapers.size
    val mySyllabusCount = remember(state.syllabi, snap) {
        if (snap == null || state.syllabi.isEmpty()) 0 else {
            val course = snap.profile.courseName.ifBlank { snap.profile.courseCode }
            val semStr = snap.profile.semester
            val names = snap.papers.map { it.paperName }.filter { it.isNotBlank() }
            state.syllabi.count { CollegeWebsiteClient.matchSyllabusItem(it, course, semStr, names) != null }
        }
    }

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
                    title = if (state.syncing) (state.syncStage ?: "Updating your records") else "No records loaded yet",
                    body = state.syncError ?: "Pull down or tap Refresh to load your attendance, marks, and papers.",
                    actionLabel = if (!state.syncing) "Refresh now" else null,
                    onAction = onRefresh
                )
            }
        }
        return
    }

    val firstName = remember(snap.profile.name) {
        snap.profile.name.trim()
            .split(Regex("\\s+"))
            .firstOrNull()
            ?.lowercase(Locale.US)
            ?.replaceFirstChar { it.uppercase(Locale.US) }
            .orEmpty()
            .ifBlank { "Student" }
    }
    val greetingLine = remember(nowMinutes, firstName) {
        val salutation = when {
            nowMinutes < 12 * 60 -> "Good morning"
            nowMinutes < 17 * 60 -> "Good afternoon"
            else -> "Good evening"
        }
        "$salutation, $firstName"
    }
    val academicContextLine = remember(snap.profile.courseName, snap.profile.semester) {
        val cleanCourse = snap.profile.courseName
            .replace(Regex("^\\([^)]*\\)\\s*"), "")
            .trim()
        val semText = snap.profile.semester.trim().takeIf { it.isNotBlank() }?.let { "Sem $it" }
        listOfNotNull(
            cleanCourse.takeIf { it.isNotBlank() },
            semText
        ).joinToString(" · ")
    }

    val nextDayPreview = remember(state.classes, todayClasses, nowMinutes, is24Hour, todayIdx) {
        rememberNextClassPreview(state.classes, todayClasses, nowMinutes, is24Hour, todayIdx)
    }
    val focusClass = remember(todayClasses, nowMinutes) {
        todayClasses.firstOrNull {
            nowMinutes >= TimetableCodec.minutes(it.start) && nowMinutes < TimetableCodec.minutes(it.end)
        } ?: todayClasses
            .filter { TimetableCodec.minutes(it.start) > nowMinutes }
            .minByOrNull { TimetableCodec.minutes(it.start) }
    }

    val eventsSplit = remember(state.events, todayIdx) {
        splitUpcomingEvents(state.events, System.currentTimeMillis())
    }
    val nothingUpcoming = remember(eventsSplit) { nothingUpcomingSentence(eventsSplit) }
    val banners = remember(state.feed) { bannersOf(state.feed) }
    val ownChannelTitle = state.feed?.own?.channel?.title ?: "Updates"
    val partialWarnings = snap.partialWarnings

    val statusFacts = portalStatusFacts(
        sessionExpired = state.sessionExpired,
        isOffline = state.isOffline,
        freshness = state.freshness,
        syncError = state.syncError,
        partialWarnings = partialWarnings
    )

    PullRefreshHost(
        isRefreshing = state.syncing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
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

            // 1. Editorial Institutional Hero Header
            item {
                val updatedClock = formatClockUpdateTime(snap.fetchedAt)
                val hiddenRefreshDescription = if (updatedClock.isNotBlank()) {
                    "Refresh, last updated $updatedClock"
                } else {
                    "Refresh, not synced yet"
                }
                val syncPill = when {
                    state.syncing -> "Updating..."
                    state.isOffline -> if (updatedClock.isNotBlank()) "Offline · Updated $updatedClock" else "Offline · Saved copy"
                    updatedClock.isNotBlank() -> "Updated $updatedClock"
                    else -> "Not synced yet"
                }
                // One short entrance, once, when Home opens. The nodes exist from the first
                // frame, so a screen reader is not kept waiting by it, and with "remove
                // animations" on it does not happen at all.
                var settled by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { settled = true }
                val entrance by animateFloatAsState(
                    targetValue = if (settled) 1f else 0f,
                    animationSpec = tween(durationMillis = motionMillis(260)),
                    label = "heroEntrance"
                )
                val rise by animateDpAsState(
                    targetValue = if (settled) 0.dp else 8.dp,
                    animationSpec = tween(durationMillis = motionMillis(260)),
                    label = "heroRise"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset(y = rise)
                        .alpha(entrance)
                        .clip(MaterialTheme.shapes.large)
                        .background(
                            when (hero.pattern) {
                                HeroPattern.SOLID -> Brush.linearGradient(
                                    listOf(hero.start, hero.start)
                                )
                                HeroPattern.VERTICAL -> Brush.verticalGradient(
                                    listOf(hero.start, hero.end)
                                )
                                HeroPattern.DIAGONAL -> Brush.linearGradient(
                                    listOf(hero.start, hero.end)
                                )
                            }
                        )
                        .semantics {
                            customActions = listOf(
                                CustomAccessibilityAction("Refresh college records") {
                                    if (!state.syncing) onRefresh()
                                    true
                                },
                                CustomAccessibilityAction("Open Attendance") {
                                    onSelectTab(PrimaryTab.ATTENDANCE)
                                    true
                                },
                                CustomAccessibilityAction("Open Timetable") {
                                    onOpenAcademicsTab(AcademicsTab.TIMETABLE)
                                    true
                                },
                                CustomAccessibilityAction("Open Updates") {
                                    onSelectTab(PrimaryTab.NOTICES)
                                    true
                                }
                            )
                        }
                ) {
                    // Visually hidden TalkBack-focusable refresh node: invisible to sighted users
                    // while keeping a full 48dp focus target with live sync freshness for TalkBack.
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(48.dp)
                            .alpha(0f)
                            .clickable(
                                enabled = !state.syncing,
                                role = Role.Button,
                                onClickLabel = "Refresh college records"
                            ) {
                                onRefresh()
                            }
                            .semantics {
                                contentDescription = hiddenRefreshDescription
                            }
                    )
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                        val photo = rememberProfileBitmap(state.hasPhoto, signature = false)
                        val initials = snap.profile.name.trim()
                            .split(Regex("\\s+"))
                            .filter { it.isNotBlank() }
                            .take(2)
                            .map { it.first().uppercaseChar() }
                            .joinToString("")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (photo != null) {
                                Image(
                                    bitmap = photo,
                                    contentDescription = "Open your profile",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable(role = Role.Button) {
                                            onSelectTab(PrimaryTab.PROFILE)
                                        }
                                )
                                Spacer(Modifier.width(12.dp))
                            } else if (initials.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(hero.onHero.copy(alpha = 0.2f))
                                        .clickable(
                                            role = Role.Button,
                                            onClickLabel = "Open your profile"
                                        ) {
                                            onSelectTab(PrimaryTab.PROFILE)
                                        }
                                        .semantics(mergeDescendants = true) {
                                            contentDescription = "Open your profile"
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = initials,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = hero.onHero,
                                        modifier = Modifier.clearAndSetSemantics { }
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "Atma Ram Sanatan Dharma College",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = hero.onHeroMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = greetingLine,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = hero.onHero,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.semantics { heading() }
                                )
                                if (academicContextLine.isNotBlank()) {
                                    Spacer(Modifier.height(Spacing.tight))
                                    Text(
                                        text = academicContextLine,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = hero.onHeroMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.extraSmall,
                                color = hero.onHero.copy(alpha = 0.16f),
                                modifier = Modifier.clearAndSetSemantics { }
                            ) {
                                Text(
                                    text = syncPill,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = hero.onHero,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Status / Update Banners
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

            // 3. Today's Schedule / Live Class Card
            item {
                val focus = focusClass
                if (focus != null) {
                    val sMin = TimetableCodec.minutes(focus.start)
                    val eMin = TimetableCodec.minutes(focus.end)
                    val running = nowMinutes in sMin until eMin
                    val moreToday = todayClasses.count { TimetableCodec.minutes(it.start) > sMin }
                    NextUpCard(
                        label = if (running) "Happening now" else "Next class",
                        title = focus.subject,
                        detail = listOfNotNull(
                            TimetableCodec.formatRange(focus, is24Hour),
                            focus.room.takeIf { it.isNotBlank() }?.let { "Room $it" },
                            focus.teacher.takeIf { it.isNotBlank() },
                            if (moreToday > 0) "$moreToday more today" else null
                        ).joinToString(" · "),
                        trailing = when {
                            running -> "${eMin - nowMinutes} min left"
                            sMin - nowMinutes <= 60 -> "In ${sMin - nowMinutes} min"
                            else -> TimetableCodec.formatDisplay(focus.start, is24Hour)
                        },
                        running = running,
                        actionLabel = "Open timetable",
                        onClick = { onOpenAcademicsTab(AcademicsTab.TIMETABLE) }
                    )
                } else {
                    NextUpCard(
                        label = if (state.classes.isEmpty()) "Timetable" else "Today",
                        title = if (state.classes.isEmpty()) "Set up your timetable" else "Nothing left today",
                        detail = if (state.classes.isEmpty()) {
                            "Add classes manually or load your department sheet."
                        } else {
                            nextDayPreview ?: "No classes scheduled for today."
                        },
                        trailing = null,
                        running = false,
                        actionLabel = if (state.classes.isEmpty()) "Add classes" else "View week",
                        onClick = { onOpenAcademicsTab(AcademicsTab.TIMETABLE) }
                    )
                }
            }

            // 4. Attendance Summary Card (per paper type, college's own figure)
            item {
                val board = remember(snap) { AttendanceSummary.board(snap) }
                val hasClasses = board.hasAnyClasses
                val isShortOverall = hasClasses && (board.statusPercent ?: 0.0) < target
                val short = hasClasses && (isShortOverall || shortPapers.isNotEmpty())
                val planHint = remember(snap, state.targetAttendancePercent) {
                    AttendanceSummary.projectionLine(snap, state.targetAttendancePercent).ifBlank { null }
                }

                CleanSurfaceCard(
                    onClick = { onSelectTab(PrimaryTab.ATTENDANCE) },
                    containerColor = if (isShortOverall) {
                        sem.warningContainer.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    borderColor = if (isShortOverall) {
                        sem.warning
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .animateContentSize()
                        .semantics {
                            customActions = listOf(
                                CustomAccessibilityAction("Open Attendance details") {
                                    onSelectTab(PrimaryTab.ATTENDANCE)
                                    true
                                }
                            )
                        }
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Attendance",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(Spacing.insideCard))
                            if (hasClasses) {
                                Surface(
                                    shape = MaterialTheme.shapes.extraSmall,
                                    color = if (short) sem.warningContainer else sem.successContainer
                                ) {
                                    Text(
                                        text = if (short) "Shortage" else "On track",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (short) sem.warning else sem.success,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        if (hasClasses) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = board.caption,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            board.lines.forEach { line ->
                                Spacer(Modifier.height(5.dp))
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
                                        if (line.countText.isNotBlank()) {
                                            Text(
                                                text = line.countText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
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
                                text = "Attendance appears once classes are recorded",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!planHint.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = planHint,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isShortOverall) sem.warning else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (shortPapers.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        SubtleDivider()
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "${shortPapers.size} paper${if (shortPapers.size == 1) "" else "s"} below ${state.targetAttendancePercent}%: ${shortPapers.first().paperName} (${formatPercent(shortPapers.first().percent)})",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = sem.warning
                        )
                    }
                }
            }

            // 5. Balanced 2x2 Quick-Access Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickTile(
                            title = "Marks",
                            subtitle = if (snap.marks.isNotEmpty()) "${snap.marks.size} subjects" else "Internal marks",
                            icon = Icons.Filled.CheckCircle,
                            iconTint = MaterialTheme.colorScheme.primary,
                            iconBg = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            onOpenAcademicsTab(AcademicsTab.MARKS)
                        }
                        QuickTile(
                            title = "Exams",
                            subtitle = examTileSubtitle,
                            icon = Icons.Filled.DateRange,
                            iconTint = MaterialTheme.colorScheme.tertiary,
                            iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            onOpenAcademicsTab(AcademicsTab.EXAMS)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickTile(
                            title = "Syllabus",
                            subtitle = if (mySyllabusCount > 0) "$mySyllabusCount matched" else "Course syllabus",
                            icon = Icons.Filled.School,
                            iconTint = MaterialTheme.colorScheme.secondary,
                            iconBg = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            onOpenAcademicsTab(AcademicsTab.SYLLABI)
                        }
                        QuickTile(
                            title = "Notes & PYQs",
                            subtitle = if (myPyqCount > 0) "$myPyqCount past papers" else "Notes & past papers",
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            iconTint = MaterialTheme.colorScheme.primary,
                            iconBg = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            onOpenAcademicsTab(AcademicsTab.STUDY)
                        }
                    }
                }
            }

            // 6. Consolidated Upcoming Exams Card (no duplicates)
            if (nextExams.isNotEmpty()) {
                item {
                    val sheetCheckedAt = state.exams?.fetchedAt ?: 0L
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            SectionHeader("Upcoming exams")
                            if (sheetCheckedAt > 0L) {
                                Text(
                                    text = "Date sheet ${formatRelativeSyncTime(sheetCheckedAt).replaceFirstChar { it.lowercase(Locale.US) }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TextButton(
                            onClick = { onOpenAcademicsTab(AcademicsTab.EXAMS) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("All exams")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    CleanSurfaceCard(
                        onClick = { onOpenAcademicsTab(AcademicsTab.EXAMS) },
                        modifier = Modifier.semantics {
                            customActions = listOf(
                                CustomAccessibilityAction("Open all exam dates") {
                                    onOpenAcademicsTab(AcademicsTab.EXAMS)
                                    true
                                }
                            )
                        }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            nextExams.forEachIndexed { idx, exam ->
                                if (idx > 0) SubtleDivider()
                                val days = if (exam.whenMillis > 0L) ExamsRepository.istDaysUntil(exam.whenMillis) else null
                                val date = if (exam.whenMillis > 0L) examDateFormatter.format(Date(exam.whenMillis)) else exam.dateText
                                val countdown = when {
                                    days == null -> ""
                                    days <= 0 -> "Today"
                                    days == 1 -> "Tomorrow"
                                    else -> "In $days days"
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (exam.whenMillis > 0L) {
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = MaterialTheme.colorScheme.tertiaryContainer,
                                            modifier = Modifier
                                                .widthIn(min = 46.dp)
                                                .clearAndSetSemantics { }
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(
                                                    text = examBadgeDayFormatter.format(Date(exam.whenMillis)),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                                )
                                                Text(
                                                    text = examBadgeMonthFormatter.format(Date(exam.whenMillis)).uppercase(Locale.US),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(12.dp))
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = exam.paperName.ifBlank { "Paper ${exam.code}" },
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = listOfNotNull(
                                                date,
                                                exam.timeText.takeIf { it.isNotBlank() }
                                            ).joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (countdown.isNotBlank()) {
                                        Spacer(Modifier.width(8.dp))
                                        Surface(
                                            shape = MaterialTheme.shapes.extraSmall,
                                            color = if (days != null && days <= 1) {
                                                sem.warningContainer
                                            } else {
                                                MaterialTheme.colorScheme.primaryContainer
                                            }
                                        ) {
                                            Text(
                                                text = countdown,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (days != null && days <= 1) {
                                                    sem.warning
                                                } else {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                },
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 7. Official Notices (top 2 directly tappable + See all button)
            item {
                val topNotices = remember(state.notices, state.newNoticeIds) {
                    val unread = state.notices.filter { it.id in state.newNoticeIds }
                    val rest = state.notices.filterNot { it.id in state.newNoticeIds }
                    (unread + rest).take(2)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader("Official notices", Modifier.weight(1f))
                    TextButton(
                        onClick = { onOpenUpdates("WEBSITE") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(if (state.notices.size > 2) "See all (${state.notices.size})" else "See all")
                    }
                }
                if (topNotices.isEmpty()) {
                    CleanSurfaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (state.noticesLoading) {
                                    "Loading official college notices..."
                                } else {
                                    "No notices saved on this phone yet."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { onOpenUpdates("WEBSITE") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Open")
                            }
                        }
                    }
                } else {
                    CleanSurfaceCard {
                        topNotices.forEachIndexed { index, notice ->
                            if (index > 0) SubtleDivider()
                            val isNew = notice.id in state.newNoticeIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clickable(role = Role.Button) {
                                        if (onOpenNotice != null) {
                                            onOpenNotice(notice)
                                        } else {
                                            onOpenUpdates("WEBSITE")
                                        }
                                    }
                                    .semantics {
                                        customActions = listOf(
                                            CustomAccessibilityAction("See all official notices") {
                                                onOpenUpdates("WEBSITE")
                                                true
                                            }
                                        )
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = if (isNew) {
                                        MaterialTheme.colorScheme.tertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clearAndSetSemantics { }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isNew) {
                                                Icons.Filled.Notifications
                                            } else {
                                                Icons.Outlined.Description
                                            },
                                            contentDescription = null,
                                            tint = if (isNew) {
                                                MaterialTheme.colorScheme.onTertiaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = notice.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = listOf(notice.dateText, notice.attachmentType, notice.source)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · ")
                                    if (sub.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (isNew) {
                                    Spacer(Modifier.width(8.dp))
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
                                } else {
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 8. Campus News & Events (live from arsdcollege.ac.in)
            val eventsNotice = state.publicNotices[com.arsdportal.data.PublicSource.Events]
            if (eventsNotice != null) {
                item {
                    if (!eventsSplit.hasUpcoming) {
                        SectionHeader("Campus news & events")
                    }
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
                        TextButton(
                            onClick = onRefreshEvents,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(eventsNotice.actionLabel)
                        }
                    }
                }
            }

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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = onRefreshEvents,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Check again")
                            }
                            if (state.events.isNotEmpty()) {
                                TextButton(
                                    onClick = { showAllEventsDialog = true },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("View past (${state.events.size})")
                                }
                            }
                        }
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
                        TextButton(
                            onClick = { showAllEventsDialog = true },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("View all")
                        }
                    }
                    CleanSurfaceCard {
                        eventsSplit.upcoming.take(3).forEachIndexed { idx, ev ->
                            if (idx > 0) SubtleDivider()
                            EventRow(
                                event = ev,
                                onDownloadBytes = onDownloadBytes,
                                onClick = {
                                    onOpenDocument(
                                        InAppDocument(
                                            title = ev.title,
                                            url = ev.url,
                                            sourceLabel = "ARSD Events",
                                            kind = DocumentKind.ARTICLE
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // 9. App Updates Feed (below core student record & notices)
            if (state.feed?.own != null || state.feedProblem != null) {
                item {
                    FeedSection(
                        feed = state.feed?.own,
                        problem = state.feedProblem,
                        fetchedAt = state.feedFetchedAt,
                        loading = state.feedLoading,
                        onViewAll = { onOpenUpdates("OWN") },
                        onDownloadBytes = onDownloadBytes,
                        onRetry = onRefresh,
                        onMessage = onMessage
                    )
                }
            }

            // 10. Campus in Pictures (closes Home cleanly)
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

    if (showAllEventsDialog) {
        AllEventsDialog(
            events = state.events,
            onDownloadBytes = onDownloadBytes,
            onOpenEvent = { ev ->
                showAllEventsDialog = false
                onOpenDocument(
                    InAppDocument(
                        title = ev.title,
                        url = ev.url,
                        sourceLabel = "ARSD Events",
                        kind = DocumentKind.ARTICLE
                    )
                )
            },
            onClose = { showAllEventsDialog = false }
        )
    }
}

@Composable
private fun EventRow(
    event: CampusEventItem,
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (event.bannerUrl.isNotBlank() && onDownloadBytes != null) {
            RemoteThumbnailImage(
                url = event.bannerUrl,
                contentDescription = null,
                onDownloadBytes = onDownloadBytes,
                modifier = Modifier
                    .size(56.dp)
                    .clip(MaterialTheme.shapes.small)
            )
            Spacer(Modifier.width(12.dp))
        } else {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .size(40.dp)
                    .clearAndSetSemantics { }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.DateRange,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = event.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val sub = listOf(event.dateText, event.venue).filter { it.isNotBlank() }.joinToString(" · ")
            if (sub.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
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

@Composable
private fun AllEventsDialog(
    events: List<CampusEventItem>,
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)?,
    onOpenEvent: (CampusEventItem) -> Unit,
    onClose: () -> Unit
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Campus news & events",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() }
                    )
                    TextButton(
                        onClick = onClose,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Close")
                    }
                }
                SubtleDivider()
                if (events.isEmpty()) {
                    EmptyOrErrorState(
                        title = "No campus events yet",
                        body = "Events and college news from arsdcollege.ac.in will appear here once loaded."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(events, key = { it.id.ifBlank { it.url } }) { ev ->
                            CleanSurfaceCard {
                                EventRow(
                                    event = ev,
                                    onDownloadBytes = onDownloadBytes,
                                    onClick = { onOpenEvent(ev) }
                                )
                            }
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
    is24Hour: Boolean,
    todayIdx: Int
): String? {
    if (allSlots.isEmpty()) return null
    val allTodayDone = todaySlots.isNotEmpty() && todaySlots.all { TimetableCodec.minutes(it.end) <= nowMinutes }
    if (!allTodayDone && todaySlots.isNotEmpty()) return null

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
        },
        shadowElevation = if (running) 2.dp else 1.dp,
        modifier = Modifier.semantics {
            customActions = listOf(
                CustomAccessibilityAction(actionLabel) {
                    onClick()
                    true
                }
            )
        }
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = MaterialTheme.shapes.extraSmall,
                color = if (running) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = if (running) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (running) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            if (!trailing.isNullOrBlank()) {
                Text(
                    text = trailing,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (running) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(Spacing.insideCard))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun QuickTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 84.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = iconBg,
                modifier = Modifier
                    .size(34.dp)
                    .clearAndSetSemantics { }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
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
