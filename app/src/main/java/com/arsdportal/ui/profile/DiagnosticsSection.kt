package com.arsdportal.ui.profile

import com.arsdportal.ui.theme.ArsdIcons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.arsdportal.data.CrashLog
import com.arsdportal.data.UpdateDiagnostics
import com.arsdportal.data.LaunchTimes
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.SubtleDivider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What the app recorded about itself, on the phone and nowhere else.
 *
 * It lives behind its own row on the About page: it is the first thing to ask for when the app
 * misbehaves, and the last thing anyone wants to read on a normal day.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiagnosticsSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var crashText by remember { mutableStateOf<String?>(null) }
    var crashSummary by remember { mutableStateOf<String?>(null) }
    var stepText by remember { mutableStateOf<String?>(null) }
    var launchLine by remember { mutableStateOf<String?>(null) }
    var showCrashDetails by rememberSaveable { mutableStateOf(false) }
    var showSteps by rememberSaveable { mutableStateOf(false) }
    var crashNote by rememberSaveable { mutableStateOf("") }
    var stepsNote by rememberSaveable { mutableStateOf("") }
    var reportNote by rememberSaveable { mutableStateOf("") }
    // Reading the crash record touches files, so it happens off the main thread, once, when the
    // section opens rather than on every redraw.
    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            Triple(CrashLog.read(context), CrashLog.lastCrashSummary(context), CrashLog.readSteps(context))
        }
        crashText = loaded.first
        crashSummary = loaded.second
        stepText = loaded.third
        // The launch times the app recorded for itself, read off the main thread with the rest.
        launchLine = withContext(Dispatchers.IO) {
            runCatching {
                LaunchTimes.line(LaunchTimes.recent(com.arsdportal.data.SecureStore(context)))
            }.getOrNull()
        }
    }

    Column {
        // What this phone actually took to open the app, timed by the app itself, so that "it
        // feels slow" is a number that can be checked rather than an impression.
        if (!launchLine.isNullOrBlank()) {
            Text(
                text = launchLine.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "From tapping the icon to the app being on screen, timed on this phone. Kept on this phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            SubtleDivider()
            Spacer(Modifier.height(10.dp))
        }
        Text(
            text = "If the app closes by itself",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "The app keeps the last crash on this phone and sends it nowhere. If it closes again, you can copy or share these details.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        if (crashSummary.isNullOrBlank()) {
            Text(
                text = "No crash recorded on this phone.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        } else {
            Text(
                text = crashSummary.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(
                    onClick = {
                        showCrashDetails = !showCrashDetails
                        crashNote = if (showCrashDetails) "Crash details shown." else "Crash details hidden."
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (showCrashDetails) "Hide details" else "Show details")
                }
                TextButton(
                    onClick = {
                        crashNote = if (copyDiagnostics(context, crashText.orEmpty())) {
                            "Crash details copied."
                        } else {
                            "Could not copy the crash details."
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Copy")
                }
                TextButton(
                    onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) { CrashLog.clear(context) }
                            crashText = null
                            crashSummary = null
                            stepText = null
                            showCrashDetails = false
                            showSteps = false
                            crashNote = "Crash record cleared."
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Clear")
                }
            }
            if (showCrashDetails && !crashText.isNullOrBlank()) {
                SelectionContainer {
                    Text(
                        text = crashText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
            }
        }
        // The result of Copy, Clear or a toggle is the only sign the tap did anything, so it is a
        // live region. The node is always composed and only its text changes: a node that appears
        // for the first time is announced far less reliably than a text change.
        AnnouncementLine(crashNote)
        // One button that puts everything worth sending into one message: the version, the phone,
        // the last crash line and the recent update steps. The student chooses who gets it.
        Spacer(Modifier.height(10.dp))
        SubtleDivider()
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Send a report",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Copies one message with this app's version, your phone, the last crash and the recent update steps. Nothing is sent until you send it yourself.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        TextButton(
            onClick = {
                val message = UpdateDiagnostics.message(
                    appVersion = com.arsdportal.BuildConfig.VERSION_NAME,
                    versionCode = com.arsdportal.BuildConfig.VERSION_CODE,
                    androidRelease = android.os.Build.VERSION.RELEASE.orEmpty(),
                    androidApi = android.os.Build.VERSION.SDK_INT,
                    phone = listOfNotNull(
                        android.os.Build.MANUFACTURER,
                        android.os.Build.MODEL
                    ).joinToString(" ").trim(),
                    steps = stepText,
                    lastCrash = crashSummary
                )
                reportNote = if (copyDiagnostics(context, message)) {
                    "Report copied. Paste it into a message to send it."
                } else {
                    "Could not copy the report on this phone."
                }
            },
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Text("Copy what happened")
        }
        AnnouncementLine(reportNote)
        if (!stepText.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            SubtleDivider()
            CompactActionRow(
                title = "Recent update steps",
                subtitle = "What the update flow did the last few times it ran",
                icon = ArsdIcons.History,
                trailingText = if (showSteps) "Hide" else "Show",
                onClick = {
                    showSteps = !showSteps
                    stepsNote = if (showSteps) "Update steps shown." else "Update steps hidden."
                }
            )
            AnnouncementLine(stepsNote)
            if (showSteps) {
                SelectionContainer {
                    Text(
                        text = stepText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
            }
        }
    }
}

/** Puts the crash record on the clipboard and reports whether the phone allowed it. */
private fun copyDiagnostics(context: android.content.Context, text: String): Boolean = runCatching {
    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
        as android.content.ClipboardManager
    clipboard.setPrimaryClip(
        android.content.ClipData.newPlainText("ARSD Campus crash record", text)
    )
    true
}.getOrDefault(false)

/**
 * One line that reports what a tap just did, as a polite live region.
 *
 * The node is always composed, even with nothing to say, because a node that appears for the first
 * time is announced far less reliably than a text change on a node that was already there. It
 * takes no room while it is empty.
 */
@Composable
internal fun AnnouncementLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (text.isNotBlank()) {
                    Modifier
                        .heightIn(min = 20.dp)
                        .padding(top = 4.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                } else {
                    Modifier.clearAndSetSemantics {}
                }
            )
    )
}

