package com.arsdportal.ui.feed

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arsdportal.AppUiState
import com.arsdportal.data.CollegeFeed
import com.arsdportal.data.CollegeNotice
import com.arsdportal.data.FeedGate
import com.arsdportal.data.FeedPost
import com.arsdportal.data.NoticeCategory
import com.arsdportal.ui.components.LoadingLine
import com.arsdportal.ui.home.UpdateAchievementsStrip
import com.arsdportal.ui.home.achievementsOf
import com.arsdportal.ui.notices.NoticesScreen

/**
 * The Updates tab.
 *
 * It carries two feeds that belong to everybody: the app's own channel, and the college website's
 * notices. A third, the college's own first-year channel, is offered only to the students it is
 * for, and only when it actually has posts in it, so no student is ever handed a tab with nothing
 * in it and no placeholder is ever shipped in its place.
 *
 * Every section says which feed it is: the section buttons carry the feed's own short name, and
 * the heading inside a channel section carries the channel's full title.
 *
 * A section is chosen from outside through [startSection], which is how a "View all" on Home lands
 * on the section it came from instead of the default.
 */
@Composable
fun NoticesWithChannel(
    state: AppUiState,
    onRefresh: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (NoticeCategory) -> Unit,
    onOpenNotice: (CollegeNotice) -> Unit,
    onMarkAllRead: () -> Unit,
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)? = null,
    startSection: UpdatesSection? = null,
    selectedSection: UpdatesSection? = null,
    onSelectSection: ((UpdatesSection) -> Unit)? = null,
    onSectionConsumed: () -> Unit = {},
    onMessage: (String) -> Unit = {}
) {
    val profile = state.snapshot?.profile
    val feed = state.feed
    val own = feed?.own
    // The college's channel is the college's own first-year batch channel, so it is shown to that
    // batch and to nobody else. The app's own channel and the college's notices are not gated at
    // all: every student sees those, which is why a second- or third-year student no longer opens
    // Updates on an empty screen.
    val collegeVisible = profile == null || FeedGate.visible(profile.enrolment, profile.semester)
    val sections = remember(feed, collegeVisible) {
        updatesSections(
            collegeChannelVisible = collegeVisible,
            collegeChannelHasPosts = feed?.posts?.isNotEmpty() == true
        )
    }
    val initial = sections.indexOf(startSection ?: selectedSection ?: UpdatesSection.OWN).let { if (it >= 0) it else 0 }
    // The section is plain state, not a pager's page: a swipe moves it by exactly one and it stays
    // there, and nothing can move it on its own. Hoisting via selectedSection keeps the active
    // sub-tab intact when opening a notice/document and pressing Back.
    var current by rememberSaveable { mutableIntStateOf(initial) }
    val activeIdx = selectedSection?.let { wanted ->
        sections.indexOf(wanted).takeIf { it >= 0 }
    } ?: current
    val safeCurrent = activeIdx.coerceIn(0, sections.lastIndex)
    val setSectionIndex: (Int) -> Unit = { nextIdx ->
        val clamped = nextIdx.coerceIn(0, sections.lastIndex)
        current = clamped
        onSelectSection?.invoke(sections[clamped])
    }
    // The request is honoured once, then cleared, so the next visit opens on the default section.
    LaunchedEffect(startSection) {
        if (startSection != null) {
            val reqIdx = sections.indexOf(startSection)
            if (reqIdx >= 0) setSectionIndex(reqIdx)
            onSectionConsumed()
        }
    }
    val swipeThreshold = with(LocalDensity.current) { 72.dp.toPx() }
    // Composite key ("OWN|id" / "COLLEGE|id") avoids ID collisions across channels.
    var openPostKey by rememberSaveable { mutableStateOf<String?>(null) }
    val openPost = remember(openPostKey, feed) {
        val key = openPostKey ?: return@remember null
        val source = key.substringBefore('|', "")
        val id = key.substringAfter('|', key)
        when (source) {
            "OWN" -> feed?.own?.posts?.firstOrNull { it.id == id }
            "COLLEGE" -> feed?.posts?.firstOrNull { it.id == id }
            else -> feed?.own?.posts?.firstOrNull { it.id == id } ?: feed?.posts?.firstOrNull { it.id == id }
        }
    }
    var openPostChannel by rememberSaveable { mutableStateOf("") }
    val achievements = remember(feed) { achievementsOf(feed) }

    Column(Modifier.fillMaxSize()) {
        // A row of buttons rather than a fixed tab strip. A fixed strip divides the width into
        // equal parts whatever the words need, so at a larger text size it cut the labels in half
        // ("Update / s", "Comin / g Soon"). These buttons take the width their words need, the row
        // scrolls when they do not all fit, and each one carries the tab role and its own selected
        // state, so the section a student is on is announced with its position.
        val sectionRow = rememberLazyListState()
        LaunchedEffect(safeCurrent, sections.size) {
            val info = sectionRow.layoutInfo
            val item = info.visibleItemsInfo.firstOrNull { it.index == safeCurrent }
            val fullyVisible = item != null &&
                item.offset >= info.viewportStartOffset &&
                item.offset + item.size <= info.viewportEndOffset
            if (!fullyVisible) sectionRow.animateScrollToItem(safeCurrent)
        }
        LazyRow(
            state = sectionRow,
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(sections, key = { _, section -> section.name }) { index, section ->
                val isSelected = safeCurrent == index
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = { setSectionIndex(index) }
                        ),
                    shape = MaterialTheme.shapes.small,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) {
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
                            text = labelOf(section),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }
        // One swipe, one section. The drag is measured to its end and applied once, so there is no
        // settling animation to carry it further and no pager state to fight over.
        var dragTotal by remember { mutableStateOf(0f) }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(sections.size, safeCurrent) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragTotal = 0f },
                        onDragEnd = {
                            if (dragTotal <= -swipeThreshold && safeCurrent < sections.lastIndex) {
                                setSectionIndex(safeCurrent + 1)
                            } else if (dragTotal >= swipeThreshold && safeCurrent > 0) {
                                setSectionIndex(safeCurrent - 1)
                            }
                            dragTotal = 0f
                        },
                        onDragCancel = { dragTotal = 0f }
                    ) { _, dragAmount -> dragTotal += dragAmount }
                }
        ) {
            when (sections[safeCurrent]) {
                UpdatesSection.OWN -> ChannelTab(
                    feed = own,
                    problem = state.feedProblem,
                    fetchedAt = state.feedFetchedAt,
                    loading = state.feedLoading,
                    onRetry = onRefresh,
                    emptyLine = "The app's own channel has not posted anything yet.",
                    feedNote = "Posts from the app itself. Every student sees this channel.",
                    onOpenPost = {
                        openPostChannel = own?.channel?.title.orEmpty().ifBlank { "Updates" }
                        openPostKey = "OWN|${it.id}"
                    },
                    onDownloadBytes = onDownloadBytes,
                    // Only achievements sit above the posts here. The pictures moved to Home, so
                    // this tab is notices and posts from the first swipe: nothing has to be walked
                    // past to reach a notice.
                    header = if (achievements.isEmpty()) {
                        null
                    } else {
                        {
                            UpdateAchievementsStrip(
                                posts = achievements,
                                channelTitle = own?.channel?.title.orEmpty().ifBlank { "Updates" },
                                onDownloadBytes = onDownloadBytes,
                                onMessage = onMessage
                            )
                        }
                    }
                )
                UpdatesSection.COLLEGE -> ChannelTab(
                    feed = feed,
                    problem = state.feedProblem,
                    fetchedAt = state.feedFetchedAt,
                    loading = state.feedLoading,
                    onRetry = onRefresh,
                    emptyLine = "The college's channel has not posted anything yet.",
                    feedNote = "The college's own channel for your batch.",
                    onOpenPost = {
                        openPostChannel = feed?.channel?.title.orEmpty().ifBlank { "College channel" }
                        openPostKey = "COLLEGE|${it.id}"
                    },
                    onDownloadBytes = onDownloadBytes
                )
                UpdatesSection.WEBSITE -> NoticesScreen(
                    state = state,
                    onRefresh = onRefresh,
                    onQueryChange = onQueryChange,
                    onCategoryChange = onCategoryChange,
                    onOpenNotice = onOpenNotice,
                    onMarkAllRead = onMarkAllRead
                )
            }
        }
    }
    openPost?.let { post ->
        FeedPostDialog(
            post = post,
            channelTitle = openPostChannel,
            onClose = { openPostKey = null },
            onDownloadBytes = onDownloadBytes,
            onMessage = onMessage
        )
    }
}

