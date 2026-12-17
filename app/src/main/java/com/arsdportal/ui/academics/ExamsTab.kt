package com.arsdportal.ui.academics

import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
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
import com.arsdportal.ui.theme.Spacing
import androidx.compose.ui.semantics.customActions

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
                verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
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
                                .padding(end = Spacing.insideCard)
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
                        itemsIndexed(matchedCatalog, key = { index, item -> "cat_${item.code}|${item.dateText}|${item.sheetUrl}#$index" }) { _, entry ->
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

                    // One provenance line, not three. It used to be three separate stops - "Checked
                    // 4 sheets: A, B, C", "These are the December 2026 exams", "Read from A
                    // (printed ...); B" - which announced the same sheet names twice and the season
                    // twice, and each was its own focus stop. A student hears the sitting, the
                    // sheets and their versions once, in one breath.
                    val provenance = provenanceLine(exams)
                    if (provenance.isNotBlank()) {
                        item(key = "exam_provenance") {
                            Text(
                                text = provenance,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(horizontal = Spacing.tight)
                                    .semantics(mergeDescendants = true) {}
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
                                modifier = Modifier.padding(horizontal = Spacing.tight)
                            )
                        }
                    }

                    if (upcoming.isNotEmpty()) {

                        item(key = "sec_upcoming") {
                            Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                                SectionHeader("Upcoming exams")
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(Spacing.insideCard)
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
                                        // The label a student reads. A reviewer's note about what the
                                        // button should do when the calendar file fails had been pasted
                                        // into it, so the button read as an instruction to the developer.
                                        Text("Add all upcoming exams to calendar")
                                    }
                                }
                            }
                        }
                        itemsIndexed(upcoming, key = { index, item -> "up_${item.code}|${item.dateText}|${item.sheetUrl}#$index" }) { _, entry ->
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
                            // A paper whose sheet prints no sitting time has a published date and no
                            // time, so "no exam date has been published" would be false for it. It
                            // gets its own sentence, and only ever one of the two.
                            ExamMissingRow(
                                name = name,
                                code = code,
                                noPrintedTime = exams.noTimePapers.any {
                                    it.paperCode.trim() == code.trim()
                                }
                            )
                        }
                    }

                    if (past.isNotEmpty()) {
                        item(key = "sec_past") { SectionHeader("Completed exams") }
                        itemsIndexed(past, key = { index, item -> "past_${item.code}|${item.dateText}|${item.sheetUrl}#$index" }) { _, entry ->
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
                                Spacer(Modifier.height(Spacing.tight))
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
                        itemsIndexed(filteredSheets, key = { index, item -> "sheet_${item.url}#$index" }) { _, sheet ->
                            CleanSurfaceCard(
                                modifier = Modifier.semantics(mergeDescendants = true) {},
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
                    itemsIndexed(tentative, key = { index, item -> "tent_${item.paperCode}|${item.preference}|${item.paperName}#$index" }) { _, t ->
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
 * The one line that says which sitting this list is for, which sheets it was read from, how old each
 * one is, and what could not be read - in that order, once, with no sheet name twice.
 *
 * It is built here rather than in the layout so the wording can be read and tested as a sentence: the
 * tab reads it aloud as one stop, and a line that repeats itself is heard as two facts.
 */
internal fun provenanceLine(exams: com.arsdportal.data.ExamResult): String {
    val parts = ArrayList<String>()
    if (exams.seasonLabel.isNotBlank()) parts.add("These are the ${exams.seasonLabel} exams.")
    val described = ArrayList<String>()
    if (exams.sheetVersions.isNotEmpty()) {
        for (v in exams.sheetVersions) {
            val marks = ArrayList<String>()
            if (v.fileDated.isNotBlank()) marks.add("file dated ${v.fileDated}")
            if (v.printedOn.isNotBlank()) marks.add("printed ${v.printedOn}")
            described.add(if (marks.isEmpty()) v.label else v.label + " (" + marks.joinToString(", ") + ")")
        }
    } else {
        // An older cached result carries the names without their versions.
        described.addAll(exams.sheetsRead)
    }
    if (described.isNotEmpty()) {
        parts.add(
            "Checked " + described.size + (if (described.size == 1) " sheet: " else " sheets: ") +
                described.joinToString("; ") + "."
        )
    }
    if (exams.excludedNonRegular > 0) {
        parts.add(
            "${exams.excludedNonRegular} " +
                (if (exams.excludedNonRegular == 1) "sitting is" else "sittings are") +
                " for SOL or NCWEB students only and " +
                (if (exams.excludedNonRegular == 1) "is" else "are") + " not shown."
        )
    }
    if (exams.skippedSheets.isNotEmpty()) {
        parts.add(
            (if (exams.skippedSheets.size == 1) "One sheet" else "${exams.skippedSheets.size} sheets") +
                " could not be read: " + exams.skippedSheets.joinToString(", ") + "."
        )
    }
    if (exams.noTimePapers.isNotEmpty()) {
        // A paper whose sheet prints no time has a date in the file and no sitting the app can put
        // in front of him, so it is not shown. It is named here with that reason: a paper that goes
        // quietly missing is the failure this line exists to prevent.
        val named = exams.noTimePapers.take(4).joinToString(", ") { "${it.paperCode} on ${it.sheet}" }
        val rest = exams.noTimePapers.size - 4
        parts.add(
            "The sheets print no sitting time for " + named +
                (if (rest > 0) " and $rest more" else "") +
                ", so no date is shown for " +
                (if (exams.noTimePapers.size == 1) "that paper." else "those papers.")
        )
    }
    return parts.joinToString(" ")
}

/**
 * A paper the sheets did not carry a date for, shown where its date would have been. It says the one
 * thing that is true - no date has been published yet - and it says which paper, so a student is
 * never left believing his paper is unsupported.
 */
@Composable
private fun ExamMissingRow(name: String, code: String, noPrintedTime: Boolean = false) {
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
        Spacer(Modifier.height(Spacing.hairline))
        // One sentence or the other, never both: the date is missing, or the time is.
        Text(
            text = if (noPrintedTime) {
                "The sheet does not print a sitting time for this paper, so no time is shown."
            } else {
                "No exam date has been published for this paper yet."
            },
            style = MaterialTheme.typography.bodySmall,
            color = sem.onSurfaceVariant
        )
        if (code.isNotBlank() && code != name) {
            Spacer(Modifier.height(Spacing.hairline))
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
    // One countdown for the whole app: Home's exam card calls the same function.
    val countdown = if (isPast) "" else ExamsRepository.examCountdown(entry.whenMillis)
    // The calendar action exists when the caller offers it. It used to be hidden for rows the sheet
    // "left unsettled", but nothing ever set that flag - it was hardcoded false - so the condition
    // claimed a check that never happened. A row whose semester was carried rather than printed says
    // so in words instead, which is the honest version of the same concern.
    val canAddToCalendar = onAddToCalendar != null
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
                    .padding(end = Spacing.insideCard)
            ) {
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isPast) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(Spacing.hairline))
                Text(
                    text = entry.paperName.ifBlank { "Exam paper" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isPast) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                if (entry.timeText.isNotBlank()) {
                    Spacer(Modifier.height(Spacing.hairline))
                    Text(
                        text = entry.timeText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (countdown.isNotBlank()) {
                    Spacer(Modifier.height(Spacing.hairline))
                    Text(
                        text = countdown,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (entry.nameUnverified) {
                    Spacer(Modifier.height(Spacing.tight))
                    // The sheet prints a name for this code that the portal's own name for the paper
                    // does not match. The row is kept - the code and the date are his - and the
                    // disagreement is named rather than hidden. This flag was parsed and never shown.
                    Text(
                        text = "The sheet prints a different name for this paper's code, so check it against your paper list before you rely on it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (entry.semesterCarried) {
                    Spacer(Modifier.height(Spacing.tight))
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
                // A 48dp square, not a glyph with a height: the touch target was about ten pixels
                // wide. Still cleared from the tree, because the custom action is the screen
                // reader's route to the same verb.
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { sheetOpen = true }
                        .clearAndSetSemantics { },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "⋮",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
    if (sheetOpen) {
        val sheetState = androidx.compose.material3.rememberModalBottomSheetState()
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = { sheetOpen = false },
            sheetState = sheetState
        ) {
            Column(Modifier.fillMaxWidth().padding(Spacing.screen)) {
                Text(
                    text = entry.paperName.ifBlank { "Exam paper" },
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(Spacing.insideCard))
                TextButton(
                    onClick = { sheetOpen = false; onAddToCalendar?.invoke() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = Spacing.touchTarget)
                ) { Text("Add to calendar") }
            }
        }
    }
}
