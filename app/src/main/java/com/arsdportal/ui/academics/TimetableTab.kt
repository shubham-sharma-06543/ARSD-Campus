package com.arsdportal.ui.academics

import android.content.Intent
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.arsdportal.AppUiState
import com.arsdportal.R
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
    val initialDay = TimetableCodec.todayIndex().coerceIn(1, 7)

    var selectedDay by rememberSaveable { mutableIntStateOf(initialDay) }
    var weekView by rememberSaveable { mutableStateOf(false) }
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
    var showImportDialog by rememberSaveable { mutableStateOf(false) }
    var exportingIcs by rememberSaveable { mutableStateOf(false) }

    val daySlots = remember(state.classes, selectedDay) {
        TimetableCodec.forDay(state.classes, selectedDay)
    }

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
            item {
                var dayMenuOpen by rememberSaveable { mutableStateOf(false) }
                val dayLabel = if (weekView) {
                    "Week overview (${pluralStringResource(R.plurals.classes, state.classes.size, state.classes.size)})"
                } else {
                    val count = daySlots.size
                    val tag = if (selectedDay == initialDay) " · Today" else ""
                    "${TimetableCodec.dayNames[selectedDay - 1]}$tag ($count)"
                }
                val dayOptions = remember(state.classes, initialDay) {
                    buildList {
                        add(0 to "Week overview (${state.classes.size})")
                        TimetableCodec.dayNames.forEachIndexed { index, name ->
                            val dayIdx = index + 1
                            val cnt = TimetableCodec.forDay(state.classes, dayIdx).size
                            val todayTag = if (dayIdx == initialDay) " (Today)" else ""
                            add(dayIdx to "$name$todayTag · $cnt")
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactDropdownSelector(
                        activeLabel = dayLabel,
                        options = dayOptions,
                        selectedKey = if (weekView) 0 else selectedDay,
                        onSelect = { key ->
                            if (key == 0) weekView = true else {
                                weekView = false
                                selectedDay = key
                            }
                        },
                        accessibilityLabel = "Select timetable day",
                        expanded = dayMenuOpen,
                        onExpandedChange = { dayMenuOpen = it },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = weekView,
                        onClick = { weekView = !weekView },
                        label = { Text("Week") }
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

            if (weekView) {
                val activeDays = (1..7).map { d -> d to TimetableCodec.forDay(state.classes, d) }
                    .filter { it.second.isNotEmpty() }
                if (activeDays.isEmpty()) {
                    item {
                        CleanSurfaceCard {
                            EmptyOrErrorState(
                                title = "Your weekly timetable is empty",
                                body = "Tap Add class to put one in, or open the college department timetable below and add a whole day at once."
                            )
                        }
                    }
                } else {
                    items(activeDays, key = { "day_${it.first}" }) { (dayNum, slots) ->
                        CleanSurfaceCard(onClick = { weekView = false; selectedDay = dayNum }) {
                            Text(
                                text = "${TimetableCodec.dayNames[dayNum - 1]} (${slots.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(6.dp))
                            slots.forEachIndexed { i, slot ->
                                if (i > 0) SubtleDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = slot.subject,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    Text(
                                        text = TimetableCodec.formatRange(slot, is24Hour),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        // A time range is one fact. It used to break after the
                                        // start time at a large text size, leaving "10:20 AM" on
                                        // a line of its own under a subject.
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (daySlots.isEmpty()) {
                item {
                    CleanSurfaceCard {
                        EmptyOrErrorState(
                            title = "No classes on ${TimetableCodec.dayNames[selectedDay - 1]}",
                            body = "Add classes for your own schedule, import from a classmate, or open an official department sheet below."
                        )
                    }
                }
            } else {
                items(daySlots, key = { it.id }) { slot ->
                    CleanSurfaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                                    .semantics(mergeDescendants = true) {}
                            ) {
                                Text(
                                    text = TimetableCodec.formatRange(slot, is24Hour),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = slot.subject,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val meta = listOfNotNull(
                                    slot.type,
                                    slot.room.takeIf { it.isNotBlank() }?.let { "Room $it" },
                                    slot.teacher.takeIf { it.isNotBlank() }
                                ).joinToString(" · ")
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            // Two actions a student has to be able to find without guessing at a
                            // symbol, and one of them deletes. They say what they do.
                            Column(horizontalAlignment = Alignment.End) {
                                TextButton(
                                    onClick = { editingSlotId = slot.id; showEditDialog = true },
                                    // The mark is decoration; the words carry the action, and the
                                    // spoken label names the class so a screen reader says which.
                                    modifier = Modifier.semantics {
                                        contentDescription = "Edit ${slot.subject}"
                                    }
                                ) {
                                    Icon(
                                        Icons.Filled.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Edit")
                                }
                                TextButton(
                                    onClick = { pendingDelete = slot },
                                    modifier = Modifier.semantics {
                                        contentDescription = "Delete ${slot.subject}"
                                    }
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Delete")
                                }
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
            initialDay = editingSlot?.day ?: selectedDay,
            existing = editingSlot,
            allSlots = state.classes,
            knownSubjects = knownSubjects,
            teacherLookup = teacherLookup,
            onDismiss = { showEditDialog = false },
            onSave = { day, start, end, subject, teacher, room, type ->
                onUpsertSlot(editingSlot?.id, day, start, end, subject, teacher, room, type)
                selectedDay = day
                weekView = false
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
