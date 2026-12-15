package com.arsdportal.ui.home

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arsdportal.AcademicsTab
import com.arsdportal.AppUiState
import com.arsdportal.PrimaryTab
import com.arsdportal.R
import com.arsdportal.data.AttendancePlanner
import com.arsdportal.data.CollegeNotice
import com.arsdportal.data.CollegeWebsiteClient
import com.arsdportal.data.DataFreshness
import com.arsdportal.data.DocumentKind
import com.arsdportal.data.ExamsRepository
import com.arsdportal.data.InAppDocument
import com.arsdportal.data.QBankMatcher
import com.arsdportal.data.TimetableCodec
import com.arsdportal.ui.components.CleanSurfaceCard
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
    onOpenAcademicsTab: (AcademicsTab) -> Unit,
    onOpenDocument: (InAppDocument) -> Unit,
    onSignInAgain: () -> Unit = {},
    onOpenCampusLinks: () -> Unit = {},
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

        // Clean institutional ARSD header (no external photo download or decorative gradient scrim)
        item {
            // The header greets and says how old the data is. Roll number, course and semester
            // belong to the You tab, so they are not repeated here.
            val meta = formatRelativeSyncTime(snap.fetchedAt)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Atma Ram Sanatan Dharma College",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Hi, $firstName",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.semantics { heading() }
                            )
                            if (meta.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                                )
                            }
                        }
                        IconButton(onClick = onRefresh, enabled = !state.syncing) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh portal data",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(MaterialTheme.colorScheme.tertiary)
                            .clearAndSetSemantics { }
                    )
                }
            }
        }

        if (state.sessionExpired || state.isOffline || state.freshness == DataFreshness.OFFLINE || !state.syncError.isNullOrBlank() || partialWarnings.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PortalStatusBanners(
                        sessionExpired = state.sessionExpired,
                        isOffline = state.isOffline || state.freshness == DataFreshness.OFFLINE,
                        syncError = state.syncError,
                        partialWarnings = partialWarnings,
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

        // Attendance summary hero card with animated progress ring & tonal status pill
        item {
            val hasClasses = snap.overallHeld > 0
            val isShortOverall = hasClasses && snap.overallPercentExact < target
            val overallPlan = AttendancePlanner.overallPlan(snap, target)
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
                        Text(
                            text = if (hasClasses) "${snap.overallPercentExact.toInt()}%" else "--",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Overall attendance",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (hasClasses) {
                                Surface(
                                    shape = MaterialTheme.shapes.extraSmall,
                                    color = if (isShortOverall) sem.warningContainer else sem.successContainer
                                ) {
                                    Text(
                                        text = if (isShortOverall) "Shortage" else "On track",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isShortOverall) sem.warning else sem.success,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (hasClasses) formatPercent(snap.overallPercentExact) else "No classes yet",
                            style = MaterialTheme.typography.titleLarge,
                            color = if (isShortOverall) sem.warning else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (hasClasses) {
                                "${snap.overallAttended} of ${snap.overallHeld} lectures · Target ${state.targetAttendancePercent}%"
                            } else {
                                "Attendance will appear once classes are recorded"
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
                        text = "${shortPapers.size} paper${if (shortPapers.size == 1) "" else "s"} below ${state.targetAttendancePercent}%: ${shortPapers.first().paperName} (${formatPercent(shortPapers.first().percent)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.warning
                    )
                } else if (hasClasses) {
                    Spacer(Modifier.height(10.dp))
                    SubtleDivider()
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (overallPlan.safe) {
                            "All subjects on track · can miss ${overallPlan.canMiss} lectures overall"
                        } else {
                            "Attend ${overallPlan.mustAttend} consecutive lectures for ${state.targetAttendancePercent}%"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (overallPlan.safe) sem.success else sem.warning
                    )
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
                    QuickTile(
                        title = "Timetable",
                        subtitle = "${todayClasses.size} today",
                        icon = Icons.Filled.DateRange,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        onOpenAcademicsTab(AcademicsTab.TIMETABLE)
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
                        subtitle = if (myPyqCount > 0) "$myPyqCount papers from past exams" else "Notes and past papers",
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

        // Today's classes
        item {
            SectionHeader("Today's classes")
            CleanSurfaceCard {
                if (todayClasses.isEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (state.classes.isEmpty()) "No timetable added yet." else "No classes scheduled today.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { onOpenAcademicsTab(AcademicsTab.TIMETABLE) }) {
                            Text(if (state.classes.isEmpty()) "Set up" else "View week")
                        }
                    }
                } else {
                    todayClasses.forEachIndexed { idx, slot ->
                        if (idx > 0) SubtleDivider()
                        val subjectLower = slot.subject.trim().lowercase(Locale.US)
                        val typeMatched = snap.attendance.filter {
                            it.hasClasses && it.category.label.equals(slot.type, ignoreCase = true)
                        }.ifEmpty { snap.attendance.filter { it.hasClasses } }
                        val matchedAtt = typeMatched.firstOrNull {
                            it.paperName.equals(slot.subject, ignoreCase = true)
                        } ?: if (subjectLower.length >= 4) {
                            typeMatched.firstOrNull {
                                val pLower = it.paperName.lowercase(Locale.US)
                                pLower.contains(subjectLower) || (pLower.length >= 4 && subjectLower.contains(pLower))
                            }
                        } else null
                        val sMin = TimetableCodec.minutes(slot.start)
                        val eMin = TimetableCodec.minutes(slot.end)
                        val timingState = when {
                            nowMinutes in sMin until eMin -> "Now (${eMin - nowMinutes}m left)"
                            nowMinutes < sMin -> {
                                val diff = sMin - nowMinutes
                                if (diff <= 60) "In $diff min" else "Upcoming"
                            }
                            else -> "Done"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) {}
                                .padding(vertical = if (idx == 0) 0.dp else 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = slot.subject,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = listOfNotNull(
                                        TimetableCodec.formatRange(slot, is24Hour),
                                        slot.room.takeIf { it.isNotBlank() }?.let { "Room $it" },
                                        timingState
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (nowMinutes in sMin until eMin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (matchedAtt != null) {
                                Text(
                                    text = formatPercent(matchedAtt.percentExact),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (matchedAtt.isShort(target)) sem.warning else sem.success
                                )
                            }
                        }
                    }
                    if (nextDayPreview != null) {
                        SubtleDivider()
                        Text(
                            text = nextDayPreview,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = { onOpenAcademicsTab(AcademicsTab.TIMETABLE) },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("Open full timetable")
                    }
                }
            }
        }

        // Next upcoming exam (only if non-expired)
        if (upcomingExam != null) {
            item {
                SectionHeader("Upcoming exam")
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
                                text = upcomingExam.paperName.ifBlank { "Paper ${upcomingExam.code}" },
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            val dateStr = if (upcomingExam.whenMillis > 0L) examDateFormatter.format(Date(upcomingExam.whenMillis)) else upcomingExam.dateText
                            val days = ExamsRepository.istDaysUntil(upcomingExam.whenMillis)
                            val countdown = when {
                                upcomingExam.whenMillis <= 0L -> ""
                                days <= 0 -> "Today"
                                days == 1 -> "Tomorrow"
                                else -> "In $days days"
                            }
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
                SectionHeader("Campus news & events")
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

        // Latest official notices preview
        item {
            SectionHeader("Official notices")
            CleanSurfaceCard {
                if (state.notices.isEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (state.noticesLoading) "Loading latest college notices..." else "Check the Notices tab for college circulars.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { onSelectTab(PrimaryTab.NOTICES) }) {
                            Text("Open")
                        }
                    }
                } else {
                    state.notices.take(3).forEachIndexed { idx, notice ->
                        if (idx > 0) SubtleDivider()
                        val isNew = notice.id in state.newNoticeIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable {
                                    if (onOpenNotice != null) {
                                        onOpenNotice(notice)
                                    } else {
                                        onOpenDocument(
                                            InAppDocument(
                                                title = notice.title,
                                                url = notice.url,
                                                sourceLabel = notice.source
                                            )
                                        )
                                    }
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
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
                                Text(
                                    text = listOf(notice.dateText, notice.source, notice.attachmentType)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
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
                            }
                        }
                    }
                    TextButton(
                        onClick = { onSelectTab(PrimaryTab.NOTICES) },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("All notices")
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
