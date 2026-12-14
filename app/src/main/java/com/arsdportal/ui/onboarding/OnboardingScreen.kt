package com.arsdportal.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arsdportal.data.LegalContent
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider

private enum class LegalDialogKind(val title: String) {
    PRIVACY("Privacy Policy"),
    TERMS("Terms of Use"),
    ADMIN("Notice to College Administration"),
    DEVELOPER("About the Developer")
}

/**
 * Focused, lightweight first-launch transparency flow shown once before Login:
 * Step 0: Welcome, accessibility mission & developer context
 * Step 1: Important Disclaimer, Privacy/Terms access & mandatory checkbox consent
 */
@Composable
fun FirstLaunchOnboardingScreen(
    onAgreeAndContinue: () -> Unit,
    onExitApp: () -> Unit
) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var accepted by rememberSaveable { mutableStateOf(false) }
    var openLegalName by rememberSaveable { mutableStateOf<String?>(null) }
    val openLegal = LegalDialogKind.entries.firstOrNull { it.name == openLegalName }
    val scrollState = rememberScrollState()

    BackHandler(enabled = step == 1) {
        step = 0
    }
    LaunchedEffect(step) {
        scrollState.scrollTo(0)
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 20.dp)
                .semantics {
                    paneTitle = if (step == 0) "Welcome to ARSD Campus" else "Important Notice and Terms"
                },
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (step == 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .clearAndSetSemantics { },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "AR",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            text = "ARSD Campus",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "Student Companion · Independent Project",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                CleanSurfaceCard {
                    Text(
                        text = "Welcome! Your college services, made simpler.",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Built by a visually impaired ARSD student to make attendance, timetable, marks, date sheets, and official college notices easier to use for everyone — with or without disabilities.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "• Simple, fast, uncluttered Material 3 interface\n" +
                            "• Built natively for TalkBack, large text & high contrast\n" +
                            "• Connects directly to official college portals over HTTPS",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                CleanSurfaceCard {
                    Text(
                        text = "Why this app was created",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = LegalContent.whyCreated,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    TextButton(
                        onClick = { openLegalName = LegalDialogKind.DEVELOPER.name },
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Text("About Developer (Shubham Sharma)")
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "Note: This is an independent student project, not an official ARSD College or University of Delhi application.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Button(
                    onClick = { step = 1 },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    Text("Get started")
                }
            } else {
                Text(
                    text = "Important Notice",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Please review before signing in.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                CleanSurfaceCard {
                    Text(
                        text = "• This is an independent student project developed by Shubham Sharma (ARSD College).\n" +
                            "• This app is NOT officially affiliated with, approved by, or endorsed by ARSD College or the University of Delhi.\n" +
                            "• Official college platforms (arsdcollege.ac.in, arsdcollege.in, exam.du.ac.in) remain the primary sources of information.\n" +
                            "• Your college credentials are never collected or sent to any developer server; they connect directly to the official portal over HTTPS.\n" +
                            "• For critical academic decisions, exams, or attendance shortages, always verify on official college sources.\n" +
                            "• College administration concerns or suggestions are always welcome.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                SectionHeader("Review full details")
                CleanSurfaceCard {
                    CompactActionRow(
                        title = "Privacy Policy",
                        onClick = { openLegalName = LegalDialogKind.PRIVACY.name }
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = "Terms of Use",
                        onClick = { openLegalName = LegalDialogKind.TERMS.name }
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = "Notice to College Administration",
                        onClick = { openLegalName = LegalDialogKind.ADMIN.name }
                    )
                }

                // Single accessible Role.Checkbox stop with ToggleableState for TalkBack
                CleanSurfaceCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .toggleable(
                                value = accepted,
                                role = Role.Checkbox,
                                onValueChange = { accepted = it }
                            )
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = accepted,
                            onCheckedChange = null,
                            modifier = Modifier.clearAndSetSemantics { }
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "I understand that this is an unofficial student project and agree to the Terms of Use and Privacy Policy.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Button(
                    onClick = onAgreeAndContinue,
                    enabled = accepted,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    Text("Agree and continue")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = { step = 0 }) {
                        Text("Back")
                    }
                    OutlinedButton(onClick = onExitApp) {
                        Text("Exit app")
                    }
                }
            }
        }
    }

    openLegal?.let { kind ->
        val body = when (kind) {
            LegalDialogKind.PRIVACY -> LegalContent.privacyPolicy
            LegalDialogKind.TERMS -> LegalContent.termsOfUse
            LegalDialogKind.ADMIN -> LegalContent.noticeToAdministration
            LegalDialogKind.DEVELOPER -> LegalContent.aboutDeveloper
        }
        AlertDialog(
            onDismissRequest = { openLegalName = null },
            title = { Text(kind.title) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    body.split("\n\n", "\n").map { it.trim() }.filter { it.isNotEmpty() }.forEach { para ->
                        Text(
                            text = para,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { openLegalName = null }) {
                    Text("Close")
                }
            }
        )
    }
}