/** The sections of Updates, in the order they are offered. */
enum class UpdatesSection { OWN, WEBSITE, COLLEGE }

/**
 * Which sections Updates offers, and in which order. The app's own channel and the college's
 * notices are always there, because they are for every student whatever year they are in. The
 * college's batch channel is offered only when it belongs to this student and only when it has
 * something in it: a tab that opens on nothing is worse than no tab.
 *
 * Read on its own so the rule can be tested without drawing the screen.
 */
internal fun updatesSections(
    collegeChannelVisible: Boolean,
    collegeChannelHasPosts: Boolean
): List<UpdatesSection> = buildList {
    add(UpdatesSection.OWN)
    add(UpdatesSection.WEBSITE)
    if (collegeChannelVisible && collegeChannelHasPosts) add(UpdatesSection.COLLEGE)
}

/**
 * What a channel section has to show. A failed read is its own state with its own sentence: an
 * empty channel and a channel the app could not reach are different news, and telling a student
 * "nothing was posted" when the request failed is a false statement.
 */
internal sealed interface ChannelTabState {
    /** The channel was read: show its posts, or say plainly that it has none. */
    data object Posts : ChannelTabState

    /** The read failed. [text] is what the app recorded, in words a student can act on. */
    data class Problem(val text: String) : ChannelTabState

