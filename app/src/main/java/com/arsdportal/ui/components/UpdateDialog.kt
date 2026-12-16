package com.arsdportal.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import com.arsdportal.data.AppUpdateUiState
import com.arsdportal.DownloadProgress
import com.arsdportal.data.AppUpdater
import com.arsdportal.data.ChangelogNotes
import com.arsdportal.data.CrashLog
import com.arsdportal.data.UpdatePrimaryAction
import com.arsdportal.data.UpdateStage
import com.arsdportal.data.manualInstallNotice
import com.arsdportal.data.primaryUpdateAction
import com.arsdportal.ui.theme.LocalSemanticColors
import java.io.File

/**
 * Home-screen prompt when a newer app release is available.
 * Avoids nested clickable card + button focus traps and wraps cleanly on scaled fonts.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UpdateBannerCard(
    updateState: AppUpdateUiState,
    onOpenDialog: () -> Unit,
    onDismiss: () -> Unit
) {
    val info = updateState.available ?: return
    if (info.tagName == updateState.dismissedBannerTag) return

    CleanSurfaceCard(
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
        modifier = Modifier.animateContentSize()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                Text(
                    text = "A new version is ready",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(2.dp))
                val sizeLabel = AppUpdater.formatSize(info.apkSizeBytes)
                Text(
                    text = if (sizeLabel.isNotBlank()) "About $sizeLabel to download" else "Tap Update to see what changed",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Button(onClick = onOpenDialog) { Text("Update") }
                TextButton(onClick = onDismiss) { Text("Later") }
            }
        }
    }
}

/**
 * In-app release update dialog with changelog notes, resumable download progress,
 * integrity checks, and clear installer failure/permission states.
 */
@Composable
fun UpdateDialog(
    updateState: AppUpdateUiState,
    progress: DownloadProgress,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallReadyApk: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onDismiss: () -> Unit
) {
    val info = updateState.available ?: return
    val sem = LocalSemanticColors.current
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
            listOf("Reading the change list for this version.")
        } else {
            updateState.availableNotes.ifEmpty {
                runCatching { ChangelogNotes.notesFor(context, info.versionName) }
                    .getOrDefault(emptyList())
            }.ifEmpty {
                AppUpdater.plainNotes(info.changelog, "", limit = null, maxLineLength = null)
            }.ifEmpty {
                listOf(
                    "The change list for this version could not be read here. " +
                        "The download page has it."
                )
            }
        }
    }
    val sizeLabel = AppUpdater.formatSize(info.apkSizeBytes)
    val isBusy = updateState.downloading || updateState.installing
    var releasePageFailed by remember(info.tagName) { mutableStateOf(false) }
    var addressCopied by remember(info.tagName) { mutableStateOf(false) }
    var copyFailed by remember(info.tagName) { mutableStateOf(false) }
    val manualNotice = manualInstallNotice(
        manualInstallNeeded = updateState.manualInstallNeeded,
        reason = updateState.manualInstallReason
    )

    AlertDialog(
        onDismissRequest = { if (!isBusy) dismissDialog() },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Update ARSD Campus",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = if (sizeLabel.isNotBlank()) {
                        "Installs over your current app. Your data and sign-in stay as they are. About $sizeLabel."
                    } else {
                        "Installs over your current app. Your data and sign-in stay as they are."
                    },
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
                if (!updateState.manualInstallNeeded && readyFile == null &&
                    !updateState.installing
                ) {
                    Text(
                        text = "The app closes to install the update and comes back on its own. " +
                            "If it does not come back, open it from your home screen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!updateState.downloading) {
                        Text(
                            text = AppUpdater.checksumSentence(updateState.checksumPublished),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                // Kept outside the scrolling body: at a large text setting the way out has to be
                // the first thing in reach, not something below a long explanation.
                if (releasePageFailed) {
                    StatusBanner(
                        message = "No browser opened on this phone. Copy the address, " +
                            "then open it on a phone or computer that has one and install the " +
                            "update from there.",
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
                        Text("Copy the address")
                    }
                    if (addressCopied) {
                        StatusBanner(
                            message = "Address copied. It is on the clipboard now.",
                            isError = false,
                            announceOnAppear = true
                        )
                    }
                    if (copyFailed) {
                        StatusBanner(
                            message = "Could not copy the address. The address is below. " +
                                "Select it and copy it, or open the ARSD Campus download page " +
                                "in a browser on another device.",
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
                                text = "What changed in v${info.versionName}",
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

                    if (updateState.downloading) {
                        val total = progress.totalBytes.coerceAtLeast(info.apkSizeBytes)
                        val rawFraction = if (total > 0L) {
                            (progress.downloadedBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        val animatedFraction by animateFloatAsState(
                            targetValue = rawFraction,
                            animationSpec = tween(durationMillis = 200),
                            label = "update_download_progress"
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (total > 0L) {
                                LinearProgressIndicator(
                                    progress = { animatedFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(MaterialTheme.shapes.extraSmall)
                                )
                                Text(
                                    text = buildString {
                                        append("Downloading ")
                                        append(AppUpdater.formatSize(progress.downloadedBytes))
                                        append(" of ")
                                        append(AppUpdater.formatSize(total))
                                        append(", ")
                                        append((rawFraction * 100).toInt())
                                        append(" percent")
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
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Text(
                                    text = "Downloading ${AppUpdater.formatSize(progress.downloadedBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else if (updateState.stage == UpdateStage.Verifying) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { liveRegion = LiveRegionMode.Polite }
                        ) {
                            Text(
                                text = "Downloaded. Checking the file before installing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else if (updateState.installing) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { liveRegion = LiveRegionMode.Polite }
                        ) {
                            Text(
                                text = "Preparing Android installer confirmation...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else if (readyFile != null &&
                        updateState.error.isNullOrBlank() &&
                        !updateState.manualInstallNeeded
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = sem.successContainer.copy(alpha = 0.7f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { liveRegion = LiveRegionMode.Polite }
                        ) {
                            Text(
                                text = if (updateState.needsInstallPermission) {
                                    "Downloaded and verified. Allow installs from this app in Settings, then tap Install."
                                } else {
                                    "Downloaded and verified. Tap Install to finish. The app closes " +
                                    "to install and comes back on its own; if it does not, open " +
                                    "it from your home screen."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = sem.success,
                                modifier = Modifier.padding(10.dp)
                            )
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
                    Button(onClick = installReady) {
                        Text(if (updateState.needsInstallPermission) "Allow and install" else "Install")
                    }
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
                        Text("Open the download page")
                    }
                }
                UpdatePrimaryAction.Update -> {
                    Button(onClick = startDownload) { Text("Update") }
                }
            }
        },
        dismissButton = {
            if (updateState.downloading) {
                OutlinedButton(onClick = cancelDownload) { Text("Cancel") }
            } else if (!updateState.installing) {
                TextButton(onClick = dismissDialog) { Text("Later") }
            }
        }
    )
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
        "verify", "checksum", "sha", "sha256" -> "The update stopped while it was checking the file."
        "download", "downloading" -> "The update stopped while it was downloading. Try again."
        "install", "installing" -> "The update stopped while it was installing. Try again."
        "permission", "unknown sources" -> "Android did not allow the install. Allow installs from this app and try again."
        else -> "The update stopped. Try again."
    }
}
