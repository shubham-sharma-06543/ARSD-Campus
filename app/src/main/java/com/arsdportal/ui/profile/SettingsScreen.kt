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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.arsdportal.AppUiState
import com.arsdportal.R
import com.arsdportal.data.ThemeMode
import com.arsdportal.data.portalStatusFacts
import com.arsdportal.ui.components.AccessibleSwitchRow
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.CompactDropdownSelector
import com.arsdportal.ui.components.PortalStatusBanners
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.components.formatRelativeSyncTime
import com.arsdportal.ui.theme.Spacing

/**
 * Settings, and the only way in: one row on the You tab.
 *
 * Five sections, each with a job. A setting lives in exactly one of them, and the same control
 * never appears a second time on another screen.
 */
@Composable
fun SettingsScreen(
    state: AppUiState,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetHighContrast: (Boolean) -> Unit,
    onSetBiometricLock: (Boolean) -> Unit,
    onSetAlerts: (Boolean) -> Unit,
    onSetExamReminders: (Boolean) -> Unit,
    onSetTargetPercent: (Int) -> Unit,
    onSetRememberIdentity: (Boolean) -> Unit,
    onSetUpdateAlerts: (Boolean) -> Unit = {},
    onSetRecordSyncMinutes: (Int) -> Unit = {},
    onSetRecordNotifications: (Boolean) -> Unit = {},
    onRefreshNow: () -> Unit,
    onClearPublicCache: () -> Unit,
    onSignInAgain: () -> Unit = {}
) {
    val context = LocalContext.current
    var themeMenuOpen by rememberSaveable { mutableStateOf(false) }
    var targetMenuOpen by rememberSaveable { mutableStateOf(false) }
    var syncMenuOpen by rememberSaveable { mutableStateOf(false) }
    // One line for a refused notification permission, whichever switch asked for it.
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }

    val notificationsGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onSetAlerts(granted)
        permissionDenied = !granted
    }
    // Its own request too, so allowing update alerts cannot switch the other two on.
    val updateAlertsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onSetUpdateAlerts(granted)
        permissionDenied = !granted
    }
    // Its own request, so granting from the exam row cannot flip the attendance switch.
    val recordNotificationLauncher = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionDenied = !granted
        if (granted) onSetRecordNotifications(true)
    }

    val examNotificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onSetExamReminders(granted)
        permissionDenied = !granted
    }

    fun openAppSettings() {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}")
                )
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.screen),
        verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards)
    ) {
        SectionHeader("Appearance")
        CleanSurfaceCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    // One stop for one setting: the label, the hint and the value belong together,
                    // and the control inside stays the action.
                    .semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = Spacing.medium)) {
                    Text(
                        text = "Theme",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Light, dark, or follow the phone",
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
            Spacer(Modifier.height(Spacing.small))
            SubtleDivider()
            AccessibleSwitchRow(
                title = stringResource(R.string.settings_high_contrast),
                subtitle = stringResource(R.string.settings_high_contrast_hint),
                checked = state.highContrast,
                onCheckedChange = onSetHighContrast
            )
        }

        SectionHeader("Notifications")
        CleanSurfaceCard {
            AccessibleSwitchRow(
                title = stringResource(R.string.settings_shortage_alerts),
                subtitle = stringResource(R.string.settings_shortage_alerts_hint),
                checked = state.alertsEnabled,
                onCheckedChange = { enable ->
                    if (!enable) {
                        permissionDenied = false
                        onSetAlerts(false)
                    } else if (!notificationsGranted) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        permissionDenied = false
                        onSetAlerts(true)
                    }
                }
            )
            SubtleDivider()
            AccessibleSwitchRow(
                title = stringResource(R.string.settings_exam_reminders),
                subtitle = stringResource(R.string.settings_exam_reminders_hint),
                checked = state.examRemindersEnabled,
                onCheckedChange = { enable ->
                    if (!enable) {
                        permissionDenied = false
                        onSetExamReminders(false)
                    } else if (!notificationsGranted) {
                        examNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        permissionDenied = false
                        onSetExamReminders(true)
                    }
                }
            )
            SubtleDivider()
            // The notification state belongs with the other settings, not on the You tab. What it
            // shows is the phone's own permission, because that is what actually decides.
            val ctx = LocalContext.current
            val notificationsOn = com.arsdportal.notifications.PushRegistration.notificationsGranted(ctx) &&
                androidx.core.app.NotificationManagerCompat.from(ctx).areNotificationsEnabled()
            CompactActionRow(
                title = stringResource(R.string.settings_notifications),
                subtitle = if (notificationsOn) {
                    "On. Tap to change this in the phone's settings."
                } else {
                    "Off. Tap to turn them on in the phone's settings."
                },
                onClick = {
                    val intent = android.content.Intent(
                        android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
                    ).apply {
                        putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { ctx.startActivity(intent) }
                }
            )
            SubtleDivider()
            AccessibleSwitchRow(
                title = stringResource(R.string.settings_record_changes),
                subtitle = stringResource(R.string.settings_record_changes_hint),
                checked = state.recordNotifications,
                onCheckedChange = { enable ->
                    if (!enable) {
                        permissionDenied = false
                        onSetRecordNotifications(false)
                    } else if (!notificationsGranted) {
                        recordNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        permissionDenied = false
                        onSetRecordNotifications(true)
                    }
                }
            )
            // Offered only once a sync has worked, so a permission is never asked for before
            // the app has anything to talk about.
            if (state.snapshot != null) {
                SubtleDivider()
                AccessibleSwitchRow(
                    title = stringResource(R.string.settings_update_alerts),
                    subtitle = stringResource(R.string.settings_update_alerts_hint),
                    checked = state.updateAlertsEnabled,
                    onCheckedChange = { enable ->
                        if (!enable) {
                            permissionDenied = false
                            onSetUpdateAlerts(false)
                        } else if (!notificationsGranted) {
                            updateAlertsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            permissionDenied = false
                            onSetUpdateAlerts(true)
                        }
                    }
                )
            }
            // Android can take the permission back at any time, not only when a switch is flipped.
            // While it is missing and any of these switches is on, the card says so, because
            // otherwise three switches read on and nothing can ever arrive.
            val anyNotificationOn = state.alertsEnabled || state.examRemindersEnabled || state.updateAlertsEnabled
            if (!notificationsGranted && anyNotificationOn) {
                Column(modifier = Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.small)) {
                    Text(
                        text = "Android did not allow notifications, so these switches cannot send anything. You can allow them in the phone's app settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    TextButton(onClick = { openAppSettings() }) {
                        Text(stringResource(R.string.settings_open_app_settings))
                    }
                }
            }
            // The sentence a reviewer left in the middle of this one ("| "both" names two switches;
            // there are four now") was shipping to students. It says the fact now, and only that.
            // It used to end "and no widget on your home screen", which was not true of the code:
            // a widget neither schedules a check nor keeps one running (ArsdSyncWorker.intervalMinutes
            // never looks at widgets), so the sentence promised a condition that does nothing.
            Text(
                text = "With both alerts off and the background check set to Off, the app never signs " +
                    "in to the portal in the background.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.small)
            )
        }

        SectionHeader("Background check")
        CleanSurfaceCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = Spacing.medium)) {
                    Text(
                        text = "Check my record",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "While the app is closed, how often the phone signs in to the portal to look for a change in your attendance, marks or exams. Every check is a sign-in.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                CompactDropdownSelector(
                    activeLabel = syncIntervalLabel(state.recordSyncMinutes),
                    options = listOf(0, 30, 60, 120, 240).map { it to syncIntervalLabel(it) },
                    selectedKey = state.recordSyncMinutes,
                    onSelect = onSetRecordSyncMinutes,
                    accessibilityLabel = "How often my record is checked in the background",
                    expanded = syncMenuOpen,
                    onExpandedChange = { syncMenuOpen = it },
                    modifier = Modifier.width(112.dp)
                )
            }
            // Off here does not mean the phone never checks: a notification switch that is on still
            // needs a check to fire, and it runs twice a day. Saying so here is what keeps "Off"
            // from reading as a promise the app does not keep.
            if (state.recordSyncMinutes <= 0 && (state.alertsEnabled || state.examRemindersEnabled)) {
                Text(
                    text = "An alert is on, so the phone still checks twice a day. This setting is " +
                        "your own clock, not the alerts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.small)
                )
            }
            Text(
                text = "Android decides when a check actually runs: it can be late, and an idle " +
                    "phone may skip one. Opening the app always checks.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.small)
            )
        }

        SectionHeader("Attendance target")
        CleanSurfaceCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = Spacing.medium)) {
                    Text(
                        text = "Minimum attendance target",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Used for shortage warnings and the what-if planner",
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

        SectionHeader("Privacy & security")
        CleanSurfaceCard {
            AccessibleSwitchRow(
                title = stringResource(R.string.settings_device_lock),
                subtitle = if (state.biometricAvailable) {
                    "Ask for your fingerprint or phone PIN before showing your record."
                } else {
                    "Set up a screen lock or fingerprint in the phone's settings to turn this on."
                },
                checked = state.biometricLock,
                enabled = state.biometricAvailable,
                // This already asks for the phone's own credential before the switch moves,
                // because the screen's caller routes it through the device-lock prompt.
                onCheckedChange = onSetBiometricLock
            )
            SubtleDivider()
            AccessibleSwitchRow(
                title = stringResource(R.string.settings_remember),
                subtitle = stringResource(R.string.settings_remember_hint),
                checked = state.rememberIdentity,
                onCheckedChange = onSetRememberIdentity
            )
        }

        SectionHeader("Sync & storage")
        CleanSurfaceCard {
            val syncTime = state.snapshot?.fetchedAt ?: 0L
            Text(
                text = formatRelativeSyncTime(syncTime),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.tight)
            )
            // The same decision Home makes, from the same function, so a fault reads identically
            // on both screens.
            val statusFacts = portalStatusFacts(
                sessionExpired = state.sessionExpired,
                isOffline = state.isOffline,
                freshness = state.freshness,
                syncError = state.syncError,
                partialWarnings = state.snapshot?.partialWarnings.orEmpty()
            )
            if (statusFacts != null) {
                Spacer(Modifier.height(Spacing.insideCard))
                Column(Modifier.padding(horizontal = Spacing.screen)) {
                    // The banner states the fact. The one button below is the one action, so a
                    // failure does not put a second, identical tap inside its own message.
                    PortalStatusBanners(
                        sessionExpired = statusFacts.sessionExpired,
                        isOffline = statusFacts.isOffline,
                        syncError = statusFacts.syncError,
                        partialWarnings = statusFacts.partialWarnings,
                        onRefresh = null,
                        onSignInAgain = onSignInAgain
                    )
                }
            }
            Spacer(Modifier.height(Spacing.insideCard))
            Button(
                onClick = onRefreshNow,
                enabled = !state.syncing && !state.sessionExpired,
                modifier = Modifier.padding(horizontal = Spacing.screen)
            ) {
                Text(
                    when {
                        state.syncing -> "Refreshing..."
                        statusFacts != null -> "Try again"
                        else -> "Refresh"
                    }
                )
            }
            Spacer(Modifier.height(Spacing.medium))
            SubtleDivider()
            CompactActionRow(
                title = stringResource(R.string.settings_clear_pages),
                // The long list was clipped at four lines on a 360 dp phone, and the part cut
                // off is the part that reassures him: what stays. The row says the short truth
                // and the confirm dialog, which has room, carries the whole list.
                subtitle = stringResource(R.string.settings_clear_pages_hint),
                onClick = { confirmClear = true }
            )
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.settings_clear_pages_confirm)) },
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
                }) { Text(stringResource(R.string.settings_clear)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.settings_cancel)) }
            }
        )
    }
}

/** How a background interval reads in the settings row. */
private fun syncIntervalLabel(minutes: Int): String = when (minutes) {
    0 -> "Off"
    30 -> "30 min"
    60 -> "1 hour"
    120 -> "2 hours"
    240 -> "4 hours"
    else -> if (minutes < 60) "$minutes min" else "${minutes / 60} hr"
}
