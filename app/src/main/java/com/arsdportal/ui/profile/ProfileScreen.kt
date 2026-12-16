package com.arsdportal.ui.profile

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.runtime.produceState
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.arsdportal.AppUiState
import com.arsdportal.R
import com.arsdportal.data.PdfExportOutcome
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SectionSwitchRow
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.components.saveBytesToDownloads
import com.arsdportal.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The You tab: his record, in two halves, and the way out of the app's own settings.
 *
 * The two halves are chosen in the bottom bar, not in this screen, so the screen draws whichever
 * half it is handed. Both halves end in the same short More section, because the tab's two jobs are
 * his record and his papers, and neither of them owns the settings.
 */
@Composable
fun ProfileScreen(
    state: AppUiState,
    onOpenSettings: () -> Unit,
    onOpenCampusHub: () -> Unit = {},
    onOpenRecordSection: (String) -> Unit = {},
    onOpenWebPortal: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onOpenAboutAndLegal: () -> Unit = {},
    onOpenCalendar: () -> Unit,
    onExportPdf: suspend () -> PdfExportOutcome,
    onSignOut: () -> Unit,
    onMessage: (String) -> Unit,
    onRefresh: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {},
    /** 0 is Student Profile, 1 is Papers & Faculties. The bottom bar owns the choice. */
    half: Int = 0
) {
    val snap = state.snapshot
    val p = snap?.profile
    val context = LocalContext.current
    val shareTitle = stringResource(R.string.you_share_summary)
    val scope = rememberCoroutineScope()
    var exporting by rememberSaveable { mutableStateOf(false) }
    var confirmLogout by rememberSaveable { mutableStateOf(false) }
    var byFaculty by rememberSaveable { mutableStateOf(false) }

    PullRefreshHost(
        isRefreshing = state.syncing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            // A little more room at the bottom than at the sides, so the last row of a long list
            // ends above the tab bar instead of flush against it.
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                ProfileHeader(
                    name = p?.name.orEmpty(),
                    roll = p?.collegeRoll.orEmpty(),
                    course = p?.courseName.orEmpty(),
                    hasPhoto = state.hasPhoto
                )
            }

            if (half == 1) {
                // Papers and faculty are one list read from two ends, so the second half of You is
                // one screen with a two-way switch rather than two destinations in the bottom bar.
                item {
                    SectionSwitchRow(
                        labels = listOf("Papers", "Faculty"),
                        selectedIndex = if (byFaculty) 1 else 0,
                        onSelect = { byFaculty = it == 1 },
                        testTag = "you_papers_sections"
                    )
                }
                val papers = snap?.papers.orEmpty().filter {
                    it.paperCode.isNotBlank() || it.paperName.isNotBlank()
                }
                papersAndFacultyItems(papers, byFaculty)
            } else {
                studentProfileItems(
                    state = state,
                    onOpenGroup = onOpenRecordSection,
                    onOpenWebPortal = onOpenWebPortal
                )
            }

            // His own links, on the More side because they are not part of his college record. One
            // row per destination, each showing the handle or the address so he knows what he is
            // about to open, and none of them opening inside the app. The Telegram channel is not
            // here: its address is not in this repository or in the app's feed, so it waits for a
            // confirmed URL rather than being guessed.
            item {
                SectionHeader("Connect")
                CleanSurfaceCard {
                    Text(
                        text = "These open outside the app, in your browser or in that service's own app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.small)
                    )
                    SubtleDivider()
                    ConnectRow(
                        service = "Email",
                        shown = "shubham.ss06543@gmail.com",
                        url = com.arsdportal.data.LegalContent.DEVELOPER_EMAIL
                    )
                    SubtleDivider()
                    ConnectRow(
                        service = "LinkedIn",
                        shown = "in/shubham-sharma-fullstack",
                        url = CONNECT_LINKEDIN
                    )
                    SubtleDivider()
                    ConnectRow(
                        service = "GitHub",
                        shown = "github.com/shubham-sharma-06543",
                        url = CONNECT_GITHUB
                    )
                    SubtleDivider()
                    ConnectRow(
                        service = "Portfolio",
                        shown = "shubham-sharma-06543.github.io",
                        url = CONNECT_PORTFOLIO
                    )
                    SubtleDivider()
                    ConnectRow(
                        service = "Instagram",
                        shown = "@btw.shubh.544",
                        url = CONNECT_INSTAGRAM
                    )
                }
            }

            // The same More section under both halves: campus pages in one row, then the app's own
            // settings, then the way out. Seven rows, one screen.
            item {
                SectionHeader(stringResource(R.string.you_section_more))
                CleanSurfaceCard {
                    CompactActionRow(
                        title = stringResource(R.string.you_campus_title),
                        subtitle = stringResource(R.string.you_campus_subtitle),
                        icon = Icons.Filled.AccountBalance,
                        onClick = onOpenCampusHub
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = if (exporting) stringResource(R.string.you_export_busy) else stringResource(R.string.you_export_title),
                        subtitle = stringResource(R.string.you_export_subtitle),
                        icon = Icons.Filled.Share,
                        // Nothing synced, nothing to export: the row says so before the tap rather
                        // than after it.
                        enabled = state.snapshot != null,
                        disabledReason = stringResource(R.string.you_export_disabled),
                        onClick = {
                            if (exporting) return@CompactActionRow
                            scope.launch {
                                exporting = true
                                val outcome = onExportPdf()
                                exporting = false
                                when (outcome) {
                                    is PdfExportOutcome.Ready -> {
                                        // The PDF is written inside the app's own cache, where a
                                        // student cannot find it in Files and Android may delete it.
                                        // A copy goes to Downloads/ARSD Campus, and the share sheet
                                        // still opens on the file; the message says where the copy is.
                                        val bytes = withContext(Dispatchers.IO) {
                                            runCatching { outcome.file.readBytes() }.getOrNull()
                                        }
                                        if (bytes != null) {
                                            val stamp = java.text.SimpleDateFormat(
                                                "yyyy-MM-dd",
                                                java.util.Locale.US
                                            ).format(java.util.Date())
                                            val saved = saveBytesToDownloads(
                                                context,
                                                "ARSD-Campus-record-$stamp.pdf",
                                                "application/pdf",
                                                bytes
                                            )
                                            onMessage(
                                                saved.getOrNull()
                                                    ?: "The PDF was made but a copy could not be saved in Downloads."
                                            )
                                        } else {
                                            onMessage("The PDF was made but could not be copied to Downloads.")
                                        }
                                        runCatching {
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
                                    }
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
                        icon = Icons.Filled.Description,
                        onClick = onOpenCalendar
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
                        title = stringResource(R.string.you_about_legal_title),
                        subtitle = stringResource(R.string.you_about_legal_subtitle),
                        icon = Icons.Filled.Description,
                        onClick = onOpenAboutAndLegal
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
                Spacer(Modifier.height(Spacing.betweenCards))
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

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text(stringResource(R.string.you_logout_confirm_title)) },
            text = { Text(stringResource(R.string.you_logout_confirm_body)) },
            confirmButton = {
                TextButton(onClick = { confirmLogout = false; onSignOut() }) {
                    Text(stringResource(R.string.you_logout_title), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text(stringResource(R.string.you_cancel)) }
            }
        )
    }
}

/**
 * Three facts and a face: who the portal says he is, and nothing else.
 *
 * It does not open anything. Everything that used to sit behind it is a half of this tab now, one
 * tap away in the bottom bar, so an identity line that was also a button would be a second way to
 * the same place.
 */
@Composable
private fun ProfileHeader(
    name: String,
    roll: String,
    course: String,
    hasPhoto: Boolean
) {
    CleanSurfaceCard(
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
    ) {
        // Initials come from the name the portal printed. When it printed none there is no avatar
        // letter to invent, so the circle is left out rather than filled with a made-up one.
        val initials = name.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .map { it.first().uppercaseChar() }
            .joinToString("")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.touchTarget)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically
        ) {
            val photo = rememberProfileBitmap(hasPhoto, signature = false)
            if (photo != null) {
                Image(
                    bitmap = photo,
                    // The header is one stop that reads the three facts; the picture is not a fact
                    // of its own on a screen where it is the only decoration.
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                )
                Spacer(Modifier.width(Spacing.betweenCards))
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
                Spacer(Modifier.width(Spacing.betweenCards))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = name.ifBlank { stringResource(R.string.you_no_name) },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (roll.isNotBlank()) {
                    Text(
                        text = "Roll number $roll",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (course.isNotBlank()) {
                    Text(
                        text = course,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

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
                        android.graphics.BitmapFactory
                            .decodeByteArray(bytes, 0, bytes.size)
                            ?.asImageBitmap()
                    }
                }.getOrNull()
            }
        }
    }
    return bitmap
}

// The three addresses the About screen already opens, read from there rather than retyped, plus the
// Instagram handle he gave. GitHub is the profile, which is the page About opens, not this repository.
private const val CONNECT_LINKEDIN = "https://www.linkedin.com/in/shubham-sharma-fullstack/"
private const val CONNECT_GITHUB = "https://github.com/shubham-sharma-06543"
private const val CONNECT_PORTFOLIO = "https://shubham-sharma-06543.github.io/"
private const val CONNECT_INSTAGRAM = "https://www.instagram.com/btw.shubh.544/"

/**
 * One destination, named, with what it will open underneath. No icon-only rows: a service name is the
 * label, and the address is what he can recognise before he taps.
 */
@Composable
private fun ConnectRow(service: String, shown: String, url: String) {
    val uriHandler = LocalUriHandler.current
    CompactActionRow(
        title = service,
        subtitle = shown,
        // No chevron: a chevron promises a screen inside the app, and this leaves it.
        showsChevron = false,
        onClick = { runCatching { uriHandler.openUri(url) } }
    )
}
