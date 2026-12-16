package com.arsdportal.ui.feed

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.arsdportal.AppUiState
import com.arsdportal.data.CollegeFeed
import com.arsdportal.data.CollegeNotice
import com.arsdportal.data.FeedGate
import com.arsdportal.data.FeedPost
import com.arsdportal.data.NoticeCategory
import com.arsdportal.ui.notices.NoticesScreen
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.home.UpdateAchievementsStrip
import com.arsdportal.ui.home.UpdatePhotoStrip
import com.arsdportal.ui.home.achievementsOf
import com.arsdportal.ui.home.bannersOf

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
    // Built once per change in what exists, not on every recomposition: a list that changed
    // identity under the screen is what made a swipe land somewhere else.
    // Three tabs. The screen opens on his own channel, which is the one he built. The restricted
    // one sits last: someone who taps it reads the line, someone who does not loses nothing.
    // The two strips on his own channel: photos with a caption, and what he chose to celebrate.
    val photoStrip = remember(feed) { bannersOf(feed) }
    val achievements = remember(feed) { achievementsOf(feed) }
    val sections = remember(own != null) {
        buildList {
            add(UpdatesSection.OWN)
            add(UpdatesSection.WEBSITE)
            add(UpdatesSection.BATCH)
        }
    }
    val initial = sections.indexOf(startSection ?: UpdatesSection.OWN).let { if (it >= 0) it else 0 }
    // The section is plain state, not a pager's page: a swipe moves it by exactly one and it stays
    // there, and nothing can move it on its own.
    var current by rememberSaveable { mutableIntStateOf(initial) }
    val safeCurrent = current.coerceIn(0, sections.lastIndex)
    // The request is honoured once, then cleared, so the next visit opens on the default section.
    LaunchedEffect(startSection) { if (startSection != null) onSectionConsumed() }
    val swipeThreshold = with(LocalDensity.current) { 72.dp.toPx() }
    var openPost by remember { mutableStateOf<FeedPost?>(null) }
    var openPostChannel by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = safeCurrent) {
            sections.forEachIndexed { index, section ->
                Tab(
                    selected = safeCurrent == index,
                    onClick = { current = index },
                    modifier = Modifier.heightIn(min = 48.dp),
                    text = { Text(labelOf(section, feed)) }
                )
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
                                current = safeCurrent + 1
                            } else if (dragTotal >= swipeThreshold && safeCurrent > 0) {
                                current = safeCurrent - 1
                            }
                            dragTotal = 0f
                        },
                        onDragCancel = { dragTotal = 0f }
                    ) { _, dragAmount -> dragTotal += dragAmount }
                }
        ) {
            when (sections[safeCurrent]) {
                UpdatesSection.BATCH -> Column(
                    Modifier.fillMaxSize().padding(16.dp)
                ) {
                    CleanSurfaceCard {
                        Text(
                            text = "Some features are currently restricted. They will come back once the college approves the app.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "It is a good feature, and it returns the moment the college approves it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                UpdatesSection.OWN -> ChannelTab(
                    feed = own,
                    problem = if (own == null) "This channel has not posted anything yet." else null,
                    fetchedAt = state.feedFetchedAt,
                    emptyLine = "This channel has not posted anything yet.",
                    onOpenPost = { openPostChannel = own?.channel?.title.orEmpty(); openPost = it },
                    onDownloadBytes = onDownloadBytes,
                    header = if (photoStrip.isEmpty() && achievements.isEmpty()) {
                        null
                    } else {
                        {
                            Column(Modifier.fillMaxWidth()) {
                                if (photoStrip.isNotEmpty()) {
                                    UpdatePhotoStrip(
                                        banners = photoStrip,
                                        channelTitle = own?.channel?.title ?: "Updates",
                                        onDownloadBytes = onDownloadBytes
                                    )
                                }
                                if (achievements.isNotEmpty()) {
                                    UpdateAchievementsStrip(
                                        posts = achievements,
                                        channelTitle = own?.channel?.title ?: "Updates"
                                    )
                                }
                            }
                        }
                    }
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
            onClose = { openPost = null },
            onDownloadBytes = onDownloadBytes
        )
    }
}

/** The three sections of Updates, in the order they are offered. */
enum class UpdatesSection { BATCH, OWN, WEBSITE }

/**
 * The tab label: one word, so it never breaks in the middle on a narrow phone at a large font
 * scale. The full channel name is the heading of the section itself, where there is room for it.
 */
private fun labelOf(section: UpdatesSection, feed: CollegeFeed?): String = when (section) {
    UpdatesSection.OWN -> "Updates"
    UpdatesSection.WEBSITE -> "Notices"
    UpdatesSection.BATCH -> "Coming Soon"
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
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)? = null,
    /** What sits above the posts on this tab, when this channel has something to put there. */
    header: (@Composable () -> Unit)? = null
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
        if (header != null) {
            item { header() }
        }
        item {
            // The heading carries the section's name, so swiping to a section has it read out
            // once, and the name is not repeated on every card below it.
            Text(
                text = feed.channel.title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                }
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

private fun clockLine(millis: Long): String {
    val format = java.text.SimpleDateFormat("d MMM, h:mm a", java.util.Locale.US)
    format.timeZone = java.util.TimeZone.getTimeZone("Asia/Kolkata")
    return format.format(java.util.Date(millis))
}
