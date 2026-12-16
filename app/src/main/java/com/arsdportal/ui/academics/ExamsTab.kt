package com.arsdportal.ui.academics

import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.arsdportal.AppUiState
import com.arsdportal.R
import com.arsdportal.data.DocumentKind
import com.arsdportal.data.ExamEntry
import com.arsdportal.data.ExamsRepository
import com.arsdportal.data.ExportCache
import com.arsdportal.data.InAppDocument
import com.arsdportal.data.PortalClient
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactDropdownSelector
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.SearchBarField
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.StatusBanner
import com.arsdportal.ui.components.TappableIconButton
import com.arsdportal.ui.components.formatRelativeSyncTime
import com.arsdportal.ui.theme.LocalSemanticColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
        runCatching { context.startActivity(calIntent) }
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
                                .semantics(mergeDescendants = true) {}
                        ) {
                            Text(
                                text = "DU Exam Date Sheets",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            // Read outside the builder: a plural lookup cannot be called from
                            // inside one.
                            val sheetsRead = exams?.sheetsRead?.size ?: 0
                            val sheetsReadText = if (sheetsRead > 0) {
                                pluralStringResource(R.plurals.nep_sheets, sheetsRead, sheetsRead)
                            } else ""
                            val meta = buildList {
                                if (exams != null && exams.fetchedAt > 0L) add(formatRelativeSyncTime(exams.fetchedAt))
                                if (sheetsReadText.isNotBlank()) add(sheetsReadText)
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
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh exam dates")
                        }
                    }
                }

                val catalog = exams?.catalog.orEmpty()
                val allSheets = exams?.allSheets.orEmpty()
                if (catalog.isNotEmpty() || allSheets.isNotEmpty()) {
                    item(key = "du_date_sheet_note") {
                    // A sentence that is always there, so it is not a live region: it is read
                    // when the student reaches it, not announced over the screen.
                    Text(
                        text = "These dates are read from the official DU date sheet. Confirm them on the DU website before you rely on them.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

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

                val trimmed = sheetFilter.trim()
                if (trimmed.isNotEmpty() && catalog.isNotEmpty()) {
                    val matchedCatalog = catalog.filter {
                        it.code.contains(trimmed, ignoreCase = true) ||
                            it.paperName.contains(trimmed, ignoreCase = true) ||
                            it.sheet.contains(trimmed, ignoreCase = true)
                    }.take(35)
                    if (matchedCatalog.isNotEmpty()) {
                        item(key = "sec_catalog_hits") {
                            SectionHeader("Papers in the date sheets that match \"$trimmed\" (${matchedCatalog.size})")
                        }
                        items(matchedCatalog, key = { "cat_${it.code}|${it.dateText}|${it.sheetUrl}" }) { entry ->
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
                                onAddToCalendar = { openExamCalendar(entry) }
                            )
                        }
                    }
                }

                if (exams == null || exams.entries.isEmpty()) {
                    item(key = "exams_empty") {
                        EmptyOrErrorState(
                            title = if (state.examBusy) "Reading DU date sheets..." else "No matched exam dates",
                            body = state.examProblem ?: "Tap Refresh to check exam.du.ac.in for your registered paper codes.",
                            actionLabel = if (!state.examBusy) "Check date sheets" else null,
                            onAction = onRefreshExams
                        )
                    }
                } else {
                    val now = System.currentTimeMillis()
                    val upcoming = ExamsRepository.upcomingExams(exams.entries, now)
                    val past = exams.entries.filter { it.whenMillis in 1 until now }
                    // A paper with no date is a row like any other, carrying its own name. Absence
                    // from the list was what made a student believe his paper was unsupported, so
                    // nothing about the list may be silently shorter than his paper list.
                    val missingPapers = exams.missing.map { code ->
                        val trimmed = code.trim()
                        val name = state.snapshot?.papers
                            ?.firstOrNull { it.paperCode.trim() == trimmed }
                            ?.paperName
                            ?.takeIf { it.isNotBlank() }
                        trimmed to (name ?: trimmed)
                    }

                    // The sheets that were read are named once, at the top: a student can see what
                    // the app actually looked at before he reads any date, and a sheet that was
                    // dropped is named here rather than being invisible.
                    if (exams.sheetsRead.isNotEmpty() || exams.skippedSheets.isNotEmpty()) {
                        item(key = "sheets_read") {
                            Text(
                                text = buildString {
                                    if (exams.sheetsRead.isNotEmpty()) {
                                        append("Checked ")
                                        append(exams.sheetsRead.size)
                                        append(if (exams.sheetsRead.size == 1) " sheet: " else " sheets: ")
                                        append(exams.sheetsRead.joinToString(", "))
                                        append(".")
                                    }
                                    if (exams.skippedSheets.isNotEmpty()) {
                                        if (isNotEmpty()) append(" ")
                                        append(
                                            if (exams.skippedSheets.size == 1) "One sheet"
                                            else "${exams.skippedSheets.size} sheets"
                                        )
                                        append(" could not be read: ")
                                        append(exams.skippedSheets.joinToString(", "))
                                        append(".")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }

                    // Which sitting this list is for, said once: the folder name is the only place
                    // the season is stated, and a student should not have to read it.
                    if (exams.seasonLabel.isNotBlank()) {
                        item(key = "exam_season") {
                            Text(
                                text = "These are the ${exams.seasonLabel} exams.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }

                    // Which sheet the list came from, and which version of it, said once. Nothing
                    // inside these PDFs says "tentative" or "rescheduled", so the version marks are
                    // the only way a stale sheet can be seen rather than trusted.
                    if (exams.sheetVersions.isNotEmpty()) {
                        item(key = "sheet_versions") {
                            val described = exams.sheetVersions.map { v ->
                                val marks = ArrayList<String>()
                                if (v.fileDated.isNotBlank()) marks.add("file dated ${v.fileDated}")
                                if (v.printedOn.isNotBlank()) marks.add("printed ${v.printedOn}")
                                if (marks.isEmpty()) v.label else v.label + " (" + marks.joinToString(", ") + ")"
                            }
                            Text(
                                text = "Read from " + described.joinToString("; ") + ".",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }

                    // A sheet whose headings came out garbled is named here, once, next to the list
                    // of sheets that were read. Its dates are real and are in the list below; what is
                    // missing is the heading, and saying so is the difference between a sheet the
                    // app could not read and a sheet the university did not print.
                    if (exams.garbledSheets.isNotEmpty()) {
                        item(key = "sheets_garbled") {
                            Text(
                                text = "The headings on " +
                                    (if (exams.garbledSheets.size == 1) "this sheet" else "these sheets") +
                                    " could not be read, so course and section names may be missing: " +
                                    exams.garbledSheets.joinToString(", ") +
                                    ". Their dates and paper codes were readable and are below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }

                    if (upcoming.isNotEmpty()) {

                        item(key = "sec_upcoming") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                SectionHeader("Upcoming exams")
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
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
                                                            upcoming.forEach { e ->
                                                                if (e.whenMillis > 0L) {
                                                                    appendLine("BEGIN:VEVENT")
                                                                    appendLine("UID:${e.code}-${e.whenMillis}@arsdcampus")
                                                                    appendLine("DTSTART:${fmtUtc.format(Date(e.whenMillis))}")
                                                                    appendLine("DTEND:${fmtUtc.format(Date(e.whenMillis + 3L * 3600_000L))}")
                                                                    appendLine(
                                                                        "SUMMARY:" + com.arsdportal.data.IcsText.escape(
                                                                            "${e.paperName.ifBlank { "Exam paper" }} Exam"
                                                                        )
                                                                    )
                                                                    appendLine("DESCRIPTION:ARSD / DU Exam")
                                                                    appendLine("END:VEVENT")
                                                                }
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
                                                        .onFailure { upcoming.firstOrNull()?.let(::openExamCalendar) }
                                                } else {
                                                    upcoming.firstOrNull()?.let(::openExamCalendar)
                                                }
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Add all upcoming exams to calendar; when the calendar file cannot be opened, say: The calendar file could not be opened, so only the first exam was added. | falls back to one exam with no word to the student")
                                    }
                                }
                            }
                        }
                        items(upcoming, key = { "up_${it.code}|${it.dateText}|${it.sheetUrl}" }) { entry ->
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
                                onAddToCalendar = { openExamCalendar(entry) }
                            )
                        }
                    }

                    if (missingPapers.isNotEmpty()) {
                        items(missingPapers, key = { "missing_${it.first}" }) { (code, name) ->
                            ExamMissingRow(name = name, code = code)
                        }
                    }

                    if (past.isNotEmpty()) {
                        item(key = "sec_past") { SectionHeader("Completed exams") }
                        items(past, key = { "past_${it.code}|${it.dateText}|${it.sheetUrl}" }) { entry ->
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

                    if (exams.unusableCodes.isNotEmpty()) {
                        item(key = "sec_unusable") {
                            CleanSurfaceCard(borderColor = sem.warning) {
                                Text(
                                    text = "Papers with a code the sheets cannot use",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = sem.warning
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    // The code on the portal is not the shape the university
                                    // prints, so no date can be found for these papers. Saying
                                    // so is the difference between "no exam" and "could not look".
                                    text = "These papers have a code the university's date sheets do not print, so no date can be found for them: ${exams.unusableCodes.joinToString(", ")}. The college's own sheets are below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (exams.missing.isNotEmpty()) {
                    }
                }

                val allSheetsList = exams?.allSheets.orEmpty()
                if (allSheetsList.isNotEmpty()) {
                    item(key = "sec_all_sheets") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // The header shares this row with a selector that had a fixed
                            // 156dp width, so at 320dp and at a large text size the heading was
                            // clipped. The heading takes what is left, and the selector keeps a
                            // floor instead of a fixed width.
                            SectionHeader(
                                "Official DU date sheets (${allSheetsList.size})",
                                modifier = Modifier.weight(1f)
                            )
                            CompactDropdownSelector(
                                activeLabel = activeSheetTypeLabel,
                                options = sheetTypeOptions,
                                selectedKey = sheetType,
                                onSelect = { sheetType = it },
                                accessibilityLabel = "Filter date sheet category",
                                expanded = sheetTypeMenuOpen,
                                onExpandedChange = { sheetTypeMenuOpen = it },
                                modifier = Modifier.widthIn(min = 140.dp)
                            )
                        }
                    }
                    val byType = when (sheetType) {
                        "MY" -> if (studentCourse.isBlank()) allSheetsList else {
                            allSheetsList.filter { ExamsRepository.scoreSheet(it.label, studentCourse) > 0 }
                        }
                        "NEP_CORE" -> allSheetsList.filter {
                            it.url.contains("/NEP/", true) &&
                                !it.label.contains("Elective", true) &&
                                !it.label.contains("Enhancement", true) &&
                                !it.label.contains("Value Addition", true) &&
                                !it.label.contains("Skill Based", true)
                        }
                        "NEP_ELEC" -> allSheetsList.filter {
                            it.label.contains("Elective", true) ||
                                it.label.contains("Enhancement", true) ||
                                it.label.contains("Value Addition", true) ||
                                it.label.contains("Skill Based", true)
                        }
                        "CBCS" -> allSheetsList.filter { it.url.contains("CBCS", true) }
                        else -> allSheetsList
                    }
                    val filteredSheets = (if (trimmed.isEmpty()) byType else {
                        byType.filter { it.label.contains(trimmed, ignoreCase = true) }
                    }).let { list ->
                        if (studentCourse.isBlank()) list
                        else list.sortedByDescending { ExamsRepository.scoreSheet(it.label, studentCourse) }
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
                        items(filteredSheets, key = { "sheet_${it.url}" }) { sheet ->
                            CleanSurfaceCard(
                                onClick = {
                                    onOpenDocument(
                                        InAppDocument(
                                            title = sheet.label,
                                            url = sheet.url,
                                            sourceLabel = "exam.du.ac.in",
                                            kind = DocumentKind.PDF
                                        )
                                    )
                                }
                            ) {
                                Text(
                                    text = sheet.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "PDF from exam.du.ac.in",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                val tentative = state.snapshot?.tentative.orEmpty()
                if (tentative.isNotEmpty()) {
                    item(key = "sec_tentative_hdr") {
                        SectionHeader("Tentative exam form selections (${tentative.size})")
                    }
                    items(tentative, key = { "tent_${it.paperCode}|${it.preference}|${it.paperName}" }) { t ->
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
                        TextButton(onClick = {
                            onOpenWebPortal(
                                "Tentative Exam Form",
                                PortalClient.URL_STUDENT + "Std_Tentative_Exam_Form_New.aspx",
                                true
                            )
                        }) {
                            Text("Open the college exam form")
                        }
                    }
                }
            }
        }
    }
}

/**
 * A paper the sheets did not carry a date for, shown where its date would have been. It says the one
 * thing that is true - no date has been published yet - and it says which paper, so a student is
 * never left believing his paper is unsupported.
 */
@Composable
private fun ExamMissingRow(name: String, code: String) {
    val sem = MaterialTheme.colorScheme
    CleanSurfaceCard(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        borderColor = sem.outline
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            color = sem.onSurface
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "No exam date has been published for this paper yet.",
            style = MaterialTheme.typography.bodySmall,
            color = sem.onSurfaceVariant
        )
        if (code.isNotBlank() && code != name) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = code,
                style = MaterialTheme.typography.bodySmall,
                color = sem.onSurfaceVariant
            )
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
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
        isPast || entry.whenMillis <= 0L -> ""
        daysLeft <= 0 -> "Today"
        daysLeft == 1 -> "Tomorrow"
        else -> "In $daysLeft days"
    }
    // The calendar action exists only when the callback is present and the row is settled: an exam
    // the sheet leaves unsettled may belong to another semester, so it is not offered. The three
    // routes below are all built from that same condition, so none of them can drift from it.
    val canAddToCalendar = onAddToCalendar != null && !entry.unsettled
    var sheetOpen by remember { mutableStateOf(false) }
    // One stop per exam. The card itself is the single accessibility node, so a screen reader reads
    // the exam once, in the order a student asks the question: the date, which paper, which shift,
    // then how far away it is. The calendar action rides on that same node as a custom action, so the
    // three sighted-or-spoken routes are one stop rather than three, and the whole card merges its
    // children instead of exposing the title and the date as separate fragments.
    //
    // The countdown is computed here and nowhere else: it is deliberately absent from the list keys
    // and from any remembered state, because it changes every midnight and a key that carried it
    // would rebuild the row for no reason.
    val interaction = if (canAddToCalendar) {
        Modifier
            // A long press only: an empty onClick here would swallow the card's own tap, which opens
            // the date sheet.
            .pointerInput(Unit) { detectTapGestures(onLongPress = { sheetOpen = true }) }
            .semantics {
                customActions = listOf(
                    androidx.compose.ui.semantics.CustomAccessibilityAction("Add to calendar") {
                        onAddToCalendar?.invoke(); true
                    }
                )
            }
    } else Modifier
    CleanSurfaceCard(
        modifier = interaction.semantics(mergeDescendants = true) {},
        onClick = if (entry.sheetUrl.isNotBlank()) onOpenPdf else null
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
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isPast) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = entry.paperName.ifBlank { "Exam paper" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isPast) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                if (entry.timeText.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = entry.timeText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (countdown.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = countdown,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (entry.unsettled) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "This row does not print a semester, so it may belong to another semester.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (entry.semesterCarried) {
                    Spacer(Modifier.height(4.dp))
                    // The date and the code are on the row; the semester came from the block above
                    // it. Saying which fact came from the layout is what keeps a carried row
                    // honest without hiding it.
                    Text(
                        text = "The sheet does not print a semester on this row; it is the same as the rows above it in this block.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            // Sighted users get the same action from a small button, cleared from the accessibility
            // tree so it is not announced twice and is not an extra focus stop, or by a long press.
            if (canAddToCalendar) {
                Text(
                    text = "⋮",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { sheetOpen = true }
                        .clearAndSetSemantics { }
                )
            }
        }
    }
    if (sheetOpen) {
        val sheetState = androidx.compose.material3.rememberModalBottomSheetState()
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = { sheetOpen = false },
            sheetState = sheetState
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text(
                    text = entry.paperName.ifBlank { "Exam paper" },
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = { sheetOpen = false; onAddToCalendar?.invoke() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Add to calendar") }
            }
        }
    }
}
