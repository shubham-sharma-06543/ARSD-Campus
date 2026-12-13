package com.arsdportal.ui.profile

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.arsdportal.AppUiState
import com.arsdportal.BuildConfig
import com.arsdportal.R
import com.arsdportal.data.AcademicCalendarItem
import com.arsdportal.data.AppUpdater
import com.arsdportal.data.CollegeSocietyItem
import com.arsdportal.data.CollegeWebsiteClient
import com.arsdportal.data.DepartmentInfo
import com.arsdportal.data.DocumentKind
import com.arsdportal.data.HelpDeskContact
import com.arsdportal.data.InAppDocument
import com.arsdportal.data.LegalContent
import com.arsdportal.data.PortalClient
import com.arsdportal.data.PortalLink
import com.arsdportal.data.ScholarshipInfo
import com.arsdportal.data.ThemeMode
import com.arsdportal.ui.components.AccessibleSwitchRow
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.StatusBanner
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.components.formatPercent
import com.arsdportal.ui.components.formatRelativeSyncTime
import com.arsdportal.ui.theme.LocalSemanticColors
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@Composable
fun ProfileScreen(
    state: AppUiState,
    onOpenSettings: () -> Unit,
    onOpenCampusLinks: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenHelpDesk: () -> Unit,
    onOpenScholarships: () -> Unit,
    onOpenStudentGuide: () -> Unit,
    onOpenAbout: () -> Unit,
    onExportPdf: suspend () -> File?,
    onSignOut: () -> Unit,
    onMessage: (String) -> Unit,
    onOpenSocieties: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onSignInAgain: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {}
) {
    val snap = state.snapshot
    val p = snap?.profile
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var exporting by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }
    var showAllRecord by rememberSaveable { mutableStateOf(false) }

    PullRefreshHost(
        isRefreshing = state.syncing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (state.syncing) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            }
            if (state.sessionExpired) {
                item {
                    StatusBanner(
                        message = "Session expired — cached profile shown",
                        isError = true,
                        actionLabel = "Sign in",
                        onAction = onSignInAgain
                    )
                }
            } else if (state.isOffline) {
                item {
                    StatusBanner(
                        message = "You are offline — cached profile shown",
                        isError = false
                    )
                }
            }
            if (p != null) {
                // Compact student ID header card
                item {
                    val initials = p.name.trim()
                        .split(Regex("\\s+"))
                        .take(2)
                        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                        .joinToString("")
                        .ifBlank { "AR" }
                    CleanSurfaceCard(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                        modifier = Modifier.semantics(mergeDescendants = true) {}
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .clearAndSetSemantics { },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "ATMA RAM SANATAN DHARMA COLLEGE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = p.name.ifBlank { "ARSD Student" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val sub = listOfNotNull(
                                    p.collegeRoll.takeIf { it.isNotBlank() },
                                    p.courseName.takeIf { it.isNotBlank() },
                                    p.semester.takeIf { it.isNotBlank() }?.let { "Sem $it" }
                                ).joinToString(" · ")
                                if (sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (snap.overallHeld > 0) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surface
                                ) {
                                    Text(
                                        text = formatPercent(snap.overallPercentExact),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    val fields = remember(p) {
                        listOf(
                            "College roll number" to p.collegeRoll,
                            "Exam roll number" to p.examRoll,
                            "Course" to p.courseName,
                            "Date of birth" to p.dateOfBirth,
                            "College email" to p.collegeEmail,
                            "Part & semester" to listOfNotNull(
                                p.part.takeIf { it.isNotBlank() }?.let { "Part $it" },
                                p.semester.takeIf { it.isNotBlank() }?.let { "Semester $it" }
                            ).joinToString(", "),
                            "Enrolment number" to p.enrolment,
                            "Category" to p.category,
                            "Father's name" to p.fathersName,
                            "Email" to p.email,
                            "Mobile" to p.mobile,
                            "Address" to p.address
                        ).filter { it.second.isNotBlank() }
                    }
                    if (fields.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionHeader("Student record (tap to copy)")
                            if (fields.size > 4) {
                                TextButton(
                                    onClick = { showAllRecord = !showAllRecord },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(if (showAllRecord) "Show less" else "All (${fields.size})")
                                }
                            }
                        }
                        CleanSurfaceCard(modifier = Modifier.animateContentSize()) {
                            val visibleFields = if (showAllRecord || fields.size <= 4) fields else fields.take(4)
                            visibleFields.forEachIndexed { idx, (label, value) ->
                                if (idx > 0) SubtleDivider()
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable(onClickLabel = "Copy $label") {
                                            clipboard.setText(AnnotatedString(value))
                                            onMessage("Copied $label")
                                        }
                                        .padding(vertical = if (idx == 0) 0.dp else 8.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = value,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

        item {
            SectionHeader("Student support & campus resources")
            CleanSurfaceCard {
                CompactActionRow(
                    title = "Academic calendar & holiday list",
                    subtitle = "2026-27 calendar of events, semester & holiday PDFs",
                    icon = Icons.Filled.DateRange,
                    onClick = onOpenCalendar
                )
                SubtleDivider()
                CompactActionRow(
                    title = "Campus services & portal forms",
                    subtitle = "Departments, library, fee payment, results & grievances",
                    painter = painterResource(R.drawable.ic_account_balance),
                    onClick = onOpenCampusLinks
                )
                SubtleDivider()
                CompactActionRow(
                    title = "College help desk & office contacts",
                    subtitle = "Live stream assistants, Principal office & email",
                    icon = Icons.Filled.Call,
                    onClick = onOpenHelpDesk
                )
                SubtleDivider()
                CompactActionRow(
                    title = "Scholarships & awards",
                    subtitle = "ARSD prizes, NSP & E-District portals",
                    painter = painterResource(R.drawable.ic_school),
                    onClick = onOpenScholarships
                )
                SubtleDivider()
                CompactActionRow(
                    title = "Student societies & clubs",
                    subtitle = "Directory of official ARSD societies",
                    painter = painterResource(R.drawable.ic_groups),
                    onClick = onOpenSocieties
                )
                SubtleDivider()
                CompactActionRow(
                    title = "Student guide & DU rules",
                    subtitle = "67% attendance, NEP electives, library, admit cards",
                    painter = painterResource(R.drawable.ic_menu_book),
                    onClick = onOpenStudentGuide
                )
            }
        }

        item {
            SectionHeader("App & account")
            CleanSurfaceCard {
                CompactActionRow(
                    title = "Settings",
                    subtitle = "Theme, biometric lock, attendance alerts, sync",
                    icon = Icons.Filled.Settings,
                    onClick = onOpenSettings
                )
                SubtleDivider()
                CompactActionRow(
                    title = if (exporting) "Exporting PDF..." else "Export attendance & marks PDF",
                    subtitle = "Generate an offline academic summary",
                    icon = Icons.Filled.Share,
                    onClick = {
                        if (exporting) return@CompactActionRow
                        scope.launch {
                            exporting = true
                            val file = onExportPdf()
                            exporting = false
                            if (file == null) {
                                onMessage("No synced record available to export.")
                            } else {
                                runCatching {
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/pdf"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(send, "Share academic summary"))
                                }.onFailure {
                                    onMessage("Could not share exported PDF.")
                                }
                            }
                        }
                    }
                )
                SubtleDivider()
                val avail = state.updateState.available
                CompactActionRow(
                    title = if (avail != null) "A new version is ready" else "Check for updates",
                    subtitle = when {
                        state.updateState.checking -> "Checking for a new version."
                        avail != null -> "Tap to see what changed and install it."
                        !state.updateState.error.isNullOrBlank() -> state.updateState.error
                        state.updateState.upToDate -> "You are on the newest version."
                        else -> "Ask whether a newer version is available."
                    },
                    icon = Icons.Filled.Refresh,
                    onClick = {
                        if (avail != null) onOpenUpdateDialog() else onCheckForUpdates()
                    }
                )
                SubtleDivider()
                CompactActionRow(
                    title = "About, Privacy Policy & Terms",
                    subtitle = "Developer statement, privacy, terms & disclaimer",
                    painter = painterResource(R.drawable.ic_description),
                    onClick = onOpenAbout
                )
            }
        }

        item {
            OutlinedButton(
                onClick = { confirmLogout = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text("Log out")
            }
        }
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Log out of ARSD Campus?") },
            text = { Text("This clears your saved credentials, portal session, cached attendance, marks, and timetable from this device.") },
            confirmButton = {
                TextButton(onClick = { confirmLogout = false; onSignOut() }) {
                    Text("Log out", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: AppUiState,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetHighContrast: (Boolean) -> Unit,
    onSetBiometricLock: (Boolean) -> Unit,
    onSetAlerts: (Boolean) -> Unit,
    onSetTargetPercent: (Int) -> Unit,
    onRefreshNow: () -> Unit,
    onClearPublicCache: () -> Unit,
    onOpenAbout: () -> Unit = {},
    onSignInAgain: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {}
) {
    val context = LocalContext.current
    var permissionDeniedNote by remember { mutableStateOf(false) }
    var themeMenuOpen by remember { mutableStateOf(false) }
    var targetMenuOpen by remember { mutableStateOf(false) }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onSetAlerts(granted)
        permissionDeniedNote = !granted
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
                Column(Modifier.weight(1f)) {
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
                Box {
                    OutlinedButton(
                        onClick = { themeMenuOpen = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(state.themeMode.label)
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = themeMenuOpen,
                        onDismissRequest = { themeMenuOpen = false }
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = mode.label,
                                        fontWeight = if (state.themeMode == mode) FontWeight.Bold else FontWeight.Normal,
                                        color = if (state.themeMode == mode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    onSetThemeMode(mode)
                                    themeMenuOpen = false
                                }
                            )
                        }
                    }
                }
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
                title = "Attendance shortage alerts",
                subtitle = "Notify only when a subject newly falls below your target.",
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
            if (permissionDeniedNote) {
                Text(
                    text = "Notification permission was denied. Enable notifications in Android App Settings to receive shortage alerts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
            SubtleDivider()
            CompactActionRow(
                title = "Clear cached notices & offline docs",
                subtitle = "Removes downloaded PDFs and public caches",
                onClick = onClearPublicCache
            )
        }

        SectionHeader("Attendance planner")
        CleanSurfaceCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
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
                Box {
                    OutlinedButton(
                        onClick = { targetMenuOpen = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("${state.targetAttendancePercent}%")
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = targetMenuOpen,
                        onDismissRequest = { targetMenuOpen = false }
                    ) {
                        listOf(67, 75, 85).forEach { pct ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "$pct%",
                                        fontWeight = if (state.targetAttendancePercent == pct) FontWeight.Bold else FontWeight.Normal,
                                        color = if (state.targetAttendancePercent == pct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    onSetTargetPercent(pct)
                                    targetMenuOpen = false
                                }
                            )
                        }
                    }
                }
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
            if (state.sessionExpired) {
                Spacer(Modifier.height(6.dp))
                StatusBanner(
                    message = "Portal session expired — sign in again to sync",
                    isError = true,
                    actionLabel = "Sign in",
                    onAction = onSignInAgain
                )
            } else if (state.isOffline) {
                Spacer(Modifier.height(6.dp))
                StatusBanner(message = "You are offline", isError = false)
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
                        text = entry.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.semantics { heading() }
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
        SectionHeader("App updates")
        CleanSurfaceCard {
            val u = state.updateState
            val sem = LocalSemanticColors.current
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "ARSD Campus",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    // One short sentence, so the answer to "am I up to date" is heard at once.
                    val updateSentence = when {
                        u.checking -> "Checking for a new version."
                        u.downloading -> "Downloading the new version."
                        u.available != null -> "A new version is ready to install."
                        !u.error.isNullOrBlank() -> u.error
                        u.upToDate -> "You are on the newest version."
                        else -> "Check for a new version any time."
                    }
                    Text(
                        text = updateSentence,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (u.available != null) sem.success else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (!u.error.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                StatusBanner(message = u.error, isError = true)
            }
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = { if (u.available != null) onOpenUpdateDialog() else onCheckForUpdates() },
                    enabled = !u.checking
                ) {
                    if (u.checking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        when {
                            u.checking -> "Checking"
                            u.available != null -> "Update"
                            else -> "Check for updates"
                        }
                    )
                }
            }
        }

        SectionHeader("About & legal")
        CleanSurfaceCard {
            CompactActionRow(
                title = "About Us, Privacy Policy & Terms",
                subtitle = "Read full developer statement, privacy & disclaimer",
                painter = painterResource(R.drawable.ic_description),
                onClick = onOpenAbout
            )
        }

        Text(
            text = "ARSD Campus v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · Developed by Shubham Sharma · Independent Student Project",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

private data class OfficialLink(
    val title: String,
    val detail: String,
    val url: String,
    val inAppArticle: Boolean = false,
    val authenticatedPortal: Boolean = false
)

private val nativePortalPaths = setOf(
    "home.aspx",
    "std_basic_details.aspx",
    "attendance_report_monthly.aspx",
    "submit_confirmation_of_ia_marks.aspx",
    "ct_assi_ca_marks_details.aspx",
    "paperdetails.aspx",
    "check_student_faculty_details.aspx",
    "mentor_details.aspx",
    "std_tentative_exam_form_new.aspx",
    "update_mandatory_basic_details.aspx",
    "change_password.aspx"
)

private val libraryAndStudyLinks = listOf(
    OfficialLink("College Library", "Library department, timings & services", CollegeWebsiteClient.LIBRARY_URL, inAppArticle = true),
    OfficialLink("Library Infrastructure & E-Resources", "Digital resources, DELNET & N-LIST", CollegeWebsiteClient.LIBRARY_FACILITIES_URL, inAppArticle = true),
    OfficialLink("DU CRL E-Resources", "Subscribed academic databases (opens in app)", CollegeWebsiteClient.DU_E_RESOURCES_URL),
    OfficialLink("ARSD Previous Question Papers", "Course & semester papers archive (opens in app)", CollegeWebsiteClient.QUESTION_PAPERS_URL),
    OfficialLink("DU Official Question Bank", "University of Delhi PYQ search (opens in app)", CollegeWebsiteClient.DU_QBANK_URL),
    OfficialLink("Prospectus (2026-27)", "Official PDF prospectus", "https://arsdcollege.ac.in/pdf/ARSDC%20Prospectus%202026-27-1.pdf"),
    OfficialLink("Student Handbook", "Official PDF handbook (~66 MB)", "https://arsdcollege.ac.in/pdf/Student%20Handbook%202024-25.pdf")
)

private val portalAndExamLinks = listOf(
    OfficialLink("Online Fee Payment", "Pay college fees inside the app", CollegeWebsiteClient.ARSD_FEE_PAYMENT_URL),
    OfficialLink("DU Official Results", "Check semester statement of marks", CollegeWebsiteClient.DU_RESULTS_URL),
    OfficialLink("DU Samarth Student Portal", "Admit cards, exam forms & marksheets", CollegeWebsiteClient.DU_SAMARTH_URL),
    OfficialLink("DU Revaluation Portal", "Apply for re-evaluation or rechecking", CollegeWebsiteClient.DU_REVALUATION_URL),
    OfficialLink("Update Basic Details", "Edit portal contact/basic details", "https://arsdcollege.in/Internet/Student/Update_Mandatory_Basic_Details.aspx", authenticatedPortal = true),
    OfficialLink("Change Portal Password", "Update your student portal password", "https://arsdcollege.in/Internet/Student/Change_Password.aspx", authenticatedPortal = true)
)

private val supportAndGrievanceLinks = listOf(
    OfficialLink("Principal ARSD Internship Scheme", "Student internship scheme details", CollegeWebsiteClient.INTERNSHIP_URL, inAppArticle = true),
    OfficialLink("Grievance Redressal", "Official student grievance mechanism", CollegeWebsiteClient.GRIEVANCE_URL, inAppArticle = true),
    OfficialLink("Public Grievances Officer", "Nodal officer & contact details", CollegeWebsiteClient.NODAL_OFFICER_URL, inAppArticle = true),
    OfficialLink("Anti-Ragging Committee", "ARSD anti-ragging helplines & committee", CollegeWebsiteClient.ANTI_RAGGING_URL, inAppArticle = true),
    OfficialLink("Internal Complaints Committee", "ICC committee & support", CollegeWebsiteClient.ICC_URL, inAppArticle = true),
    OfficialLink("SC/ST/OBC Cell", "Student welfare & grievance cell", CollegeWebsiteClient.SC_ST_OBC_URL, inAppArticle = true),
    OfficialLink("IA Monitoring Committee", "Internal assessment monitoring details", CollegeWebsiteClient.IA_MONITORING_URL, inAppArticle = true)
)

@Composable
fun CampusLinksScreen(
    portalLinks: List<PortalLink>,
    departments: List<DepartmentInfo> = emptyList(),
    departmentsLoading: Boolean = false,
    departmentsFetched: Boolean = false,
    onRefreshDepartments: () -> Unit = {},
    onOpenDocument: (InAppDocument) -> Unit,
    onOpenWebPortal: (String, String, Boolean) -> Unit = { _, _, _ -> },
    studentCourse: String = ""
) {
    val nonNativePortalLinks = remember(portalLinks) {
        portalLinks.filter { link ->
            val file = link.path.substringAfterLast('/').substringBefore('?').lowercase(Locale.US)
            file !in nativePortalPaths
        }
    }
    var serviceQuery by rememberSaveable { mutableStateOf("") }
    var selectedSection by rememberSaveable { mutableStateOf("ALL") }
    var sectionMenuOpen by remember { mutableStateOf(false) }

    val sectionOptions = remember(nonNativePortalLinks.isNotEmpty()) {
        buildList {
            add("ALL" to "All services")
            add("FORMS" to "Forms, fees & results")
            add("LIBRARY" to "Library & handbooks")
            add("SUPPORT" to "Support & grievances")
            add("DEPTS" to "Academic departments")
            if (nonNativePortalLinks.isNotEmpty()) add("PORTAL" to "Additional portal pages")
        }
    }
    val activeSectionLabel = sectionOptions.firstOrNull { it.first == selectedSection }?.second ?: "All services"
    val q = serviceQuery.trim()
    val filteredForms = remember(q) {
        if (q.isEmpty()) portalAndExamLinks else portalAndExamLinks.filter {
            it.title.contains(q, true) || it.detail.contains(q, true)
        }
    }
    val filteredLib = remember(q) {
        if (q.isEmpty()) libraryAndStudyLinks else libraryAndStudyLinks.filter {
            it.title.contains(q, true) || it.detail.contains(q, true)
        }
    }
    val filteredSupport = remember(q) {
        if (q.isEmpty()) supportAndGrievanceLinks else supportAndGrievanceLinks.filter {
            it.title.contains(q, true) || it.detail.contains(q, true)
        }
    }
    val courseTokens = remember(studentCourse) {
        CollegeWebsiteClient.normalizeCourseText(studentCourse)
            .split(' ').filter { it.length >= 4 && it !in setOf("hons", "prog", "course") }.toSet()
    }
    val filteredDepts = remember(departments, q, courseTokens) {
        val base = if (q.isEmpty()) departments else departments.filter { it.name.contains(q, true) }
        if (courseTokens.isEmpty()) base else base.sortedByDescending { d ->
            val norm = CollegeWebsiteClient.normalizeCourseText(d.name)
            courseTokens.count { norm.contains(it) }
        }
    }
    val filteredPortal = remember(nonNativePortalLinks, q) {
        if (q.isEmpty()) nonNativePortalLinks else nonNativePortalLinks.filter { it.title.contains(q, true) }
    }

    fun openLink(link: OfficialLink) {
        when {
            link.url.endsWith(".pdf", ignoreCase = true) -> onOpenDocument(
                InAppDocument(
                    title = link.title,
                    url = link.url,
                    sourceLabel = "arsdcollege.ac.in",
                    kind = DocumentKind.PDF
                )
            )
            link.inAppArticle -> onOpenDocument(
                InAppDocument(
                    title = link.title,
                    url = link.url,
                    sourceLabel = "arsdcollege.ac.in",
                    kind = DocumentKind.ARTICLE
                )
            )
            else -> onOpenWebPortal(link.title, link.url, link.authenticatedPortal)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            OutlinedTextField(
                value = serviceQuery,
                onValueChange = { serviceQuery = it },
                placeholder = { Text("Search forms, library, or departments") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = if (serviceQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { serviceQuery = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Clear services search")
                        }
                    }
                } else null,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Box {
                OutlinedButton(
                    onClick = { sectionMenuOpen = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("Category: $activeSectionLabel")
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                }
                DropdownMenu(
                    expanded = sectionMenuOpen,
                    onDismissRequest = { sectionMenuOpen = false }
                ) {
                    sectionOptions.forEach { (key, label) ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = label,
                                    fontWeight = if (selectedSection == key) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selectedSection == key) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            onClick = { selectedSection = key; sectionMenuOpen = false }
                        )
                    }
                }
            }
        }

        if ((selectedSection == "ALL" || selectedSection == "FORMS") && filteredForms.isNotEmpty()) {
            item { SectionHeader("Forms, fees & results (in-app)") }
            itemsIndexed(filteredForms, key = { idx, it -> "pe_${idx}_${it.url}" }) { _, link ->
                CleanSurfaceCard {
                    CompactActionRow(
                        title = link.title,
                        subtitle = link.detail,
                        painter = painterResource(R.drawable.ic_account_balance),
                        onClick = { openLink(link) }
                    )
                }
            }
        }

        if ((selectedSection == "ALL" || selectedSection == "LIBRARY") && filteredLib.isNotEmpty()) {
            item { SectionHeader("Library, question papers & handbooks") }
            itemsIndexed(filteredLib, key = { idx, it -> "ls_${idx}_${it.url}" }) { _, link ->
                CleanSurfaceCard {
                    CompactActionRow(
                        title = link.title,
                        subtitle = link.detail,
                        painter = painterResource(R.drawable.ic_menu_book),
                        onClick = { openLink(link) }
                    )
                }
            }
        }

        if ((selectedSection == "ALL" || selectedSection == "SUPPORT") && filteredSupport.isNotEmpty()) {
            item { SectionHeader("Student support, internships & grievances") }
            itemsIndexed(filteredSupport, key = { idx, it -> "sg_${idx}_${it.url}" }) { _, link ->
                CleanSurfaceCard {
                    CompactActionRow(
                        title = link.title,
                        subtitle = link.detail,
                        painter = painterResource(R.drawable.ic_description),
                        onClick = { openLink(link) }
                    )
                }
            }
        }

        if (selectedSection == "ALL" || selectedSection == "DEPTS") {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader("Academic departments (${filteredDepts.size})")
                    IconButton(onClick = onRefreshDepartments, enabled = !departmentsLoading) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh departments directory")
                    }
                }
            }
            if (departmentsLoading && departments.isEmpty()) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            } else if (departments.isEmpty() && departmentsFetched) {
                // The college's department page carries no directory at all, so this says so
                // rather than offering a button that will never produce a list.
                item {
                    EmptyOrErrorState(
                        title = "No department list published",
                        body = "The college website has not published a department directory, so there is nothing to show here yet."
                    )
                }
            } else if (departments.isEmpty()) {
                item {
                    CleanSurfaceCard {
                        CompactActionRow(
                            title = "Look for a department directory",
                            subtitle = "Checks the college website for a published list",
                            painter = painterResource(R.drawable.ic_school),
                            onClick = onRefreshDepartments
                        )
                    }
                }
            } else {
                itemsIndexed(filteredDepts, key = { idx, d -> "dept_${idx}_${d.url}" }) { _, dept ->
                    val isMine = courseTokens.isNotEmpty() && courseTokens.any {
                        CollegeWebsiteClient.normalizeCourseText(dept.name).contains(it)
                    }
                    CleanSurfaceCard(
                        borderColor = if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ) {
                        CompactActionRow(
                            title = if (isMine) "Department of ${dept.name} (My course)" else "Department of ${dept.name}",
                            subtitle = "Open department overview & photos in app",
                            painter = painterResource(R.drawable.ic_school),
                            onClick = {
                                onOpenDocument(
                                    InAppDocument(
                                        title = "Department of ${dept.name}",
                                        url = dept.url,
                                        sourceLabel = "arsdcollege.ac.in",
                                        kind = DocumentKind.ARTICLE
                                    )
                                )
                            }
                        )
                    }
                }
            }
        }

        if ((selectedSection == "ALL" || selectedSection == "PORTAL") && filteredPortal.isNotEmpty()) {
            item { SectionHeader("Additional portal pages") }
            itemsIndexed(filteredPortal, key = { idx, it -> "pl_${idx}_${it.path}" }) { _, link ->
                CleanSurfaceCard {
                    CompactActionRow(
                        title = link.title,
                        subtitle = "Opens inside app with your active session",
                        onClick = { onOpenWebPortal(link.title, PortalClient.URL_STUDENT + link.path, true) }
                    )
                }
            }
        }

        val nothingVisible = filteredForms.isEmpty() && filteredLib.isEmpty() &&
            filteredSupport.isEmpty() && filteredDepts.isEmpty() && filteredPortal.isEmpty()
        if (q.isNotEmpty() && nothingVisible) {
            item {
                EmptyOrErrorState(
                    title = "No matching campus services",
                    body = "Try clearing your search or switching Category.",
                    actionLabel = "Reset filter",
                    onAction = {
                        serviceQuery = ""
                        selectedSection = "ALL"
                    }
                )
            }
        }
    }
}

@Composable
fun SocietiesScreen(
    items: List<CollegeSocietyItem>,
    loading: Boolean,
    onRefresh: () -> Unit,
    onOpenDocument: (InAppDocument) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var categoryFilter by rememberSaveable { mutableStateOf("ALL") }
    var categoryMenuOpen by remember { mutableStateOf(false) }

    val categories = remember(items) {
        listOf("ALL") + items.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val filtered = remember(items, query, categoryFilter) {
        val byCat = if (categoryFilter == "ALL") items else items.filter { it.category == categoryFilter }
        val q = query.trim()
        if (q.isEmpty()) byCat else byCat.filter {
            it.name.contains(q, true) || it.category.contains(q, true)
        }
    }

    PullRefreshHost(isRefreshing = loading, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Filter society or category") },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Filled.Clear, contentDescription = "Clear societies filter")
                                }
                            }
                        } else null,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onRefresh, enabled = !loading) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh societies directory")
                    }
                }
                if (categories.size > 2) {
                    Box {
                        OutlinedButton(
                            onClick = { categoryMenuOpen = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(if (categoryFilter == "ALL") "All categories (${items.size})" else categoryFilter)
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = categoryMenuOpen,
                            onDismissRequest = { categoryMenuOpen = false }
                        ) {
                            categories.forEach { cat ->
                                val label = if (cat == "ALL") "All categories (${items.size})" else cat
                                val selected = categoryFilter == cat
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = label,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = { categoryFilter = cat; categoryMenuOpen = false }
                                )
                            }
                        }
                    }
                }
            }

            if (filtered.isEmpty() && !loading) {
                EmptyOrErrorState(
                    title = if (items.isEmpty()) "No societies loaded" else "No matching societies",
                    body = if (items.isEmpty()) {
                        "Pull down or tap Refresh to fetch active student societies from arsdcollege.ac.in."
                    } else {
                        "Try clearing your filter."
                    },
                    actionLabel = if (items.isEmpty()) "Load societies" else "Clear filter",
                    onAction = {
                        if (items.isEmpty()) onRefresh() else query = ""
                    }
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(key = "soc_header") {
                        SectionHeader("Student societies & clubs (${filtered.size})")
                    }
                    itemsIndexed(filtered, key = { idx, s -> "${idx}_${s.name}" }) { _, soc ->
                        CleanSurfaceCard(
                            onClick = {
                                onOpenDocument(
                                    InAppDocument(
                                        title = soc.name,
                                        url = soc.url,
                                        sourceLabel = "arsdcollege.ac.in",
                                        kind = DocumentKind.ARTICLE
                                    )
                                )
                            }
                        ) {
                            Text(
                                text = soc.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = soc.category,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AcademicCalendarScreen(
    items: List<AcademicCalendarItem>,
    loading: Boolean,
    onRefresh: () -> Unit,
    onOpenDocument: (InAppDocument) -> Unit
) {
    PullRefreshHost(isRefreshing = loading, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (items.isEmpty() && !loading) {
                EmptyOrErrorState(
                    title = "No calendar PDFs loaded",
                    body = "Pull down or tap Refresh to fetch official academic calendars and holiday lists from arsdcollege.ac.in.",
                    actionLabel = "Refresh",
                    onAction = onRefresh
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ARSD & DU session calendars",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onRefresh, enabled = !loading) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Refresh calendar")
                            }
                        }
                    }
                    itemsIndexed(items, key = { idx, it -> "${idx}_${it.url}" }) { _, cal ->
                        CleanSurfaceCard(
                            onClick = {
                                onOpenDocument(
                                    InAppDocument(
                                        title = cal.title,
                                        url = cal.url,
                                        sourceLabel = "Academic Calendar",
                                        kind = DocumentKind.PDF
                                    )
                                )
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = cal.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                if (cal.isCurrent) {
                                    Surface(
                                        shape = MaterialTheme.shapes.extraSmall,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "Current",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val verifiedHelpDeskContacts = listOf(
    HelpDeskContact("Overall & Arts", "Ms. Shivangi Lingwal", "7982415615", "shivangilingwal@arsd.du.ac.in"),
    HelpDeskContact("Commerce", "Ms. Vanshika Kaushik", "9772920236", "vkaushik@arsd.du.ac.in"),
    HelpDeskContact("Science", "Mr. Arun Kumar Meena", "9509204497", "akmeena@arsd.du.ac.in"),
    HelpDeskContact("College Office / Principal", "ARSD College Office (10 AM – 4 PM)", "+911124113436", "principal@arsd.du.ac.in")
)

@Composable
fun HelpDeskScreen(
    liveContacts: List<HelpDeskContact>,
    loading: Boolean,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    val mergedContacts = remember(liveContacts) {
        if (liveContacts.isEmpty()) verifiedHelpDeskContacts
        else {
            val base = liveContacts.toMutableList()
            val office = verifiedHelpDeskContacts.last()
            if (base.none { it.email.equals(office.email, ignoreCase = true) }) base.add(office)
            base
        }
    }

    PullRefreshHost(isRefreshing = loading, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (loading) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            }
            item {
                Text(
                    text = if (liveContacts.isEmpty()) {
                        "Contacts written into the app, because the college website could not be read just now. Check them before relying on one."
                    } else {
                        "Contacts read from arsdcollege.ac.in, with the college office added."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            itemsIndexed(mergedContacts, key = { idx, it -> "${idx}_${it.stream}|${it.email}" }) { _, contact ->
                CleanSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                                .semantics(mergeDescendants = true) {}
                        ) {
                            Text(
                                text = contact.stream,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = contact.officerName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = listOf(contact.phone, contact.email).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row {
                            if (contact.phone.isNotBlank()) {
                                IconButton(onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phone}")))
                                    }
                                }) {
                                    Icon(Icons.Filled.Call, contentDescription = "Call ${contact.officerName}")
                                }
                            }
                            if (contact.email.isNotBlank()) {
                                IconButton(onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${contact.email}")))
                                    }
                                }) {
                                    Icon(Icons.Filled.Email, contentDescription = "Email ${contact.officerName}")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val fallbackScholarships = listOf(
    ScholarshipInfo("National Scholarship Portal (NSP)", "Academic & income criteria", "All courses"),
    ScholarshipInfo("E-District Delhi / State Portals", "Resident, category & income criteria", "All courses"),
    ScholarshipInfo("Taneja Foundation Scholarship", "10 Students (Merit + Need)", "All courses"),
    ScholarshipInfo("Sultan Chand Dropadi Devi Memorial", "Best Student", "B.Com. (Hons.)"),
    ScholarshipInfo("Dr. Usha Aggarwal Tejaswi", "Best Student", "B.Com. (Prog.)"),
    ScholarshipInfo("Principal C.L. Suri Memorial Prize", "Best Student", "B.A. (Hons.) Political Science"),
    ScholarshipInfo("Sanjeev Arora Memorial Prize", "Best Student", "B.Sc. (Hons.) Computer Science"),
    ScholarshipInfo("Jitender Arora Memorial Prize", "Best Student", "B.A. (Prog.)")
)

@Composable
fun ScholarshipsScreen(
    items: List<ScholarshipInfo>,
    loading: Boolean,
    onRefresh: () -> Unit,
    studentCourse: String = "",
    onOpenWebPortal: (String, String, Boolean) -> Unit = { _, _, _ -> }
) {
    val base = if (items.isNotEmpty()) items else fallbackScholarships
    val courseTokens = remember(studentCourse) {
        CollegeWebsiteClient.normalizeCourseText(studentCourse)
            .split(' ').filter { it.length >= 3 && it !in setOf("hons", "prog", "course") }.toSet()
    }
    val shown = remember(base, courseTokens) {
        if (courseTokens.isEmpty()) base else base.sortedByDescending { info ->
            val norm = CollegeWebsiteClient.normalizeCourseText(info.course)
            when {
                courseTokens.any { norm.contains(it) } -> 2
                info.course.contains("all", true) -> 1
                else -> 0
            }
        }
    }

    PullRefreshHost(isRefreshing = loading, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ARSD College scholarships & prizes",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onRefresh, enabled = !loading) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh scholarships")
                        }
                    }
                }
                itemsIndexed(shown, key = { idx, it -> "${idx}_${it.name}|${it.course}" }) { _, item ->
                    val isForCourse = courseTokens.isNotEmpty() && courseTokens.any {
                        CollegeWebsiteClient.normalizeCourseText(item.course).contains(it)
                    }
                    CleanSurfaceCard(
                        borderColor = if (isForCourse) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.semantics(mergeDescendants = true) {}
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            if (isForCourse) {
                                Surface(
                                    shape = MaterialTheme.shapes.extraSmall,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "For your course",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Course: ${item.course} · Criteria: ${item.criteria}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                item {
                    CleanSurfaceCard(onClick = {
                        onOpenWebPortal("National Scholarship Portal", "https://scholarships.gov.in/", false)
                    }) {
                        Text("National Scholarship Portal (NSP)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Apply or track central/state scholarships inside the app",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                item {
                    CleanSurfaceCard(onClick = {
                        onOpenWebPortal("E-District Delhi Portal", "https://edistrict.delhigovt.nic.in/", false)
                    }) {
                        Text("E-District Delhi Scholarship Portal", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Track Delhi SC/ST/OBC/Minority fee reimbursement in app",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

private data class GuideItem(val title: String, val body: String)

private val studentGuideItems = listOf(
    GuideItem(
        "67% Attendance Rule & Short-Attendance Undertakings",
        "University of Delhi norms require at least 67% attendance to appear in end-semester examinations without undertaking requirements. Between 40% and 67%, students typically submit an undertaking during admit card stamping; below 40%, stricter college verification/affidavit rules apply."
    ),
    GuideItem(
        "Internal Assessment Attendance Marks (6 Marks)",
        "DU attendance reward slab: >=85% = 6.0 marks, 80–85% = 4.8 marks, 75–80% = 3.6 marks, 70–75% = 2.4 marks, 67–70% = 1.2 marks, below 67% = 0 marks."
    ),
    GuideItem(
        "NEP-UGCF Paper Categories (DSC / GE / AEC / SEC / VAC)",
        "Core papers are DSCs. Generic Electives (GE) come from outside your main discipline (earning 7 semesters of GE in one field can qualify for a Minor). AEC covers Environmental Science or languages; SEC & VAC focus on practical skills."
    ),
    GuideItem(
        "Admit Cards, Exam Forms & Results (Samarth Portal)",
        "Semester exam forms, admit cards, and final marksheets/results are issued on the DU Samarth Student Portal (slc.uod.ac.in). Always check college notices for admit card stamping schedules."
    ),
    GuideItem(
        "ARSD Library Timings & Borrowing Limits",
        "Mon–Fri: 9:00 AM to 5:30 PM (Office: 9:30 AM – 4:00 PM), Sat: 9:00 AM to 4:30 PM. Borrowing allowance: Prog. courses 3 books, Hons. courses 4 books, Masters 5 books."
    ),
    GuideItem(
        "Admin Office Timings & Student ID Replacement",
        "Admin office handles student queries between 10:00 AM and 4:00 PM on working days. Keep your college ID card safe; replacement requires an application and FIR copy as per college rules."
    )
)

@Composable
fun StudentGuideScreen() {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "guide_provenance") {
            Text(
                text = "These notes are written into the app, not read from the college website, and they are not dated. Check the college notice board for the current rule.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        itemsIndexed(studentGuideItems, key = { idx, it -> "${idx}_${it.title}" }) { _, item ->
            CleanSurfaceCard {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = item.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MultiParagraphBody(text: String, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    val parts = remember(text) {
        text.split("\n\n", "\n").map { it.trim() }.filter { it.isNotEmpty() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        parts.forEach { para ->
            Text(
                text = para,
                style = MaterialTheme.typography.bodyMedium,
                color = color
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutScreen(
    onOpenWebPortal: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onCheckForUpdates: () -> Unit = {},
    isCheckingUpdate: Boolean = false
) {
    val uriHandler = LocalUriHandler.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CleanSurfaceCard {
            Text(
                text = "ARSD Campus",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · Independent Student Project",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "ARSD Campus is a fast, accessible, privacy-first Android companion designed for students of Atma Ram Sanatan Dharma College (University of Delhi). It brings portal attendance, timetable, internal marks, university date sheets, syllabi, and official college notices together in one simple native experience.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Button(onClick = onCheckForUpdates, enabled = !isCheckingUpdate) {
                    Text(if (isCheckingUpdate) "Checking..." else "Check for updates")
                }
                OutlinedButton(onClick = { runCatching { uriHandler.openUri(AppUpdater.REPO_URL) } }) {
                    Text("GitHub Repository")
                }
            }
        }

        CleanSurfaceCard {
            Text("About the Developer", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            MultiParagraphBody(LegalContent.aboutDeveloper, MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedButton(onClick = { runCatching { uriHandler.openUri("https://github.com/shubham-sharma-06543") } }) {
                    Text("GitHub")
                }
                OutlinedButton(onClick = { runCatching { uriHandler.openUri("https://www.linkedin.com/in/shubham-sharma-fullstack/") } }) {
                    Text("LinkedIn")
                }
                OutlinedButton(onClick = { runCatching { uriHandler.openUri("https://shubham-sharma-06543.github.io/") } }) {
                    Text("Portfolio")
                }
                OutlinedButton(onClick = { runCatching { uriHandler.openUri(LegalContent.DEVELOPER_EMAIL) } }) {
                    Text("Email")
                }
            }
        }

        CleanSurfaceCard {
            Text("Why This App Was Created", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            MultiParagraphBody(LegalContent.whyCreated)
        }

        CleanSurfaceCard {
            Text("Purpose & Official Disclaimer", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            MultiParagraphBody(LegalContent.disclaimerAndPurpose)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onOpenWebPortal("ARSD Official Website", LegalContent.OFFICIAL_WEBSITE, false) }) {
                    Text("Official Website")
                }
                TextButton(onClick = { onOpenWebPortal("ARSD Student Portal", LegalContent.OFFICIAL_PORTAL, true) }) {
                    Text("Official Portal")
                }
            }
        }

        CleanSurfaceCard {
            Text("Notice to College Administration", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            MultiParagraphBody(LegalContent.noticeToAdministration)
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { runCatching { uriHandler.openUri(LegalContent.DEVELOPER_EMAIL) } }) {
                Text("Contact Developer (shubham.ss06543@gmail.com)")
            }
        }

        CleanSurfaceCard {
            Text("Privacy Policy & Security", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            MultiParagraphBody(LegalContent.privacyPolicy)
        }

        CleanSurfaceCard {
            Text("Terms of Use", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            MultiParagraphBody(LegalContent.termsOfUse)
        }
    }
}
