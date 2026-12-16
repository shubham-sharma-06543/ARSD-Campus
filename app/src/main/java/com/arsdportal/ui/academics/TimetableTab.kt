package com.arsdportal.ui.academics

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.semantics.clearAndSetSemantics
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.arsdportal.AppUiState
import com.arsdportal.data.ClashDetector
import com.arsdportal.data.AutoTimetableResult
import com.arsdportal.data.ClassSlot
import com.arsdportal.data.DocumentKind
import com.arsdportal.data.ExportCache
import com.arsdportal.data.InAppDocument
import com.arsdportal.data.TimetableCodec
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactDropdownSelector
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.QrCodeImage
import com.arsdportal.ui.components.SearchBarField
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.StatusBanner
import com.arsdportal.ui.components.SubtleDivider
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun TimetableTab(
    state: AppUiState,
    onUpsertSlot: (String?, Int, String, String, String, String, String, String) -> Unit,
    onDeleteSlot: (String) -> Unit,
    onUndoDelete: () -> Unit,
    onImportTimetable: (String) -> Boolean,
    onRefreshDeptTimetables: () -> Unit,
    onOpenDocument: (InAppDocument) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val is24Hour = android.text.format.DateFormat.is24HourFormat(context)
    var deptQuery by rememberSaveable { mutableStateOf("") }
    var showOfficialSheets by rememberSaveable { mutableStateOf(false) }
    // The slot being edited is remembered by its id, so a rotation keeps editing that slot
    // rather than quietly turning the open form into a new one.
    var editingSlotId by rememberSaveable { mutableStateOf<String?>(null) }
    // The class whose delete has been tapped and is waiting for a yes.
    var pendingDelete by remember { mutableStateOf<ClassSlot?>(null) }
    val editingSlot = remember(editingSlotId, state.classes) {
        editingSlotId?.let { id -> state.classes.firstOrNull { it.id == id } }
    }
    var showEditDialog by rememberSaveable { mutableStateOf(false) }
    var showShareDialog by rememberSaveable { mutableStateOf(false) }
    // Two classes at the same time on the same day. Both are shown and the pair is marked, rather
    // than one quietly winning.
    val clashes = remember(state.classes) { ClashDetector.clashingSlots(state.classes) }
    // Which view of the week is shown. "today" follows the date rather than a day number, so a
    // remembered selection means "today" and not the day it happened to be when it was chosen.
    var viewKey by rememberSaveable { mutableStateOf(VIEW_TODAY) }
    var todayDow by remember { mutableStateOf(TimetableCodec.todayIndex()) }
    // Today rolls over by itself: re-read the date when the screen resumes and just after midnight,
    // so a backgrounded phone or a timezone change cannot leave yesterday's classes under a label
    // that says Today.
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                todayDow = TimetableCodec.todayIndex()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            val now = java.util.Calendar.getInstance()
            val nextMidnight = (now.clone() as java.util.Calendar).apply {
                add(java.util.Calendar.DAY_OF_MONTH, 1)
                set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 1)
            }
            kotlinx.coroutines.delay((nextMidnight.timeInMillis - now.timeInMillis).coerceAtLeast(1000L))
            todayDow = TimetableCodec.todayIndex()
        }
    }
    var showImportDialog by rememberSaveable { mutableStateOf(false) }
    var exportingIcs by rememberSaveable { mutableStateOf(false) }

    val knownSubjects = remember(state.snapshot, state.classes) {
        val set = LinkedHashSet<String>()
        state.snapshot?.papers?.forEach { if (it.paperName.isNotBlank()) set.add(it.paperName.trim()) }
        state.snapshot?.attendance?.forEach { if (it.paperName.isNotBlank()) set.add(it.paperName.trim()) }
        state.classes.forEach { if (it.subject.isNotBlank()) set.add(it.subject.trim()) }
        set.sortedBy { it.lowercase(Locale.US) }
    }

    val teacherLookup = remember(state.snapshot) {
        val map = HashMap<String, String>()
        state.snapshot?.papers?.forEach { p ->
            if (p.paperName.isNotBlank() && p.faculty.isNotBlank()) {
                map[p.paperName.trim().lowercase(Locale.US)] = p.faculty.trim()
            }
        }
        state.snapshot?.attendance?.forEach { a ->
            val key = a.paperName.trim().lowercase(Locale.US)
            if (key.isNotBlank() && a.faculty.isNotBlank() && !map.containsKey(key)) {
                map[key] = a.faculty.trim()
            }
        }
        map
    }

    val courseTokens = remember(state.snapshot) {
        val course = (state.snapshot?.profile?.courseName.orEmpty() + " " + state.snapshot?.profile?.courseCode.orEmpty())
            .uppercase(Locale.US)
        Regex("[A-Z]{3,}").findAll(course)
            .map { it.value }
            .filter { it !in setOf("HONS", "PROG", "PROGRAM", "COURSE", "WITH", "AND") }
            .toSet()
    }

    val sortedDeptLinks = remember(state.deptTimetables, courseTokens, deptQuery) {
        val q = deptQuery.trim().lowercase(Locale.US)
        val filtered = if (q.isEmpty()) state.deptTimetables else {
            state.deptTimetables.filter { it.title.lowercase(Locale.US).contains(q) }
        }
        if (courseTokens.isEmpty()) filtered else {
            filtered.sortedByDescending { link ->
                val upper = link.title.uppercase(Locale.US)
                courseTokens.count { upper.contains(it) }
            }
        }
    }

    PullRefreshHost(
        isRefreshing = state.deptTimetablesLoading,
        onRefresh = onRefreshDeptTimetables,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (state.isOffline) {
                item {
                    StatusBanner(message = "You are offline — personal timetable works normally", isError = false)
                }
            }
            // The sheet the week comes from, named at the top and always visible: which course,
            // semester and section, when the college posted it, and that a wrong guess can be
            // corrected here. Seeing the source before the week is what lets a student catch a
            // sheet from the wrong section before they trust a single row of it.
            item { TimetableSourceCard(sheet = state.autoTimetable, loading = state.autoTimetableLoading) }
            // One line, a count and nothing else. Everything on this screen is a class that matched
            // one of his papers; what did not match is not shown, only counted.
            val unmatched = state.autoTimetable?.unmatchedCells ?: 0
            if (unmatched > 0) {
                item(key = "unmatched_count") {
                    Text(
                        text = "The sheet had $unmatched " +
                            (if (unmatched == 1) "entry that did not match any of your papers, so it is"
                            else "entries that did not match any of your papers, so they are") +
                            " not shown.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .semantics(mergeDescendants = true) {
                                contentDescription = "The sheet had $unmatched " +
                                    (if (unmatched == 1) "entry that did not match any of your papers, so it is"
                                    else "entries that did not match any of your papers, so they are") +
                                    " not shown."
                            }
                    )
                }
            }
            // The way back sits where the class was deleted and stays until another class is
            // deleted or it is used. A message that vanishes after four seconds is not an undo.
            state.lastDeletedSlot?.let { deleted ->
                item(key = "undo_delete") {
                    CleanSurfaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Deleted ${deleted.subject}, ${TimetableCodec.dayNames[deleted.day - 1]} ${TimetableCodec.formatRange(deleted, is24Hour)}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            TextButton(onClick = onUndoDelete) { Text("Undo") }
                        }
                    }
                }
            }

            item {
                // Three actions, two of them as wide as their words. In a Row the weighted
                // "Add class" measured to nothing at 2x text on a 320dp screen, so the only way
                // to add a class disappeared; a FlowRow lets the buttons drop to their own lines.
                androidx.compose.foundation.layout.FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { editingSlotId = null; showEditDialog = true }
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add class")
                    }
                    OutlinedButton(
                        onClick = {
                            if (state.classes.isEmpty()) showImportDialog = true
                            else showShareDialog = true
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.QrCode2,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.classes.isEmpty()) "Import" else "Share timetable")
                    }
                    if (state.classes.isNotEmpty()) {
                        TextButton(onClick = { showImportDialog = true }) {
                            Icon(
                                Icons.Filled.QrCodeScanner,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Import from a classmate")
                        }
                    }
                }
            }

            val weekDays = remember(state.classes) {
                (1..7).map { day -> day to TimetableCodec.forDay(state.classes, day) }
                    .filter { it.second.isNotEmpty() }
            }
            // One selector for the whole screen. Today first and following the date, then only the
            // days that have classes, then the whole week.
            val todayName = TimetableCodec.dayNames.getOrElse(todayDow - 1) { "Today" }
            val todayCount = weekDays.firstOrNull { it.first == todayDow }?.second?.size ?: 0
            val viewOptions = buildList {
                add(VIEW_TODAY to "Today · $todayName ($todayCount)")
                weekDays.filter { it.first != todayDow }.forEach { (day, slots) ->
                    val name = TimetableCodec.dayNames.getOrElse(day - 1) { "Day $day" }
                    add("d$day" to "$name (${slots.size})")
                }
                add(VIEW_WEEK to "Week")
            }
            var viewExpanded by remember { mutableStateOf(false) }
            val selectedView = if (viewOptions.any { it.first == viewKey }) viewKey else VIEW_WEEK
            val shownDays = when (selectedView) {
                VIEW_WEEK -> weekDays
                VIEW_TODAY -> weekDays.filter { it.first == todayDow }
                else -> weekDays.filter { it.first == selectedView.removePrefix("d").toIntOrNull() }
            }
            val shownCount = shownDays.sumOf { it.second.size }
            val statusText = when (selectedView) {
                VIEW_WEEK -> "Week of $todayName. $shownCount classes."
                VIEW_TODAY -> "Today, $todayName. $shownCount classes."
                else -> {
                    val day = selectedView.removePrefix("d").toIntOrNull() ?: 0
                    val name = TimetableCodec.dayNames.getOrElse(day - 1) { "Day $day" }
                    "$name. $shownCount classes."
                }
            }
            item(key = "view_selector") {
                Column {
                    CompactDropdownSelector(
                        activeLabel = viewOptions.first { it.first == selectedView }.second,
                        options = viewOptions,
                        selectedKey = selectedView,
                        onSelect = { viewKey = it },
                        accessibilityLabel = "Which part of the timetable to show",
                        expanded = viewExpanded,
                        onExpandedChange = { viewExpanded = it }
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .semantics {
                                liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite
                            }
                    )
                }
            }
            if (weekDays.isEmpty()) {
                item {
                    CleanSurfaceCard {
                        EmptyOrErrorState(
                            title = "Your weekly timetable is empty",
                            body = "Add a class, import one from a classmate, or open a department sheet below.",
                            actionLabel = "Add a class",
                            onAction = { editingSlotId = null; showEditDialog = true }
                        )
                    }
                }
            } else {
                // The whole week in one scroll, Monday first, with today's heading saying Today.
                // No day picker and no week switch: a week that needs a control to be a week is a
                // list of days.
                shownDays.forEach { (dayNum, slots) ->
                    val dayName = TimetableCodec.dayNames.getOrElse(dayNum - 1) { "Day $dayNum" }
                    item(key = "week_head_$dayNum") {
                        SectionHeader(
                            title = if (dayNum == todayDow) "Today" else dayName,
                            style = MaterialTheme.typography.titleMedium,
                            spaceAbove = 20.dp,
                            modifier = Modifier.semantics { heading() }
                        )
                    }
                    item(key = "week_rows_$dayNum") {
                        CleanSurfaceCard {
                            slots.forEachIndexed { i, slot ->
                                if (i > 0) SubtleDivider()
                                WeekClassRow(
                                    slot = slot,
                                    is24Hour = is24Hour,
                                    clashesWith = clashes[slot.id].orEmpty(),
                                    onEdit = { editingSlotId = slot.id; showEditDialog = true },
                                    onDelete = { pendingDelete = slot }
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader("Official department timetables")
                CleanSurfaceCard {
                    Text(
                        text = "Open your department spreadsheet inside the app and tap + to add classes directly to your schedule.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    // Two long labels side by side do not fit a narrow screen at large text, and a
                    // Row squeezed the second button to nothing: it was laid out zero wide, so it
                    // could not be seen or tapped. FlowRow lets it drop to its own line instead.
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = {
                            if (!showOfficialSheets && state.deptTimetables.isEmpty()) onRefreshDeptTimetables()
                            showOfficialSheets = !showOfficialSheets
                        }) {
                            Text(if (showOfficialSheets) "Hide sheets" else "Open department sheets")
                        }
                        TextButton(onClick = onRefreshDeptTimetables, enabled = !state.deptTimetablesLoading) {
                            Text("Refresh")
                        }
                    }
                    if (state.deptTimetablesLoading) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    state.deptTimetablesError?.let { err ->
                        Spacer(Modifier.height(8.dp))
                        StatusBanner(message = err, isError = state.deptTimetables.isEmpty())
                    }
                    if (showOfficialSheets) {
                        Spacer(Modifier.height(8.dp))
                        if (state.deptTimetables.isEmpty() && !state.deptTimetablesLoading) {
                            Text(
                                text = "No department spreadsheets cached yet. Tap Refresh or check your connection.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (state.deptTimetables.isNotEmpty()) {
                            SearchBarField(
                                query = deptQuery,
                                onQueryChange = { deptQuery = it },
                                placeholder = "Filter department or course (e.g. BCOM, CS)",
                                clearDescription = "Clear department filter",
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            sortedDeptLinks.forEachIndexed { idx, link ->
                                if (idx > 0) SubtleDivider()
                                val matchedCourse = courseTokens.isNotEmpty() &&
                                    courseTokens.any { link.title.uppercase(Locale.US).contains(it) }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable {
                                            onOpenDocument(
                                                InAppDocument(
                                                    title = link.title,
                                                    url = link.url,
                                                    sourceLabel = "ARSD Timetable",
                                                    kind = if (link.url.endsWith(".xlsx", true)) DocumentKind.XLSX else DocumentKind.AUTO
                                                )
                                            )
                                        }
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = link.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    if (matchedCourse && idx == 0) {
                                        Surface(
                                            shape = MaterialTheme.shapes.extraSmall,
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = "Course match",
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

    if (showEditDialog) {
        SlotEditorDialog(
            initialDay = editingSlot?.day ?: TimetableCodec.todayIndex().coerceIn(1, 7),
            existing = editingSlot,
            allSlots = state.classes,
            knownSubjects = knownSubjects,
            teacherLookup = teacherLookup,
            onDismiss = { showEditDialog = false },
            onSave = { day, start, end, subject, teacher, room, type ->
                onUpsertSlot(editingSlot?.id, day, start, end, subject, teacher, room, type)
                showEditDialog = false
            }
        )
    }

    // A class can be deleted in one tap, so the tap asks first and names what is going.
    pendingDelete?.let { slot ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete this class?") },
            text = {
                Text(
                    "${slot.subject}, ${TimetableCodec.dayNames[slot.day - 1]} " +
                        "${TimetableCodec.formatRange(slot, is24Hour)}. You can put it back straight after."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val going = slot
                    pendingDelete = null
                    onDeleteSlot(going.id)
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    if (showShareDialog) {
        val shareUri = remember(state.classes) { TimetableCodec.encodeShareUri(state.classes) }
        AlertDialog(
            onDismissRequest = { showShareDialog = false },
            title = { Text("Share timetable") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QrCodeImage(content = shareUri, sizeDp = 190)
                    Text(
                        text = "Scan or share the link so another ARSD Campus user can import your schedule.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "My ARSD Campus timetable:\n$shareUri")
                    }
                    runCatching { context.startActivity(Intent.createChooser(send, "Share timetable")) }
                }) { Text("Share the calendar file") }
            },
            dismissButton = {
                Row {
                    TextButton(
                        enabled = !exportingIcs,
                        onClick = {
                            scope.launch {
                                exportingIcs = true
                                val icsFile = withContext(Dispatchers.IO) {
                                    runCatching { writeTimetableIcs(context.cacheDir, state.classes) }.getOrNull()
                                }
                                exportingIcs = false
                                if (icsFile != null) {
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", icsFile)
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/calendar"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(send, "Export Save as a calendar file (.ics) calendar")) }
                                    showShareDialog = false
                                } else {
                                    onMessage("Could not export .ics file.")
                                }
                            }
                        }
                    ) { Text(if (exportingIcs) "Exporting..." else "Save as a calendar file (.ics)") }
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(shareUri))
                        onMessage("Timetable link copied.")
                        showShareDialog = false
                    }) { Text("Copy") }
                    TextButton(onClick = { showShareDialog = false }) { Text("Close") }
                }
            }
        )
    }

    if (showImportDialog) {
        var importText by rememberSaveable { mutableStateOf("") }
        var importError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import timetable") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it; importError = null },
                        label = { Text("Paste timetable link or code") },
                        isError = importError != null,
                        supportingText = importError?.let { msg -> { Text(msg) } },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (onImportTimetable(importText)) {
                        showImportDialog = false
                    } else {
                        importError = "Invalid or corrupted timetable code."
                    }
                }) { Text("Import from a classmate") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
            }
        )
    }
}

private fun writeTimetableIcs(cacheDir: File, slots: List<ClassSlot>): File {
    val exportDir = ExportCache.dir(cacheDir)
    val outFile = File(exportDir, "arsd-timetable.ics")
    val dayByDay = arrayOf("MO", "TU", "WE", "TH", "FR", "SA", "SU")
    val cal = java.util.Calendar.getInstance()
    val sb = StringBuilder()
    sb.appendLine("BEGIN:VCALENDAR")
    sb.appendLine("VERSION:2.0")
    sb.appendLine("PRODID:-//ARSD Campus//Student Timetable//EN")
    slots.forEachIndexed { idx, slot ->
        val dayCode = dayByDay.getOrElse(slot.day - 1) { "MO" }
        val targetDow = if (slot.day == 7) java.util.Calendar.SUNDAY else slot.day + 1
        val eventCal = (cal.clone() as java.util.Calendar).apply {
            while (get(java.util.Calendar.DAY_OF_WEEK) != targetDow) {
                add(java.util.Calendar.DAY_OF_MONTH, 1)
            }
        }
        val ymd = String.format(
            Locale.US,
            "%04d%02d%02d",
            eventCal.get(java.util.Calendar.YEAR),
            eventCal.get(java.util.Calendar.MONTH) + 1,
            eventCal.get(java.util.Calendar.DAY_OF_MONTH)
        )
        val sCompact = slot.start.replace(":", "") + "00"
        val eCompact = slot.end.replace(":", "") + "00"
        sb.appendLine("BEGIN:VEVENT")
        sb.appendLine("UID:arsd-$idx-${slot.id}@arsdcampus.local")
        sb.appendLine("SUMMARY:${slot.subject.replace("\n", " ")} (${slot.type})")
        sb.appendLine("DTSTART;TZID=Asia/Kolkata:${ymd}T$sCompact")
        sb.appendLine("DTEND;TZID=Asia/Kolkata:${ymd}T$eCompact")
        sb.appendLine("RRULE:FREQ=WEEKLY;BYDAY=$dayCode")
        if (slot.room.isNotBlank()) sb.appendLine("LOCATION:Room ${slot.room.replace("\n", " ")}")
        if (slot.teacher.isNotBlank()) sb.appendLine("DESCRIPTION:Faculty: ${slot.teacher.replace("\n", " ")}")
        sb.appendLine("END:VEVENT")
    }
    sb.appendLine("END:VCALENDAR")
    outFile.writeText(sb.toString(), Charsets.UTF_8)
    return outFile
}

/**
 * One class in the week: the time, the paper, and where and with whom, on one stop.
 *
 * The two actions say what they do in words rather than in a symbol, and each spoken label names
 * the class, so a reader knows which row a button belongs to before tapping it.
 */
@Composable
private fun WeekClassRow(
    slot: ClassSlot,
    is24Hour: Boolean,
    clashesWith: List<String> = emptyList(),
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var sheetOpen by remember { mutableStateOf(false) }
    val meta = listOfNotNull(
        slot.type.takeIf { it.isNotBlank() },
        slot.room.takeIf { it.isNotBlank() }?.let { "Room $it" },
        slot.teacher.takeIf { it.isNotBlank() }
    ).joinToString(" · ")
    val spoken = buildString {
        append(TimetableCodec.formatRange(slot, is24Hour))
        append(". ")
        append(slot.subject)
        if (meta.isNotBlank()) { append(". "); append(meta) }
        if (clashesWith.isNotEmpty()) {
            append(". Clashes with ")
            append(clashesWith.joinToString(" and "))
            append(" at the same time")
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = {}, onLongClick = { sheetOpen = true })
            .semantics(mergeDescendants = true) {
                contentDescription = spoken
                customActions = listOf(
                    androidx.compose.ui.semantics.CustomAccessibilityAction("Edit") { onEdit(); true },
                    androidx.compose.ui.semantics.CustomAccessibilityAction("Delete") { onDelete(); true }
                )
            }
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(
            Modifier
                .weight(1f)
                .padding(end = 8.dp)
        ) {
            Text(
                text = TimetableCodec.formatRange(slot, is24Hour),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                // A time range is one fact; it does not break after the start time.
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = slot.subject,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (meta.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (clashesWith.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Clashes with " + clashesWith.joinToString(" and ") + " at the same time",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        // The three-dot button is for sighted users only: the custom actions above already give a
        // screen reader both verbs, so this is cleared from the tree and is not a focus stop.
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

    // The same two verbs for a sighted user, by the button above or a long press on the row.
    if (sheetOpen) {
        AlertDialog(
            onDismissRequest = { sheetOpen = false },
            title = { Text(slot.subject) },
            text = { Text("What would you like to do with this class?") },
            confirmButton = {
                TextButton(onClick = { sheetOpen = false; onEdit() }) { Text("Edit") }
            },
            dismissButton = {
                TextButton(onClick = { sheetOpen = false; onDelete() }) { Text("Delete") }
            }
        )
    }
}

/**
 * Where the week came from: the course, semester and section the college's sheet was read for,
 * and when it was posted.
 *
 * Always visible rather than tucked into a menu, because a sheet for the wrong section looks
 * exactly like a sheet for the right one and the student is the only one who can tell. Nothing is
 * claimed before the sheet has been read: the card says that instead.
 */
@Composable
private fun TimetableSourceCard(sheet: AutoTimetableResult?, loading: Boolean) {
    CleanSurfaceCard {
        if (sheet == null || sheet.courseLabel.isBlank()) {
            Text(
                text = if (loading) {
                    "Reading the college's timetable sheet..."
                } else {
                    "The college's timetable sheet has not been read yet. Pull to refresh."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@CleanSurfaceCard
        }
        val where = listOfNotNull(
            sheet.courseLabel.takeIf { it.isNotBlank() },
            "Semester ${sheet.semester}".takeIf { sheet.semester > 0 },
            sheet.section.takeIf { it.isNotBlank() }?.let { "Section $it" }
        ).joinToString(" · ")
        Text(
            text = where,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription = "Timetable from $where"
            }
        )
        val posted = sheet.sourceUpdatedAt.ifBlank {
            sheet.fetchedAt.takeIf { it > 0 }
                ?.let {
                    java.text.SimpleDateFormat("d MMM, h:mm a", java.util.Locale.getDefault())
                        .format(java.util.Date(it))
                }
                .orEmpty()
        }
        if (posted.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Posted $posted",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        // When the sheet was read, not only when it was posted. A timetable that is a week old and
        // a timetable read an hour ago look identical without this line.
        val readAt = sheet.fetchedAt.takeIf { it > 0 }?.let {
            java.text.SimpleDateFormat("d MMM, h:mm a", java.util.Locale.getDefault())
                .format(java.util.Date(it))
        }
        if (!readAt.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Read from the college's sheet $readAt. It is fetched once a day; pull to " +
                    "refresh for a fresh copy.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = "Sheet read $readAt. Fetched once a day; pull to refresh."
                }
            )
        }
        // What was read and what was assumed, in words. The picker works these out carefully and
        // then used to say nothing about them, so a student had no way to tell an assumed section
        // from a printed one.
        Spacer(Modifier.height(4.dp))
        // One sentence, chosen by what actually happened. When the portal printed a semester it says
        // so; when the app worked one out from the part and the term it says that instead, because
        // two sentences that contradict each other are worse than none.
        val readFromPortal = if (sheet.semesterWasDerived) {
            "Your course is read from your portal record. The semester was worked out from your part " +
                "and the current term, because the portal does not print one" +
                (if (sheet.semester > 0) ", and is semester ${sheet.semester}." else ".")
        } else {
            buildString {
                append("Course and semester are read from your portal record")
                if (sheet.semester > 0) append(", semester ${sheet.semester}")
                append(".")
            }
        }
        Text(
            text = readFromPortal,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = readFromPortal }
        )
        sheet.warnings.filter { it.isNotBlank() }.forEach { warning ->
            Spacer(Modifier.height(2.dp))
            Text(
                text = warning,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = warning }
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Wrong course, semester or section? Change it in the sheet settings on this screen.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** The view that follows the date rather than a day number. */
private const val VIEW_TODAY = "today"

/** The whole week, Monday first. */
private const val VIEW_WEEK = "week"
