package com.arsdportal.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.arsdportal.DownloadProgress
import com.arsdportal.data.AppUpdateUiState
import com.arsdportal.data.AppUpdater
import com.arsdportal.data.ChangelogNotes
import com.arsdportal.data.CrashLog
import com.arsdportal.data.UpdatePrimaryAction
import com.arsdportal.data.UpdateStage
import com.arsdportal.data.UpdateWords
import com.arsdportal.data.manualInstallNotice
import com.arsdportal.data.primaryUpdateAction
import com.arsdportal.ui.theme.LocalSemanticColors
import java.io.File

/**
 * The update card: one screen, in the app's own words.
 *
 * It says four things and stops: a new version is ready, what changed, how big it is, and what to
 * tap next. The steps that take a while (downloading, checking, waiting for the phone) replace each
 * other in the same place instead of stacking up, so the card never grows into a page.
 *
 * For a screen reader, the card is a heading, a short list, one progress line that changes in whole
 * quarters and not on every percent, and buttons with words on them. Nothing technical is said
 * anywhere: the sentences come from [UpdateWords], which the unit tests read.
 */
@Composable
fun UpdateDialog(
    updateState: AppUpdateUiState,
    progress: DownloadProgress,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallReadyApk: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenInstallPermission: () -> Unit,
    onSkipVersion: () -> Unit,
    onDismiss: () -> Unit
) {
    val info = updateState.available ?: return
    val readyFile = updateState.downloadedApkPath
        ?.let { File(it) }
        ?.takeIf { it.exists() && it.length() > 0L }
    val context = LocalContext.current
    // The install closes the app, and being allowed to notify is what lets the app say the update
    // is ready and come back afterwards. The question is asked here, but the download never waits
    // for the answer: this dialog used to register an activity-result launcher the moment it was
    // shown, which is the kind of thing that closes an app on the tap that opens it. Asking is now
    // a plain request the screen makes, it is asked once per run of the app, and a phone that
    // refuses it still gets the download.
    val notificationsAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    val askForNotifications: () -> Unit = {
        if (!notificationsAllowed && !NotificationAsk.settled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            NotificationAsk.settled = true
            runCatching { onRequestNotificationPermission() }
                .onFailure { CrashLog.recordStep(context, "permission-request", it.toString()) }
        }
    }
    // Every button in this dialog goes through here, so nothing a tap starts can escape as an
    // exception and take the app down with it. A step that fails says so in the dialog instead.
    val startDownload: () -> Unit = {
        askForNotifications()
        runCatching { onStartDownload() }
            .onFailure { CrashLog.recordStep(context, "start-download", it.toString()) }
    }
    val installReady: () -> Unit = {
        runCatching { onInstallReadyApk() }
            .onFailure { CrashLog.recordStep(context, "install-ready", it.toString()) }
    }
    val cancelDownload: () -> Unit = {
        runCatching { onCancelDownload() }
            .onFailure { CrashLog.recordStep(context, "cancel-download", it.toString()) }
    }
    val openSetting: () -> Unit = {
        runCatching { onOpenInstallPermission() }
            .onFailure { CrashLog.recordStep(context, "install-permission", it.toString()) }
    }
    val skipVersion: () -> Unit = {
        runCatching { onSkipVersion() }
            .onFailure { CrashLog.recordStep(context, "skip-version", it.toString()) }
    }
    val dismissDialog: () -> Unit = {
        runCatching { onDismiss() }
            .onFailure { CrashLog.recordStep(context, "dismiss-dialog", it.toString()) }
    }
    val notes = remember(
        info.versionName,
        info.changelog,
        updateState.availableNotes,
        updateState.availableNotesPending
    ) {
        // Best source first: the change list read for this release, then the copy that ships in
        // the app, then the release notes text. A bare link is never shown as the change list.
        val waiting = updateState.availableNotesPending && updateState.availableNotes.isEmpty()
        if (waiting) {
            listOf(UpdateWords.READING_CHANGES)
        } else {
            updateState.availableNotes.ifEmpty {
                runCatching { ChangelogNotes.notesFor(context, info.versionName) }
                    .getOrDefault(emptyList())
            }.ifEmpty {
                AppUpdater.plainNotes(info.changelog, "", limit = null, maxLineLength = null)
            }.ifEmpty {
                listOf(UpdateWords.NO_CHANGES_LISTED)
            }
        }
    }
    val sizeLabel = AppUpdater.formatSize(info.apkSizeBytes)
    val summary = buildString {
        append("Version ")
        append(info.versionName)
        if (sizeLabel.isNotBlank()) {
            append(". About ")
            append(sizeLabel)
        }
        append(". Installs over the app you have, and your sign-in stays.")
    }
    val isBusy = updateState.downloading
    var releasePageFailed by remember(info.tagName) { mutableStateOf(false) }
    var addressCopied by remember(info.tagName) { mutableStateOf(false) }
    var copyFailed by remember(info.tagName) { mutableStateOf(false) }
    val manualNotice = manualInstallNotice(
        manualInstallNeeded = updateState.manualInstallNeeded,
        reason = updateState.manualInstallReason
    )

    AlertDialog(
        // A download in flight is the one state the card does not let itself be closed on: the
        // file would stop arriving with nothing said. Every other state closes freely.
        onDismissRequest = { if (!isBusy) dismissDialog() },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = UpdateWords.CARD_TITLE,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Kept outside the scrolling body: at a large text setting the way out has to be
                // the first thing in reach, not something below a long explanation.
                if (releasePageFailed) {
                    StatusBanner(
                        message = UpdateWords.NO_BROWSER,
                        isError = true,
                        announceOnAppear = true
                    )
                    OutlinedButton(
                        onClick = {
                            val copied = copyToClipboard(context, info.htmlUrl)
                            addressCopied = copied
                            copyFailed = !copied
                        }
                    ) {
                        Text(UpdateWords.COPY_ADDRESS)
                    }
                    if (addressCopied) {
                        StatusBanner(
                            message = UpdateWords.ADDRESS_COPIED,
                            isError = false,
                            announceOnAppear = true
                        )
                    }
                    if (copyFailed) {
                        StatusBanner(
                            message = UpdateWords.COPY_FAILED,
                            isError = true,
                            announceOnAppear = true
                        )
                        // Shown as selectable text so it can still be copied by hand when the
                        // clipboard refuses the button.
                        SelectionContainer {
                            Text(
                                text = info.htmlUrl,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .animateContentSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = UpdateWords.WHATS_NEW,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.semantics { heading() }
                            )
                            notes.forEach { line ->
                                Text(
                                    text = line,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // One step at a time in one place: whatever the update is doing now replaces
                    // what it was doing before, instead of adding another paragraph under it.
                    when {
                        updateState.downloading -> {
                            val total = progress.totalBytes.coerceAtLeast(info.apkSizeBytes)
                            val rawFraction = if (total > 0L) {
                                (progress.downloadedBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                            } else 0f
                            val animatedFraction by animateFloatAsState(
                                targetValue = rawFraction,
                                animationSpec = tween(durationMillis = 200),
                                label = "update_download_progress"
                            )
                            // The line a screen reader hears changes in whole quarters, so a
                            // download is a handful of sentences and not a hundred of them.
                            val quarter = AppUpdater.progressQuarter(rawFraction)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                StageLine(text = UpdateWords.progress(quarter))
                                if (total > 0L) {
                                    LinearProgressIndicator(
                                        progress = { animatedFraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(MaterialTheme.shapes.extraSmall)
                                    )
                                } else {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                }
                                Text(
                                    text = buildString {
                                        append("Downloading ")
                                        append(AppUpdater.formatSize(progress.downloadedBytes))
                                        append(" of ")
                                        append(AppUpdater.formatSize(total))
                                        val speedLabel = AppUpdater.formatSpeed(progress.speedBytesPerSecond)
                                        if (speedLabel.isNotBlank()) {
                                            append(", ")
                                            append(speedLabel)
                                        }
                                        val etaLabel = AppUpdater.formatEta(progress.etaSeconds)
                                        if (etaLabel.isNotBlank()) {
                                            append(", ")
                                            append(etaLabel)
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        updateState.stage == UpdateStage.Verifying ->
                            StageLine(text = UpdateWords.VERIFYING)
                        updateState.installing ->
                            StageLine(text = UpdateWords.WAITING_FOR_PHONE)
                        readyFile != null &&
                            updateState.error.isNullOrBlank() &&
                            !updateState.manualInstallNeeded ->
                            StageLine(text = UpdateWords.READY_TO_INSTALL, success = true)
                        !updateState.manualInstallNeeded ->
                            Text(
                                text = UpdateWords.APP_CLOSES,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                    }

                    // The phone's permission, in one line, with the one button that opens the page
                    // where it is given. Nothing jumps the student to a settings screen by itself.
                    if (updateState.needsInstallPermission && !updateState.installing) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = UpdateWords.INSTALL_PERMISSION,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                OutlinedButton(onClick = openSetting) {
                                    Text(UpdateWords.OPEN_SETTING)
                                }
                            }
                        }
                    }

                    if (manualNotice != null) {
                        StatusBanner(
                            message = manualNotice,
                            isError = true,
                            announceOnAppear = true
                        )
                    }

                    if (manualNotice == null && !updateState.error.isNullOrBlank()) {
                        val stepLabel = updateState.failedStep
                        if (!stepLabel.isNullOrBlank()) {
                            Text(
                                text = updateStepSentence(stepLabel),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusBanner(
                            message = updateState.error,
                            isError = true,
                            announceOnAppear = true
                        )
                    }
                }
            }
        },
        confirmButton = {
            when (
                primaryUpdateAction(
                    downloading = updateState.downloading,
                    installing = updateState.installing,
                    manualInstallNeeded = updateState.manualInstallNeeded,
                    apkReady = readyFile != null,
                    hasError = !updateState.error.isNullOrBlank()
                )
            ) {
                UpdatePrimaryAction.Downloading -> {
                    Button(onClick = {}, enabled = false) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Downloading")
                    }
                }
                UpdatePrimaryAction.Installing -> {
                    Button(onClick = {}, enabled = false) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Installing")
                    }
                }
                UpdatePrimaryAction.Install -> {
                    Button(onClick = installReady) { Text("Install") }
                }
                UpdatePrimaryAction.RetryDownload -> {
                    Button(onClick = startDownload) { Text("Try again") }
                }
                UpdatePrimaryAction.OpenReleasePage -> {
                    val uriHandler = LocalUriHandler.current
                    Button(onClick = {
                        releasePageFailed = runCatching { uriHandler.openUri(info.htmlUrl) }.isFailure
                        if (releasePageFailed) {
                            CrashLog.recordStep(context, "open-release-page", info.htmlUrl)
                        }
                    }) {
                        Text(UpdateWords.OPEN_UPDATES_PAGE)
                    }
                }
                UpdatePrimaryAction.Update -> {
                    // Download is the step this starts, and in the normal flow it is the only tap
                    // the app asks for: when the file is finished the same action hands it to the
                    // phone, whose own screen asks for the confirmation. An Install button appears
                    // only when that hand-over did not happen, such as after a restart or after the
                    // phone's permission was given.
                    Button(onClick = startDownload) { Text("Download") }
                }
            }
        },
        dismissButton = {
            if (updateState.downloading) {
                OutlinedButton(onClick = cancelDownload) { Text(UpdateWords.CANCEL) }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = dismissDialog) { Text(UpdateWords.LATER) }
                    // Skipping is not offered while the install is already with the phone: there
                    // is nothing left to skip, only a confirmation to answer.
                    if (!updateState.installing) {
                        TextButton(onClick = skipVersion) { Text(UpdateWords.SKIP_VERSION) }
                    }
                }
            }
        }
    )
}

/**
 * One line that says what the update is doing now. It is a polite live region, so a screen reader
 * says it when it changes and never interrupts what is being read.
 */
@Composable
private fun StageLine(text: String, success: Boolean = false) {
    val sem = LocalSemanticColors.current
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (success) {
            sem.successContainer.copy(alpha = 0.7f)
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        },
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = if (success) sem.success else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(10.dp)
        )
    }
}

/** Puts text on the clipboard and reports whether the phone allowed it. */
private fun copyToClipboard(context: android.content.Context, text: String): Boolean = runCatching {
    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
        as android.content.ClipboardManager
    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Release address", text))
    true
}.getOrDefault(false)

/** Remembers, for this run of the app, that the notification question has been asked. */
private object NotificationAsk {
    var settled = false
}

/**
 * What a student is told when the update stopped, in the words of the step it stopped at. The
 * step's own name is for the log, not for the screen.
 */
private fun updateStepSentence(step: String?): String {
    android.util.Log.w("UpdateDialog", "update stopped at step: $step")
    return when (step?.lowercase()?.trim()) {
        "verify", "verifying", "checksum", "sha", "sha256" ->
            "The update stopped while it was checking the file."
        "download", "downloading" -> "The update stopped while it was downloading. Try again."
        "install", "installing" -> "The update stopped while it was installing. Try again."
        "permission", "unknown sources" ->
            "The phone did not allow the install. Allow this app to install its updates and try again."
        else -> "The update stopped. Try again."
    }
}
