package com.arsdportal.ui.feed

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.arsdportal.AppUiState
import com.arsdportal.data.CampusEventItem
import com.arsdportal.data.CollegeFeed
import com.arsdportal.data.CollegeNotice
import com.arsdportal.data.FeedGate
import com.arsdportal.data.FeedPost
import com.arsdportal.data.NoticeCategory
import com.arsdportal.data.splitUpcomingEvents
import com.arsdportal.ui.notices.NoticesScreen
import kotlinx.coroutines.launch

/**
 * The Updates tab.
 *
 * Four things live here and they stay apart: the college's first-year channel, the college
 * website's notices, the app's own "ARSD Campus Updates" channel, and events. Each is its own
 * sub-tab with its own spoken name, and a sub-tab with nothing in it says so in words rather than
 * showing an empty panel.
 *
 * The college's channel opens first because it posts most. A sub-tab can be chosen from outside
 * through [startSection], which is how a "View all" on Home lands on the section it came from
 * instead of the default.
 */
@OptIn(ExperimentalFoundationApi::class)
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
    onSectionConsumed: () -> Unit = {}
) {
    val profile = state.snapshot?.profile
    val batchVisible = profile == null || FeedGate.visible(profile.enrolment, profile.semester)
    val feed = state.feed
    val own = feed?.own

    // Only the sections that exist for this student are offered: no empty tab for a channel the
    // batch does not have, and no "ARSD Campus Updates" tab before the feed carries it.
    val sections = buildList {
        if (batchVisible && (feed != null || state.feedProblem != null)) add(UpdatesSection.BATCH)
        add(UpdatesSection.WEBSITE)
        if (own != null) add(UpdatesSection.OWN)
        add(UpdatesSection.EVENTS)
    }
    val initial = sections.indexOf(startSection ?: UpdatesSection.BATCH).let { if (it >= 0) it else 0 }
    val pagerState = rememberPagerState(initialPage = initial) { sections.size }
    // The request is honoured once, then cleared, so the next visit opens on the default section.
    LaunchedEffect(startSection) { if (startSection != null) onSectionConsumed() }
    val scope = rememberCoroutineScope()
    var openPost by remember { mutableStateOf<FeedPost?>(null) }
    var openPostChannel by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = pagerState.currentPage, edgePadding = 8.dp) {
            sections.forEachIndexed { index, section ->
                Tab(
                    selected = pagerState.currentPage == index,
                    onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                    modifier = Modifier.heightIn(min = 48.dp),
                    text = { Text(labelOf(section, feed)) }
                )
            }
        }
        // Said once, in words, so which section is showing is never carried by a colour alone.
        Text(
            text = "Showing ${labelOf(sections[pagerState.currentPage], feed)}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
        )
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            key = { sections[it].name }
        ) { page ->
            when (sections[page]) {
                UpdatesSection.BATCH -> ChannelTab(
                    feed = feed,
                    problem = state.feedProblem,
                    fetchedAt = state.feedFetchedAt,
                    emptyLine = "This channel has not posted anything yet.",
                    onOpenPost = { openPostChannel = feed?.channel?.title.orEmpty(); openPost = it },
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
                UpdatesSection.OWN -> ChannelTab(
                    feed = own,
                    problem = if (own == null) "This channel has not posted anything yet." else null,
                    fetchedAt = state.feedFetchedAt,
                    emptyLine = "This channel has not posted anything yet.",
                    onOpenPost = { openPostChannel = own?.channel?.title.orEmpty(); openPost = it },
                    onDownloadBytes = onDownloadBytes
                )
                UpdatesSection.EVENTS -> EventsTab(state.events)
            }
        }
    }
    openPost?.let { post ->
        FeedPostDialog(
            post = post,
            channelTitle = openPostChannel,
            onClose = { openPost = null },
            onDownloadBytes = onDownloadBytes
        )
    }
}

/** The four sections of Updates, in the order they are offered. */
enum class UpdatesSection { BATCH, WEBSITE, OWN, EVENTS }

private fun labelOf(section: UpdatesSection, feed: CollegeFeed?): String = when (section) {
    UpdatesSection.BATCH -> feed?.channel?.title ?: "College channel"
    UpdatesSection.WEBSITE -> "College website"
    UpdatesSection.OWN -> feed?.own?.channel?.title ?: "ARSD Campus Updates"
    UpdatesSection.EVENTS -> "Events"
}

/**
 * The channel's posts, newest first, each with the exact date and time it was posted. The feed
 * carries the channel's whole history in one document, so the list is complete as it stands and
 * there is nothing left to fetch at the end of it.
 */
@Composable
fun ChannelTab(
    feed: CollegeFeed?,
    problem: String?,
    fetchedAt: Long,
    emptyLine: String = "This channel has not posted anything yet.",
    onOpenPost: (FeedPost) -> Unit,
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)? = null
) {
    if (feed == null) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text(
                text = problem ?: emptyLine,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }
    if (feed.posts.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text(
                text = feed.channel.title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }
            )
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
        item {
            Text(
                text = feed.channel.title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = "Every post keeps its own date and time.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(feed.posts, key = { it.id }) { post ->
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

/**
 * What the college has announced is coming, each with its own date, time and place. Nothing is
 * invented: an event the college has not dated is not given a date here, and an event with a link
 * opens the college's own page for it.
 */
@Composable
private fun EventsTab(events: List<CampusEventItem>) {
    val uriHandler = LocalUriHandler.current
    val split = splitUpcomingEvents(events, System.currentTimeMillis())
    if (events.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text(
                text = "Events",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "The college has not listed any events yet. Pull down on Home, or tap Refresh there, to read them again.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }
    // Coming up first, then everything the college has already held: nothing is dropped from the
    // list just because its date has gone by.
    val ordered = split.upcoming + events.filter { ev -> split.upcoming.none { it.id == ev.id } }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "Events",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = buildString {
                    append("${split.upcoming.size} coming up")
                    if (split.passedCount > 0) append(", ${split.passedCount} already held")
                    if (split.undatedCount > 0) append(", ${split.undatedCount} with no date the app could read")
                    append(".")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(ordered, key = { it.id }) { event ->
            val line = listOf(event.dateText, event.timeText, event.venue)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable(enabled = event.url.isNotBlank()) {
                        runCatching { uriHandler.openUri(event.url) }
                    }
                    .padding(vertical = 8.dp)
            ) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (line.isNotBlank()) {
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (event.summary.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = event.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (event.url.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Open the college's page for this event",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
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
