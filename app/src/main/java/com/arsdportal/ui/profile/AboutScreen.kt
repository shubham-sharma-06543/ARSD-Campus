package com.arsdportal.ui.profile

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arsdportal.AppUiState
import com.arsdportal.BuildConfig
import com.arsdportal.data.AppUpdater
import com.arsdportal.data.LegalContent
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.SubtleDivider

@Composable
private fun MultiParagraphBody(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    val parts = remember(text) {
        text.split("\n\n", "\n").map { it.trim() }.filter { it.isNotEmpty() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        parts.forEach { para ->
            Text(
                text = para,
                style = MaterialTheme.typography.bodyMedium,
                color = color
            )
        }
    }
}

/**
 * A card that starts closed and opens from its own header, so a long page stays short until
 * something in it is wanted.
 */
@Composable
private fun CollapsibleCard(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    initiallyHiddenNote: String? = null,
    content: @Composable () -> Unit
) {
    CleanSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            TextButton(
                onClick = onToggle,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(if (expanded) "Hide" else "Show")
            }
        }
        if (expanded) {
            Spacer(Modifier.height(4.dp))
            content()
        } else if (initiallyHiddenNote != null) {
            Text(
                text = initiallyHiddenNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutScreen(
    state: AppUiState,
    onOpenWebPortal: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onOpenTerms: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onOpenDisclaimer: () -> Unit = {},
    onOpenAboutUs: () -> Unit = {},
    onOpenPermissions: () -> Unit = {},
    onOpenGrievance: () -> Unit = {},
    onOpenThirdParties: () -> Unit = {},
    onOpenAccessibility: () -> Unit = {},
    onOpenCopyright: () -> Unit = {}
) {
    val uriHandler = LocalUriHandler.current
    var showWhatsNew by rememberSaveable { mutableStateOf(false) }
    var showWhy by rememberSaveable { mutableStateOf(false) }
    var showNotice by rememberSaveable { mutableStateOf(false) }
    var showDiagnostics by rememberSaveable { mutableStateOf(false) }
    val running = state.whatsNew.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CleanSurfaceCard {
            // The mark and the name, drawn rather than pictured, so the name grows with the
            // phone's font size and can be read out.
            BrandLockup()
            Spacer(Modifier.height(10.dp))
            // The college's own crest, at a size where the motto can be read. It is the college's
            // mark, and this screen says plainly that the app is not the college's.
            Image(
                painter = androidx.compose.ui.res.painterResource(id = com.arsdportal.R.drawable.arsd_college_crest),
                contentDescription = "The crest of Atma Ram Sanatan Dharma College",
                modifier = Modifier
                    .size(120.dp)
                    .align(androidx.compose.ui.Alignment.CenterHorizontally)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Student-made app. Not an official ARSD College app.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(androidx.compose.ui.Alignment.CenterHorizontally)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Version ${BuildConfig.VERSION_NAME} · Independent Student Project",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "An app for students of Atma Ram Sanatan Dharma College, University of Delhi. Your attendance, timetable, marks, date sheets, syllabus and college notices sit in one place, and what it reads is kept on your phone so it opens without waiting.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (running != null) {
            CollapsibleCard(
                title = "What changed in this version",
                expanded = showWhatsNew,
                onToggle = { showWhatsNew = !showWhatsNew },
                initiallyHiddenNote = "Version ${running.version}. Tap Show to read it."
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    running.lines.forEach { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        CleanSurfaceCard {
            Text("About the Developer", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            Text(
                text = "ARSD Campus was built by Shubham Sharma, a visually impaired student of Atma Ram Sanatan Dharma College.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            MultiParagraphBody(LegalContent.aboutDeveloper, MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { runCatching { uriHandler.openUri("https://github.com/shubham-sharma-06543") } },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("GitHub") }
                OutlinedButton(
                    onClick = { runCatching { uriHandler.openUri("https://www.linkedin.com/in/shubham-sharma-fullstack/") } },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("LinkedIn") }
                OutlinedButton(
                    onClick = { runCatching { uriHandler.openUri("https://shubham-sharma-06543.github.io/") } },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Portfolio") }
                OutlinedButton(
                    onClick = { runCatching { uriHandler.openUri(LegalContent.DEVELOPER_EMAIL) } },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Email") }
            }
        }

        CollapsibleCard(
            title = "Why this app was created",
            expanded = showWhy,
            onToggle = { showWhy = !showWhy },
            initiallyHiddenNote = "Tap Show to read why it exists."
        ) {
            MultiParagraphBody(LegalContent.whyCreated)
        }

        CleanSurfaceCard {
            Text(
                text = "The small print",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Each of these opens on its own screen and reads top to bottom.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            CompactActionRow(
                title = "Terms and Conditions",
                subtitle = "What this app is, what it does not promise, and your account",
                onClick = onOpenTerms
            )
            SubtleDivider()
            CompactActionRow(
                title = "Privacy Policy",
                subtitle = "What stays on your phone, what leaves it, and how to delete it",
                onClick = onOpenPrivacy
            )
            SubtleDivider()
            CompactActionRow(
                title = "Disclaimer",
                subtitle = "Not an official college app, and where the official record is",
                onClick = onOpenDisclaimer
            )
            SubtleDivider()
            CompactActionRow(
                title = "About Us",
                subtitle = "Who made it, why, and how to reach him",
                onClick = onOpenAboutUs
            )
            SubtleDivider()
            CompactActionRow(
                title = "Data and permissions",
                subtitle = "Every permission this app asks for, why, and what a refusal costs",
                onClick = onOpenPermissions
            )
            SubtleDivider()
            CompactActionRow(
                title = "Grievance and contact",
                subtitle = "What is kept, how to report an issue, and how to reach the developer",
                onClick = onOpenGrievance
            )
            SubtleDivider()
            CompactActionRow(
                title = "Third-party services",
                subtitle = "College sites, GitHub releases and notification delivery",
                onClick = onOpenThirdParties
            )
            SubtleDivider()
            CompactActionRow(
                title = "Accessibility statement",
                subtitle = "What works with TalkBack and large text, and honest limitations",
                onClick = onOpenAccessibility
            )
            SubtleDivider()
            CompactActionRow(
                title = "Copyright and trademark",
                subtitle = "ARSD College and DU ownership and student project notice",
                onClick = onOpenCopyright
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = { onOpenWebPortal("ARSD Official Website", LegalContent.OFFICIAL_WEBSITE, false) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Official Website") }
                TextButton(
                    onClick = { onOpenWebPortal("ARSD Student Portal", LegalContent.OFFICIAL_PORTAL, true) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Official Portal") }
            }
        }

        CollapsibleCard(
            title = "Notice to the college",
            expanded = showNotice,
            onToggle = { showNotice = !showNotice },
            initiallyHiddenNote = "Tap Show to read it."
        ) {
            MultiParagraphBody(LegalContent.noticeToAdministration)
            Spacer(Modifier.height(8.dp))
            var emailNote by rememberSaveable { mutableStateOf("") }
            TextButton(
                onClick = {
                    val opened = runCatching { uriHandler.openUri(LegalContent.DEVELOPER_EMAIL) }.isSuccess
                    if (!opened) {
                        emailNote = "No email app found. You can write to ${LegalContent.DEVELOPER_EMAIL.removePrefix("mailto:")}."
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Email the developer")
            }
            if (emailNote.isNotBlank()) {
                Text(
                    text = emailNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        HelpAndFeedbackCard()

        CollapsibleCard(
            title = "Diagnostics",
            expanded = showDiagnostics,
            onToggle = { showDiagnostics = !showDiagnostics },
            initiallyHiddenNote = "What the app recorded the last time it closed by itself, and what the update flow did."
        ) {
            DiagnosticsSection()
        }
    }
}
