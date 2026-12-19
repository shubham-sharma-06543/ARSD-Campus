package com.arsdportal.ui.profile

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.arsdportal.data.SupportContent
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.components.openInCustomTabOrBrowser

/**
 * The Well-being and Counselling Centre, written clearly for both visual browsing and TalkBack.
 */
@Composable
fun WellbeingScreen(
    onOpenWebPortal: (String, String, Boolean) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val toolbarColor = MaterialTheme.colorScheme.surface.toArgb()

    fun openEmail() {
        val opened = runCatching {
            context.startActivity(
                Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${SupportContent.COUNSELLOR_EMAIL}"))
            )
        }.isSuccess
        if (!opened) onMessage("No email app found. Counsellor email: ${SupportContent.COUNSELLOR_EMAIL}")
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "wellbeing_today") {
            CleanSurfaceCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f)) {
                Text(
                    text = "If you want to talk to someone",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${SupportContent.COUNSELLING_DAYS}, ${SupportContent.COUNSELLING_TIME}, in ${SupportContent.COUNSELLING_ROOM}. Walk in — no prior appointment required.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "During examinations, online counselling sessions are also available by messaging ${SupportContent.COUNSELLING_WHATSAPP} on WhatsApp for a Google Meet link.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Confidential counselling in a private room.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                SubtleDivider()
                CompactActionRow(
                    title = "Message counsellor on WhatsApp",
                    subtitle = SupportContent.COUNSELLING_WHATSAPP,
                    icon = Icons.AutoMirrored.Outlined.Chat,
                    onClick = {
                        openInCustomTabOrBrowser(
                            context,
                            SupportContent.COUNSELLING_WHATSAPP_LINK,
                            toolbarColor,
                            onMessage
                        )
                    }
                )
                SubtleDivider()
                CompactActionRow(
                    title = "Email counsellor",
                    subtitle = SupportContent.COUNSELLOR_EMAIL,
                    icon = Icons.Outlined.Email,
                    onClick = { openEmail() }
                )
            }
        }

        item(key = "wellbeing_counselling_header") {
            SectionHeader("Counselling details")
        }
        item(key = "wellbeing_counselling") {
            CleanSurfaceCard {
                Text(
                    text = "Students can approach the centre with any personal, academic, or exam stress. ${SupportContent.CENTRE_MOTTO}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(10.dp))
                WellbeingFactLine("Days", SupportContent.COUNSELLING_DAYS)
                WellbeingFactLine("Time", SupportContent.COUNSELLING_TIME)
                WellbeingFactLine("Room", SupportContent.COUNSELLING_ROOM)
                WellbeingFactLine("Counsellor", SupportContent.COUNSELLOR_NAME)
                WellbeingFactLine("Exam online sessions", "WhatsApp ${SupportContent.COUNSELLING_WHATSAPP}")
            }
        }

        item(key = "wellbeing_medical_header") {
            SectionHeader("Campus medical room")
        }
        item(key = "wellbeing_medical") {
            CleanSurfaceCard {
                Text(
                    text = "First aid and primary care for minor illness or injury on campus.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(10.dp))
                WellbeingFactLine("Location", SupportContent.MEDICAL_ROOM_WHERE)
                WellbeingFactLine("Hours", SupportContent.MEDICAL_ROOM_HOURS)
                WellbeingFactLine("Staff", SupportContent.MEDICAL_ROOM_STAFF)
            }
        }

        item(key = "wellbeing_page") {
            CleanSurfaceCard {
                CompactActionRow(
                    title = "College well-being page",
                    subtitle = "Official timings and updates on arsdcollege.ac.in",
                    icon = Icons.Outlined.Language,
                    onClick = {
                        onOpenWebPortal(
                            "Well-being and Counselling Centre",
                            SupportContent.WELLBEING_PAGE,
                            false
                        )
                    }
                )
                SubtleDivider()
                CompactActionRow(
                    title = "College announcements",
                    subtitle = "Notices for updated timings",
                    icon = Icons.Outlined.LocalHospital,
                    onClick = {
                        onOpenWebPortal(
                            "College announcements",
                            SupportContent.ANNOUNCEMENTS_PAGE,
                            false
                        )
                    }
                )
            }
        }

        item(key = "wellbeing_note") {
            Text(
                text = "Timings can change during examinations; the college's notice board and website are the final authority.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun WellbeingFactLine(label: String, value: String) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
