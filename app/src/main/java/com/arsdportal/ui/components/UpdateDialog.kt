package com.arsdportal.ui.components

import android.content.Intent
import android.net.Uri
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arsdportal.BuildConfig
import com.arsdportal.data.AppUpdateUiState
import com.arsdportal.data.AppUpdater
import com.arsdportal.ui.theme.LocalSemanticColors
import java.io.File

/**
 * Non-intrusive Home card shown only when a newer GitHub release is available and not dismissed.
 */
@Composable
fun UpdateBannerCard(
    updateState: AppUpdateUiState,
    onOpenDialog: () -> Unit,
    onDismiss: () -> Unit
) {
    val info = updateState.available ?: return
    if (info.tagName == updateState.dismissedBannerTag) return

    CleanSurfaceCard(
        onClick = onOpenDialog,
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
        modifier = Modifier.animateContentSize()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = "Update available · ${info.tagName}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(2.dp))
                val sizeLabel = AppUpdater.formatSize(info.apkSizeBytes)
                val meta = listOfNotNull(
                    "New release on GitHub",
                    sizeLabel.takeIf { it.isNotBlank() }
                ).joinToString(" · ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) {
                    Text("Later")
                }
                Button(onClick = onOpenDialog) {
                    Text(if (updateState.downloading) "Viewing..." else "Update")
                }
            }
        }
    }
}

/**
 * Full-featured GitHub Release updater modal with release notes, live download progress bar,
 * SHA-256 verification status, permission guidance, and package installer launch.
 */
@Composable
fun UpdateDialog(
    updateState: AppUpdateUiState,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallReadyApk: () -> Unit,
    onDismiss: () -> Unit
) {
    val info = updateState.available ?: return
    val context = LocalContext.current
    val sem = LocalSemanticColors.current
    val readyFile = updateState.downloadedApkPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }

    AlertDialog(
        onDismissRequest = {
            if (!updateState.downloading) onDismiss()
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "GITHUB RELEASE · v${BuildConfig.VERSION_NAME} → ${info.tagName}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = info.releaseTitle,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() }
                )
                val metaParts = listOfNotNull(
                    info.publishedDate.takeIf { it.isNotBlank() },
                    AppUpdater.formatSize(info.apkSizeBytes).takeIf { it.isNotBlank() },
                    // A published hash is not a verified download. It only says verified
                    // once the file on this phone has actually been hashed and matched.
                    when {
                        readyFile != null && !info.apkSha256.isNullOrBlank() -> "SHA-256 verified"
                        !info.apkSha256.isNullOrBlank() -> "SHA-256 published"
                        else -> null
                    }
                )
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "What's new",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = info.changelog,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (updateState.downloading) {
                    val total = updateState.totalBytes.coerceAtLeast(info.apkSizeBytes)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (total > 0L) {
                            val rawFraction = (updateState.downloadedBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                            val animatedFraction by animateFloatAsState(
                                targetValue = rawFraction,
                                animationSpec = tween(durationMillis = 200),
                                label = "apk_download_progress"
                            )
                            LinearProgressIndicator(
                                progress = { animatedFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(MaterialTheme.shapes.extraSmall)
                            )
                            Text(
                                text = "Downloading ${AppUpdater.formatSize(updateState.downloadedBytes)} / ${AppUpdater.formatSize(total)} (${(rawFraction * 100).toInt()}%)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text(
                                text = "Downloading APK (${AppUpdater.formatSize(updateState.downloadedBytes)})...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else if (readyFile != null) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = sem.successContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (updateState.needsInstallPermission) {
                                "APK downloaded & verified. Enable \"Allow from this source\" in Android Settings, then tap Install update."
                            } else {
                                "APK downloaded & verified (${info.apkFileName}). Ready to install!"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = sem.success,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (!updateState.error.isNullOrBlank()) {
                    StatusBanner(
                        message = updateState.error,
                        isError = true,
                        announceOnAppear = true
                    )
                }

                TextButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.htmlUrl)))
                        }
                    }
                ) {
                    Text("View release notes on GitHub")
                }
            }
        },
        confirmButton = {
            when {
                updateState.downloading -> {
                    Button(onClick = {}, enabled = false) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Downloading")
                    }
                }
                readyFile != null -> {
                    Button(onClick = onInstallReadyApk) {
                        Text(if (updateState.needsInstallPermission) "Allow & Install" else "Install ${info.tagName}")
                    }
                }
                else -> {
                    Button(onClick = onStartDownload) {
                        Text("Download & Install")
                    }
                }
            }
        },
        dismissButton = {
            if (updateState.downloading) {
                OutlinedButton(onClick = onCancelDownload) {
                    Text("Cancel")
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Later")
                }
            }
        }
    )
}