    /** The read is still running. */
    data object Waiting : ChannelTabState

    /** The read finished and there is nothing at all to show. */
    data class Empty(val text: String) : ChannelTabState
}

internal fun channelTabState(
    feed: CollegeFeed?,
    problem: String?,
    loading: Boolean,
    emptyLine: String
): ChannelTabState = when {
    feed != null -> ChannelTabState.Posts
    !problem.isNullOrBlank() -> ChannelTabState.Problem(problem)
    loading -> ChannelTabState.Waiting
    else -> ChannelTabState.Empty(emptyLine)
}

/**
 * The tab label: one short word, so it reads as the feed's name rather than as a sentence. The
 * full channel name is the heading of the section itself, where there is room for it.
 */
private fun labelOf(section: UpdatesSection): String = when (section) {
    UpdatesSection.OWN -> "Updates"
    UpdatesSection.WEBSITE -> "Notices"
    UpdatesSection.COLLEGE -> "College"
}

/**
 * One channel's posts, newest first, each with the exact date and time it was posted. The feed
 * carries the channel's whole history in one document, so the list is complete as it stands and
 * there is nothing left to fetch at the end of it.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun ChannelTab(
    feed: CollegeFeed?,
    problem: String?,
    fetchedAt: Long,
    emptyLine: String = "This channel has not posted anything yet.",
    onOpenPost: (FeedPost) -> Unit,
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)? = null,
    /** The read is still running, so a wait is drawn instead of a verdict. */
    loading: Boolean = false,
    /** What a failed read offers: one tap that tries again. */
    onRetry: (() -> Unit)? = null,
    /** One line that says whose channel this is, when the title alone could be read two ways. */
    feedNote: String? = null,
    /** What sits above the posts on this tab, when this channel has something to put there. */
    header: (@Composable () -> Unit)? = null
) {
    val shape = channelTabState(feed, problem, loading, emptyLine)
    if (shape !is ChannelTabState.Posts) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (shape) {
                is ChannelTabState.Problem -> {
                    Text(
                        text = shape.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                    if (onRetry != null) {
                        OutlinedButton(
                            onClick = onRetry,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Try again") }
                    }
                }
                ChannelTabState.Waiting -> LoadingLine("Reading the channel.")
                is ChannelTabState.Empty -> Text(
                    text = shape.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ChannelTabState.Posts -> Unit
            }
        }
        return
    }
    val shown = feed ?: return
    if (shown.posts.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text(
                text = shown.channel.title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }
            )
            feedNote?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = emptyLine,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (header != null) {
            item { header() }
        }
        item {
            // The heading carries the section's name, so swiping to a section has it read out
            // once, and the name is not repeated on every card below it.
            Text(
                text = shown.channel.title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                }
            )
            feedNote?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "Every post keeps its own date and time.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        itemsIndexed(shown.posts, key = { idx, it -> "${idx}_${it.id}" }) { _, post ->
            FeedPostRow(post = post, onClick = { onOpenPost(post) })
        }
        item {
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                if (fetchedAt > 0L) {
                    Text(
                        text = "Read ${clockLine(fetchedAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun clockLine(millis: Long): String {
    val format = java.text.SimpleDateFormat("d MMM, h:mm a", java.util.Locale.US)
    format.timeZone = java.util.TimeZone.getTimeZone("Asia/Kolkata")
    return format.format(java.util.Date(millis))
}
