package com.arsdportal.ui.academics

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.arsdportal.data.ClassSlot
import com.arsdportal.data.TimetableCodec
import com.arsdportal.ui.components.CompactDropdownSelector
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SlotEditorDialog(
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
    // What the student typed is kept across a rotation: a half-filled slot is work in progress,
    // and turning the phone should not empty it.
    var day by rememberSaveable(existing?.id, initialDay) { mutableIntStateOf(initialDay.coerceIn(1, 7)) }
    var subject by rememberSaveable(existing?.id) { mutableStateOf(existing?.subject ?: "") }
    var start by rememberSaveable(existing?.id) { mutableStateOf(existing?.start ?: "09:30") }
    var end by rememberSaveable(existing?.id) { mutableStateOf(existing?.end ?: "10:30") }
    var room by rememberSaveable(existing?.id) { mutableStateOf(existing?.room ?: "") }
    var teacher by rememberSaveable(existing?.id) { mutableStateOf(existing?.teacher ?: "") }
    var classType by rememberSaveable(existing?.id) { mutableStateOf(existing?.type ?: "Theory") }
    var error by rememberSaveable(existing?.id) { mutableStateOf<String?>(null) }
    var activeTimePicker by remember { mutableStateOf<TimePickerDialog?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            activeTimePicker?.dismiss()
            activeTimePicker = null
        }
    }
    var subjectMenuOpen by rememberSaveable { mutableStateOf(false) }
    var periodMenuOpen by rememberSaveable { mutableStateOf(false) }
    var editorDayMenuOpen by rememberSaveable { mutableStateOf(false) }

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

    // The message about what is wrong sits at the end of a form that scrolls, so at a large text
    // size it can land below the fold: Save would look like it did nothing. The form scrolls to
    // the message as soon as there is one.
    val formScroll = rememberScrollState()
    LaunchedEffect(error) {
        if (error != null) formScroll.animateScrollTo(formScroll.maxValue)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add class" else "Edit class") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(formScroll),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (knownSubjects.isNotEmpty()) {
                    val activeSub = knownSubjects.firstOrNull { it.equals(subject, true) }
                        ?: "Pick from registered subjects (${knownSubjects.size})"
                    CompactDropdownSelector(
                        activeLabel = activeSub,
                        options = knownSubjects.map { it to it },
                        selectedKey = knownSubjects.firstOrNull { it.equals(subject, true) } ?: "",
                        onSelect = { s ->
                            subject = s
                            error = null
                            teacherLookup[s.lowercase(Locale.US)]?.let { matchedT ->
                                teacher = matchedT
                            }
                        },
                        accessibilityLabel = "Pick registered subject",
                        expanded = subjectMenuOpen,
                        onExpandedChange = { subjectMenuOpen = it }
                    )
                }

                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it; error = null },
                    label = { Text("Subject name") },
                    singleLine = true,
                    isError = error != null && subject.isBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics {
                            if (error != null && subject.isBlank()) error(error!!)
                        }
                )

                val periodKey = "$start|$end"
                val activeStd = duStandardSlots.firstOrNull { it.first == start && it.second == end }
                val periodLabel = if (activeStd != null) {
                    "Period: ${TimetableCodec.formatDisplay(activeStd.first, is24Hour)}–${TimetableCodec.formatDisplay(activeStd.second, is24Hour)}"
                } else "Pick standard DU period"
                CompactDropdownSelector(
                    activeLabel = periodLabel,
                    options = duStandardSlots.map { (sSlot, eSlot) ->
                        "$sSlot|$eSlot" to "${TimetableCodec.formatDisplay(sSlot, is24Hour)} – ${TimetableCodec.formatDisplay(eSlot, is24Hour)}"
                    },
                    selectedKey = periodKey,
                    onSelect = { key ->
                        val parts = key.split('|')
                        if (parts.size == 2) {
                            start = parts[0]
                            end = parts[1]
                            error = null
                        }
                    },
                    accessibilityLabel = "Standard DU period",
                    expanded = periodMenuOpen,
                    onExpandedChange = { periodMenuOpen = it }
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val curMin = TimetableCodec.minutes(start).takeIf { it >= 0 } ?: (9 * 60 + 30)
                            activeTimePicker?.dismiss()
                            lateinit var dlg: TimePickerDialog
                            dlg = TimePickerDialog(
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
                            ).apply {
                                setOnDismissListener { if (activeTimePicker === dlg) activeTimePicker = null }
                            }
                            activeTimePicker = dlg
                            dlg.show()
                        },
                        modifier = Modifier
                            .weight(1f, fill = true)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Start: ${TimetableCodec.formatDisplay(start, is24Hour)}")
                    }
                    OutlinedButton(
                        onClick = {
                            val curMin = TimetableCodec.minutes(end).takeIf { it >= 0 } ?: (10 * 60 + 30)
                            activeTimePicker?.dismiss()
                            lateinit var dlg: TimePickerDialog
                            dlg = TimePickerDialog(
                                context,
                                { _, h, m ->
                                    end = TimetableCodec.format24(h * 60 + m)
                                    error = null
                                },
                                curMin / 60,
                                curMin % 60,
                                is24Hour
                            ).apply {
                                setOnDismissListener { if (activeTimePicker === dlg) activeTimePicker = null }
                            }
                            activeTimePicker = dlg
                            dlg.show()
                        },
                        modifier = Modifier
                            .weight(1f, fill = true)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("End: ${TimetableCodec.formatDisplay(end, is24Hour)}")
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(60 to "+1 hr", 90 to "+1.5 hr", 120 to "+2 hr").forEach { (mins, label) ->
                        OutlinedButton(
                            onClick = {
                                val sMin = TimetableCodec.minutes(start)
                                if (sMin >= 0) end = TimetableCodec.format24(sMin + mins)
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) { Text(label, style = MaterialTheme.typography.labelMedium) }
                    }
                }

                if (overlappingSlot != null) {
                    Text(
                        text = "Overlaps with ${overlappingSlot.subject} (${TimetableCodec.formatRange(overlappingSlot, is24Hour)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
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
                            modifier = Modifier.heightIn(min = 48.dp),
                            selected = classType == t,
                            onClick = { classType = t },
                            label = { Text(t) }
                        )
                    }
                }

                Text(
                    text = "Day",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CompactDropdownSelector(
                    activeLabel = TimetableCodec.dayNames.getOrElse(day - 1) { TimetableCodec.dayNames.first() },
                    options = TimetableCodec.dayNames.mapIndexed { idx, name -> (idx + 1) to name },
                    selectedKey = day,
                    onSelect = { day = it },
                    accessibilityLabel = "Day of week",
                    expanded = editorDayMenuOpen,
                    onExpandedChange = { editorDayMenuOpen = it }
                )

                error?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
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
            }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel")
            }
        }
    )
}
