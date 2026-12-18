package com.arsdportal.ui.profile

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.arsdportal.BuildConfig
import com.arsdportal.data.AppUpdater
import com.arsdportal.data.CrashLog
import com.arsdportal.data.LegalContent
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.SubtleDivider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Help and feedback, without asking anyone to sign in to anything.
 *
 * A report opens the phone's email app with the details filled in, so the student sends it from
 * their own address and can read it first. Copy puts the same text on the clipboard for anyone who
 * would rather send it another way. The GitHub page is there for students who already have an
 * account, and it says so instead of pretending otherwise.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HelpAndFeedbackCard() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    var showReport by rememberSaveable { mutableStateOf(false) }
    var whatHappened by rememberSaveable { mutableStateOf("") }
    var crashSummary by remember { mutableStateOf<String?>(null) }
    var note by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) {
        crashSummary = withContext(Dispatchers.IO) { CrashLog.lastCrashSummary(context) }
    }

    CleanSurfaceCard {
        Text(
            text = "Help and feedback",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "If something went wrong, or something here is missing, say so. You do not need an account anywhere.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        CompactActionRow(
            title = "Report a problem or send feedback",
            subtitle = "Write what happened. It opens your email app with the details filled in.",
            icon = Icons.Outlined.BugReport,
            onClick = { showReport = true }
        )
        SubtleDivider()
        CompactActionRow(
            title = "The project on GitHub",
            subtitle = "Read the code and the change list, or open an issue there. Posting on GitHub needs a GitHub account.",
            painter = painterResource(id = com.arsdportal.R.drawable.ic_brand_github),
            onClick = {
                val opened = runCatching { uriHandler.openUri(AppUpdater.REPO_URL) }.isSuccess
                if (!opened) {
                    note = "Could not open a browser on this phone."
                }
            }
        )
        AnnouncementLine(note)
    }

    if (showReport) {
        val report = buildReport(whatHappened, crashSummary)
        AlertDialog(
            onDismissRequest = { showReport = false },
            title = { Text("Report a problem") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = "Say what happened. The app adds its version and the last crash record, if there is one. Nothing leaves the phone until you send it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = whatHappened,
                        onValueChange = { whatHappened = it },
                        label = { Text("What happened?") },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 96.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val subject = "ARSD Campus ${BuildConfig.VERSION_NAME}: report"
                        val mail = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:${LegalContent.DEVELOPER_EMAIL.removePrefix("mailto:")}")
                            putExtra(Intent.EXTRA_SUBJECT, subject)
                            putExtra(Intent.EXTRA_TEXT, report)
                        }
                        val opened = runCatching { context.startActivity(mail) }.isSuccess
                        showReport = false
                        note = if (opened) {
                            "Your email app is open with the report in it. Send it from there."
                        } else {
                            "No email app opened on this phone. Use Copy and send it any way you like."
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Open email") }
            },
            dismissButton = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(report))
                            showReport = false
                            note = "Report copied."
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Copy") }
                    TextButton(
                        onClick = { showReport = false },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Cancel") }
                }
            }
        )
    }
}

/** The report as the student will read it before sending: their words, then the facts the app adds. */
private fun buildReport(whatHappened: String, crashSummary: String?): String {
    val lines = StringBuilder()
    lines.append(whatHappened.trim().ifBlank { "(nothing written)" })
    lines.append("\n\n")
    lines.append("App version: ${BuildConfig.VERSION_NAME}\n")
    lines.append("Android version: ${android.os.Build.VERSION.RELEASE}\n")
    lines.append("Phone: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n")
    if (!crashSummary.isNullOrBlank()) {
        lines.append("\nLast time the app closed by itself:\n")
        lines.append(crashSummary.trim())
        lines.append("\n")
    }
    lines.append("\nSent from the app's help screen. Nothing else was attached.")
    return lines.toString()
}
