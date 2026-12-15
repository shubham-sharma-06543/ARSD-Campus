package com.arsdportal.ui.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.arsdportal.ui.components.openInCustomTabOrBrowser
import kotlinx.coroutines.delay

/**
 * A recording from the college's channel, played inside the app.
 *
 * The controls are the app's own rather than a player's chrome, because a screen reader has to be
 * able to use them: three large stops (back ten seconds, play or pause, forward ten seconds), a
 * position slider that says where it is in words, and a line that reads the position and the
 * length. Everything that changes is spoken as it changes, so nothing has to be found by looking.
 *
 * A recording that will not play says so, and offers the browser as the way out, rather than
 * showing a black rectangle and leaving the student to guess.
 */
@Composable
fun MediaPlayerDialog(
    title: String,
    mediaUrl: String,
    isVideo: Boolean,
    onClose: () -> Unit,
    onMessage: (String) -> Unit = {}
) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        MediaPlayerContent(
            title = title,
            mediaUrl = mediaUrl,
            isVideo = isVideo,
            onClose = onClose,
            onMessage = onMessage
        )
    }
}

@Composable
private fun MediaPlayerContent(
    title: String,
    mediaUrl: String,
    isVideo: Boolean,
    onClose: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var playing by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }

    val player = remember(mediaUrl) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(mediaUrl))
            playWhenReady = true
            prepare()
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
                view.announceForAccessibility(if (isPlaying) "Playing" else "Paused")
            }

            override fun onPlaybackStateChanged(state: Int) {
                ready = state == Player.STATE_READY || state == Player.STATE_BUFFERING
                if (state == Player.STATE_ENDED) {
                    playing = false
                    view.announceForAccessibility("The recording has finished.")
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                failure = "This recording could not be played here."
                playing = false
                view.announceForAccessibility(failure!!)
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    // A student who leaves the app does not leave a recording playing behind them.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) player.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // The position is read while it plays, so the slider and the line keep up.
    LaunchedEffect(player, playing) {
        while (true) {
            position = player.currentPosition.coerceAtLeast(0L)
            duration = player.duration.takeIf { it > 0L } ?: 0L
            delay(if (playing) 500L else 1000L)
        }
    }

    fun say(what: String) = view.announceForAccessibility(what)

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onClose) { Text("Close") }
                Text(
                    text = if (isVideo) "Video from the college's channel" else "Audio from the college's channel",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }
            )

            if (isVideo && failure == null) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            this.player = player
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .semantics { contentDescription = "The video that is playing" }
                )
            }

            if (failure != null) {
                Text(
                    text = failure!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
                TextButton(onClick = {
                    openInCustomTabOrBrowser(context, mediaUrl, 0, onMessage)
                }) { Text("Open it in the browser instead") }
            } else {
                Text(
                    text = if (!ready) "Reading the recording" else if (playing) "Playing" else "Paused",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            val to = (player.currentPosition - 10_000L).coerceAtLeast(0L)
                            player.seekTo(to)
                            say("Back ten seconds, ${spokenTime(to)} of ${spokenTime(duration)}")
                        },
                        modifier = Modifier.size(64.dp)
                    ) {
                        Icon(
                            Icons.Filled.FastRewind,
                            contentDescription = "Back ten seconds",
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Spacer(Modifier.size(24.dp))
                    IconButton(
                        onClick = {
                            if (player.isPlaying) {
                                player.pause()
                            } else {
                                player.play()
                            }
                        },
                        modifier = Modifier.size(80.dp)
                    ) {
                        Icon(
                            imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (playing) "Pause" else "Play",
                            modifier = Modifier.size(52.dp)
                        )
                    }
                    Spacer(Modifier.size(24.dp))
                    IconButton(
                        onClick = {
                            val max = duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                            val to = (player.currentPosition + 10_000L).coerceAtMost(max)
                            player.seekTo(to)
                            say("Forward ten seconds, ${spokenTime(to)} of ${spokenTime(duration)}")
                        },
                        modifier = Modifier.size(64.dp)
                    ) {
                        Icon(
                            Icons.Filled.FastForward,
                            contentDescription = "Forward ten seconds",
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                if (duration > 0L) {
                    Slider(
                        value = position.coerceIn(0L, duration).toFloat(),
                        valueRange = 0f..duration.toFloat(),
                        onValueChange = { player.seekTo(it.toLong()) },
                        onValueChangeFinished = {
                            say("At ${spokenTime(player.currentPosition)} of ${spokenTime(duration)}")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics {
                                contentDescription = "Position in the recording"
                                stateDescription =
                                    "${spokenTime(position)} of ${spokenTime(duration)}"
                            }
                    )
                }

                Text(
                    text = "${clockTime(position)} of ${clockTime(duration)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = "This recording is the college's own. It is played from the channel, not from a copy on the phone.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Box(Modifier.fillMaxWidth())
        }
    }
}

/** 1:07, the way a player shows a position. */
internal fun clockTime(millis: Long): String {
    if (millis <= 0L) return "0:00"
    val totalSeconds = millis / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}

/** The same position in words, for a reader who cannot see the digits. */
internal fun spokenTime(millis: Long): String {
    if (millis <= 0L) return "the start"
    val totalSeconds = millis / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return when {
        minutes <= 0L -> "$seconds seconds"
        seconds == 0L -> "$minutes minutes"
        else -> "$minutes minutes $seconds seconds"
    }
}
