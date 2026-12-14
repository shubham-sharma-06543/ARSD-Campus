package com.arsdportal.ui.profile

import android.content.Intent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.arsdportal.AppUiState
import com.arsdportal.PdfExportOutcome
import com.arsdportal.BuildConfig
import com.arsdportal.R
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.PortalStatusBanners
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.components.formatPercent
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun ProfileScreen(
    state: AppUiState,
    onOpenSettings: () -> Unit,
    onOpenCampusLinks: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenHelpDesk: () -> Unit,
    onOpenScholarships: () -> Unit,
    onOpenAbout: () -> Unit,
    onExportPdf: suspend () -> PdfExportOutcome,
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
    var confirmLogout by rememberSaveable { mutableStateOf(false) }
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
            if (state.sessionExpired || state.isOffline || !state.syncError.isNullOrBlank() || snap?.partialWarnings?.isNotEmpty() == true) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PortalStatusBanners(
                            sessionExpired = state.sessionExpired,
                            isOffline = state.isOffline,
                            syncError = state.syncError,
                            partialWarnings = snap?.partialWarnings.orEmpty(),
                            onRefresh = onRefresh,
                            onSignInAgain = onSignInAgain
                        )
                    }
                }
            }
            if (p != null) {
                item {
                    // Initials come from the name the portal printed. When it printed none there is
                    // no avatar letter to invent, so the circle is left out rather than filled with
                    // a made-up one.
                    val initials = p.name.trim()
                        .split(Regex("\\s+"))
                        .filter { it.isNotBlank() }
                        .take(2)
                        .map { it.first().uppercaseChar() }
                        .joinToString("")
                    CleanSurfaceCard(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                        modifier = Modifier.semantics(mergeDescendants = true) {}
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (initials.isNotBlank()) {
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
                            }
                            Column(Modifier.weight(1f)) {
                                // The name the portal printed, or nothing. The app does not fill
                                // a blank name with one of its own.
                                if (p.name.isNotBlank()) {
                                    Text(
                                        text = p.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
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
                        subtitle = "Session calendars, semester & holiday PDFs",
                        icon = Icons.Filled.DateRange,
                        onClick = onOpenCalendar
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = "Campus services & portal forms",
                        subtitle = "Departments, library, fee payment, FAQs & grievances",
                        painter = painterResource(R.drawable.ic_account_balance),
                        onClick = onOpenCampusLinks
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = "College help desk & office contacts",
                        subtitle = "Stream help desk, Principal office & email",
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
                }
            }

            item {
                SectionHeader("App & account")
                CleanSurfaceCard {
                    CompactActionRow(
                        title = "Settings",
                        subtitle = "Theme, high contrast, device lock, alerts & sync",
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
                                val outcome = onExportPdf()
                                exporting = false
                                when (outcome) {
                                    is PdfExportOutcome.Ready -> runCatching {
                                        val uri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            outcome.file
                                        )
                                        val send = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/pdf"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(send, "Share academic summary"))
                                    }.onFailure { onMessage("Could not share exported PDF.") }
                                    PdfExportOutcome.NoRecord ->
                                        onMessage("Nothing has been synced yet, so there is no record to export.")
                                    is PdfExportOutcome.Failed -> onMessage(outcome.message)
                                }
                            }
                        }
                    )
                    SubtleDivider()
                    val avail = state.updateState.available
                    CompactActionRow(
                        title = if (avail != null) "Update ready (${avail.tagName})" else "Check for updates",
                        subtitle = when {
                            state.updateState.checking -> "Checking GitHub Releases..."
                            avail != null -> "Tap to inspect release notes and install"
                            !state.updateState.error.isNullOrBlank() -> state.updateState.error
                            state.updateState.upToDate -> "You are running the latest version (v${BuildConfig.VERSION_NAME})"
                            else -> "Check GitHub Releases for a newer version"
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
