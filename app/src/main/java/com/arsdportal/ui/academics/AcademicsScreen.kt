package com.arsdportal.ui.academics

import android.app.TimePickerDialog
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arsdportal.AcademicsTab
import com.arsdportal.AppUiState
import com.arsdportal.R
import com.arsdportal.data.AutoElectiveSchedule
import com.arsdportal.data.AutoTimetableClass
import com.arsdportal.data.ClassSlot
import com.arsdportal.data.CollegeWebsiteClient
import com.arsdportal.data.CourseTimetableEngine
import com.arsdportal.data.DataFreshness
import com.arsdportal.data.DocumentKind
import com.arsdportal.data.ExamEntry
import com.arsdportal.data.ExamsRepository
import com.arsdportal.data.InAppDocument
import com.arsdportal.data.MarksRow
import com.arsdportal.data.PortalClient
import com.arsdportal.data.PortalParser
import com.arsdportal.data.QBankMatcher
import com.arsdportal.data.PyqSource
import com.arsdportal.data.QuestionPaperItem
import com.arsdportal.data.StudyNoteItem
import com.arsdportal.data.TimetableCodec
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.QrCodeImage
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.StatusBanner
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.components.formatRelativeSyncTime
import com.arsdportal.ui.components.rememberSpeechReader
import com.arsdportal.ui.components.safeOpenExternalUri
import com.arsdportal.ui.theme.LocalSemanticColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun AcademicsScreen(
    state: AppUiState,
    onSelectSubTab: (AcademicsTab) -> Unit,
    onUpsertSlot: (String?, Int, String, String, String, String, String, String) -> Unit,
    onDeleteSlot: (String) -> Unit,
    onImportTimetable: (String) -> Boolean,
    onRefreshPortal: () -> Unit,
    onRefreshExams: () -> Unit,
    onRefreshDeptTimetables: () -> Unit,
    onOpenDocument: (InAppDocument) -> Unit,
    onMessage: (String) -> Unit,
    onRefreshSyllabi: () -> Unit = {},
    onOpenWebPortal: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onSearchStudyNotes: (String) -> Unit = {},
    onRefreshDuQBank: () -> Unit = {},
    onOpenStudyNote: (StudyNoteItem) -> Unit = {},
    onOpenQBankPaper: (QuestionPaperItem) -> Unit = {},
    onOpenSubjectStudy: (String) -> Unit = {},
    onLoadAutoTimetable: (Boolean, String, Int?, String) -> Unit = { _, _, _, _ -> },
    onImportAutoTimetable: () -> Unit = {}
) {
    // Four things a student actually comes here for. The rest of the old seven tab row
    // sits behind one overflow control, because a tab that holds two lines of text is
    // not a destination, it is noise.
    val tabs = listOf(
        AcademicsTab.MARKS,
        AcademicsTab.PAPERS,
        AcademicsTab.TIMETABLE,
        AcademicsTab.STUDY
    )
    val otherTabs = AcademicsTab.entries.filterNot { it in tabs }
    var moreOpen by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ScrollableTabRow(
                selectedTabIndex = tabs.indexOf(state.academicsTab).coerceAtLeast(0),
                edgePadding = 12.dp,
                modifier = Modifier.weight(1f)
            ) {
                tabs.forEach { tab ->
                    Tab(
                        selected = state.academicsTab == tab,
                        onClick = { onSelectSubTab(tab) },
                        text = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }
            Box {
                IconButton(onClick = { moreOpen = true }) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = "More in Academics",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(expanded = moreOpen, onDismissRequest = { moreOpen = false }) {
                    otherTabs.forEach { tab ->
                        DropdownMenuItem(
                            text = { Text(tab.label) },
                            onClick = {
                                moreOpen = false
                                onSelectSubTab(tab)
                            }
                        )
                    }
                }
            }
        }
        SubtleDivider()

        Crossfade(
            targetState = state.academicsTab,
            animationSpec = tween(durationMillis = 160),
            label = "academics_subtab_fade"
        ) { activeSubTab ->
        when (activeSubTab) {
            AcademicsTab.TIMETABLE -> TimetableTab(
                state = state,
                onUpsertSlot = onUpsertSlot,
                onDeleteSlot = onDeleteSlot,
                onImportTimetable = onImportTimetable,
                onRefreshDeptTimetables = onRefreshDeptTimetables,
                onOpenDocument = onOpenDocument,
                onMessage = onMessage
            )
            AcademicsTab.AUTO_TIMETABLE -> AutoTimetableBetaTab(
                state = state,
                onLoad = onLoadAutoTimetable,
                onImportToPersonal = onImportAutoTimetable,
                onOpenDocument = onOpenDocument
            )
            AcademicsTab.MARKS -> MarksTab(state, onRefreshPortal)
            AcademicsTab.PAPERS -> PapersAndFacultyTab(
                state = state,
                onRefresh = onRefreshPortal,
                onOpenSubjectStudy = onOpenSubjectStudy,
                onOpenSyllabus = { onSelectSubTab(AcademicsTab.SYLLABI) },
                onMessage = onMessage
            )
            AcademicsTab.SYLLABI -> SyllabusTab(state, onRefreshSyllabi, onOpenDocument)
            AcademicsTab.STUDY -> StudyAndPyqTab(
                state = state,
                onSearchNotes = onSearchStudyNotes,
                onRefreshQBank = onRefreshDuQBank,
                onOpenStudyNote = onOpenStudyNote,
                onOpenQBankPaper = onOpenQBankPaper,
                onOpenDocument = onOpenDocument,
                onOpenWebPortal = onOpenWebPortal
            )
            AcademicsTab.EXAMS -> ExamsTab(state, onRefreshExams, onOpenDocument, onOpenWebPortal)
        }
        }
    }
}

