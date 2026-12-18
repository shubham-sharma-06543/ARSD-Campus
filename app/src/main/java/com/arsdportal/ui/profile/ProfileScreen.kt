package com.arsdportal.ui.profile

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import com.arsdportal.ui.components.formatRelativeSyncTime
import com.arsdportal.ui.components.SubtleDivider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.arsdportal.ui.components.TappableIconButton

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
    onOpenCredits: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onOpenTerms: () -> Unit = {},
    onOpenDisclaimer: () -> Unit = {},
    onExportPdf: suspend () -> PdfExportOutcome,
    onSignOut: () -> Unit,
    onMessage: (String) -> Unit,
    onOpenSocieties: () -> Unit = {},
    onOpenWellbeing: () -> Unit = {},
    onOpenResults: () -> Unit = {},
    onOpenLibrary: () -> Unit = {},
    onOpenAdmitCard: () -> Unit = {},
    onOpenAdmissions: () -> Unit = {},
    onOpenResearch: () -> Unit = {},
    onOpenCollege: () -> Unit = {},
    onOpenCommittees: () -> Unit = {},
    onOpenFacilities: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onSignInAgain: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {},
    onOpenThemeGallery: () -> Unit = {}
) {
    val snap = state.snapshot
    val p = snap?.profile
    val context = LocalContext.current
    val shareTitle = stringResource(R.string.you_share_summary)
    val openRecordLabel = stringResource(R.string.you_open_record)
    val scope = rememberCoroutineScope()
    var exporting by rememberSaveable { mutableStateOf(false) }
    var confirmLogout by rememberSaveable { mutableStateOf(false) }
    var showRecord by rememberSaveable { mutableStateOf(false) }

    PullRefreshHost(
        isRefreshing = state.syncing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            // A little more room at the bottom than at the sides, so the last row of a long list
            // ends above the tab bar instead of flush against it.
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Pulling to refresh already spins its own indicator, and this tab is about his record
            // rather than about syncing, so a second bar here would only be a duplicate spinner
            // that pushes the content down as it appears. Sync state lives on Home and Settings.
            // Sync state lives on Home, where it is about today, and on Settings, where it is
            // fixed. This tab is about his record, and the fixed line above every screen already
            // says when the information was fetched and whether it is saved, so the same fault
            // does not have to be repeated here in a third wording.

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
                            .clickable(onClickLabel = openRecordLabel) { showRecord = true }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val photo = rememberProfileBitmap(state.hasPhoto, signature = false)
                        if (photo != null) {
                            Image(
                                bitmap = photo,
                                // The row is one stop that says where it goes. A description on
                                // the picture made the reader hear "your photograph" before the
                                // row itself, on a screen where the picture is only decoration.
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(Modifier.width(14.dp))
                        } else if (initials.isNotBlank()) {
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
                            // The tab carries one entry, not his name and course read out on a
                            // screen that is a list of places to go. The details live one tap in,
                            // in the record itself.
                            Text(
                                text = "My basic details",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (p == null) "No record synced yet" else "Your record from the college portal",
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
                SectionHeader(stringResource(R.string.you_section_studies))
                CleanSurfaceCard {
                    CompactActionRow(
                        title = if (exporting) stringResource(R.string.you_export_busy) else stringResource(R.string.you_export_title),
                        subtitle = stringResource(R.string.you_export_subtitle),
                        icon = Icons.Filled.Share,
                        onClick = {
                            if (exporting) return@CompactActionRow
                            scope.launch {
                                exporting = true
                                val outcome = try {
                                    onExportPdf()
                                } finally {
                                    exporting = false
                                }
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
                                        context.startActivity(Intent.createChooser(send, shareTitle))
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
                        title = stringResource(R.string.you_calendar_title),
                        subtitle = stringResource(R.string.you_calendar_subtitle),
                        icon = Icons.Filled.DateRange,
                        onClick = onOpenCalendar
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = "Results",
                        subtitle = "SGPA and CGPA, from the college portal",
                        icon = Icons.Filled.School,
                        onClick = onOpenResults
                    )
                }
            }

            item {
                SectionHeader(stringResource(R.string.you_section_campus))
                CleanSurfaceCard {
                    CompactActionRow(
                        title = "Well-being and counselling",
                        subtitle = "Counselling, the medical room and who to talk to",
                        icon = Icons.Filled.Favorite,
                        onClick = onOpenWellbeing
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = stringResource(R.string.you_services_title),
                        subtitle = stringResource(R.string.you_services_subtitle),
                        icon = Icons.Filled.AccountBalance,
                        onClick = onOpenCampusLinks
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = stringResource(R.string.you_helpdesk_title),
                        subtitle = stringResource(R.string.you_helpdesk_subtitle),
                        icon = Icons.Filled.Call,
                        onClick = onOpenHelpDesk
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = stringResource(R.string.you_scholarships_title),
                        subtitle = stringResource(R.string.you_scholarships_subtitle),
                        icon = Icons.Filled.School,
                        onClick = onOpenScholarships
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = stringResource(R.string.you_societies_title),
                        subtitle = stringResource(R.string.you_societies_subtitle),
                        icon = Icons.Filled.Groups,
                        onClick = onOpenSocieties
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = "Library",
                        subtitle = "Hours, borrowing rules and the cabin for visually impaired students",
                        icon = Icons.Filled.MenuBook,
                        onClick = onOpenLibrary
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = "Exam admit cards",
                        subtitle = "Where the card comes from, and the stamping the college asks for",
                        icon = Icons.Filled.Description,
                        onClick = onOpenAdmitCard
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = "Campus and facilities",
                        subtitle = "What is on campus, including the accessibility facilities",
                        icon = Icons.Filled.Info,
                        onClick = onOpenFacilities
                    )
                }
            }

            item {
                SectionHeader("The college")
                CleanSurfaceCard {
                    CompactActionRow(
                        title = "Admissions",
                        subtitle = "Bulletins, the grievance route and the college's own forms",
                        icon = Icons.Filled.School,
                        onClick = onOpenAdmissions
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = "Research",
                        subtitle = "PRABODH, student publications and the research facilities",
                        icon = Icons.Filled.Description,
                        onClick = onOpenResearch
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = "How the college is run",
                        subtitle = "Governing Body, administration, IQAC, NIRF and the alumni pages",
                        icon = Icons.Filled.Info,
                        onClick = onOpenCollege
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = "Committees and cells",
                        subtitle = "Who convenes each cell, and who to tell when something is wrong",
                        icon = Icons.Filled.Groups,
                        onClick = onOpenCommittees
                    )
                }
            }

            item {
                CleanSurfaceCard {
                    CompactActionRow(
                        title = "Appearance",
                        subtitle = "Theme: ${state.themeFamily.label}. Light, dark and contrast too.",
                        icon = Icons.Outlined.Palette,
                        onClick = onOpenThemeGallery
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = stringResource(R.string.you_settings_title),
                        subtitle = stringResource(R.string.you_settings_subtitle),
                        icon = Icons.Filled.Settings,
                        onClick = onOpenSettings
                    )
                    SubtleDivider()
                    val availableUpdate = state.updateState.available
                    CompactActionRow(
                        title = if (availableUpdate != null) {
                            stringResource(R.string.you_update_ready, availableUpdate.versionName)
                        } else {
                            stringResource(R.string.you_check_updates)
                        },
                        subtitle = when {
                            state.updateState.checking -> stringResource(R.string.you_checking)
                            availableUpdate != null -> stringResource(R.string.you_update_subtitle_ready)
                            !state.updateState.error.isNullOrBlank() -> state.updateState.error
                            state.updateState.upToDate -> stringResource(R.string.you_update_subtitle_newest)
                            else -> stringResource(R.string.you_update_subtitle_ask)
                        },
                        icon = Icons.Filled.Refresh,
                        onClick = {
                            if (availableUpdate != null) onOpenUpdateDialog() else onCheckForUpdates()
                        }
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = stringResource(R.string.you_about_title),
                        subtitle = stringResource(R.string.you_about_subtitle),
                        icon = Icons.Filled.Description,
                        onClick = onOpenAbout
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = "Credits and testers",
                        subtitle = "Who helped with this app, and what they did",
                        icon = Icons.Filled.Groups,
                        onClick = onOpenCredits
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = "Privacy Policy",
                        subtitle = "What is kept on your phone, what leaves it, and how to delete it",
                        icon = Icons.Filled.Lock,
                        onClick = onOpenPrivacy
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = "Terms and Conditions",
                        subtitle = "What this app is for, and what it does not promise",
                        icon = Icons.Filled.Gavel,
                        onClick = onOpenTerms
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = "Disclaimer",
                        subtitle = "Not an official college app, and where the official record is",
                        icon = Icons.Filled.Info,
                        onClick = onOpenDisclaimer
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = stringResource(R.string.you_logout_title),
                        subtitle = stringResource(R.string.you_logout_subtitle),
                        icon = Icons.AutoMirrored.Filled.ExitToApp,
                        // Logging out does not open a screen, and it is not an ordinary action:
                        // it keeps the red treatment and loses the chevron.
                        showsChevron = false,
                        titleColor = MaterialTheme.colorScheme.error,
                        onClick = { confirmLogout = true }
                    )
                }
                // The build on this phone, where every app puts it: last, under the way out.
                Spacer(Modifier.height(12.dp))
                val version = com.arsdportal.BuildConfig.VERSION_NAME
                val build = com.arsdportal.BuildConfig.VERSION_CODE
                Text(
                    text = "ARSD Campus $version (build $build)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics {
                        contentDescription = "App version $version, build number $build"
                    }
                )
                Text(
                    text = "© 2026 Shubham Sharma. Built by a student; not an official college app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showRecord) {
        RecordDialog(
            sections = recordSections(p),
            hasPhoto = state.hasPhoto,
            hasSignature = state.hasSignature,
            sessionExpired = state.sessionExpired,
            onSignInAgain = {
                showRecord = false
                onSignInAgain()
            },
            onDismiss = { showRecord = false }
        )
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text(stringResource(R.string.you_logout_confirm_title)) },
            text = { Text(stringResource(R.string.you_logout_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = { confirmLogout = false; onSignOut() },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.you_logout_title), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmLogout = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(stringResource(R.string.you_cancel)) }
            }
        )
    }
}

/**
 * The record the portal printed, grouped the way a person reads it. A field the portal carries is
 * always shown: an empty one says it is not provided rather than disappearing, because another
 * student's record may have it filled.
 */
/** One section of the record: what a student needs first, and the rest under a second group. */
internal data class RecordSection(
    val title: String,
    val rows: List<Pair<String, String>>,
    val more: List<Pair<String, String>>
)

/**
 * A portal token is not a value a person should read. The parser already refuses these, and this
 * is the second line of defence where the record is drawn: a field the student has not filled
 * says so in plain English, and the field itself stays visible because another student may have
 * a real value there.
 */
internal fun recordValue(raw: String): String =
    if (raw.isBlank() || com.arsdportal.data.PortalParser.isPlaceholder(raw)) "Not given" else raw.trim()

internal const val NOT_GIVEN = "Not given"

internal fun recordSections(p: com.arsdportal.data.Profile?): List<RecordSection> {
    if (p == null) return emptyList()
    // The fields a student opens this for stay on the section even when one is empty: a missing
    // name or roll is something to notice, not something to tuck away.
    fun primary(label: String, value: String): Pair<String, String> = label to recordValue(value)
    fun secondary(label: String, value: String): Pair<String, String> = label to recordValue(value)

    fun section(
        title: String,
        primaryRows: List<Pair<String, String>>,
        rest: List<Pair<String, String>>
    ): RecordSection {
        // A field that carries nothing moves to the second group; one that carries something
        // stays where a student looks for it.
        val (filled, empty) = rest.partition { it.second != NOT_GIVEN }
        return RecordSection(title, primaryRows + filled, empty)
    }

    return listOf(
        section(
            "Identity",
            listOf(
                primary("College name", "Atma Ram Sanatan Dharma College"),
                primary("Student name", p.name),
                primary("College roll number", p.collegeRoll),
                primary("Course", p.courseName),
                primary("Semester", p.semester),
                primary("Date of birth", p.dateOfBirth)
            ),
            listOf(
                secondary("Exam roll number", p.examRoll),
                secondary("Enrolment number", p.enrolment),
                secondary("Course code", p.courseCode),
                secondary("Part", p.part),
                secondary("Exam type", p.examType),
                secondary("Gender", p.gender)
            )
        ),
        section(
            "Family",
            emptyList(),
            listOf(
                secondary("Father's name", p.fathersName),
                secondary("Mother's name", p.motherName),
            )
        ),
        section(
            "Contact",
            listOf(
                primary("Student mobile number", p.studentMobile.ifBlank { p.mobile }),
                primary("Student email address", p.studentEmailPersonal.ifBlank { p.email })
            ),
            listOf(
                secondary("College email address", p.collegeEmail),
                secondary("Father's mobile number", p.fatherMobile),
                secondary("Father's email address", p.fatherEmail)
            )
        ),
        section(
            "Address",
            emptyList(),
            listOf(
                secondary("Local address", p.address),
                secondary("Correspondence address", p.correspondenceAddress),
                secondary("Home state", p.homeState),
                secondary("Admission category", p.admissionCategory.ifBlank { p.category })
            )
        )
    )
}

/**
 * The full record, in a dialog, so opening it does not move him off the tab he was on. The rows
 * are for reading: there is no copy action and no hint about copying.
 */
@Composable
internal fun RecordDialog(
    sections: List<RecordSection>,
    hasPhoto: Boolean,
    hasSignature: Boolean,
    sessionExpired: Boolean = false,
    onSignInAgain: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        // The way out sits where a reader looks for it first, at the top left, instead of a
        // button at the bottom after the whole record has been read out.
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TappableIconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.you_close)
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.you_record_title))
            }
        },
        text = {
            if (sections.isEmpty() && !hasPhoto && !hasSignature) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.you_record_empty))
                    if (sessionExpired && onSignInAgain != null) {
                        TextButton(
                            onClick = onSignInAgain,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Sign in again")
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    // The picture and the signature belong to the record, each under its own
                    // heading, so a reader meets them in order with the rest of the fields.
                    val photo = rememberProfileBitmap(hasPhoto, signature = false)
                    if (photo != null) {
                        RecordPictureHeading("Photograph")
                        Image(
                            bitmap = photo,
                            contentDescription = stringResource(R.string.you_photo_description),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.height(96.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    val signature = rememberProfileBitmap(hasSignature, signature = true)
                    if (signature != null) {
                        RecordPictureHeading("Signature")
                        Image(
                            bitmap = signature,
                            contentDescription = stringResource(R.string.you_signature_description),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.height(56.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    RecordContent(sections)
                }
            }
        },
        confirmButton = {}
    )
}

/** A heading inside the record dialog, read as a heading by a screen reader. */
@Composable
private fun RecordPictureHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(bottom = 6.dp)
            .semantics { heading() }
    )
}

/**
 * What the record itself says, apart from the window it sits in. It is drawn inside the dialog and
 * it is what the design renders draw, because a dialog lives in its own window and a picture of it
 * cannot be taken from the screen's own root.
 */
@Composable
internal fun RecordContent(sections: List<RecordSection>) {
    sections.forEachIndexed { sectionIdx, section ->
        if (sectionIdx > 0) Spacer(Modifier.height(12.dp))
        Text(
            text = section.title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(Modifier.height(4.dp))
        RecordRows(section.rows)
        if (section.more.isNotEmpty()) {
            var open by rememberSaveable { mutableStateOf(false) }
            Spacer(Modifier.height(6.dp))
            TextButton(
                onClick = { open = !open },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    if (open) stringResource(R.string.you_hide_more)
                    else stringResource(R.string.you_show_more, section.more.size)
                )
            }
            if (open) RecordRows(section.more)
        }
    }
}

@Composable
private fun RecordRows(rows: List<Pair<String, String>>) {
    rows.forEachIndexed { idx, (label, value) ->
        if (idx > 0) SubtleDivider()
        Column(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                // One stop per field. Drawn as two texts, a screen reader read the label and then
                // the value as two separate swipes, and the field felt repeated. It is one fact,
                // so it is one node, read as "Name, Shubham Sharma".
                .clearAndSetSemantics { contentDescription = "$label, $value" }
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = if (value == NOT_GIVEN) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * The student's photograph or signature, read from the phone. A student who has uploaded neither
 * sees neither, and nothing is said about it: no picture is not a problem to report.
 */
@Composable
internal fun rememberProfileBitmap(has: Boolean, signature: Boolean): ImageBitmap? {
    val context = LocalContext.current
    // Reading the picture means opening a sealed file and decoding a JPEG. Neither belongs on the
    // thread that draws the screen, so it happens off it and the picture appears when it is ready.
    val bitmap by produceState<ImageBitmap?>(initialValue = null, has, signature) {
        value = if (!has) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = com.arsdportal.data.ProfileImages.readBytes(context, signature)
                    if (bytes == null) {
                        null
                    } else {
                        val bounds = android.graphics.BitmapFactory.Options().apply {
                            inJustDecodeBounds = true
                        }
                        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                        var sample = 1
                        val maxDim = 512
                        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                            sample *= 2
                        }
                        val opts = android.graphics.BitmapFactory.Options().apply {
                            inSampleSize = sample
                        }
                        android.graphics.BitmapFactory
                            .decodeByteArray(bytes, 0, bytes.size, opts)
                            ?.asImageBitmap()
                    }
                }.getOrNull()
            }
        }
    }
    return bitmap
}
