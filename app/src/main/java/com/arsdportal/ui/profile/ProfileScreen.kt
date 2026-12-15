package com.arsdportal.ui.profile

import android.content.Intent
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.arsdportal.AppUiState
import com.arsdportal.PdfExportOutcome
import com.arsdportal.R
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.PortalStatusBanners
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider
import kotlinx.coroutines.launch
import java.io.File

/**
 * The You tab: his own record, in one place, and nothing else competing with it.
 *
 * The identity card shows who the portal says he is. The full record, with copy on every line,
 * opens from the card itself rather than sitting open on the screen.
 */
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
    var showRecord by rememberSaveable { mutableStateOf(false) }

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

            item {
                CleanSurfaceCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                ) {
                    // Initials come from the name the portal printed. When it printed none there is
                    // no avatar letter to invent, so the circle is left out rather than filled with
                    // a made-up one.
                    val initials = p?.name?.trim().orEmpty()
                        .split(Regex("\\s+"))
                        .filter { it.isNotBlank() }
                        .take(2)
                        .map { it.first().uppercaseChar() }
                        .joinToString("")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .clickable(onClickLabel = "Open your full record") { showRecord = true }
                            .padding(vertical = 4.dp),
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
                            // The name the portal printed, or nothing. The app does not fill a
                            // blank name with one of its own.
                            if (!p?.name.isNullOrBlank()) {
                                Text(
                                    text = p?.name.orEmpty(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            val sub = listOfNotNull(
                                p?.collegeRoll?.takeIf { it.isNotBlank() },
                                p?.courseName?.takeIf { it.isNotBlank() },
                                p?.semester?.takeIf { it.isNotBlank() }?.let { "Sem $it" }
                            ).joinToString(" · ")
                            Text(
                                text = sub.ifBlank {
                                    if (p == null) "No record synced yet" else "Tap to open your record"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                SectionHeader("Your studies")
                CleanSurfaceCard {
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
                    CompactActionRow(
                        title = "Academic calendar & holiday list",
                        subtitle = "Session calendars, semester & holiday PDFs",
                        icon = Icons.Filled.DateRange,
                        onClick = onOpenCalendar
                    )
                }
            }

            item {
                SectionHeader("Campus")
                CleanSurfaceCard {
                    CompactActionRow(
                        title = "Campus services & portal forms",
                        subtitle = "Departments, library, fee payment, FAQs & grievances",
                        icon = Icons.Filled.AccountBalance,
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
                        icon = Icons.Filled.School,
                        onClick = onOpenScholarships
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = "Student societies & clubs",
                        subtitle = "Directory of official ARSD societies",
                        icon = Icons.Filled.Groups,
                        onClick = onOpenSocieties
                    )
                }
            }

            item {
                SectionHeader("App")
                CleanSurfaceCard {
                    CompactActionRow(
                        title = "Settings",
                        subtitle = "Appearance, notifications, target, privacy & sync",
                        icon = Icons.Filled.Settings,
                        onClick = onOpenSettings
                    )
                    SubtleDivider()
                    val availableUpdate = state.updateState.available
                    CompactActionRow(
                        title = if (availableUpdate != null) {
                            "Update ready (version ${availableUpdate.versionName})"
                        } else {
                            "Check for updates"
                        },
                        subtitle = when {
                            state.updateState.checking -> "Checking..."
                            availableUpdate != null -> "Read what changed and install it"
                            !state.updateState.error.isNullOrBlank() -> state.updateState.error
                            state.updateState.upToDate -> "You are on the newest version."
                            else -> "Ask whether a newer version is ready"
                        },
                        icon = Icons.Filled.Refresh,
                        onClick = {
                            if (availableUpdate != null) onOpenUpdateDialog() else onCheckForUpdates()
                        }
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = "About, privacy policy & terms",
                        subtitle = "Who built it, what changed, privacy, terms & diagnostics",
                        icon = Icons.Filled.Description,
                        onClick = onOpenAbout
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = "Log out",
                        subtitle = "Clears your saved sign-in and everything synced on this phone",
                        icon = Icons.AutoMirrored.Filled.ExitToApp,
                        // Logging out does not open a screen, and it is not an ordinary action:
                        // it keeps the red treatment and loses the chevron.
                        showsChevron = false,
                        titleColor = MaterialTheme.colorScheme.error,
                        onClick = { confirmLogout = true }
                    )
                }
            }
        }
    }

    if (showRecord) {
        RecordDialog(
            sections = recordSections(p),
            onDismiss = { showRecord = false }
        )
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

/**
 * The record the portal printed, grouped the way a person reads it. A field the portal carries is
 * always shown: an empty one says it is not provided rather than disappearing, because another
 * student's record may have it filled.
 */
internal fun recordSections(p: com.arsdportal.data.Profile?): List<Pair<String, List<Pair<String, String>>>> {
    if (p == null) return emptyList()
    fun row(label: String, value: String): Pair<String, String> =
        label to value.trim().ifBlank { "Not provided" }
    val identity = listOf(
        row("College name", "Atma Ram Sanatan Dharma College"),
        row("Student name", p.name),
        row("Student name in Hindi", p.nameHindi),
        row("College roll number", p.collegeRoll),
        row("Exam roll number", p.examRoll),
        row("Enrolment number", p.enrolment),
        row("Course", p.courseName),
        row("Course code", p.courseCode),
        row("Part", p.part),
        row("Semester", p.semester),
        row("Exam type", p.examType),
        row("Date of birth", p.dateOfBirth),
        row("Gender", p.gender)
    )
    val family = listOf(
        row("Father's name", p.fathersName),
        row("Father's name in Hindi", p.fatherNameHindi),
        row("Mother's name", p.motherName),
        row("Mother's name in Hindi", p.motherNameHindi)
    )
    val contact = listOf(
        row("Student mobile number", p.studentMobile.ifBlank { p.mobile }),
        row("Student email address", p.studentEmailPersonal.ifBlank { p.email }),
        row("College email address", p.collegeEmail),
        row("Father's mobile number", p.fatherMobile),
        row("Father's email address", p.fatherEmail)
    )
    val address = listOf(
        row("Local address", p.address),
        row("Correspondence address", p.correspondenceAddress),
        row("Home state", p.homeState),
        row("Admission category", p.admissionCategory.ifBlank { p.category })
    )
    return listOf(
        "Identity" to identity,
        "Family" to family,
        "Contact" to contact,
        "Address" to address
    )
}

/**
 * The full record, in a dialog, so opening it does not move him off the tab he was on. The rows
 * are for reading: there is no copy action and no hint about copying.
 */
@Composable
internal fun RecordDialog(
    sections: List<Pair<String, List<Pair<String, String>>>>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Your record") },
        text = {
            if (sections.isEmpty()) {
                Text("Nothing has been synced yet, so there is no record to show.")
            } else {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    sections.forEachIndexed { sectionIdx, (title, rows) ->
                        if (sectionIdx > 0) Spacer(Modifier.height(12.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(Modifier.height(4.dp))
                        rows.forEachIndexed { idx, (label, value) ->
                            if (idx > 0) SubtleDivider()
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = value,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (value == "Not provided") MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
