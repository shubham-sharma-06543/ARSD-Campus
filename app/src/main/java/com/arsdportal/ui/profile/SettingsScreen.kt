package com.arsdportal.ui.profile

import com.arsdportal.ui.components.CompactDropdownSelector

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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.arsdportal.AppUiState
import com.arsdportal.R
import com.arsdportal.data.AccentPalette
import com.arsdportal.data.ThemeMode
import com.arsdportal.data.portalStatusFacts
import com.arsdportal.ui.components.AccessibleSwitchRow
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.LabeledDropdownRow
import com.arsdportal.ui.components.PortalStatusBanners
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SettingRow
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.components.formatRelativeSyncTime
import com.arsdportal.ui.theme.BrandColours
import com.arsdportal.ui.theme.LocalEffectiveDark
import com.arsdportal.ui.theme.LocalSemanticColors
import com.arsdportal.ui.theme.LocalSemanticColors
import com.arsdportal.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToInt

/**
 * Settings, and the only way in: one row on the You tab.
 *
 * Six groups, each with one job, in the order a student reaches for them: how the app looks, what
 * it tells him, the target it measures against, when it looks in the background, what protects it,
 * and what it keeps on the phone. A setting with more than two choices is a dropdown, an on/off
 * setting is a switch, and the one row here that deletes anything sits alone in the last group.
 *
 * Every row is one stop for a reader of the screen: the label, the hint and the current value are
 * read together, and the control inside the row is the action. No row is decoration. Each one
 * either changes what the app does or states a fact the student cannot get anywhere else.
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
    onSetTextScale: (Float) -> Unit = {},
    onSetReduceMotion: (Boolean) -> Unit = {},
    onSetAccent: (AccentPalette) -> Unit = {},
    onSetAmoledBlack: (Boolean) -> Unit = {},
    onSetDynamicColour: (Boolean) -> Unit = {},
    onReadDocumentCache: suspend () -> Long = { 0L },
    onRefreshNow: () -> Unit,
    onClearPublicCache: () -> Unit,
    onSignInAgain: () -> Unit = {},
    /**
     * True on a screen wide enough for two panes: the six groups stand down the side as a way in,
     * and the rows themselves keep the one column they have always had, scrolled to the group
     * that was chosen.
     *
     * The rows are not split into six separate screens. Each group holds its own state - an open
     * dropdown, a permission launcher, a switch mid-request - and composing them one at a time
     * would either duplicate that state or lose it every time a group was left. One column that
     * scrolls keeps one copy of every row, and keeps the reading order a reader already walks.
     */
    wide: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var themeMenuOpen by rememberSaveable { mutableStateOf(false) }
    var textSizeMenuOpen by rememberSaveable { mutableStateOf(false) }
    var accentMenuOpen by rememberSaveable { mutableStateOf(false) }
    var targetMenuOpen by rememberSaveable { mutableStateOf(false) }
    var syncMenuOpen by rememberSaveable { mutableStateOf(false) }
    // One line for a refused notification permission, whichever switch asked for it.
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    // What the offline documents take. Read from the disk when the screen opens, and again after
    // a clear, so the row never quotes a size that has already changed.
    var documentBytes by remember { mutableStateOf<Long?>(null) }

    // A size the phone cannot read is a row that says nothing, not a screen that closes: this runs
    // in the composition's own coroutine, where an exception ends the app.
    LaunchedEffect(Unit) { documentBytes = runCatching { onReadDocumentCache() }.getOrNull() }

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
    val recordNotificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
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

    val columnScroll = rememberScrollState()
    // Where each group starts in the column, measured rather than guessed: the rows above a group
    // grow with the text size, so a fixed offset would land in the wrong place at a large one.
    val groupOffsets = remember { mutableStateMapOf<Int, Int>() }
    val groupTitles = listOf(
        "Appearance",
        "Notifications",
        "Attendance target",
        "Background check",
        "Privacy & security",
        "Data & storage"
    )
    val settingsColumn: @Composable () -> Unit = {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(columnScroll)
            .padding(Spacing.screen),
        verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards)
    ) {
        // ---- 1. How the app looks --------------------------------------------------------
        SectionHeader(
            "Appearance",
            modifier = Modifier.onGloballyPositioned {
                groupOffsets[0] = it.positionInParent().y.roundToInt()
            }
        )
        CleanSurfaceCard {
            // "Follow the phone" is a question only the phone can answer. The theme answers it once
            // for the whole app, so these rows read that answer instead of working it out again.
            val effectiveDark = LocalEffectiveDark.current
            // Wallpaper colours need Android 12. Below it there is no such API, so the switch is
            // not offered at all rather than offered and ignored.
            val canUseWallpaper = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            val wallpaperActive = canUseWallpaper && state.dynamicColour

            LabeledDropdownRow(
                title = "Theme",
                subtitle = "Light, dark, or follow the phone",
                activeLabel = state.themeMode.label,
                options = ThemeMode.entries.map { it to it.label },
                selectedKey = state.themeMode,
                onSelect = onSetThemeMode,
                accessibilityLabel = "Theme",
                expanded = themeMenuOpen,
                onExpandedChange = { themeMenuOpen = it }
            )
            Spacer(Modifier.height(Spacing.small))
            SubtleDivider()
            // Hidden while the wallpaper is painting the app: an accent that changes nothing on
            // screen is a control that lies about what it does.
            if (!wallpaperActive) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).padding(end = Spacing.medium)) {
                        Text(
                            text = stringResource(R.string.settings_accent),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.settings_accent_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    CompactDropdownSelector(
                        activeLabel = state.accent.label,
                        options = AccentPalette.entries.map { it to it.label },
                        selectedKey = state.accent,
                        onSelect = onSetAccent,
                        accessibilityLabel = stringResource(R.string.settings_accent),
                        expanded = accentMenuOpen,
                        onExpandedChange = { accentMenuOpen = it },
                        modifier = Modifier.width(136.dp),
                        // The swatch is the accent itself, always beside its name and never
                        // instead of it, so the choice reads the same with the colour unseen. It
                        // is the primary of the mode being drawn, not always the light one.
                        swatch = { accent ->
                            val roles = if (effectiveDark) BrandColours.dark(accent) else BrandColours.light(accent)
                            Color(roles.primary)
                        }
                    )
                }
                Spacer(Modifier.height(Spacing.small))
                SubtleDivider()
            }
            if (canUseWallpaper) {
                AccessibleSwitchRow(
                    title = stringResource(R.string.settings_wallpaper_colours),
                    subtitle = stringResource(R.string.settings_wallpaper_colours_hint),
                    checked = state.dynamicColour,
                    onCheckedChange = onSetDynamicColour
                )
                SubtleDivider()
            }
            // Only while the app is dark. In the light theme there is no black to offer, and a
            // switch that would change nothing is worse than no switch.
            if (effectiveDark) {
                AccessibleSwitchRow(
                    title = stringResource(R.string.settings_true_black),
                    subtitle = stringResource(R.string.settings_true_black_hint),
                    checked = state.amoledBlack,
                    onCheckedChange = onSetAmoledBlack
                )
                SubtleDivider()
            }
            LabeledDropdownRow(
                title = stringResource(R.string.settings_text_size),
                subtitle = stringResource(R.string.settings_text_size_hint),
                activeLabel = textScaleLabel(state.textScale),
                options = TEXT_SCALES.map { it to textScaleLabel(it) },
                selectedKey = nearestTextScale(state.textScale),
                onSelect = onSetTextScale,
                accessibilityLabel = "Text size",
                expanded = textSizeMenuOpen,
                onExpandedChange = { textSizeMenuOpen = it }
            )
            Spacer(Modifier.height(Spacing.small))
            SubtleDivider()
            AccessibleSwitchRow(
                title = stringResource(R.string.settings_high_contrast),
                subtitle = stringResource(R.string.settings_high_contrast_hint),
                checked = state.highContrast,
                onCheckedChange = onSetHighContrast
            )
            SubtleDivider()
            AccessibleSwitchRow(
                title = stringResource(R.string.settings_reduce_motion),
                subtitle = stringResource(R.string.settings_reduce_motion_hint),
                checked = state.reduceMotion,
                onCheckedChange = onSetReduceMotion
            )
            Spacer(Modifier.height(Spacing.small))
            // The whole look, in words, in one place: which mode, which accent, and whether the
            // extra layers are on. Everything above is a control; this line is the answer to
            // "so what am I looking at right now", and it needs no colour to read.
            Text(
                text = "Now showing: " + listOfNotNull(
                    when (state.themeMode) {
                        ThemeMode.SYSTEM -> "follows the phone"
                        ThemeMode.LIGHT -> "light"
                        ThemeMode.DARK -> "dark"
                    },
                    if (wallpaperActive) "wallpaper colours" else state.accent.label + " accent",
                    "true black".takeIf { effectiveDark && state.amoledBlack },
                    "high contrast".takeIf { state.highContrast }
                ).joinToString(", ") + ".",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // ---- 2. What the app tells him ---------------------------------------------------
        SectionHeader(
            "Notifications",
            modifier = Modifier.onGloballyPositioned {
                groupOffsets[1] = it.positionInParent().y.roundToInt()
            }
        )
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
            // Offered only once a sync has worked, so a permission is never asked for before the
            // app has anything to talk about.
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
            // The phone's own switch is the one that decides, so the row that says whether
            // notifications can arrive at all sits under the four that depend on it.
            val notificationsOn =
                com.arsdportal.notifications.PushRegistration.notificationsGranted(context) &&
                    androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
            SubtleDivider()
            CompactActionRow(
                title = stringResource(R.string.settings_notifications),
                subtitle = if (notificationsOn) {
                    "On. Tap to change this in the phone's settings."
                } else {
                    "Off. Tap to turn them on in the phone's settings."
                },
                onClick = {
                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { context.startActivity(intent) }
                }
            )
            // Android can take the permission back at any time, not only when a switch is flipped.
            // While it is missing and any of these switches is on, the card says so, because
            // otherwise four switches read on and nothing can ever arrive.
            val anyNotificationOn =
                state.alertsEnabled || state.examRemindersEnabled || state.updateAlertsEnabled ||
                    state.recordNotifications
            if (!notificationsGranted && anyNotificationOn) {
                Column(modifier = Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.small)) {
                    Text(
                        text = stringResource(R.string.settings_notifications_blocked),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    TextButton(onClick = { openAppSettings() }) {
                        Text(stringResource(R.string.settings_open_app_settings))
                    }
                }
            }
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

        // ---- 3. The number the app measures against --------------------------------------
        SectionHeader(
            "Attendance target",
            modifier = Modifier.onGloballyPositioned {
                groupOffsets[2] = it.positionInParent().y.roundToInt()
            }
        )
        CleanSurfaceCard {
            LabeledDropdownRow(
                title = "Minimum attendance target",
                subtitle = "Used for shortage warnings and the what-if planner",
                activeLabel = "${state.targetAttendancePercent}%",
                options = listOf(67, 75, 85).map { it to "$it%" },
                selectedKey = state.targetAttendancePercent,
                onSelect = onSetTargetPercent,
                accessibilityLabel = "Minimum attendance target",
                expanded = targetMenuOpen,
                onExpandedChange = { targetMenuOpen = it }
            )
        }

        // ---- 4. When it looks in the background ------------------------------------------
        SectionHeader(
            "Background check",
            modifier = Modifier.onGloballyPositioned {
                groupOffsets[3] = it.positionInParent().y.roundToInt()
            }
        )
        CleanSurfaceCard {
            LabeledDropdownRow(
                title = "Check my record",
                subtitle = "While the app is closed, how often the phone signs in to the portal to look for a change in your attendance, marks or exams. Every check is a sign-in.",
                activeLabel = syncIntervalLabel(state.recordSyncMinutes),
                options = listOf(0, 30, 60, 120, 240).map { it to syncIntervalLabel(it) },
                selectedKey = state.recordSyncMinutes,
                onSelect = onSetRecordSyncMinutes,
                accessibilityLabel = "How often my record is checked in the background",
                expanded = syncMenuOpen,
                onExpandedChange = { syncMenuOpen = it }
            )
            // Off here does not mean the phone never checks: a notification switch that is on still
            // needs a check to fire, and it runs twice a day. Saying so here is what keeps "Off"
            // from reading as a promise the app does not keep.
            if (state.recordSyncMinutes <= 0 && (state.alertsEnabled || state.examRemindersEnabled)) {
                Text(
                    text = "An alert is on, so the phone still checks twice a day. This setting is " +
                        "your own schedule, not the alerts.",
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

        // ---- 5. What protects it ---------------------------------------------------------
        SectionHeader(
            "Privacy & security",
            modifier = Modifier.onGloballyPositioned {
                groupOffsets[4] = it.positionInParent().y.roundToInt()
            }
        )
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

        // ---- 6. What it keeps on the phone, and the one way to empty it -------------------
        SectionHeader(
            "Data & storage",
            modifier = Modifier.onGloballyPositioned {
                groupOffsets[5] = it.positionInParent().y.roundToInt()
            }
        )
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
            // The size is the one fact that turns "clear the cache" from a guess into a decision,
            // so the row that clears it carries the figure rather than a separate row saying it.
            CompactActionRow(
                title = stringResource(R.string.settings_clear_pages),
                subtitle = documentBytes?.let { bytes ->
                    if (bytes > 0L) {
                        "Frees ${formatBytes(bytes)}. Removes the saved college pages and the documents kept for offline reading."
                    } else {
                        "Removes the saved college pages. No documents are stored right now."
                    }
                } ?: stringResource(R.string.settings_clear_pages_hint),
                showsChevron = false,
                titleColor = MaterialTheme.colorScheme.error,
                onClick = { confirmClear = true }
            )
        }
    }
    }
    // Two panes: the six groups as a way in on the left, the rows on the right. The rows are the
    // same composable either way - one column, composed once - so nothing is on screen twice and
    // the reading order is the order the groups are written in.
    if (wide) {
        Row(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .width(248.dp)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
            ) {
                groupTitles.forEachIndexed { index, title ->
                    CompactActionRow(
                        title = title,
                        showsChevron = false,
                        onClick = {
                            // The group is scrolled to rather than swapped in, so the rows it
                            // holds are the same rows, still in the same column.
                            val target = groupOffsets[index] ?: 0
                            scope.launch { columnScroll.animateScrollTo(target) }
                        }
                    )
                }
            }
            Box(
                Modifier
                    .fillMaxHeight()
                    .width(1.dp)
                    .background(LocalSemanticColors.current.hairline)
            )
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                settingsColumn()
            }
        }
    } else {
        settingsColumn()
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
                    // The figure on the row is now wrong, so it is read again rather than left
                    // saying what used to be there.
                    scope.launch { documentBytes = runCatching { onReadDocumentCache() }.getOrNull() }
                }) { Text(stringResource(R.string.settings_clear)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(R.string.settings_cancel))
                }
            }
        )
    }
}

/** The three sizes the app's own text setting offers, smallest first. */
private val TEXT_SCALES = listOf(1f, 1.15f, 1.3f)

/** The nearest offered size, so a stored value that is a hair off still shows its own name. */
private fun nearestTextScale(scale: Float): Float =
    TEXT_SCALES.minByOrNull { abs(it - scale) } ?: 1f

/** How a text size reads in the settings row. */
private fun textScaleLabel(scale: Float): String = when (nearestTextScale(scale)) {
    1.3f -> "Largest"
    1.15f -> "Large"
    else -> "Default"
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

/** A size a person can act on: megabytes with one decimal, or kilobytes when it is small. */
private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "${(bytes / 1024L).coerceAtLeast(1L)} KB"
    else -> "$bytes bytes"
}
