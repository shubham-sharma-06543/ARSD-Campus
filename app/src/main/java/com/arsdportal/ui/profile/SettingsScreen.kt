package com.arsdportal.ui.profile

import com.arsdportal.ui.theme.ArsdIcons

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.arsdportal.AppUiState
import com.arsdportal.BuildConfig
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
import com.arsdportal.ui.theme.ThemeModeRow
import com.arsdportal.ui.theme.ThemeSwatchRow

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
    onSetThemeFamily: (com.arsdportal.data.ThemeFamily) -> Unit = {},
    onOpenThemeGallery: () -> Unit = {},
    onSetHighContrast: (Boolean) -> Unit,
    onSetBiometricLock: (Boolean) -> Unit,
    onSetAlerts: (Boolean) -> Unit,
    onSetExamReminders: (Boolean) -> Unit,
    onSetTargetPercent: (Int) -> Unit,
    onSetRememberIdentity: (Boolean) -> Unit,
    onSetUpdateAlerts: (Boolean) -> Unit = {},
    onSetUpdateOpenItself: (Boolean) -> Unit = {},
    onSetUpdateWifiOnly: (Boolean) -> Unit = {},
    onSetRecordSyncMinutes: (Int) -> Unit = {},
    onSetRecordNotifications: (Boolean) -> Unit = {},
    onRefreshNow: () -> Unit,
    onClearPublicCache: () -> Unit,
    onSignInAgain: () -> Unit = {}
) {
    val context = LocalContext.current
    var targetMenuOpen by rememberSaveable { mutableStateOf(false) }
    var syncMenuOpen by rememberSaveable { mutableStateOf(false) }
    // One line for a refused notification permission, whichever switch asked for it.
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }

    var notificationsGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var notificationsOn by remember {
        mutableStateOf(
            com.arsdportal.notifications.PushRegistration.notificationsGranted(context) &&
                androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
        )
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                notificationsOn = com.arsdportal.notifications.PushRegistration.notificationsGranted(context) &&
                    androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
                if (notificationsGranted) permissionDenied = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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
        val notifIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else null
        val detailsIntent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
        val launched = notifIntent != null && runCatching { context.startActivity(notifIntent) }.isSuccess
        if (!launched) {
            runCatching { context.startActivity(detailsIntent) }
        }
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
            CompactActionRow(
                title = "Theme gallery",
                subtitle = "${state.themeFamily.label}. ${state.themeFamily.meaning}",
                icon = ArsdIcons.Palette,
                trailingText = state.themeFamily.label,
                onClick = onOpenThemeGallery
            )
            SubtleDivider()
            Column(
                Modifier.padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Every theme",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                ThemeSwatchRow(
                    currentFamily = state.themeFamily,
                    onSelectFamily = onSetThemeFamily
                )
            }
            SubtleDivider()
            Column(
                Modifier.padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Light or dark",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                ThemeModeRow(
                    themeMode = state.themeMode,
                    onSelectThemeMode = onSetThemeMode
                )
            }
            SubtleDivider()
            AccessibleSwitchRow(
                title = "High contrast",
                subtitle = "Stronger text contrast and border outlines.",
                checked = state.highContrast,
                onCheckedChange = onSetHighContrast
            )
        }

        SectionHeader("Notifications")
        CleanSurfaceCard {
            AccessibleSwitchRow(
                title = "Attendance shortage & summary alerts",
                subtitle = "A warning when a subject drops below your target, and a weekly summary.",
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
                title = "Exam reminders",
                subtitle = "A reminder a day and a half before an exam the app found for your papers.",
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
            CompactActionRow(
                title = "Notifications",
                subtitle = if (notificationsOn) {
                    "On. Tap to change this in the phone's settings."
                } else {
                    "Off. Tap to turn them on in the phone's settings."
                },
                icon = ArsdIcons.NotificationsActive,
                onClick = { openAppSettings() }
            )
            SubtleDivider()
            AccessibleSwitchRow(
                title = "Changes to my record",
                subtitle = "One quiet note when a check finds a change in your attendance, marks or exams. Never for a check that found nothing.",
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
                    title = "Update alerts",
                    subtitle = "A notification when a newer version of the app is ready. Nothing is asked of you until you turn this on.",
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
            // A whole update is about thirteen megabytes, which is real money on a student's data
            // pack, so waiting for Wi-Fi is a choice they can make once here.
            SubtleDivider()
            AccessibleSwitchRow(
                title = com.arsdportal.data.UpdateCopy.WIFI_ONLY_TITLE,
                subtitle = com.arsdportal.data.UpdateCopy.WIFI_ONLY_SUBTITLE,
                checked = state.updateWifiOnly,
                onCheckedChange = onSetUpdateWifiOnly
            )
            // After an update the app can come back on its own, which Android 14 and later allow
            // only once the student turns it on. The row is here so it can be found any time.
            SubtleDivider()
            AccessibleSwitchRow(
                title = com.arsdportal.data.UpdateCopy.OPEN_ITSELF_TITLE,
                subtitle = if (!com.arsdportal.data.UpdateInstall.hasOpenItselfSetting()) {
                    com.arsdportal.data.UpdateCopy.OPEN_ITSELF_SETTINGS_MISSING
                } else {
                    com.arsdportal.data.UpdateCopy.OPEN_ITSELF_SUBTITLE
                },
                checked = state.updateOpenItself,
                onCheckedChange = onSetUpdateOpenItself
            )
            // Android can take the permission back at any time, not only when a switch is flipped.
            // While it is missing and any of these switches is on, the card says so, because
            // otherwise three switches read on and nothing can ever arrive.
            val anyNotificationOn = state.alertsEnabled || state.examRemindersEnabled ||
                state.updateAlertsEnabled || state.recordNotifications
            if (permissionDenied || (!notificationsOn && anyNotificationOn)) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text(
                        text = "Android did not allow notifications, so these switches cannot send anything. You can allow them in your phone settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                    TextButton(
                        onClick = { openAppSettings() },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Open app settings")
                    }
                }
            }
            Text(
                text = "With notifications off, the background check below off and no widget on your home screen, the app does not sign in to the portal in the background.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        PermissionsSection()

        SectionHeader("Background check")
        CleanSurfaceCard {
            SettingsDropdownRow(
                title = "Check my record",
                subtitle = "While the app is closed, how often the phone signs in to look for changes in attendance, marks, or exams.",
                selector = { widthModifier ->
                    CompactDropdownSelector(
                        activeLabel = syncIntervalLabel(state.recordSyncMinutes),
                        options = listOf(0, 30, 60, 120, 240).map { it to syncIntervalLabel(it) },
                        selectedKey = state.recordSyncMinutes,
                        onSelect = onSetRecordSyncMinutes,
                        accessibilityLabel = "How often my record is checked in the background",
                        expanded = syncMenuOpen,
                        onExpandedChange = { syncMenuOpen = it },
                        modifier = widthModifier
                    )
                },
                compactWidth = 120.dp
            )
            // Off here does not mean the phone never checks: a notification switch that is on
            // still needs a check to fire, and it runs twice a day. Saying so here is what keeps
            // "Off" from reading as a promise the app does not keep.
            if (state.recordSyncMinutes <= 0 && (state.alertsEnabled || state.examRemindersEnabled || state.recordNotifications)) {
                Text(
                    text = "An alert switch above is on, so the phone still checks twice a day. This setting is about your own clock, not about turning the alerts off.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
            Text(
                text = "Android decides when a background check actually runs. Opening the app always checks when needed.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        SectionHeader("Attendance target")
        CleanSurfaceCard {
            SettingsDropdownRow(
                title = "Minimum attendance target",
                subtitle = "Used for shortage warnings and the attendance calculator",
                selector = { widthModifier ->
                    CompactDropdownSelector(
                        activeLabel = "${state.targetAttendancePercent}%",
                        options = listOf(67, 75, 85).map { it to "$it%" },
                        selectedKey = state.targetAttendancePercent,
                        onSelect = onSetTargetPercent,
                        accessibilityLabel = "Minimum attendance target",
                        expanded = targetMenuOpen,
                        onExpandedChange = { targetMenuOpen = it },
                        modifier = widthModifier
                    )
                },
                compactWidth = 112.dp
            )
        }

        SectionHeader("Privacy & security")
        CleanSurfaceCard {
            AccessibleSwitchRow(
                title = "Device lock",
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
                title = "Remember roll number & name",
                subtitle = "Fills them in on the sign-in screen. Your password is never kept.",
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
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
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
                Spacer(Modifier.height(8.dp))
                Column(Modifier.padding(horizontal = 16.dp)) {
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
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onRefreshNow,
                enabled = !state.syncing && !state.sessionExpired,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .heightIn(min = 48.dp)
            ) {
                Text(
                    when {
                        state.syncing -> "Syncing..."
                        statusFacts != null -> "Try again"
                        else -> "Sync now"
                    }
                )
            }
            Spacer(Modifier.height(10.dp))
            SubtleDivider()
            CompactActionRow(
                title = "Clear saved college pages & downloads",
                // The long list was clipped at four lines on a 360 dp phone, and the part cut
                // off is the part that reassures him: what stays. The row says the short truth
                // and the confirm dialog, which has room, carries the whole list.
                subtitle = "Removes saved college pages and downloaded documents.",
                icon = ArsdIcons.DeleteSweep,
                onClick = { confirmClear = true }
            )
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
                TextButton(
                    onClick = {
                        confirmClear = false
                        onClearPublicCache()
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Clear") }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmClear = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsDropdownRow(
    title: String,
    subtitle: String,
    compactWidth: androidx.compose.ui.unit.Dp,
    selector: @Composable (Modifier) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val stacked = LocalDensity.current.fontScale >= 1.4f || maxWidth < 330.dp
        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                selector(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                selector(Modifier.width(compactWidth))
            }
        }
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

