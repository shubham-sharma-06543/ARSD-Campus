package com.arsdportal.ui.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.arsdportal.AppUiState
import com.arsdportal.data.CollegeFeed
import com.arsdportal.data.CollegeNotice
import com.arsdportal.data.FeedGate
import com.arsdportal.data.FeedPost
import com.arsdportal.data.NoticeCategory
import com.arsdportal.ui.notices.NoticesScreen

/**
 * Notices, with the college's own channel beside it when this student's batch has one. The second
 * tab carries the channel's real name, because a student has to be able to tell the college's posts
 * apart from the app's own words. Every other batch sees exactly the screen it saw before: one tab,
 * no empty second one.
 */
@Composable
fun NoticesWithChannel(
    state: AppUiState,
    onRefresh: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (NoticeCategory) -> Unit,
    onOpenNotice: (CollegeNotice) -> Unit,
    onMarkAllRead: () -> Unit,
    onLoadMoreFeed: () -> Unit = {},
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)? = null
) {
    val profile = state.snapshot?.profile
    val channelVisible = profile == null || FeedGate.visible(profile.enrolment, profile.semester)
    val feed = state.feed
    val showTabs = channelVisible && (feed != null || state.feedProblem != null)

    if (!showTabs) {
        NoticesScreen(
            state = state,
            onRefresh = onRefresh,
            onQueryChange = onQueryChange,
            onCategoryChange = onCategoryChange,
            onOpenNotice = onOpenNotice,
            onMarkAllRead = onMarkAllRead
        )
        return
    }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var openPost by remember { mutableStateOf<FeedPost?>(null) }
    val channelName = feed?.channel?.title ?: "College channel"
    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("College notices") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(channelName) })
        }
        if (tab == 0) {
            NoticesScreen(
                state = state,
                onRefresh = onRefresh,
                onQueryChange = onQueryChange,
                onCategoryChange = onCategoryChange,
                onOpenNotice = onOpenNotice,
                onMarkAllRead = onMarkAllRead
            )
        } else {
            ChannelTab(
                feed = feed,
                problem = state.feedProblem,
                fetchedAt = state.feedFetchedAt,
                loading = state.feedLoading,
                onLoadMore = onLoadMoreFeed,
                onOpenPost = { openPost = it },
                onDownloadBytes = onDownloadBytes
            )
        }
    }
    openPost?.let { post ->
        FeedPostDialog(
            post = post,
            channelTitle = feed?.channel?.title ?: "College channel",
            onClose = { openPost = null },
            onDownloadBytes = onDownloadBytes
        )
    }
}

/**
 * The channel's posts, newest first, each with the exact date and time it was posted. The list is
 * the whole history the app has read; older posts are added as the student scrolls back.
 */
@Composable
fun ChannelTab(
    feed: CollegeFeed?,
    problem: String?,
    fetchedAt: Long,
    loading: Boolean,
    onLoadMore: () -> Unit,
    onOpenPost: (FeedPost) -> Unit,
    onDownloadBytes: (suspend (String, Boolean) -> ByteArray?)? = null
) {
    if (feed == null) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text(
                text = problem ?: "Reading the channel.",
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
                text = "Posted by the college. Every post keeps its own date and time.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(feed.posts, key = { it.id }) { post ->
            FeedPostRow(post = post, onClick = { onOpenPost(post) })
        }
        item {
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                if (loading) {
                    Text(
                        text = "Reading more posts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    TextButton(onClick = onLoadMore) { Text("Load more") }
                }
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
