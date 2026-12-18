package com.arsdportal.ui.profile

import com.arsdportal.ui.theme.ArsdIcons
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arsdportal.AppUiState
import com.arsdportal.BuildConfig
import com.arsdportal.data.AppUpdater
import com.arsdportal.data.LegalContent
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.SubtleDivider
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip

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

/** A URL may break after a separator, never in the middle of a word. */
private fun breakableUrl(url: String): String =
    url.replace("/", "/\u200B").replace(".", ".\u200B").replace("-", "-\u200B")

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
            // The crest gets its own surface. The asset is a JPEG on a white ground, so on a dark
            // card it drew as a white rectangle. Knocking the white out is not an option: the emblem
            // has white inside it. A fixed pale plaque is deliberate in both themes and leaves the
            // asset untouched.
            Box(
                modifier = Modifier
                    .align(androidx.compose.ui.Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                    .padding(8.dp)
            ) {
                Image(
                    painter = androidx.compose.ui.res.painterResource(id = com.arsdportal.R.drawable.arsd_college_crest),
                    contentDescription = "The crest of Atma Ram Sanatan Dharma College",
                    modifier = Modifier.size(120.dp)
                )
            }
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
            val clipboard = LocalClipboardManager.current
            var devNote by rememberSaveable { mutableStateOf("") }
            fun openExternalUrl(label: String, url: String) {
                val opened = runCatching { uriHandler.openUri(url) }.isSuccess
                if (!opened) {
                    devNote = "Could not open $label on this phone."
                } else if (devNote.isNotBlank()) {
                    devNote = ""
                }
            }

            Text(
                text = "About the Developer",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .size(44.dp)
                        .clearAndSetSemantics { }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "SS",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Shubham Sharma",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Full-Stack Developer · ARSD College Student",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "ARSD Campus was built by Shubham Sharma, a visually impaired student of Atma Ram Sanatan Dharma College.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            MultiParagraphBody(LegalContent.aboutDeveloper, MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(10.dp))
            SubtleDivider()
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Connect & Portfolio",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(4.dp))
            CompactActionRow(
                title = "Portfolio Website",
                subtitle = breakableUrl("shubham-sharma-06543.github.io"),
                icon = ArsdIcons.Language,
                showsChevron = false,
                trailingText = "Open",
                onClick = { openExternalUrl("Portfolio", LegalContent.DEVELOPER_PORTFOLIO) }
            )
            SubtleDivider()
            CompactActionRow(
                title = "Instagram",
                subtitle = breakableUrl("@btw.shub.544"),
                painter = painterResource(id = com.arsdportal.R.drawable.ic_brand_instagram),
                showsChevron = false,
                trailingText = "Open",
                onClick = { openExternalUrl("Instagram", LegalContent.DEVELOPER_INSTAGRAM) }
            )
            SubtleDivider()
            CompactActionRow(
                title = "LinkedIn",
                subtitle = breakableUrl("linkedin.com/in/shubham-sharma-fullstack"),
                painter = painterResource(id = com.arsdportal.R.drawable.ic_brand_linkedin),
                showsChevron = false,
                trailingText = "Open",
                onClick = { openExternalUrl("LinkedIn", LegalContent.DEVELOPER_LINKEDIN) }
            )
            SubtleDivider()
            CompactActionRow(
                title = "GitHub",
                subtitle = breakableUrl("github.com/shubham-sharma-06543"),
                painter = painterResource(id = com.arsdportal.R.drawable.ic_brand_github),
                showsChevron = false,
                trailingText = "Open",
                onClick = { openExternalUrl("GitHub", LegalContent.DEVELOPER_GITHUB) }
            )
            SubtleDivider()
            CompactActionRow(
                title = "Telegram",
                subtitle = "@shubham-sharma-06543",
                painter = painterResource(id = com.arsdportal.R.drawable.ic_brand_telegram),
                showsChevron = false,
                trailingText = "Open",
                onClick = { openExternalUrl("Telegram", LegalContent.DEVELOPER_TELEGRAM) }
            )
            SubtleDivider()
            CompactActionRow(
                title = "Email",
                subtitle = LegalContent.DEVELOPER_ADDRESS,
                icon = ArsdIcons.Email,
                showsChevron = false,
                trailingText = "Send",
                onClick = {
                    val opened = runCatching { uriHandler.openUri(LegalContent.DEVELOPER_EMAIL) }.isSuccess
                    if (!opened) {
                        clipboard.setText(AnnotatedString(LegalContent.DEVELOPER_ADDRESS))
                        devNote = "No email app found. Email copied: ${LegalContent.DEVELOPER_ADDRESS}"
                    } else if (devNote.isNotBlank()) {
                        devNote = ""
                    }
                }
            )
            TextButton(
                onClick = {
                    clipboard.setText(AnnotatedString(LegalContent.DEVELOPER_ADDRESS))
                    devNote = "Email copied: ${LegalContent.DEVELOPER_ADDRESS}"
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Copy email address")
            }
            AnnouncementLine(devNote)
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
                icon = ArsdIcons.Gavel,
                onClick = onOpenTerms
            )
            SubtleDivider()
            CompactActionRow(
                title = "Privacy Policy",
                subtitle = "What stays on your phone, what leaves it, and how to delete it",
                icon = ArsdIcons.Lock,
                onClick = onOpenPrivacy
            )
            SubtleDivider()
            CompactActionRow(
                title = "Disclaimer",
                subtitle = "Not an official college app, and where the official record is",
                icon = ArsdIcons.Info,
                onClick = onOpenDisclaimer
            )
            SubtleDivider()
            CompactActionRow(
                title = "About Us",
                subtitle = "Who made it, why, and how to reach him",
                icon = ArsdIcons.Person,
                onClick = onOpenAboutUs
            )
            SubtleDivider()
            CompactActionRow(
                title = "Data and permissions",
                subtitle = "Every permission this app asks for, why, and what a refusal costs",
                icon = ArsdIcons.Security,
                onClick = onOpenPermissions
            )
            SubtleDivider()
            CompactActionRow(
                title = "Grievance and contact",
                subtitle = "What is kept, how to report an issue, and how to reach the developer",
                icon = ArsdIcons.ContactSupport,
                onClick = onOpenGrievance
            )
            SubtleDivider()
            CompactActionRow(
                title = "Third-party services",
                subtitle = "College sites, GitHub releases and notification delivery",
                icon = ArsdIcons.CloudQueue,
                onClick = onOpenThirdParties
            )
            SubtleDivider()
            CompactActionRow(
                title = "Accessibility statement",
                subtitle = "What works with TalkBack and large text, and honest limitations",
                icon = ArsdIcons.AccessibilityNew,
                onClick = onOpenAccessibility
            )
            SubtleDivider()
            CompactActionRow(
                title = "Copyright and trademark",
                subtitle = "ARSD College and DU ownership and student project notice",
                icon = ArsdIcons.Copyright,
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
