package com.arsdportal.ui.academics

import com.arsdportal.ui.theme.ArsdIcons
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arsdportal.AppUiState
import com.arsdportal.data.AutoElectiveSchedule
import com.arsdportal.data.AutoTimetableClass
import com.arsdportal.data.CourseTimetableEngine
import com.arsdportal.data.DocumentKind
import com.arsdportal.data.InAppDocument
import com.arsdportal.data.TimetableCodec
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactDropdownSelector
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.StatusBanner
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.components.TappableIconButton
import com.arsdportal.ui.components.formatRelativeSyncTime
import java.util.Locale

@Composable
internal fun AutoTimetableBetaTab(
    state: AppUiState,
    onLoad: (Boolean, String, Int?, String) -> Unit,
    onImportToPersonal: () -> Unit,
    onOpenDocument: (InAppDocument) -> Unit
) {
    val context = LocalContext.current
    val is24Hour = android.text.format.DateFormat.is24HourFormat(context)
    val rawToday = TimetableCodec.todayIndex()
    val hasCollegeToday = rawToday in 1..6
    val initialDay = rawToday.coerceIn(1, 6)
    var selectedDay by rememberSaveable { mutableIntStateOf(initialDay) }
    var weekView by rememberSaveable { mutableStateOf(false) }

    var courseMenuOpen by rememberSaveable { mutableStateOf(false) }
    var semMenuOpen by rememberSaveable { mutableStateOf(false) }
    var secMenuOpen by rememberSaveable { mutableStateOf(false) }
    var dayMenuOpen by rememberSaveable { mutableStateOf(false) }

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

    // Spoken forms of the two abbreviated labels, so TalkBack says "Semester 3" and not "Auto Sem".
    val activeSemSpoken = state.autoTimetableSemOverride?.let { "Semester $it" }
        ?: res?.semester?.let { "Semester $it, detected automatically" }
        ?: "Semester not chosen"
    val activeSecSpoken = if (state.autoTimetableSectionOverride.isNotBlank()) {
        "Section ${state.autoTimetableSectionOverride}"
    } else {
        res?.section?.let { "Section $it, detected automatically" } ?: "Section not chosen"
    }

    val dayClasses = remember(res?.classes, selectedDay) {
        res?.classes?.filter { it.day == selectedDay }.orEmpty()
    }
    val visibleClasses = if (weekView) res?.classes.orEmpty() else dayClasses
    val autoClashes = remember(visibleClasses) {
        com.arsdportal.data.ClashDetector.clashingAutoIndices(visibleClasses)
    }

    val keyedClasses = remember(visibleClasses) {
        val seen = HashMap<String, Int>()
        visibleClasses.map { cls ->
            val base = "${cls.day}|${cls.start}|${cls.subject}|${cls.room}|${cls.type}"
            val occ = (seen[base] ?: 0) + 1
            seen[base] = occ
            "$base#$occ" to cls
        }
    }

    PullRefreshHost(
        isRefreshing = state.autoTimetableLoading,
        onRefresh = {
            onLoad(true, state.autoTimetableCourseOverride, state.autoTimetableSemOverride, state.autoTimetableSectionOverride)
        },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (state.autoTimetableLoading) {
                item(key = "beta_progress") {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }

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
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                                .semantics(mergeDescendants = true) {
                                    customActions = buildList {
                                        add(
                                            CustomAccessibilityAction("Refresh course timetable") {
                                                onLoad(true, state.autoTimetableCourseOverride, state.autoTimetableSemOverride, state.autoTimetableSectionOverride)
                                                true
                                            }
                                        )
                                        if (res != null && res.classes.isNotEmpty()) {
                                            add(
                                                CustomAccessibilityAction("Import all classes to timetable") {
                                                    onImportToPersonal()
                                                    true
                                                }
                                            )
                                        }
                                    }
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = MaterialTheme.shapes.extraSmall,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "AUTO",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = "Course Timetable",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.semantics { heading() }
                                )
                            }
                            Spacer(Modifier.height(4.dp))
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
                                text = "Reads your department sheet for your course, semester, and section. Cross-check with the official sheet when updated.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TappableIconButton(
                            onClick = {
                                onLoad(true, state.autoTimetableCourseOverride, state.autoTimetableSemOverride, state.autoTimetableSectionOverride)
                            },
                            enabled = !state.autoTimetableLoading
                        ) {
                            Icon(ArsdIcons.Refresh, contentDescription = "Refresh course timetable")
                        }
                    }
                }
            }

            item(key = "beta_selectors") {
                val courseOptions = remember(portalCourse, coreCourses) {
                    buildList {
                        if (portalCourse.isNotBlank()) add("" to "Auto ($portalCourse)")
                        coreCourses.forEach { add(it to it) }
                    }
                }
                val semOptions = remember {
                    buildList {
                        add(0 to "Auto semester")
                        (1..8).forEach { s -> add(s to "Semester $s") }
                    }
                }
                val secOptions = remember(sectionChoices) {
                    buildList {
                        add("" to "Auto section")
                        sectionChoices.forEach { sec -> add(sec to "Section $sec") }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactDropdownSelector(
                        activeLabel = "Course: $activeCourseLabel",
                        options = courseOptions,
                        selectedKey = state.autoTimetableCourseOverride,
                        onSelect = { chosen ->
                            onLoad(false, chosen, state.autoTimetableSemOverride, if (chosen.isBlank()) state.autoTimetableSectionOverride else "")
                        },
                        accessibilityLabel = "Select course workbook",
                        expanded = courseMenuOpen,
                        onExpandedChange = { courseMenuOpen = it }
                    )

                    val stackControls = LocalDensity.current.fontScale >= 1.4f
                    if (stackControls) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CompactDropdownSelector(
                                activeLabel = activeSemLabel,
                                options = semOptions,
                                selectedKey = state.autoTimetableSemOverride ?: 0,
                                onSelect = { sem ->
                                    onLoad(false, state.autoTimetableCourseOverride, if (sem == 0) null else sem, state.autoTimetableSectionOverride)
                                },
                                accessibilityLabel = "Select semester",
                                spokenValue = activeSemSpoken,
                                expanded = semMenuOpen,
                                onExpandedChange = { semMenuOpen = it },
                                modifier = Modifier.fillMaxWidth()
                            )
                            CompactDropdownSelector(
                                activeLabel = activeSecLabel,
                                options = secOptions,
                                selectedKey = state.autoTimetableSectionOverride,
                                onSelect = { sec ->
                                    onLoad(false, state.autoTimetableCourseOverride, state.autoTimetableSemOverride, sec)
                                },
                                accessibilityLabel = "Select section",
                                spokenValue = activeSecSpoken,
                                expanded = secMenuOpen,
                                onExpandedChange = { secMenuOpen = it },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CompactDropdownSelector(
                                activeLabel = activeSemLabel,
                                options = semOptions,
                                selectedKey = state.autoTimetableSemOverride ?: 0,
                                onSelect = { sem ->
                                    onLoad(false, state.autoTimetableCourseOverride, if (sem == 0) null else sem, state.autoTimetableSectionOverride)
                                },
                                accessibilityLabel = "Select semester",
                                spokenValue = activeSemSpoken,
                                expanded = semMenuOpen,
                                onExpandedChange = { semMenuOpen = it },
                                modifier = Modifier.weight(1f)
                            )
                            CompactDropdownSelector(
                                activeLabel = activeSecLabel,
                                options = secOptions,
                                selectedKey = state.autoTimetableSectionOverride,
                                onSelect = { sec ->
                                    onLoad(false, state.autoTimetableCourseOverride, state.autoTimetableSemOverride, sec)
                                },
                                accessibilityLabel = "Select section",
                                spokenValue = activeSecSpoken,
                                expanded = secMenuOpen,
                                onExpandedChange = { secMenuOpen = it },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (state.isOffline) {
                item(key = "beta_offline") {
                    StatusBanner(message = "You are offline — showing saved course timetable", isError = false)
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
                            title = if (state.autoTimetableLoading) "Building your schedule..." else "Could not build timetable",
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
                                            sourceLabel = "College Timetable",
                                            kind = DocumentKind.XLSX
                                        )
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Open the college sheet")
                            }
                        }
                    }
                }
            } else if (res != null) {
                item(key = "beta_day_bar") {
                    val dayLabel = if (weekView) {
                        "Full week (${res.classes.size} classes)"
                    } else {
                        val todayTag = if (hasCollegeToday && selectedDay == rawToday) " · Today" else ""
                        "${TimetableCodec.dayNames[selectedDay - 1]}$todayTag (${dayClasses.size})"
                    }
                    val dayOptions = remember(res.classes, hasCollegeToday, rawToday) {
                        buildList {
                            add(0 to "Full week (${res.classes.size})")
                            (1..6).forEach { dayNum ->
                                val cnt = res.classes.count { it.day == dayNum }
                                val tTag = if (hasCollegeToday && dayNum == rawToday) " (Today)" else ""
                                add(dayNum to "${TimetableCodec.dayNames[dayNum - 1]}$tTag · $cnt")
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
                            accessibilityLabel = "Select auto timetable day",
                            expanded = dayMenuOpen,
                            onExpandedChange = { dayMenuOpen = it },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            modifier = Modifier.heightIn(min = 48.dp),
                            selected = weekView,
                            onClick = { weekView = !weekView },
                            leadingIcon = {
                                Icon(
                                    imageVector = ArsdIcons.CalendarViewWeek,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Week") }
                        )
                    }
                }

                if (visibleClasses.isEmpty()) {
                    item(key = "beta_empty_day") {
                        EmptyOrErrorState(
                            title = "No lectures listed for ${TimetableCodec.dayNames[selectedDay - 1]}",
                            body = "Switch days or toggle Week to inspect other scheduled days or GE/SEC/VAC electives below."
                        )
                    }
                } else {
                    var lastDay = -1
                    keyedClasses.forEachIndexed { clsIdx, (itemKey, cls) ->
                        if (weekView && cls.day != lastDay) {
                            lastDay = cls.day
                            item(key = "beta_day_hdr_${cls.day}") {
                                SectionHeader(TimetableCodec.dayNames.getOrElse(cls.day - 1) { "Day ${cls.day}" })
                            }
                        }
                        item(key = "beta_cls_$itemKey") {
                            val matchedElective = res.electives.firstOrNull { el ->
                                cls.isElectivePlaceholder && cls.subject.contains(el.category, ignoreCase = true)
                            }
                            AutoClassCard(
                                cls = cls,
                                is24Hour = is24Hour,
                                matchedElective = matchedElective,
                                clashesWith = autoClashes[clsIdx].orEmpty()
                            )
                        }
                    }
                }

                if (res.electives.isNotEmpty()) {
                    item(key = "beta_elec_hdr") {
                        SectionHeader("Your GE / SEC / VAC electives (${res.electives.size})")
                    }
                    itemsIndexed(res.electives, key = { idx, it -> "beta_elec_${idx}_${it.category}|${it.paperCode}|${it.paperName}" }) { _, elec ->
                        AutoElectiveCard(elec = elec, onOpenDocument = onOpenDocument)
                    }
                }

                if (res.classes.isNotEmpty() || res.coreWorkbookUrl.isNotBlank()) {
                    item(key = "beta_actions") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (res.classes.isNotEmpty()) {
                                Button(
                                    onClick = onImportToPersonal,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("Import all ${res.classes.size} classes to Timetable")
                                }
                            }
                            if (res.coreWorkbookUrl.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        onOpenDocument(
                                            InAppDocument(
                                                title = res.coreWorkbookTitle.ifBlank { "Official Department Excel" },
                                                url = res.coreWorkbookUrl,
                                                sourceLabel = "College Timetable",
                                                kind = DocumentKind.XLSX
                                            )
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("Open the college sheet")
                                }
                            }
                        }
                    }
                }
            } else {
                item(key = "beta_initial") {
                    EmptyOrErrorState(
                        title = "Load your course schedule",
                        body = "Reads your course timetable from the college website for your semester and section, including your GE, SEC, VAC and AEC papers.",
                        actionLabel = "Load course timetable",
                        onAction = {
                            onLoad(true, state.autoTimetableCourseOverride, state.autoTimetableSemOverride, state.autoTimetableSectionOverride)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AutoClassCard(
    cls: AutoTimetableClass,
    is24Hour: Boolean,
    matchedElective: AutoElectiveSchedule?,
    clashesWith: List<String> = emptyList()
) {
    val startDisp = TimetableCodec.formatDisplay(cls.start, is24Hour)
    val endDisp = TimetableCodec.formatDisplay(cls.end, is24Hour)
    CleanSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = listOfNotNull(
                    "$startDisp – $endDisp",
                    cls.periodLabel.takeIf { it.isNotBlank() }?.let { "Period $it" }
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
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
        if (clashesWith.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Same time as ${clashesWith.joinToString(", ")}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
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
    val openSheet = if (elec.sheetUrl.isNotBlank()) {
        {
            onOpenDocument(
                InAppDocument(
                    title = "${elec.category} Official Sheet",
                    url = elec.sheetUrl,
                    sourceLabel = "College Timetable",
                    kind = DocumentKind.XLSX
                )
            )
        }
    } else null
    CleanSurfaceCard(
        modifier = Modifier.semantics(mergeDescendants = true) {
            if (openSheet != null) {
                customActions = listOf(
                    CustomAccessibilityAction("Open ${elec.category} official sheet") {
                        openSheet()
                        true
                    }
                )
            }
        },
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
        onClick = openSheet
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
