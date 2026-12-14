package com.arsdportal.ui.profile

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.arsdportal.AppUiState
import com.arsdportal.BuildConfig
import com.arsdportal.data.CrashLog
import com.arsdportal.data.ThemeMode
import com.arsdportal.ui.components.AccessibleSwitchRow
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.CompactDropdownSelector
import com.arsdportal.ui.components.PortalStatusBanners
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.components.formatRelativeSyncTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    state: AppUiState,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetHighContrast: (Boolean) -> Unit,
    onSetBiometricLock: (Boolean) -> Unit,
    onSetAlerts: (Boolean) -> Unit,
    onSetExamReminders: (Boolean) -> Unit,
    onSetTargetPercent: (Int) -> Unit,
    onRefreshNow: () -> Unit,
    onClearPublicCache: () -> Unit,
    onSignInAgain: () -> Unit = {}
) {
    val context = LocalContext.current
    var permissionDeniedNote by remember { mutableStateOf(false) }
    var themeMenuOpen by remember { mutableStateOf(false) }
    var targetMenuOpen by remember { mutableStateOf(false) }
    var examPermissionDenied by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var crashText by remember { mutableStateOf<String?>(null) }
    var crashSummary by remember { mutableStateOf<String?>(null) }
    var stepText by remember { mutableStateOf<String?>(null) }
    var showCrashDetails by remember { mutableStateOf(false) }
    var showSteps by remember { mutableStateOf(false) }
    var crashNote by remember { mutableStateOf("") }
    var stepsNote by remember { mutableStateOf("") }
    // Reading the crash record touches files, so it happens off the main thread, once, when the
    // screen opens rather than on every redraw.
    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            Triple(CrashLog.read(context), CrashLog.lastCrashSummary(context), CrashLog.readSteps(context))
        }
        crashText = loaded.first
        crashSummary = loaded.second
        stepText = loaded.third
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onSetAlerts(granted)
        permissionDeniedNote = !granted
    }
    // Its own request, so granting from the exam row cannot flip the attendance switch.
    val examNotificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onSetExamReminders(granted)
        examPermissionDenied = !granted
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader("Appearance")
        CleanSurfaceCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = "Theme",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Light, Dark, or follow system",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                CompactDropdownSelector(
                    activeLabel = state.themeMode.label,
                    options = ThemeMode.entries.map { it to it.label },
                    selectedKey = state.themeMode,
                    onSelect = onSetThemeMode,
                    accessibilityLabel = "Theme",
                    expanded = themeMenuOpen,
                    onExpandedChange = { themeMenuOpen = it },
                    modifier = Modifier.width(136.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            SubtleDivider()
            AccessibleSwitchRow(
                title = "High contrast",
                subtitle = "Stronger text contrast and border outlines.",
                checked = state.highContrast,
                onCheckedChange = onSetHighContrast
            )
        }

        SectionHeader("Security & notifications")
        CleanSurfaceCard {
            AccessibleSwitchRow(
                title = "Biometric / device lock",
                subtitle = if (state.biometricAvailable) {
                    "Require fingerprint or device PIN before showing academic records."
                } else {
                    "Set up screen lock or fingerprint in Android Settings to enable."
                },
                checked = state.biometricLock,
                enabled = state.biometricAvailable,
                onCheckedChange = onSetBiometricLock
            )
            SubtleDivider()
            AccessibleSwitchRow(
                title = "Attendance shortage & summary alerts",
                subtitle = "Notify when attendance drops below target or send weekly summaries. Exam reminders and widgets stay active.",
                checked = state.alertsEnabled,
                onCheckedChange = { enable ->
                    if (!enable) {
                        permissionDeniedNote = false
                        onSetAlerts(false)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        permissionDeniedNote = false
                        onSetAlerts(true)
                    }
                }
            )
            SubtleDivider()
            AccessibleSwitchRow(
                title = "Exam reminders",
                subtitle = "A reminder a day and a half before an exam date the app found for your papers.",
                checked = state.examRemindersEnabled,
                onCheckedChange = { enable ->
                    if (!enable) {
                        examPermissionDenied = false
                        onSetExamReminders(false)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        examNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        examPermissionDenied = false
                        onSetExamReminders(true)
                    }
                }
            )
            if (examPermissionDenied) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text(
                        text = "Notification permission was denied, so exam reminders cannot be shown. Enable notifications in Android App Settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    TextButton(onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${context.packageName}")
                                )
                            )
                        }
                    }) {
                        Text("Open App Settings")
                    }
                }
            }
            Text(
                text = "With both switches off and no widget on your home screen, the app does not sign in to the portal in the background. A widget on the home screen keeps the refresh running so the widget stays current.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
            if (permissionDeniedNote) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text(
                        text = "Notification permission was denied. Enable notifications in Android App Settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    TextButton(onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                            )
                        }
                    }) {
                        Text("Open App Settings")
                    }
                }
            }
            SubtleDivider()
            CompactActionRow(
                title = "Clear saved college pages & downloads",
                subtitle = "Removes saved notices, syllabi, societies, departments, calendar, events, help desk and scholarship pages, and downloaded documents. Your exported PDF and your sign-in stay.",
                onClick = { confirmClear = true }
            )
        }

        SectionHeader("Attendance planner")
        CleanSurfaceCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = "Minimum attendance target",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Threshold used for warnings & what-if calculations",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                CompactDropdownSelector(
                    activeLabel = "${state.targetAttendancePercent}%",
                    options = listOf(67, 75, 85).map { it to "$it%" },
                    selectedKey = state.targetAttendancePercent,
                    onSelect = onSetTargetPercent,
                    accessibilityLabel = "Minimum attendance target",
                    expanded = targetMenuOpen,
                    onExpandedChange = { targetMenuOpen = it },
                    modifier = Modifier.width(112.dp)
                )
            }
        }

        SectionHeader("Synchronization")
        CleanSurfaceCard {
            val syncTime = state.snapshot?.fetchedAt ?: 0L
            Text(
                text = formatRelativeSyncTime(syncTime),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (state.sessionExpired || state.isOffline || !state.syncError.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                PortalStatusBanners(
                    sessionExpired = state.sessionExpired,
                    isOffline = state.isOffline,
                    syncError = state.syncError,
                    onRefresh = onRefreshNow,
                    onSignInAgain = onSignInAgain
                )
            }
            Spacer(Modifier.height(10.dp))
            Button(onClick = onRefreshNow, enabled = !state.syncing && !state.sessionExpired) {
                Text(if (state.syncing) "Syncing..." else "Sync portal now")
            }
        }

        if (state.whatsNew.isNotEmpty()) {
            SectionHeader("What's new")
            state.whatsNew.forEach { entry ->
                CleanSurfaceCard {
                    Text(
                        text = "Version ${entry.version}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = entry.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    entry.lines.forEach { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
        }

        SectionHeader("Diagnostics")
        CleanSurfaceCard {
            Text(
                text = "If the app closes by itself",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "The app keeps the last crash on this phone and sends it nowhere. " +
                    "If it closes again, this is what to read out or send.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            if (crashSummary.isNullOrBlank()) {
                Text(
                    text = "No crash recorded since this version was installed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            } else {
                Text(
                    text = crashSummary.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        showCrashDetails = !showCrashDetails
                        crashNote = if (showCrashDetails) {
                            "Crash details shown."
                        } else {
                            "Crash details hidden."
                        }
                    }) {
                        Text(if (showCrashDetails) "Hide details" else "Show details")
                    }
                    TextButton(onClick = {
                        crashNote = if (copyDiagnostics(context, crashText.orEmpty())) {
                            "Crash details copied."
                        } else {
                            "Could not copy the crash details."
                        }
                    }) {
                        Text("Copy")
                    }
                    TextButton(onClick = {
                        CrashLog.clear(context)
                        crashText = null
                        crashSummary = null
                        stepText = null
                        showCrashDetails = false
                        showSteps = false
                        crashNote = "Crash record cleared."
                    }) {
                        Text("Clear")
                    }
                }
                if (showCrashDetails && !crashText.isNullOrBlank()) {
                    SelectionContainer {
                        Text(
                            text = crashText.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                }
            }
            // The result of Copy, Clear or a toggle is the only sign the tap did anything, so it
            // is a live region. The node is always composed and only its text changes: a node that
            // appears for the first time is announced far less reliably than a text change.
            AnnouncementLine(crashNote)
            if (!stepText.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                SubtleDivider()
                CompactActionRow(
                    title = "Recent update steps",
                    subtitle = "What the update flow did the last few times it ran",
                    trailingText = if (showSteps) "Hide" else "Show",
                    onClick = {
                        showSteps = !showSteps
                        stepsNote = if (showSteps) {
                            "Update steps shown."
                        } else {
                            "Update steps hidden."
                        }
                    }
                )
                AnnouncementLine(stepsNote)
                if (showSteps) {
                    SelectionContainer {
                        Text(
                            text = stepText.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                }
            }
        }

        if (confirmClear) {
            AlertDialog(
                onDismissRequest = { confirmClear = false },
                title = { Text("Clear saved college pages?") },
                text = {
                    Text(
                        "This removes the saved notices, syllabi, societies, departments, academic " +
                            "calendar, events, help desk and scholarship pages, and any downloaded " +
                            "documents. Your exported PDF, your sign-in and your settings stay."
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        confirmClear = false
                        onClearPublicCache()
                    }) { Text("Clear") }
                },
                dismissButton = {
                    TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
                }
            )
        }

        Text(
            text = "ARSD Campus v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · Independent Student Project",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

/** Puts the crash record on the clipboard and reports whether the phone allowed it. */
private fun copyDiagnostics(context: android.content.Context, text: String): Boolean = runCatching {
    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
        as android.content.ClipboardManager
    clipboard.setPrimaryClip(
        android.content.ClipData.newPlainText("ARSD Campus crash record", text)
    )
    true
}.getOrDefault(false)

/**
 * One line that reports what a tap just did, as a polite live region.
 *
 * The node is always composed, even with nothing to say, because a node that appears for the first
 * time is announced far less reliably than a text change on a node that was already there. It
 * takes no room while it is empty.
 */
@Composable
private fun AnnouncementLine(text: String) {
    // The line keeps its height whether or not it has something to say. A node squeezed to zero
    // height is one the accessibility layer may drop, and a node it has dropped cannot announce
    // the result that arrives a moment later.
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 20.dp)
            .padding(top = 4.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
    )
}
