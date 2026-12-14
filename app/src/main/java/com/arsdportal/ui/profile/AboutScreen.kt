package com.arsdportal.ui.profile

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
            TextButton(onClick = onToggle) {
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
    onOpenWebPortal: (String, String, Boolean) -> Unit = { _, _, _ -> }
) {
    val uriHandler = LocalUriHandler.current
    var showWhatsNew by rememberSaveable { mutableStateOf(false) }
    var showTerms by rememberSaveable { mutableStateOf(false) }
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
            Text(
                text = "ARSD Campus",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · Independent Student Project",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "ARSD Campus is a fast, private Android companion built for students of Atma Ram Sanatan Dharma College (University of Delhi). It brings portal attendance, timetable, internal marks, university date sheets, syllabi, and official college notices together in one simple native experience.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedButton(onClick = { runCatching { uriHandler.openUri(AppUpdater.REPO_URL) } }) {
                    Text("GitHub Repository")
                }
            }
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
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedButton(onClick = { runCatching { uriHandler.openUri("https://github.com/shubham-sharma-06543") } }) {
                    Text("GitHub")
                }
                OutlinedButton(onClick = { runCatching { uriHandler.openUri("https://www.linkedin.com/in/shubham-sharma-fullstack/") } }) {
                    Text("LinkedIn")
                }
                OutlinedButton(onClick = { runCatching { uriHandler.openUri("https://shubham-sharma-06543.github.io/") } }) {
                    Text("Portfolio")
                }
                OutlinedButton(onClick = { runCatching { uriHandler.openUri(LegalContent.DEVELOPER_EMAIL) } }) {
                    Text("Email")
                }
            }
        }

        CleanSurfaceCard {
            Text("Why This App Was Created", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            MultiParagraphBody(LegalContent.whyCreated)
        }

        CleanSurfaceCard {
            Text("Purpose & Official Disclaimer", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            MultiParagraphBody(LegalContent.disclaimerAndPurpose)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onOpenWebPortal("ARSD Official Website", LegalContent.OFFICIAL_WEBSITE, false) }) {
                    Text("Official Website")
                }
                TextButton(onClick = { onOpenWebPortal("ARSD Student Portal", LegalContent.OFFICIAL_PORTAL, true) }) {
                    Text("Official Portal")
                }
            }
        }

        CleanSurfaceCard {
            Text("Notice to College Administration", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            MultiParagraphBody(LegalContent.noticeToAdministration)
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { runCatching { uriHandler.openUri(LegalContent.DEVELOPER_EMAIL) } }) {
                Text("Contact Developer (shubham.ss06543@gmail.com)")
            }
        }

        CleanSurfaceCard {
            Text("Privacy Policy & Security", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            MultiParagraphBody(LegalContent.privacyPolicy)
        }

        CollapsibleCard(
            title = "Terms of Use",
            expanded = showTerms,
            onToggle = { showTerms = !showTerms },
            initiallyHiddenNote = "Tap Show to read the terms."
        ) {
            MultiParagraphBody(LegalContent.termsOfUse)
        }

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

/** A small row used inside the About page for one line of text with a value beside it. */
@Composable
internal fun AboutValueRow(label: String, value: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
