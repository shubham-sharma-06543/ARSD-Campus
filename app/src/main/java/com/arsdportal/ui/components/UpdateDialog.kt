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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.arsdportal.data.AppUpdateUiState
import com.arsdportal.data.AppUpdater
import com.arsdportal.data.ChangelogNotes
import com.arsdportal.data.CrashLog
import com.arsdportal.data.DownloadNetworkGate
import com.arsdportal.data.SecureStore
import com.arsdportal.data.UpdateCopy
import com.arsdportal.data.UpdateInstall
import com.arsdportal.data.UpdateNetwork
import com.arsdportal.data.UpdatePrimaryAction
import com.arsdportal.data.UpdateStage
import com.arsdportal.data.downloadNetworkGate
import com.arsdportal.data.manualInstallNotice
import com.arsdportal.data.primaryUpdateAction
import com.arsdportal.ui.theme.LocalSemanticColors
import java.io.File

/**
 * The one line that says an update is waiting, shown above the screen the student is already on.
 *
 * It is not a dialog on purpose. A modal prompt takes the screen away in the middle of whatever
 * they were doing, and the news is not that urgent: the bar can be read and used at any moment,
 * and it is announced politely when it appears rather than cutting across a sentence.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UpdateAvailableBar(
    updateState: AppUpdateUiState,
    onOpenDialog: () -> Unit,
    onDismiss: () -> Unit
) {
    val info = updateState.available ?: return
    if (AppUpdater.isSkipped(info.tagName, updateState.skippedTag)) return
    if (info.tagName == updateState.dismissedBannerTag) return
    if (updateState.showDialog || updateState.downloading || updateState.installing) return
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = UpdateCopy.downloadAvailable(
                    version = info.versionName,
                    size = AppUpdater.formatSize(info.apkSizeBytes)
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f, fill = false)
            )
            Button(onClick = onOpenDialog, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(UpdateCopy.BUTTON_UPDATE_NOW)
            }
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(UpdateCopy.BUTTON_LATER)
            }
        }
    }
}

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
    if (AppUpdater.isSkipped(info.tagName, updateState.skippedTag)) return
    if (info.tagName == updateState.dismissedBannerTag) return

    CleanSurfaceCard(
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
        modifier = Modifier.animateContentSize()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(
                modifier = Modifier.semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = UpdateCopy.AVAILABLE_TITLE,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = UpdateCopy.downloadAvailable(
                        version = info.versionName,
                        size = AppUpdater.formatSize(info.apkSizeBytes)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Button(onClick = onOpenDialog, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(UpdateCopy.BUTTON_UPDATE_NOW)
                }
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(UpdateCopy.BUTTON_LATER)
                }
            }
        }
    }
}

/**
 * The update prompt: what changed, one step at a time, and a single button that does the next
 * thing. Every phase has a sentence, so nothing is carried by a spinner or a colour alone.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UpdateDialog(
    updateState: AppUpdateUiState,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallReadyApk: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onCheckNow: () -> Unit = {},
    onSkipVersion: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val info = updateState.available ?: return
    val sem = LocalSemanticColors.current
    val context = LocalContext.current
    val readyFile = updateState.downloadedApkPath
        ?.let { File(it) }
        ?.takeIf { it.exists() && it.length() > 0L }
    // Being allowed to notify is what lets the app say the update is ready and come back after it.
    // The question is asked here, once per run of the app, and the download never waits for it.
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
    // Every button goes through here, so nothing a tap starts can escape as an exception and take
    // the app down with it. A step that fails says so in the prompt instead.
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
            listOf("Reading what changed in this version.")
        } else {
            updateState.availableNotes.ifEmpty {
                runCatching { ChangelogNotes.notesFor(context, info.versionName) }
                    .getOrDefault(emptyList())
            }.ifEmpty {
                AppUpdater.plainNotes(info.changelog, "", limit = null, maxLineLength = null)
            }.ifEmpty {
                listOf("What changed in this version could not be read here. The download page has it.")
            }
        }
    }
    val sizeLabel = AppUpdater.formatSize(info.apkSizeBytes)
    val isBusy = updateState.downloading || updateState.installing
    // Read once per release: whether this connection is one the student pays for by the megabyte.
    val metered = remember(info.tagName) { UpdateNetwork.isMetered(context) }
    val networkGate = downloadNetworkGate(metered = metered, wifiOnly = updateState.wifiOnly)
    var releasePageFailed by rememberSaveable(info.tagName) { mutableStateOf(false) }
    var addressCopied by rememberSaveable(info.tagName) { mutableStateOf(false) }
    var copyFailed by rememberSaveable(info.tagName) { mutableStateOf(false) }
    val manualNotice = manualInstallNotice(
        manualInstallNeeded = updateState.manualInstallNeeded,
        reason = updateState.manualInstallReason
    )
    // Android 14 and later will only let the app open itself after an update once the student
    // allows it in a system setting. The offer is made here, once, in plain words, and never in
    // the middle of an install.
    val store = remember(context) { runCatching { SecureStore(context) }.getOrNull() }
    var offerOpenItself by remember {
        mutableStateOf(
            !isBusy && UpdateInstall.hasOpenItselfSetting() &&
                !UpdateInstall.canOpenItselfWhenUpdateFinishes(context) &&
                store?.updateOpenItselfAsked != true
        )
    }
    val totalBytes = updateState.totalBytes.coerceAtLeast(info.apkSizeBytes)
    val fraction = if (totalBytes > 0L) {
        (updateState.downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val percent = (fraction * 100).toInt()
    val pausedPercent = if (totalBytes > 0L && updateState.pausedBytes > 0L) {
        ((updateState.pausedBytes.toFloat() / totalBytes.toFloat()) * 100).toInt().coerceIn(0, 99)
    } else {
        0
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy) dismissDialog() },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = UpdateCopy.TITLE,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = if (sizeLabel.isNotBlank()) {
                        "Installs over the app you have now. Your data and sign-in stay as they are. About $sizeLabel."
                    } else {
                        "Installs over the app you have now. Your data and sign-in stay as they are."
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
                // Kept outside the scrolling body: at a large text setting the copy or retry
                // action has to be the first thing in reach, not buried under the change list.
                if (releasePageFailed) {
                    StatusBanner(
                        message = "No browser opened on this phone. Copy the address, then open it " +
                            "on a phone or computer that has one and install the update from there.",
                        isError = true,
                        announceOnAppear = true
                    )
                    OutlinedButton(
                        onClick = {
                            val copied = copyToClipboard(context, info.htmlUrl)
                            addressCopied = copied
                            copyFailed = !copied
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(UpdateCopy.BUTTON_COPY_ADDRESS)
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
                            message = "Could not copy the address. The address is below. Select it " +
                                "and copy it, or open the ARSD Campus download page in a browser on " +
                                "another device.",
                            isError = true,
                            announceOnAppear = true
                        )
                        // Selectable, so it can still be copied by hand when the button cannot.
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
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // When the app last asked, so "up to date" is a fact with a time on it rather
                    // than a claim, and the student can ask again without leaving the screen.
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (updateState.checking) {
                                UpdateCopy.CHECKING
                            } else {
                                UpdateCopy.checkedAgo(
                                    nowMillis = System.currentTimeMillis(),
                                    checkedAtMillis = updateState.checkedAtMillis
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!isBusy) {
                            TextButton(
                                onClick = { runCatching { onCheckNow() } },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(UpdateCopy.BUTTON_CHECK_NOW)
                            }
                        }
                    }

                    // The step the update is on. It changes rarely, so it is the one line that is
                    // announced as it changes; the byte counter below is not.
                    val stageLine = when {
                        updateState.checking -> UpdateCopy.CHECKING
                        updateState.downloading -> UpdateCopy.DOWNLOADING
                        updateState.installing -> UpdateCopy.INSTALLING
                        updateState.stage == UpdateStage.Verifying -> UpdateCopy.CHECKING_FILE
                        readyFile != null && updateState.error.isNullOrBlank() &&
                            !updateState.manualInstallNeeded -> UpdateCopy.READY
                        updateState.pausedBytes > 0L && updateState.error.isNullOrBlank() ->
                            "Download paused"
                        else -> ""
                    }
                    if (stageLine.isNotBlank()) {
                        Text(
                            text = stageLine,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }

                    // What this download will cost, said before it starts rather than after. On
                    // mobile data the button below names the cost, so going ahead is a choice.
                    if (metered && !isBusy && readyFile == null && updateState.error.isNullOrBlank()) {
                        StatusBanner(
                            message = if (networkGate == DownloadNetworkGate.WaitingForWifi) {
                                UpdateCopy.WAITING_FOR_WIFI
                            } else {
                                UpdateCopy.meteredWarning(sizeLabel)
                            },
                            isError = false,
                            announceOnAppear = true
                        )
                    }
                    if (!updateState.manualInstallNeeded && readyFile == null &&
                        !updateState.installing && !updateState.downloading &&
                        updateState.pausedBytes <= 0L
                    ) {
                        Text(
                            text = UpdateCopy.installingLine(updateState.installsItself),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (updateState.pausedBytes > 0L && !updateState.downloading &&
                        updateState.error.isNullOrBlank()
                    ) {
                        StatusBanner(
                            message = UpdateCopy.pausedAt(pausedPercent),
                            isError = false,
                            announceOnAppear = true
                        )
                    }

                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "What changed in version ${info.versionName}",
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
                        val animatedFraction by animateFloatAsState(
                            targetValue = fraction,
                            animationSpec = tween(durationMillis = 200),
                            label = "update_download_progress"
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (totalBytes > 0L) {
                                LinearProgressIndicator(
                                    progress = { animatedFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(MaterialTheme.shapes.extraSmall)
                                        .semantics {
                                            stateDescription = "$percent percent downloaded"
                                        }
                                )
                                Text(
                                    text = UpdateCopy.progress(
                                        read = AppUpdater.formatSize(updateState.downloadedBytes),
                                        total = AppUpdater.formatSize(totalBytes),
                                        percent = percent,
                                        speed = AppUpdater.formatSpeed(updateState.speedBytesPerSecond),
                                        eta = AppUpdater.formatEta(updateState.etaSeconds)
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                // Announced in quarters. Every block would be noise; silence for
                                // the whole download would leave a screen reader with nothing.
                                if (percent in 1..99 && percent % 25 == 0) {
                                    Text(
                                        text = "$percent percent downloaded",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.semantics {
                                            liveRegion = LiveRegionMode.Polite
                                        }
                                    )
                                }
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Text(
                                    text = "Downloading ${AppUpdater.formatSize(updateState.downloadedBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else if (updateState.stage == UpdateStage.Verifying) {
                        StatusBanner(
                            message = UpdateCopy.CHECKING_FILE,
                            isError = false,
                            announceOnAppear = true
                        )
                    } else if (updateState.installing) {
                        StatusBanner(
                            message = UpdateCopy.installingLine(updateState.installsItself),
                            isError = false,
                            announceOnAppear = true
                        )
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
                                    UpdateCopy.NEEDS_INSTALL_PERMISSION
                                } else {
                                    "Downloaded and checked. Tap Install to finish."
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
                                text = "Stopped at: $stepLabel",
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

                    if (offerOpenItself) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = UpdateCopy.OPEN_ITSELF_ASK,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = UpdateCopy.OPEN_ITSELF_WHY,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            store?.updateOpenItselfAsked = true
                                            store?.updateOpenItself = true
                                            offerOpenItself = false
                                            UpdateInstall.openItselfSettingsIntent(context)?.let { intent ->
                                                runCatching { context.startActivity(intent) }
                                                    .onFailure {
                                                        CrashLog.recordStep(
                                                            context,
                                                            "open-itself-settings",
                                                            it.toString()
                                                        )
                                                    }
                                            }
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Allow")
                                    }
                                    TextButton(
                                        onClick = {
                                            store?.updateOpenItselfAsked = true
                                            offerOpenItself = false
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Not now")
                                    }
                                }
                            }
                        }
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
                    Button(onClick = {}, enabled = false, modifier = Modifier.heightIn(min = 48.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(UpdateCopy.DOWNLOADING)
                    }
                }
                UpdatePrimaryAction.Installing -> {
                    Button(onClick = {}, enabled = false, modifier = Modifier.heightIn(min = 48.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(UpdateCopy.INSTALLING)
                    }
                }
                UpdatePrimaryAction.Install -> {
                    Button(onClick = installReady, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(
                            if (updateState.needsInstallPermission) {
                                UpdateCopy.BUTTON_ALLOW_AND_INSTALL
                            } else {
                                UpdateCopy.BUTTON_INSTALL
                            }
                        )
                    }
                }
                UpdatePrimaryAction.RetryDownload -> {
                    Button(onClick = startDownload, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(
                            if (networkGate == DownloadNetworkGate.Allowed) {
                                UpdateCopy.BUTTON_TRY_AGAIN
                            } else {
                                UpdateCopy.BUTTON_DOWNLOAD_ON_DATA
                            }
                        )
                    }
                }
                UpdatePrimaryAction.OpenReleasePage -> {
                    val uriHandler = LocalUriHandler.current
                    Button(
                        onClick = {
                            releasePageFailed = runCatching { uriHandler.openUri(info.htmlUrl) }.isFailure
                            if (releasePageFailed) {
                                CrashLog.recordStep(context, "open-release-page", info.htmlUrl)
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(UpdateCopy.BUTTON_OPEN_DOWNLOAD_PAGE)
                    }
                }
                UpdatePrimaryAction.Update -> {
                    Button(onClick = startDownload, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(
                            if (networkGate == DownloadNetworkGate.Allowed) {
                                UpdateCopy.BUTTON_UPDATE
                            } else {
                                UpdateCopy.BUTTON_DOWNLOAD_ON_DATA
                            }
                        )
                    }
                }
            }
        },
        dismissButton = {
            if (updateState.downloading) {
                OutlinedButton(onClick = cancelDownload, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(UpdateCopy.BUTTON_CANCEL)
                }
            } else if (!updateState.installing) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = dismissDialog, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(UpdateCopy.BUTTON_LATER)
                    }
                    // Skipping is per release and reversible from the Profile row, so it can never
                    // silence updates the way a remembered "Later" used to.
                    TextButton(
                        onClick = { runCatching { onSkipVersion() } },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(UpdateCopy.BUTTON_SKIP)
                    }
                }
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