@Composable
private fun TimetableTab(
    state: AppUiState,
    onUpsertSlot: (String?, Int, String, String, String, String, String, String) -> Unit,
    onDeleteSlot: (String) -> Unit,
    onImportTimetable: (String) -> Boolean,
    onRefreshDeptTimetables: () -> Unit,
    onOpenDocument: (InAppDocument) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val is24Hour = android.text.format.DateFormat.is24HourFormat(context)
    val initialDay = TimetableCodec.todayIndex().coerceIn(1, 7)

    var selectedDay by rememberSaveable { mutableIntStateOf(initialDay) }
    var weekView by rememberSaveable { mutableStateOf(false) }
    var deptQuery by rememberSaveable { mutableStateOf("") }
    var editingSlot by remember { mutableStateOf<ClassSlot?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showOfficialSheets by remember { mutableStateOf(false) }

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
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (state.isOffline) {
                item {
                    StatusBanner(message = "You are offline — personal timetable works normally", isError = false)
                }
            }
        // Day / Week selector dropdown + quick Week chip (no cramped 8-chip scroll!)
        item {
            var dayMenuOpen by remember { mutableStateOf(false) }
            val dayLabel = if (weekView) {
                "Week overview (${state.classes.size} classes)"
            } else {
                val count = daySlots.size
                val tag = if (selectedDay == initialDay) " · Today" else ""
                "${TimetableCodec.dayNames[selectedDay - 1]}$tag ($count)"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { dayMenuOpen = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = dayLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = dayMenuOpen,
                        onDismissRequest = { dayMenuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Week overview (${state.classes.size})",
                                    fontWeight = if (weekView) FontWeight.Bold else FontWeight.Normal,
                                    color = if (weekView) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            onClick = { weekView = true; dayMenuOpen = false }
                        )
                        TimetableCodec.dayNames.forEachIndexed { index, name ->
                            val dayIdx = index + 1
                            val cnt = TimetableCodec.forDay(state.classes, dayIdx).size
                            val todayTag = if (dayIdx == initialDay) " (Today)" else ""
                            val active = !weekView && selectedDay == dayIdx
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "$name$todayTag · $cnt",
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = { weekView = false; selectedDay = dayIdx; dayMenuOpen = false }
                            )
                        }
                    }
                }
                FilterChip(
                    selected = weekView,
                    onClick = { weekView = !weekView },
                    label = { Text("Week") }
                )
            }
        }

        // Quick action bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { editingSlot = null; showEditDialog = true },
                    modifier = Modifier.weight(1f)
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
                        painter = painterResource(R.drawable.ic_qr_code),
                        contentDescription = null
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.classes.isEmpty()) "Import" else "Share / QR")
                }
                if (state.classes.isNotEmpty()) {
                    IconButton(onClick = { showImportDialog = true }) {
                        Icon(Icons.Filled.Share, contentDescription = "Import shared timetable")
                    }
                }
            }
        }

        if (weekView) {
            val activeDays = (1..6).map { d -> d to TimetableCodec.forDay(state.classes, d) }
                .filter { it.second.isNotEmpty() }
            if (activeDays.isEmpty()) {
                item {
                    CleanSurfaceCard {
                        EmptyOrErrorState(
                            title = "Your weekly timetable is empty",
                            body = "Tap Add class or open an official department Excel sheet below to add classes in 1 tap."
                        )
                    }
                }
            } else {
                itemsIndexed(activeDays, key = { idx, it -> "${idx}_${it.first}" }) { _, (dayNum, slots) ->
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
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
            itemsIndexed(daySlots, key = { idx, it -> "${idx}_${it.id}" }) { _, slot ->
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
                        Row {
                            IconButton(onClick = { editingSlot = slot; showEditDialog = true }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit ${slot.subject}")
                            }
                            IconButton(onClick = { onDeleteSlot(slot.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete ${slot.subject}")
                            }
                        }
                    }
                }
            }
        }

        // Official college department timetables (.xlsx on arsdcollege.ac.in — opened natively inside the app!)
        item {
            SectionHeader("Official department timetables")
            CleanSurfaceCard {
                Text(
                    text = "Open your department spreadsheet inside the app and tap + to add classes directly to your schedule.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        OutlinedTextField(
                            value = deptQuery,
                            onValueChange = { deptQuery = it },
                            placeholder = { Text("Filter department or course (e.g. BCOM, CS)") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = if (deptQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { deptQuery = "" }) {
                                        Icon(Icons.Filled.Clear, contentDescription = "Clear department filter")
                                    }
                                }
                            } else null,
                            singleLine = true,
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

    if (showShareDialog) {
        val shareUri = remember(state.classes) { TimetableCodec.encodeShareUri(state.classes) }
        AlertDialog(
            onDismissRequest = { showShareDialog = false },
            title = { Text("Share timetable") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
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
                }) { Text("Share link") }
            },
            dismissButton = {
                Row {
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
        var importText by remember { mutableStateOf("") }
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
                }) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SlotEditorDialog(
    initialDay: Int,
    existing: ClassSlot?,
    allSlots: List<ClassSlot>,
    knownSubjects: List<String>,
    teacherLookup: Map<String, String>,
    onDismiss: () -> Unit,
    onSave: (Int, String, String, String, String, String, String) -> Unit
) {
    val context = LocalContext.current
    val is24Hour = android.text.format.DateFormat.is24HourFormat(context)
    var day by remember(existing?.id, initialDay) { mutableIntStateOf(initialDay) }
    var subject by remember(existing?.id) { mutableStateOf(existing?.subject ?: "") }
    var start by remember(existing?.id) { mutableStateOf(existing?.start ?: "09:30") }
    var end by remember(existing?.id) { mutableStateOf(existing?.end ?: "10:30") }
    var room by remember(existing?.id) { mutableStateOf(existing?.room ?: "") }
    var teacher by remember(existing?.id) { mutableStateOf(existing?.teacher ?: "") }
    var classType by remember(existing?.id) { mutableStateOf(existing?.type ?: "Theory") }
    var error by remember(existing?.id) { mutableStateOf<String?>(null) }
    var subjectMenuOpen by remember { mutableStateOf(false) }
    var periodMenuOpen by remember { mutableStateOf(false) }

    val duStandardSlots = remember {
        listOf(
            "08:30" to "09:30",
            "09:30" to "10:30",
            "10:30" to "11:30",
            "11:30" to "12:30",
            "12:30" to "13:30",
            "13:30" to "14:30",
            "14:30" to "15:30",
            "15:30" to "16:30",
            "16:30" to "17:30"
        )
    }

    val overlappingSlot = remember(day, start, end, allSlots, existing) {
        val s = TimetableCodec.minutes(start)
        val e = TimetableCodec.minutes(end)
        if (s < 0 || e <= s) null else {
            allSlots.firstOrNull { other ->
                other.id != existing?.id &&
                    other.day == day &&
                    TimetableCodec.minutes(other.start) < e &&
                    TimetableCodec.minutes(other.end) > s
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add class" else "Edit class") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (knownSubjects.isNotEmpty()) {
                    Box {
                        OutlinedButton(
                            onClick = { subjectMenuOpen = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = knownSubjects.firstOrNull { it.equals(subject, true) }
                                    ?: "Pick from registered subjects (${knownSubjects.size})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = subjectMenuOpen,
                            onDismissRequest = { subjectMenuOpen = false }
                        ) {
                            knownSubjects.forEach { s ->
                                val selected = subject.equals(s, ignoreCase = true)
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = s,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        subject = s
                                        error = null
                                        teacherLookup[s.lowercase(Locale.US)]?.let { matchedT ->
                                            teacher = matchedT
                                        }
                                        subjectMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it; error = null },
                    label = { Text("Subject name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Box {
                    val activeStd = duStandardSlots.firstOrNull { it.first == start && it.second == end }
                    OutlinedButton(
                        onClick = { periodMenuOpen = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (activeStd != null) {
                                "Period: ${TimetableCodec.formatDisplay(activeStd.first, is24Hour)}–${TimetableCodec.formatDisplay(activeStd.second, is24Hour)}"
                            } else "Pick standard DU period",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = periodMenuOpen,
                        onDismissRequest = { periodMenuOpen = false }
                    ) {
                        duStandardSlots.forEach { (sSlot, eSlot) ->
                            val selected = start == sSlot && end == eSlot
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "${TimetableCodec.formatDisplay(sSlot, is24Hour)} – ${TimetableCodec.formatDisplay(eSlot, is24Hour)}",
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    start = sSlot
                                    end = eSlot
                                    error = null
                                    periodMenuOpen = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val curMin = TimetableCodec.minutes(start).takeIf { it >= 0 } ?: (9 * 60 + 30)
                            TimePickerDialog(
                                context,
                                { _, h, m ->
                                    start = TimetableCodec.format24(h * 60 + m)
                                    val eMin = TimetableCodec.minutes(end)
                                    if (eMin <= h * 60 + m) {
                                        end = TimetableCodec.format24(h * 60 + m + 60)
                                    }
                                    error = null
                                },
                                curMin / 60,
                                curMin % 60,
                                is24Hour
                            ).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Start: ${TimetableCodec.formatDisplay(start, is24Hour)}")
                    }
                    OutlinedButton(
                        onClick = {
                            val curMin = TimetableCodec.minutes(end).takeIf { it >= 0 } ?: (10 * 60 + 30)
                            TimePickerDialog(
                                context,
                                { _, h, m ->
                                    end = TimetableCodec.format24(h * 60 + m)
                                    error = null
                                },
                                curMin / 60,
                                curMin % 60,
                                is24Hour
                            ).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("End: ${TimetableCodec.formatDisplay(end, is24Hour)}")
                    }
                }

                // Quick duration extenders for 2-hr practical labs
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(60 to "+1 hr", 90 to "+1.5 hr", 120 to "+2 hr").forEach { (mins, label) ->
                        OutlinedButton(
                            onClick = {
                                val sMin = TimetableCodec.minutes(start)
                                if (sMin >= 0) end = TimetableCodec.format24(sMin + mins)
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                        ) { Text(label, style = MaterialTheme.typography.labelMedium) }
                    }
                }

                if (overlappingSlot != null) {
                    Text(
                        text = "Overlaps with ${overlappingSlot.subject} (${TimetableCodec.formatRange(overlappingSlot, is24Hour)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                OutlinedTextField(
                    value = teacher,
                    onValueChange = { teacher = it },
                    label = { Text("Faculty (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Room number (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Class type",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TimetableCodec.classTypes.forEach { t ->
                        FilterChip(
                            selected = classType == t,
                            onClick = { classType = t },
                            label = { Text(t) }
                        )
                    }
                }

                var editorDayMenuOpen by remember { mutableStateOf(false) }
                Text(
                    text = "Day",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box {
                    OutlinedButton(
                        onClick = { editorDayMenuOpen = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = TimetableCodec.dayNames[day - 1],
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = editorDayMenuOpen,
                        onDismissRequest = { editorDayMenuOpen = false }
                    ) {
                        TimetableCodec.dayNames.forEachIndexed { idx, name ->
                            val dayNum = idx + 1
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = name,
                                        fontWeight = if (day == dayNum) FontWeight.Bold else FontWeight.Normal,
                                        color = if (day == dayNum) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = { day = dayNum; editorDayMenuOpen = false }
                            )
                        }
                    }
                }

                error?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (subject.isBlank()) {
                    error = "Enter a subject name."
                    return@TextButton
                }
                if (TimetableCodec.minutes(start) < 0 || TimetableCodec.minutes(end) < 0) {
                    error = "Enter times in 24-hour HH:mm format (e.g. 09:30 and 14:30)."
                    return@TextButton
                }
                if (!TimetableCodec.isValidRange(start, end)) {
                    error = "End time must be after start time."
                    return@TextButton
                }
                onSave(day, start, end, subject, teacher, room, classType)
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun MarksTab(state: AppUiState, onRefresh: () -> Unit) {
    val snap = state.snapshot
    if (snap == null || (snap.marks.isEmpty() && snap.classTest.isEmpty())) {
        PullRefreshHost(isRefreshing = state.syncing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (state.sessionExpired) {
                    item { StatusBanner(message = "Session expired — sign in to refresh marks", isError = true) }
                } else if (state.isOffline || state.freshness == DataFreshness.OFFLINE) {
                    item { StatusBanner(message = "You are offline — showing saved marks", isError = false) }
                }
                item {
                    // Three different situations, three different sentences. "Nothing has
                    // been published" is a fact about the college; "it could not be read"
                    // is a fact about the connection; "not on this phone yet" is a fact
                    // about this install. Telling them apart stops a failed read looking
                    // like an empty record.
                    val neverRead = state.snapshot == null
                    val failed = state.syncError != null || state.sessionExpired
                    EmptyOrErrorState(
                        title = when {
                            neverRead -> "Marks are not on this phone yet"
                            failed -> "Marks could not be read just now"
                            else -> "No marks published yet"
                        },
                        body = when {
                            neverRead -> "Read your record from the college portal to see internal assessment, tutorial and class test marks."
                            failed -> "The portal did not answer with your marks. The next read will try again, and nothing saved has been removed."
                            else -> "Internal assessment, tutorial, and class test marks will appear here once uploaded by your department."
                        },
                        actionLabel = "Refresh",
                        onAction = onRefresh
                    )
                }
            }
        }
        return
    }

    // Merge marks + class test rows so orphan Class Test entries are never hidden.
    val mergedRows = remember(snap.marks, snap.classTest) {
        val usedCtIndices = HashSet<Int>()
        val combined = ArrayList<MarksRow>(snap.marks.size + snap.classTest.size)
        snap.marks.forEach { m ->
            val ctIdx = snap.classTest.indexOfFirst { ctRow ->
                if (m.paperCode.isNotBlank() && ctRow.paperCode.isNotBlank()) {
                    ctRow.paperCode.equals(m.paperCode, ignoreCase = true)
                } else {
                    ctRow.paperName.equals(m.paperName, ignoreCase = true)
                }
            }
            if (ctIdx >= 0) {
                usedCtIndices.add(ctIdx)
                val ct = snap.classTest[ctIdx]
                combined.add(
                    m.copy(
                        classTest = ct.classTest,
                        maxClassTest = ct.maxClassTest,
                        assignment = ct.assignment,
                        maxAssignment = ct.maxAssignment
                    )
                )
            } else {
                combined.add(m)
            }
        }
        snap.classTest.forEachIndexed { idx, ct ->
            if (idx !in usedCtIndices) combined.add(ct)
        }
        combined
    }

    val iaScoredTotal = remember(mergedRows) {
        var got = 0
        var max = 0
        mergedRows.forEach { r ->
            val v = PortalParser.strictInt(r.ia)
            val m = PortalParser.strictInt(r.maxIa)
            if (v != null && m != null && m > 0) {
                got += v
                max += m
            }
        }
        if (max > 0) got to max else null
    }

    PullRefreshHost(isRefreshing = state.syncing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (state.syncing) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            }
            if (state.sessionExpired) {
                item { StatusBanner(message = "Session expired — cached marks shown", isError = true) }
            } else if (state.isOffline || state.freshness == DataFreshness.OFFLINE) {
                item { StatusBanner(message = "You are offline — showing saved marks", isError = false) }
            }
            item {
                val publishedCount = mergedRows.count { it.ia.isNotBlank() || it.classTest.isNotBlank() || it.tu.isNotBlank() }
                CleanSurfaceCard(modifier = Modifier.semantics(mergeDescendants = true) {}) {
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
                                text = "Assessment summary",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$publishedCount of ${mergedRows.size} papers have marks",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (iaScoredTotal != null) {
                            Text(
                                text = "${iaScoredTotal.first} / ${iaScoredTotal.second} IA",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
            val confirmStatus = state.snapshot?.iaConfirmStatus.orEmpty()
            val confirmDate = state.snapshot?.iaConfirmDate.orEmpty()
            if (confirmStatus.isNotBlank() || confirmDate.isNotBlank()) {
                val confirmed = confirmStatus.isNotBlank() && !confirmStatus.equals("nil", ignoreCase = true)
                item(key = "ia_confirm") {
                    CleanSurfaceCard {
                        Text(
                            text = if (confirmed) {
                                "Marks confirmed" + if (confirmDate.isNotBlank()) " on $confirmDate" else ""
                            } else {
                                "Marks not confirmed yet"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = if (confirmed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "The portal says: $confirmStatus" + if (confirmDate.isNotBlank()) ", $confirmDate" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            itemsIndexed(mergedRows, key = { idx, it -> "${idx}_${it.paperCode}|${it.paperName}" }) { _, m ->
                CleanSurfaceCard {
                    Text(
                        text = m.paperName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(10.dp))
                    MarkMetricRow("Internal assessment", m.ia, m.maxIa)
                    SubtleDivider()
                    MarkMetricRow("Tutorial", m.tu, m.maxTu)
                    if (m.classTest.isNotBlank() || m.assignment.isNotBlank()) {
                        SubtleDivider()
                        MarkMetricRow("Class test", m.classTest, m.maxClassTest)
                        if (m.assignment.isNotBlank()) {
                            SubtleDivider()
                            MarkMetricRow("Assignment", m.assignment, m.maxAssignment)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkMetricRow(label: String, value: String, max: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val shown = when {
            value.isBlank() -> "Not published"
            max.isNotBlank() -> "$value / $max"
            else -> value
        }
        Text(
            text = shown,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (value.isNotBlank()) FontWeight.Medium else FontWeight.Normal,
            color = if (value.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PapersAndFacultyTab(
    state: AppUiState,
    onRefresh: () -> Unit,
    onOpenSubjectStudy: (String) -> Unit,
    onOpenSyllabus: () -> Unit,
    onMessage: (String) -> Unit
) {
    val snap = state.snapshot
    val context = LocalContext.current
    if (snap == null) {
        PullRefreshHost(isRefreshing = state.syncing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (state.sessionExpired) {
                    item { StatusBanner(message = "Session expired — sign in to load papers", isError = true) }
                } else if (state.isOffline || state.freshness == DataFreshness.OFFLINE) {
                    item { StatusBanner(message = "You are offline — no saved papers found", isError = false) }
                }
                item {
                    EmptyOrErrorState(
                        title = "No paper details loaded",
                        body = "Refresh from Home to load your registered papers and faculty.",
                        actionLabel = "Refresh",
                        onAction = onRefresh
                    )
                }
            }
        }
        return
    }

    PullRefreshHost(isRefreshing = state.syncing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (state.syncing) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            }
            if (state.sessionExpired) {
                item { StatusBanner(message = "Session expired — cached paper details shown", isError = true) }
            } else if (state.isOffline || state.freshness == DataFreshness.OFFLINE) {
                item { StatusBanner(message = "You are offline — showing saved paper details", isError = false) }
            }
            if (snap.mentor.name.isNotBlank()) {
                item {
                    SectionHeader("Assigned mentor")
                    CleanSurfaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                Modifier
                                    .weight(1f)
                                    .semantics(mergeDescendants = true) {}
                            ) {
                                Text(
                                    text = snap.mentor.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val details = listOf(snap.mentor.department, snap.mentor.email)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                if (details.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = details,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (snap.mentor.email.isNotBlank()) {
                                IconButton(onClick = {
                                    safeOpenExternalUri(context, "mailto:${snap.mentor.email}", onError = onMessage)
                                }) {
                                    Icon(Icons.Filled.Email, contentDescription = "Email mentor ${snap.mentor.name}")
                                }
                            }
                        }
                    }
                }
            }

            item {
                val hdr = if (snap.papers.isNotEmpty()) "Registered papers & faculty (${snap.papers.size})" else "Registered papers & faculty"
                SectionHeader(hdr)
            }
            if (snap.papers.isEmpty()) {
                item {
                    CleanSurfaceCard {
                        Text(
                            text = if (state.syncError != null || state.sessionExpired)
                                "Your papers could not be read just now. The next read will try again."
                            else "No papers or faculty records were returned by the portal.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                itemsIndexed(snap.papers, key = { idx, it -> "${idx}_${it.paperCode}|${it.paperName}" }) { _, p ->
                    CleanSurfaceCard {
                        Column(Modifier.semantics(mergeDescendants = true) {}) {
                            Text(
                                text = p.paperName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            val codeMeta = listOfNotNull(
                                p.paperCode.takeIf { it.isNotBlank() }?.let { "Code $it" },
                                p.section.takeIf { it.isNotBlank() }?.let { "Section $it" },
                                p.maxTheory.takeIf { it.isNotBlank() }?.let { "Max TH $it" },
                                p.maxIa.takeIf { it.isNotBlank() }?.let { "Max IA $it" }
                            ).joinToString(" · ")
                            if (codeMeta.isNotBlank()) {
                                Text(
                                    text = codeMeta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Faculty: ${p.faculty.ifBlank { "Not listed" }}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = { onOpenSubjectStudy(p.paperName) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("Notes & PYQs")
                            }
                            TextButton(
                                onClick = onOpenSyllabus,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("Syllabus")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SyllabusTab(
    state: AppUiState,
    onRefreshSyllabi: () -> Unit,
    onOpenDocument: (InAppDocument) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var levelFilter by rememberSaveable { mutableStateOf("ALL") }
    var levelMenuOpen by remember { mutableStateOf(false) }
    val snap = state.snapshot
    val studentCourse = snap?.profile?.let {
        it.courseName.ifBlank { it.courseCode }
    }.orEmpty()
    val studentSem = snap?.profile?.semester?.trim().orEmpty()
    val studentPaperNames = remember(snap) {
        if (snap == null) emptyList() else {
            (snap.papers.map { it.paperName } +
                snap.attendance.map { it.paperName } +
                snap.tentative.map { it.paperName })
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
        }
    }

    val levelOptions = remember(studentCourse, studentPaperNames) {
        buildList {
            add("ALL" to "All programs")
            if (studentCourse.isNotBlank() || studentPaperNames.isNotEmpty()) {
                add("MY" to "My course & subjects")
            }
            add("UG" to "Undergraduate")
            add("PG" to "Postgraduate")
            add("UGCF" to "UGCF 2022")
        }
    }
    val activeLevelLabel = levelOptions.firstOrNull { it.first == levelFilter }?.second ?: "All programs"

    val matchedMap = remember(state.syllabi, studentCourse, studentSem, studentPaperNames) {
        if (studentCourse.isBlank() && studentPaperNames.isEmpty()) emptyMap()
        else state.syllabi.mapNotNull { item ->
            CollegeWebsiteClient.matchSyllabusItem(item, studentCourse, studentSem, studentPaperNames)
                ?.let { item.url to it }
        }.toMap()
    }

    val filtered = remember(state.syllabi, query, levelFilter, matchedMap) {
        val byLevel = when (levelFilter) {
            "MY" -> state.syllabi.filter { matchedMap.containsKey(it.url) }
            "UG" -> state.syllabi.filter {
                it.url.contains("UNDERGRADUATE", true) || it.course.contains("B.", true)
            }
            "PG" -> state.syllabi.filter {
                it.url.contains("POSTGRADUATE", true) || it.course.contains("M.", true)
            }
            "UGCF" -> state.syllabi.filter {
                it.url.contains("UGCF", true) || it.department.contains("NEP", true) || it.course.contains("UGCF", true)
            }
            else -> state.syllabi
        }
        val q = query.trim()
        val matching = if (q.isEmpty()) byLevel else {
            byLevel.filter { item ->
                item.course.contains(q, true) ||
                    item.department.contains(q, true) ||
                    item.semester.contains(q, true) ||
                    (matchedMap[item.url]?.reason?.contains(q, true) == true)
            }
        }
        matching.sortedByDescending { matchedMap[it.url]?.score ?: 0 }
    }

    val recommendedItems = remember(filtered, matchedMap) {
        filtered.filter { matchedMap.containsKey(it.url) }
    }
    val otherItems = remember(filtered, matchedMap, levelFilter) {
        if (levelFilter == "MY") emptyList() else filtered.filterNot { matchedMap.containsKey(it.url) }
    }
    val defaultPdfHint = remember(studentPaperNames) {
        studentPaperNames.firstOrNull()
            ?.replace(Regex("\\([^)]*\\)"), " ")
            ?.trim()
            .orEmpty()
    }

    PullRefreshHost(isRefreshing = state.syllabiLoading, onRefresh = onRefreshSyllabi, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (state.syllabiLoading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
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
                        placeholder = { Text("Filter course, subject, or semester") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Filled.Clear, contentDescription = "Clear syllabus search")
                                }
                            }
                        } else null,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onRefreshSyllabi, enabled = !state.syllabiLoading) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh syllabus")
                    }
                }
                Box {
                    OutlinedButton(
                        onClick = { levelMenuOpen = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Program: $activeLevelLabel")
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = levelMenuOpen,
                        onDismissRequest = { levelMenuOpen = false }
                    ) {
                        levelOptions.forEach { (key, label) ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = label,
                                        fontWeight = if (levelFilter == key) FontWeight.Bold else FontWeight.Normal,
                                        color = if (levelFilter == key) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = { levelFilter = key; levelMenuOpen = false }
                            )
                        }
                    }
                }
            }

            if (state.isOffline) {
                StatusBanner(
                    message = "You are offline — cached syllabus PDFs open normally",
                    isError = false,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
            if (filtered.isEmpty() && !state.syllabiLoading) {
                EmptyOrErrorState(
                    title = if (state.syllabi.isEmpty()) "No syllabus loaded" else "No matching syllabus",
                    body = if (state.syllabi.isEmpty()) {
                        "Pull down or tap Refresh to fetch official UG, PG, and UGCF-2022 course syllabus PDFs from arsdcollege.ac.in."
                    } else {
                        "Try switching Program or clearing your filter."
                    },
                    actionLabel = if (state.syllabi.isEmpty()) "Load syllabus" else "Clear filter",
                    onAction = {
                        if (state.syllabi.isEmpty()) onRefreshSyllabi() else {
                            query = ""
                            levelFilter = "ALL"
                        }
                    }
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (recommendedItems.isNotEmpty()) {
                        item(key = "my_syllabus_hdr") {
                            SectionHeader("For your course & subjects (${recommendedItems.size})")
                        }
                        itemsIndexed(recommendedItems, key = { idx, it -> "my_${idx}_${it.url}" }) { _, item ->
                            val match = matchedMap[item.url]
                            CleanSurfaceCard(
                                borderColor = MaterialTheme.colorScheme.primary,
                                onClick = {
                                    onOpenDocument(
                                        InAppDocument(
                                            title = item.title,
                                            url = item.url,
                                            sourceLabel = "Course Syllabus PDF",
                                            kind = DocumentKind.PDF,
                                            initialSearchQuery = defaultPdfHint
                                        )
                                    )
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.course,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    if (match != null && match.reason.isNotBlank()) {
                                        Surface(
                                            shape = MaterialTheme.shapes.extraSmall,
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = match.reason,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                val meta = listOf(item.semester, item.department)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                Text(
                                    text = meta.ifBlank { "Open syllabus PDF" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    if (otherItems.isNotEmpty()) {
                        item(key = "syllabi_header") {
                            SectionHeader("Official ARSD & DU syllabus (${otherItems.size})")
                        }
                        itemsIndexed(otherItems, key = { idx, it -> "${idx}_${it.url}" }) { _, item ->
                            CleanSurfaceCard(
                                onClick = {
                                    onOpenDocument(
                                        InAppDocument(
                                            title = item.title,
                                            url = item.url,
                                            sourceLabel = "Course Syllabus PDF",
                                            kind = DocumentKind.PDF
                                        )
                                    )
                                }
                            ) {
                                Text(
                                    text = item.course,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(2.dp))
                                val meta = listOf(item.semester, item.department)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                Text(
                                    text = meta.ifBlank { "Open syllabus PDF" },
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
}

@Composable
private fun StudyAndPyqTab(
    state: AppUiState,
    onSearchNotes: (String) -> Unit,
    onRefreshQBank: () -> Unit,
    onOpenStudyNote: (StudyNoteItem) -> Unit,
    onOpenQBankPaper: (QuestionPaperItem) -> Unit,
    onOpenDocument: (InAppDocument) -> Unit,
    onOpenWebPortal: (String, String, Boolean) -> Unit
) {
    var query by rememberSaveable(state.studyQuery) { mutableStateOf(state.studyQuery) }
    // The question bank list is already narrowed to his papers by the view model, so
    // the default view is his papers rather than the whole university's.
    // Nothing here filters by a code any more: the view model has already matched papers
    // from the library to this student's own papers, by printed name and semester.
    val snap = state.snapshot
    val paperNames = remember(snap) {
        if (snap == null) emptyList() else {
            (snap.papers.map { it.paperName } + snap.attendance.map { it.paperName })
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .take(8)
        }
    }

    PullRefreshHost(
        isRefreshing = state.studyNotesLoading || state.qbankLoading,
        onRefresh = {
            onSearchNotes(query)
            onRefreshQBank()
        },
        modifier = Modifier.fillMaxSize()
    ) {
        Column(Modifier.fillMaxSize()) {
            if (state.studyNotesLoading || state.qbankLoading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search topic or subject notes") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchNotes(query) }),
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear notes search")
                            }
                        }
                    } else null,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                Button(onClick = { onSearchNotes(query) }, enabled = !state.studyNotesLoading) {
                    Text("Find")
                }
            }

            if (paperNames.isNotEmpty() || state.qbankItems.isNotEmpty()) {
                var subjectMenuOpen by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (paperNames.isNotEmpty()) {
                        Box(Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { subjectMenuOpen = true },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val activeSub = paperNames.firstOrNull { it.equals(query, ignoreCase = true) }
                                Text(
                                    text = if (activeSub != null) activeSub else "My subjects (${paperNames.size})",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                            }
                            DropdownMenu(
                                expanded = subjectMenuOpen,
                                onDismissRequest = { subjectMenuOpen = false }
                            ) {
                                paperNames.forEach { subject ->
                                    val cleanSubject = subject.replace(Regex("\\([^)]*\\)"), " ").replace(Regex("\\s+"), " ").trim()
                                    val selected = query.equals(cleanSubject, ignoreCase = true) || query.equals(subject, ignoreCase = true)
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = subject,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            query = cleanSubject
                                            subjectMenuOpen = false
                                            onSearchNotes(cleanSubject)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            if (state.isOffline) {
                StatusBanner(
                    message = "You are offline — cached PDFs open normally, search needs internet",
                    isError = false,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (state.pyqPapers.isNotEmpty()) {
                    item(key = "pyq_hdr") {
                        SectionHeader("Past papers for your papers (${state.pyqPapers.size})")
                    }
                    itemsIndexed(state.pyqPapers, key = { idx, paper -> "pyq_${idx}_${paper.pdfUrl}" }) { _, paper ->
                        // One sentence per row, and it says the paper is a scan, because the
                        // text inside a scanned paper does not read cleanly.
                        CleanSurfaceCard(
                            onClick = {
                                onOpenDocument(
                                    InAppDocument(
                                        title = paper.title,
                                        url = paper.pdfUrl,
                                        kind = DocumentKind.PDF
                                    )
                                )
                            }
                        ) {
                            Text(
                                text = PyqSource.sentence(paper),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                if (state.pyqMessage != null) {
                    item(key = "pyq_message") {
                        EmptyOrErrorState(
                            title = "Past papers",
                            body = state.pyqMessage
                        )
                    }
                }
                if (state.pyqLoading && state.pyqPapers.isEmpty()) {
                    item(key = "pyq_loading") {
                        Text(
                            text = "Looking for past papers for your course.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item(key = "qbank_search_row") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            onOpenWebPortal("DU Official Question Bank", CollegeWebsiteClient.DU_QBANK_URL, false)
                        }) {
                            Text("Browse DU QBank")
                        }
                        OutlinedButton(onClick = {
                            onOpenWebPortal("ARSD Question Papers", CollegeWebsiteClient.QUESTION_PAPERS_URL, false)
                        }) {
                            Text("ARSD PYQs")
                        }
                    }
                }

                item(key = "notes_hdr") {
                    SectionHeader("Open study notes & units (${state.studyNotes.size})")
                }
                if (state.studyNotes.isEmpty() && !state.studyNotesLoading) {
                    item(key = "notes_empty") {
                        EmptyOrErrorState(
                            title = "No study notes loaded yet",
                            body = "Tap one of your subjects above or search a topic to open free PDF study units inside the app.",
                            actionLabel = "Search notes",
                            onAction = { onSearchNotes(query) }
                        )
                    }
                } else {
                    itemsIndexed(state.studyNotes, key = { idx, it -> "note_${idx}_${it.detailUrl}" }) { _, note ->
                        CleanSurfaceCard(onClick = { onOpenStudyNote(note) }) {
                            Text(
                                text = note.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = listOf(note.source, note.year).filter { it.isNotBlank() }.joinToString(" · ") + " · Opens PDF in app",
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
private fun ExamsTab(
    state: AppUiState,
    onRefreshExams: () -> Unit,
    onOpenDocument: (InAppDocument) -> Unit,
    onOpenWebPortal: (String, String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val sem = LocalSemanticColors.current
    val exams = state.exams
    val speech = rememberSpeechReader()
    val studentCourse = state.snapshot?.profile?.let { it.courseName.ifBlank { it.courseCode } }.orEmpty()
    var sheetFilter by rememberSaveable { mutableStateOf("") }
    var sheetType by rememberSaveable { mutableStateOf("ALL") }
    var sheetTypeMenuOpen by remember { mutableStateOf(false) }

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
                verticalArrangement = Arrangement.spacedBy(10.dp),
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
                            val meta = buildList {
                                if (exams != null && exams.fetchedAt > 0L) add(formatRelativeSyncTime(exams.fetchedAt))
                                if (exams != null && exams.sheetsRead.isNotEmpty()) add("${exams.sheetsRead.size} NEP sheets scanned")
                            }.joinToString(" · ")
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = onRefreshExams, enabled = !state.examBusy) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh exam dates")
                        }
                    }
                }

                val catalog = exams?.catalog.orEmpty()
                val allSheets = exams?.allSheets.orEmpty()
                if (catalog.isNotEmpty() || allSheets.isNotEmpty()) {
                    item(key = "all_sheets_search") {
                        OutlinedTextField(
                            value = sheetFilter,
                            onValueChange = { sheetFilter = it },
                            placeholder = { Text("Search paper code, subject, or NEP sheet") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = if (sheetFilter.isNotEmpty()) {
                                {
                                    IconButton(onClick = { sheetFilter = "" }) {
                                        Icon(Icons.Filled.Clear, contentDescription = "Clear exam search")
                                    }
                                }
                            } else null,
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
                            SectionHeader("Extracted papers matching \"$trimmed\" (${matchedCatalog.size})")
                        }
                        itemsIndexed(matchedCatalog, key = { idx, it -> "cat_${idx}_${it.code}|${it.dateText}" }) { _, entry ->
                            ExamEntryCard(
                                entry = entry,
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
                                            if (speech.isSpeaking) {
                                                speech.stop()
                                            } else {
                                                val summary = upcoming.joinToString(". ") { e ->
                                                    "${e.paperName.ifBlank { "Exam paper" }} on ${e.dateText} ${e.timeText}"
                                                }
                                                speech.speak("Your upcoming exams: $summary")
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(if (speech.isSpeaking) "Stop audio" else "Listen schedule")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                val exportDir = java.io.File(context.cacheDir, "exports").apply { mkdirs() }
                                                val icsFile = java.io.File(exportDir, "arsd_upcoming_exams.ics")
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
                                                            appendLine("SUMMARY:${e.paperName.ifBlank { "Exam paper" }} Exam")
                                                            appendLine("DESCRIPTION:ARSD / DU Exam")
                                                            appendLine("END:VEVENT")
                                                        }
                                                    }
                                                    appendLine("END:VCALENDAR")
                                                }
                                                icsFile.writeText(ics)
                                                val uri = androidx.core.content.FileProvider.getUriForFile(
                                                    context,
                                                    "${context.packageName}.fileprovider",
                                                    icsFile
                                                )
                                                val calView = Intent(Intent.ACTION_VIEW).apply {
                                                    setDataAndType(uri, "text/calendar")
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(calView)
                                            }.onFailure {
                                                upcoming.firstOrNull()?.let { openExamCalendar(it) }
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Add all to calendar")
                                    }
                                }
                            }
                        }
                        itemsIndexed(upcoming, key = { idx, it -> "up_${idx}_${it.code}" }) { _, entry ->
                            ExamEntryCard(
                                entry = entry,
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

                    if (past.isNotEmpty()) {
                        item(key = "sec_past") { SectionHeader("Completed exams") }
                        itemsIndexed(past, key = { idx, it -> "past_${idx}_${it.code}" }) { _, entry ->
                            ExamEntryCard(
                                entry = entry,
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
                                    text = "Unmatched codes: ${exams.missing.joinToString(", ")}. Open an official PDF below or verify on exam.du.ac.in.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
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
                            SectionHeader("Official DU date sheets (${allSheetsList.size})")
                            Box {
                                TextButton(
                                    onClick = { sheetTypeMenuOpen = true },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(activeSheetTypeLabel)
                                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                                }
                                DropdownMenu(
                                    expanded = sheetTypeMenuOpen,
                                    onDismissRequest = { sheetTypeMenuOpen = false }
                                ) {
                                    sheetTypeOptions.forEach { (key, label) ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = label,
                                                    fontWeight = if (sheetType == key) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (sheetType == key) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                )
                                            },
                                            onClick = { sheetType = key; sheetTypeMenuOpen = false }
                                        )
                                    }
                                }
                            }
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
                        itemsIndexed(filteredSheets, key = { idx, s -> "sheet_${idx}_${s.url}" }) { _, sheet ->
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
                                    text = "DU Date Sheet PDF",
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
                    itemsIndexed(tentative, key = { idx, it -> "tent_${idx}_${it.paperCode}|${it.preference}" }) { _, t ->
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
                            Text("Manage tentative exam form in app")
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
    isPast: Boolean,
    onOpenPdf: () -> Unit,
    onAddToCalendar: (() -> Unit)?
) {
    val fmt = SimpleDateFormat("EEEE, d MMM yyyy", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("Asia/Kolkata")
    }
    val dateLabel = if (entry.whenMillis > 0L) fmt.format(Date(entry.whenMillis)) else entry.dateText
    val daysLeft = ExamsRepository.istDaysUntil(entry.whenMillis)
    val countdown = when {
        isPast || entry.whenMillis <= 0L -> ""
        daysLeft <= 0 -> "Today"
        daysLeft == 1 -> "Tomorrow"
        else -> "In $daysLeft days"
    }
    CleanSurfaceCard(onClick = if (entry.sheetUrl.isNotBlank()) onOpenPdf else null) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
                    .semantics(mergeDescendants = true) {}
            ) {
                Text(
                    text = entry.paperName.ifBlank { "Exam paper" },
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isPast) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = listOf(dateLabel, entry.timeText, countdown).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isPast) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                )
            }
            if (onAddToCalendar != null) {
                IconButton(onClick = onAddToCalendar) {
                    Icon(
                        imageVector = Icons.Filled.DateRange,
                        contentDescription = "Add ${entry.paperName.ifBlank { entry.code }} exam to calendar"
                    )
                }
            }
        }
    }
}

@Composable
private fun AutoTimetableBetaTab(
    state: AppUiState,
    onLoad: (Boolean, String, Int?, String) -> Unit,
    onImportToPersonal: () -> Unit,
    onOpenDocument: (InAppDocument) -> Unit
) {
    val context = LocalContext.current
    val is24Hour = android.text.format.DateFormat.is24HourFormat(context)
    val initialDay = TimetableCodec.todayIndex().coerceIn(1, 6)
    var selectedDay by rememberSaveable { mutableIntStateOf(initialDay) }
    var weekView by rememberSaveable { mutableStateOf(false) }

    var courseMenuOpen by remember { mutableStateOf(false) }
    var semMenuOpen by remember { mutableStateOf(false) }
    var secMenuOpen by remember { mutableStateOf(false) }
    var dayMenuOpen by remember { mutableStateOf(false) }

    val res = state.autoTimetable
    val activeSession = remember {
        CourseTimetableEngine.currentAcademicSession().let { "${it.academicYear} · ${it.termLabel}" }
    }
    val portalCourse = state.snapshot?.profile?.let { it.courseName.ifBlank { it.courseCode } }.orEmpty()
    val coreCourses = remember(state.deptTimetables) {
        state.deptTimetables.filterNot {
            val l = it.title.lowercase(Locale.US)
            l.contains("sec & vac") || l.contains("sec&vac") || l.contains("aec evs") || l.startsWith("ge ")
        }.map { it.title }
    }

    val activeCourseLabel = state.autoTimetableCourseOverride.ifBlank {
        portalCourse.ifBlank { res?.courseLabel ?: "Pick course" }
    }
    val activeSemLabel = state.autoTimetableSemOverride?.let { "Sem $it" }
        ?: (res?.semester?.let { "Auto (Sem $it)" } ?: "Auto Sem")
    val sectionChoices = remember(res?.availableSections) {
        val base = res?.availableSections.orEmpty()
        if (base.isNotEmpty()) base else listOf("A", "B", "C")
    }
    val activeSecLabel = state.autoTimetableSectionOverride.ifBlank {
        res?.section?.let { "Auto (Sec $it)" } ?: "Auto Sec"
    }

    val dayClasses = remember(res?.classes, selectedDay) {
        res?.classes?.filter { it.day == selectedDay }.orEmpty()
    }
    val visibleClasses = if (weekView) res?.classes.orEmpty() else dayClasses

    PullRefreshHost(
        isRefreshing = state.autoTimetableLoading,
        onRefresh = {
            onLoad(true, state.autoTimetableCourseOverride, state.autoTimetableSemOverride, state.autoTimetableSectionOverride)
        },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (state.autoTimetableLoading) {
                item(key = "beta_progress") {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }

            // Beta header card + dynamic session info
            item(key = "beta_hdr") {
                CleanSurfaceCard(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f),
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.extraSmall,
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = "BETA",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = "Course Timetable",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = {
                                onLoad(true, state.autoTimetableCourseOverride, state.autoTimetableSemOverride, state.autoTimetableSectionOverride)
                            },
                            enabled = !state.autoTimetableLoading
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh auto timetable")
                        }
                    }
                    Text(
                        text = res?.sessionLabel?.ifBlank { activeSession } ?: activeSession,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val sheetDesc = listOfNotNull(
                        res?.coreWorkbookTitle?.takeIf { it.isNotBlank() },
                        res?.coreSheetName?.takeIf { it.isNotBlank() }?.let { "Sheet: $it" },
                        res?.fetchedAt?.takeIf { it > 0L }?.let { formatRelativeSyncTime(it) }
                    ).joinToString(" · ")
                    if (sheetDesc.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = sheetDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Auto-parsed by course, semester & section (updates every July & Jan). Cross-check against the official Excel sheet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Course, Semester & Section selector dropdowns
            item(key = "beta_selectors") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        OutlinedButton(
                            onClick = { courseMenuOpen = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Course: $activeCourseLabel",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = courseMenuOpen,
                            onDismissRequest = { courseMenuOpen = false }
                        ) {
                            if (portalCourse.isNotBlank()) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Auto ($portalCourse)",
                                            fontWeight = if (state.autoTimetableCourseOverride.isBlank()) FontWeight.Bold else FontWeight.Normal,
                                            color = if (state.autoTimetableCourseOverride.isBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        courseMenuOpen = false
                                        onLoad(false, "", state.autoTimetableSemOverride, state.autoTimetableSectionOverride)
                                    }
                                )
                            }
                            coreCourses.forEach { title ->
                                val selected = state.autoTimetableCourseOverride == title
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = title,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        courseMenuOpen = false
                                        onLoad(false, title, state.autoTimetableSemOverride, "")
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { semMenuOpen = true },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = activeSemLabel,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                            }
                            DropdownMenu(
                                expanded = semMenuOpen,
                                onDismissRequest = { semMenuOpen = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Auto semester",
                                            fontWeight = if (state.autoTimetableSemOverride == null) FontWeight.Bold else FontWeight.Normal,
                                            color = if (state.autoTimetableSemOverride == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        semMenuOpen = false
                                        onLoad(false, state.autoTimetableCourseOverride, null, state.autoTimetableSectionOverride)
                                    }
                                )
                                (1..8).forEach { s ->
                                    val selected = state.autoTimetableSemOverride == s
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "Semester $s",
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            semMenuOpen = false
                                            onLoad(false, state.autoTimetableCourseOverride, s, state.autoTimetableSectionOverride)
                                        }
                                    )
                                }
                            }
                        }

                        Box(Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { secMenuOpen = true },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = activeSecLabel,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                            }
                            DropdownMenu(
                                expanded = secMenuOpen,
                                onDismissRequest = { secMenuOpen = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Auto section",
                                            fontWeight = if (state.autoTimetableSectionOverride.isBlank()) FontWeight.Bold else FontWeight.Normal,
                                            color = if (state.autoTimetableSectionOverride.isBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        secMenuOpen = false
                                        onLoad(false, state.autoTimetableCourseOverride, state.autoTimetableSemOverride, "")
                                    }
                                )
                                sectionChoices.forEach { sec ->
                                    val selected = state.autoTimetableSectionOverride == sec
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "Section $sec",
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            secMenuOpen = false
                                            onLoad(false, state.autoTimetableCourseOverride, state.autoTimetableSemOverride, sec)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.isOffline) {
                item(key = "beta_offline") {
                    StatusBanner(message = "You are offline — showing saved Beta timetable", isError = false)
                }
            }
            res?.warnings?.forEachIndexed { idx, warn ->
                item(key = "beta_warn_$idx") {
                    StatusBanner(message = warn, isError = false)
                }
            }

            val problem = res?.problem?.takeIf { it.isNotBlank() } ?: state.autoTimetableError
            if (!problem.isNullOrBlank() && (res == null || res.classes.isEmpty())) {
                item(key = "beta_problem") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        EmptyOrErrorState(
                            title = if (state.autoTimetableLoading) "Building your schedule..." else "Could not auto-build timetable",
                            body = problem,
                            actionLabel = if (!state.autoTimetableLoading) "Retry" else null,
                            onAction = {
                                onLoad(true, state.autoTimetableCourseOverride, state.autoTimetableSemOverride, state.autoTimetableSectionOverride)
                            }
                        )
                        if (res?.coreWorkbookUrl?.isNotBlank() == true) {
                            OutlinedButton(
                                onClick = {
                                    onOpenDocument(
                                        InAppDocument(
                                            title = res.coreWorkbookTitle.ifBlank { "Department Timetable" },
                                            url = res.coreWorkbookUrl,
                                            sourceLabel = "arsdcollege.ac.in",
                                            kind = DocumentKind.XLSX
                                        )
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Open source Excel sheet")
                            }
                        }
                    }
                }
            } else if (res != null) {
                // Day / Week selector row
                item(key = "beta_day_bar") {
                    val dayLabel = if (weekView) {
                        "Full week (${res.classes.size} classes)"
                    } else {
                        val todayTag = if (selectedDay == initialDay) " · Today" else ""
                        "${TimetableCodec.dayNames[selectedDay - 1]}$todayTag (${dayClasses.size})"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { dayMenuOpen = true },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = dayLabel,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                            }
                            DropdownMenu(
                                expanded = dayMenuOpen,
                                onDismissRequest = { dayMenuOpen = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Full week (${res.classes.size})",
                                            fontWeight = if (weekView) FontWeight.Bold else FontWeight.Normal,
                                            color = if (weekView) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = { weekView = true; dayMenuOpen = false }
                                )
                                (1..6).forEach { dayNum ->
                                    val cnt = res.classes.count { it.day == dayNum }
                                    val tTag = if (dayNum == initialDay) " (Today)" else ""
                                    val selected = !weekView && selectedDay == dayNum
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "${TimetableCodec.dayNames[dayNum - 1]}$tTag · $cnt",
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = { weekView = false; selectedDay = dayNum; dayMenuOpen = false }
                                    )
                                }
                            }
                        }
                        FilterChip(
                            selected = weekView,
                            onClick = { weekView = !weekView },
                            label = { Text("Week") }
                        )
                    }
                }

                if (visibleClasses.isEmpty()) {
                    item(key = "beta_empty_day") {
                        CleanSurfaceCard {
                            EmptyOrErrorState(
                                title = "No classes on ${TimetableCodec.dayNames[selectedDay - 1]}",
                                body = "Try switching to another day or tapping Week to view all days."
                            )
                        }
                    }
                } else if (weekView) {
                    (1..6).forEach { dayNum ->
                        val itemsForDay = res.classes.filter { it.day == dayNum }
                        if (itemsForDay.isNotEmpty()) {
                            item(key = "beta_wk_hdr_$dayNum") {
                                SectionHeader("${TimetableCodec.dayNames[dayNum - 1]} (${itemsForDay.size})")
                            }
                            itemsIndexed(itemsForDay, key = { idx, c -> "bw_${dayNum}_${idx}_${c.start}_${c.subject}" }) { _, cls ->
                                AutoClassCard(cls, res.electives, is24Hour)
                            }
                        }
                    }
                } else {
                    itemsIndexed(visibleClasses, key = { idx, c -> "bd_${idx}_${c.day}_${c.start}_${c.subject}" }) { _, cls ->
                        AutoClassCard(cls, res.electives, is24Hour)
                    }
                }

                // Matched GE / SEC / VAC Electives section
                if (res.electives.isNotEmpty()) {
                    item(key = "beta_elec_hdr") {
                        SectionHeader("Matched Electives & Skill Papers (${res.electives.size})")
                    }
                    itemsIndexed(res.electives, key = { idx, e -> "el_${idx}_${e.category}_${e.paperName}" }) { _, elec ->
                        AutoElectiveCard(elec, onOpenDocument)
                    }
                }

                // Import & raw Excel actions
                item(key = "beta_actions") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (res.classes.isNotEmpty()) {
                            Button(
                                onClick = onImportToPersonal,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Import ${res.classes.size} classes to My Timetable")
                            }
                        }
                        if (res.coreWorkbookUrl.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    onOpenDocument(
                                        InAppDocument(
                                            title = res.coreWorkbookTitle.ifBlank { "Official Department Excel" },
                                            url = res.coreWorkbookUrl,
                                            sourceLabel = "arsdcollege.ac.in",
                                            kind = DocumentKind.XLSX
                                        )
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Open source Excel sheet in app")
                            }
                            if (res.sourceUpdatedAt.isNotBlank() || res.sourceSha256.isNotBlank()) {
                                Text(
                                    text = listOfNotNull(
                                        res.sourceUpdatedAt.takeIf { it.isNotBlank() }?.let { "Workbook checked: $it" },
                                        res.sourceSha256.takeIf { it.isNotBlank() }?.let { "SHA-256: $it" }
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoClassCard(
    cls: AutoTimetableClass,
    electives: List<AutoElectiveSchedule>,
    is24Hour: Boolean
) {
    val startDisp = TimetableCodec.formatDisplay(cls.start, is24Hour)
    val endDisp = TimetableCodec.formatDisplay(cls.end, is24Hour)
    val dayShort = TimetableCodec.dayNames[(cls.day - 1).coerceIn(0, 6)].take(3)
    val matchedElective = if (cls.isElectivePlaceholder) {
        electives.firstOrNull { el ->
            cls.subject.contains(el.category, ignoreCase = true) &&
                (el.daysSummary.isBlank() || el.daysSummary.contains(dayShort, ignoreCase = true))
        }
    } else null

    CleanSurfaceCard(
        borderColor = if (matchedElective != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.semantics(mergeDescendants = true) {}
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = listOfNotNull(
                    "$startDisp – $endDisp",
                    cls.periodLabel.takeIf { it.isNotBlank() }?.let { "Period $it" }
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Surface(
                shape = MaterialTheme.shapes.extraSmall,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = cls.type,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = cls.subject,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        val details = listOfNotNull(
            cls.teacher.takeIf { it.isNotBlank() }?.let { "Faculty: $it" },
            cls.room.takeIf { it.isNotBlank() }?.let { "Room $it" }
        ).joinToString(" · ")
        if (details.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = details,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (matchedElective != null) {
            Spacer(Modifier.height(6.dp))
            SubtleDivider()
            Spacer(Modifier.height(4.dp))
            val elMeta = listOfNotNull(
                "Your ${matchedElective.category}: ${matchedElective.paperName}",
                matchedElective.teacher.takeIf { it.isNotBlank() },
                matchedElective.room.takeIf { it.isNotBlank() }?.let { "Room $it" }
            ).joinToString(" · ")
            Text(
                text = elMeta,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun AutoElectiveCard(
    elec: AutoElectiveSchedule,
    onOpenDocument: (InAppDocument) -> Unit
) {
    CleanSurfaceCard(
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
        onClick = if (elec.sheetUrl.isNotBlank()) {
            {
                onOpenDocument(
                    InAppDocument(
                        title = "${elec.category} Official Sheet",
                        url = elec.sheetUrl,
                        sourceLabel = "arsdcollege.ac.in",
                        kind = DocumentKind.XLSX
                    )
                )
            }
        } else null
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraSmall,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = elec.category,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = elec.paperName,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        val meta = listOfNotNull(
            elec.daysSummary.takeIf { it.isNotBlank() }?.let { "Days: $it" },
            elec.slotTimeHint.takeIf { it.isNotBlank() }?.let { "Slot: $it" },
            elec.room.takeIf { it.isNotBlank() }?.let { "Room $it" },
            elec.teacher.takeIf { it.isNotBlank() }?.let { "Faculty: $it" },
            elec.department.takeIf { it.isNotBlank() }
        ).joinToString(" · ")
        if (meta.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
