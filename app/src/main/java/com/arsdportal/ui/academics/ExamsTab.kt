package com.arsdportal.ui.academics

import com.arsdportal.ui.theme.ArsdIcons
import com.arsdportal.data.ExportCache
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.provider.CalendarContract
import androidx.core.content.FileProvider
import com.arsdportal.AppUiState
import com.arsdportal.data.DocumentKind
import com.arsdportal.data.ExamEntry
import com.arsdportal.data.ExamsRepository
import com.arsdportal.data.InAppDocument
import com.arsdportal.data.PortalClient
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactDropdownSelector
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.SearchBarField
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.StatusBanner
import com.arsdportal.ui.components.formatRelativeSyncTime
import com.arsdportal.ui.theme.LocalSemanticColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import com.arsdportal.ui.components.TappableIconButton

@Composable
internal fun ExamsTab(
    state: AppUiState,
    onRefreshExams: () -> Unit,
    onOpenDocument: (InAppDocument) -> Unit,
    onOpenWebPortal: (String, String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sem = LocalSemanticColors.current
    val exams = state.exams
    val studentCourse = state.snapshot?.profile?.let { it.courseName.ifBlank { it.courseCode } }.orEmpty()
    var sheetFilter by rememberSaveable { mutableStateOf("") }
    var sheetType by rememberSaveable { mutableStateOf("ALL") }
    var sheetTypeMenuOpen by rememberSaveable { mutableStateOf(false) }

    val examDateFormatter = remember {
        SimpleDateFormat("EEEE, d MMM yyyy", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }
    }

    val sheetTypeOptions = remember(studentCourse) {
        buildList {
            add("ALL" to "All sheets")
            if (studentCourse.isNotBlank()) add("MY" to "My course")
            add("NEP_CORE" to "NEP 2022 Core")
            add("NEP_ELEC" to "NEP Electives (GE/DSE/AEC/SEC/VAC)")
            add("CBCS" to "CBCS (Old)")
        }
    }
    val activeSheetTypeLabel = sheetTypeOptions.firstOrNull { it.first == sheetType }?.second ?: "All sheets"

    val catalog = exams?.catalog.orEmpty()
    val allSheets = exams?.allSheets.orEmpty()
    val trimmed = sheetFilter.trim()
    val matchedCatalog = remember(catalog, trimmed) {
        if (trimmed.isEmpty() || catalog.isEmpty()) emptyList()
        else catalog.filter {
            it.code.contains(trimmed, ignoreCase = true) ||
                it.paperName.contains(trimmed, ignoreCase = true) ||
                it.sheet.contains(trimmed, ignoreCase = true)
        }.take(35)
    }
    val examsFetchedAt = exams?.fetchedAt ?: 0L
    val examsEntries = exams?.entries.orEmpty()
    val now = remember(examsFetchedAt, examsEntries.size) { System.currentTimeMillis() }
    val datedUpcoming = remember(examsEntries, now) { ExamsRepository.upcomingExams(examsEntries, now) }
    val undated = remember(examsEntries) { examsEntries.filter { it.whenMillis <= 0L } }
    val upcoming = remember(datedUpcoming, undated) { datedUpcoming + undated }
    val exportableUpcoming = remember(upcoming) { upcoming.filter { it.whenMillis > 0L && !it.unsettled } }
    var exportingAllIcs by rememberSaveable { mutableStateOf(false) }
    val past = remember(examsEntries, now) { examsEntries.filter { it.whenMillis in 1 until now } }
    val filteredSheets = remember(allSheets, sheetType, trimmed, studentCourse) {
        val byType = when (sheetType) {
            "MY" -> if (studentCourse.isBlank()) allSheets else {
                allSheets.filter { ExamsRepository.scoreSheet(it.label, studentCourse, it.url) > 0 }
            }
            "NEP_CORE" -> allSheets.filter {
                it.url.contains("/NEP/", true) &&
                    !it.label.contains("Elective", true) &&
                    !it.label.contains("Enhancement", true) &&
                    !it.label.contains("Value Addition", true) &&
                    !it.label.contains("Skill Based", true)
            }
            "NEP_ELEC" -> allSheets.filter {
                it.label.contains("Elective", true) ||
                    it.label.contains("Enhancement", true) ||
                    it.label.contains("Value Addition", true) ||
                    it.label.contains("Skill Based", true)
            }
            "CBCS" -> allSheets.filter { it.url.contains("CBCS", true) }
            else -> allSheets
        }
        val matched = if (trimmed.isEmpty()) byType else {
            byType.filter { it.label.contains(trimmed, ignoreCase = true) }
        }
        if (studentCourse.isBlank()) matched
        else matched.sortedByDescending { ExamsRepository.scoreSheet(it.label, studentCourse) }
    }

    fun openExamCalendar(entry: ExamEntry) {
        val calIntent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, "${entry.paperName.ifBlank { entry.code }} Exam")
            putExtra(CalendarContract.Events.DESCRIPTION, "ARSD / DU Exam")
            if (entry.whenMillis > 0L) {
                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, entry.whenMillis)
                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, entry.whenMillis + 3L * 60 * 60 * 1000L)
            }
        }
        runCatching { context.startActivity(calIntent) }.onFailure {
            Toast.makeText(context, "No calendar app found on this phone.", Toast.LENGTH_SHORT).show()
        }
    }

    PullRefreshHost(isRefreshing = state.examBusy, onRefresh = onRefreshExams, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (state.examBusy) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            if (state.isOffline) {
                StatusBanner(
                    message = "You are offline — showing saved exam dates",
                    isError = false,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "exams_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                                .semantics(mergeDescendants = true) {
                                    customActions = listOf(
                                        CustomAccessibilityAction("Refresh exam dates") {
                                            onRefreshExams()
                                            true
                                        }
                                    )
                                }
                        ) {
                            Text(
                                text = "DU Exam Date Sheets",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.semantics { heading() }
                            )
                            val meta = buildList {
                                if (exams != null && exams.fetchedAt > 0L) add(formatRelativeSyncTime(exams.fetchedAt))
                                if (exams != null && exams.sheetsRead.isNotEmpty()) {
                                    val count = exams.sheetsRead.size
                                    add("$count ${if (count == 1) "sheet" else "sheets"} checked")
                                }
                            }.joinToString(" · ")
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TappableIconButton(onClick = onRefreshExams, enabled = !state.examBusy) {
                            Icon(ArsdIcons.Refresh, contentDescription = "Refresh exam dates")
                        }
                    }
                }

                if (catalog.isNotEmpty() || allSheets.isNotEmpty()) {
                    item(key = "all_sheets_search") {
                        SearchBarField(
                            query = sheetFilter,
                            onQueryChange = { sheetFilter = it },
                            placeholder = "Search paper code, subject, or NEP sheet",
                            clearDescription = "Clear exam search",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (matchedCatalog.isNotEmpty()) {
                        item(key = "sec_catalog_hits") {
                            SectionHeader("Extracted papers matching \"$trimmed\" (${matchedCatalog.size})")
                        }
                        itemsIndexed(matchedCatalog, key = { idx, it -> "cat_${idx}_${it.code}|${it.dateText}|${it.sheetUrl}" }) { _, entry ->
                            ExamEntryCard(
                                entry = entry,
                                dateFormatter = examDateFormatter,
                                isPast = false,
                                onOpenPdf = {
                                    if (entry.sheetUrl.isNotBlank()) {
                                        onOpenDocument(
                                            InAppDocument(
                                                title = entry.sheet,
                                                url = entry.sheetUrl,
                                                sourceLabel = "DU Exam Date Sheet",
                                                kind = DocumentKind.PDF
                                            )
                                        )
                                    }
                                },
                                onAddToCalendar = if (entry.whenMillis > 0L) {
                                    { openExamCalendar(entry) }
                                } else null
                            )
                        }
                }

                if (exams == null || exams.entries.isEmpty()) {
                    item(key = "exams_empty") {
                        EmptyOrErrorState(
                            title = if (state.examBusy) "Checking DU date sheets..." else "No matched exam dates",
                            body = state.examProblem ?: "Tap Check date sheets to match your subjects against DU's official schedules.",
                            actionLabel = if (!state.examBusy) "Check date sheets" else null,
                            onAction = onRefreshExams
                        )
                    }
                } else {

                    if (upcoming.isNotEmpty()) {
                        item(key = "sec_upcoming") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                SectionHeader("Upcoming exams")
                                if (exportableUpcoming.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            enabled = !exportingAllIcs,
                                            onClick = {
                                                scope.launch {
                                                    exportingAllIcs = true
                                                    try {
                                                        val result = withContext(Dispatchers.IO) {
                                                            runCatching {
                                                                val exportDir = ExportCache.dir(context)
                                                                val icsFile = File(exportDir, "arsd_upcoming_exams.ics")
                                                                val fmtUtc = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply {
                                                                    timeZone = TimeZone.getTimeZone("UTC")
                                                                }
                                                                val ics = buildString {
                                                                    appendLine("BEGIN:VCALENDAR")
                                                                    appendLine("VERSION:2.0")
                                                                    appendLine("PRODID:-//ARSD Campus//Exam Schedule//EN")
                                                                    exportableUpcoming.forEach { e ->
                                                                        appendLine("BEGIN:VEVENT")
                                                                        appendLine("UID:${e.code}-${e.whenMillis}@arsdcampus")
                                                                        appendLine("DTSTART:${fmtUtc.format(Date(e.whenMillis))}")
                                                                        appendLine("DTEND:${fmtUtc.format(Date(e.whenMillis + 3L * 3600_000L))}")
                                                                        val escapedPaper = com.arsdportal.data.IcsText.escape(e.paperName.ifBlank { "Exam paper" })
                                                                        appendLine("SUMMARY:$escapedPaper Exam")
                                                                        appendLine("DESCRIPTION:ARSD / DU Exam")
                                                                        appendLine("END:VEVENT")
                                                                    }
                                                                    appendLine("END:VCALENDAR")
                                                                }
                                                                icsFile.writeText(ics)
                                                                FileProvider.getUriForFile(
                                                                    context,
                                                                    "${context.packageName}.fileprovider",
                                                                    icsFile
                                                                )
                                                            }.getOrNull()
                                                        }
                                                        if (result != null) {
                                                            val calView = Intent(Intent.ACTION_VIEW).apply {
                                                                setDataAndType(result, "text/calendar")
                                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                            }
                                                            runCatching { context.startActivity(calView) }
                                                                .onFailure { exportableUpcoming.firstOrNull()?.let(::openExamCalendar) }
                                                        } else {
                                                            exportableUpcoming.firstOrNull()?.let(::openExamCalendar)
                                                        }
                                                    } finally {
                                                        exportingAllIcs = false
                                                    }
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Icon(
                                                imageVector = ArsdIcons.EventAvailable,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(if (exportingAllIcs) "Preparing calendar..." else "Add all to calendar")
                                        }
                                    }
                                }
                            }
                        }
                        itemsIndexed(upcoming, key = { idx, it -> "up_${idx}_${it.code}|${it.dateText}|${it.sheetUrl}" }) { _, entry ->
                            ExamEntryCard(
                                entry = entry,
                                dateFormatter = examDateFormatter,
                                isPast = false,
                                onOpenPdf = {
                                    if (entry.sheetUrl.isNotBlank()) {
                                        onOpenDocument(
                                            InAppDocument(
                                                title = entry.sheet,
                                                url = entry.sheetUrl,
                                                sourceLabel = "DU Exam Date Sheet",
                                                kind = DocumentKind.PDF
                                            )
                                        )
                                    }
                                },
                                onAddToCalendar = if (entry.whenMillis > 0L) {
                                    { openExamCalendar(entry) }
                                } else null
                            )
                        }
                    }

                    if (past.isNotEmpty()) {
                        item(key = "sec_past") { SectionHeader("Completed exams") }
                        itemsIndexed(past, key = { idx, it -> "past_${idx}_${it.code}|${it.dateText}|${it.sheetUrl}" }) { _, entry ->
                            ExamEntryCard(
                                entry = entry,
                                dateFormatter = examDateFormatter,
                                isPast = true,
                                onOpenPdf = {
                                    if (entry.sheetUrl.isNotBlank()) {
                                        onOpenDocument(
                                            InAppDocument(
                                                title = entry.sheet,
                                                url = entry.sheetUrl,
                                                sourceLabel = "DU Exam Date Sheet",
                                                kind = DocumentKind.PDF
                                            )
                                        )
                                    }
                                },
                                onAddToCalendar = null
                            )
                        }
                    }

                    if (exams.missing.isNotEmpty()) {
                        item(key = "sec_missing") {
                            CleanSurfaceCard(borderColor = sem.warning) {
                                Text(
                                    text = if (exams.skippedSheets.isNotEmpty()) "Some sheets could not be checked" else "Papers not matched",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = sem.warning
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "No date has been published yet for: ${exams.missing.joinToString(", ")}. The college's own sheets are below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                val allSheetsList = allSheets
                if (allSheetsList.isNotEmpty()) {
                    item(key = "sec_all_sheets") {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SectionHeader("Official DU date sheets (${allSheetsList.size})")
                            CompactDropdownSelector(
                                activeLabel = "Category: $activeSheetTypeLabel",
                                options = sheetTypeOptions,
                                selectedKey = sheetType,
                                onSelect = { sheetType = it },
                                accessibilityLabel = "Filter date sheet category",
                                expanded = sheetTypeMenuOpen,
                                onExpandedChange = { sheetTypeMenuOpen = it },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    if (filteredSheets.isEmpty()) {
                        item(key = "sec_no_sheets_match") {
                            EmptyOrErrorState(
                                title = "No matching date sheets",
                                body = "Try switching Sheet Type or clearing your exam search.",
                                actionLabel = "Reset filter",
                                onAction = {
                                    sheetType = "ALL"
                                    sheetFilter = ""
                                }
                            )
                        }
                    } else {
                        itemsIndexed(filteredSheets, key = { idx, it -> "sheet_${idx}_${it.url}" }) { _, sheet ->
                            val openSheet = {
                                onOpenDocument(
                                    InAppDocument(
                                        title = sheet.label,
                                        url = sheet.url,
                                        sourceLabel = "DU Exam Date Sheet",
                                        kind = DocumentKind.PDF
                                    )
                                )
                            }
                            CleanSurfaceCard(
                                modifier = Modifier
                                    .heightIn(min = 56.dp)
                                    .semantics(mergeDescendants = true) {
                                        customActions = listOf(
                                            CustomAccessibilityAction("Open date sheet PDF") {
                                                openSheet()
                                                true
                                            }
                                        )
                                    },
                                onClick = openSheet
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = ArsdIcons.PictureAsPdf,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = sheet.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "DU Date Sheet PDF",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                val tentative = state.snapshot?.tentative.orEmpty()
                if (tentative.isNotEmpty()) {
                    item(key = "sec_tentative_hdr") {
                        SectionHeader("Tentative exam form selections (${tentative.size})")
                    }
                    itemsIndexed(tentative, key = { idx, it -> "tent_${idx}_${it.paperCode}|${it.preference}|${it.paperName}" }) { _, t ->
                        CleanSurfaceCard(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                            Text(t.paperName, style = MaterialTheme.typography.titleSmall)
                            val meta = listOfNotNull(
                                t.paperType.takeIf { it.isNotBlank() },
                                t.preference.takeIf { it.isNotBlank() }?.let { "Pref: $it" },
                                t.semester.takeIf { it.isNotBlank() }?.let { "Sem $it" }
                            ).joinToString(" · ")
                            if (meta.isNotBlank()) {
                                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                if (state.signedIn) {
                    item(key = "exam_form_btn") {
                        OutlinedButton(
                            onClick = {
                                onOpenWebPortal(
                                    "Tentative Exam Form",
                                    PortalClient.URL_STUDENT + "Std_Tentative_Exam_Form_New.aspx",
                                    true
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = ArsdIcons.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Open the college exam form")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExamEntryCard(
    entry: ExamEntry,
    dateFormatter: SimpleDateFormat,
    isPast: Boolean,
    onOpenPdf: () -> Unit,
    onAddToCalendar: (() -> Unit)?
) {
    val dateLabel = if (entry.whenMillis > 0L) dateFormatter.format(Date(entry.whenMillis)) else entry.dateText
    val daysLeft = ExamsRepository.istDaysUntil(entry.whenMillis)
    val countdown = when {
        isPast -> "Completed"
        entry.whenMillis <= 0L -> ""
        daysLeft <= 0 -> "Today"
        daysLeft == 1 -> "Tomorrow"
        else -> "In $daysLeft days"
    }
    val urgent = !isPast && entry.whenMillis > 0L && daysLeft <= 2
    CleanSurfaceCard(
        borderColor = if (urgent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        onClick = if (entry.sheetUrl.isNotBlank()) onOpenPdf else null,
        modifier = Modifier.semantics {
            val actions = buildList {
                if (entry.sheetUrl.isNotBlank()) {
                    add(
                        CustomAccessibilityAction("Open exam date sheet") {
                            onOpenPdf()
                            true
                        }
                    )
                }
                if (onAddToCalendar != null && !entry.unsettled) {
                    add(
                        CustomAccessibilityAction("Add to calendar") {
                            onAddToCalendar()
                            true
                        }
                    )
                }
            }
            if (actions.isNotEmpty()) customActions = actions
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                // The countdown sits on its own line above the paper's name, right-aligned, so
                // it lands in the same place on every card. Beside the name it drifted with the
                // length of the name: at 1.5x a long paper wrapped to three lines and the chip
                // ended up floating in the middle of the title.
                if (countdown.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = when {
                                urgent -> MaterialTheme.colorScheme.primaryContainer
                                isPast -> MaterialTheme.colorScheme.surfaceContainerHigh
                                else -> MaterialTheme.colorScheme.secondaryContainer
                            }
                        ) {
                            Text(
                                text = countdown,
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    urgent -> MaterialTheme.colorScheme.onPrimaryContainer
                                    isPast -> MaterialTheme.colorScheme.onSurfaceVariant
                                    else -> MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    text = entry.paperName.ifBlank { "Exam paper" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isPast) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    // "9:30 am" is one fact, so it must not break across lines as "9:30" and
                    // "am" when the text is large. A non-breaking space inside the time keeps it
                    // whole; the separator is the only place a line may break.
                    text = listOf(
                        dateLabel,
                        entry.timeText.trim().replace(" ", "\u00A0")
                    ).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isPast) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                )
                if (entry.unsettled) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Semester not shown on this date sheet row; double check before scheduling.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            // A row the sheet leaves unsettled could be another semester's sitting or another
            // paper, so it is not offered for the calendar.
            if (onAddToCalendar != null && !entry.unsettled) {
                TappableIconButton(onClick = onAddToCalendar) {
                    Icon(
                        imageVector = ArsdIcons.DateRange,
                        contentDescription = "Add ${entry.paperName.ifBlank { entry.code }} exam to calendar"
                    )
                }
            }
        }
    }
}
