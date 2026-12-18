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
import androidx.compose.material.icons.outlined.Chat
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
 * The Well-being and Counselling Centre, in words a screen reader can carry.
 *
 * The college's page is a picture-led page about a service a student reaches in person, so this
 * screen says the four things a student actually needs: who to talk to, when, where, and how to
 * reach them without walking to the room. Nothing here is invented: every line comes from the
 * college's own Well-being page or its own notices, and the page itself is one tap away because
 * the college is the authority on its own timings.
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
        if (!opened) onMessage("No email app found. The counsellor's address is ${SupportContent.COUNSELLOR_EMAIL}.")
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "wellbeing_today") {
            CleanSurfaceCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f)) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "If you want to talk to someone",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${SupportContent.COUNSELLING_DAYS}, ${SupportContent.COUNSELLING_TIME}, " +
                            "in ${SupportContent.COUNSELLING_ROOM}. Walk in; you do not need an appointment.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "During examinations the college also runs online sessions. " +
                            "Message ${SupportContent.COUNSELLING_WHATSAPP} on WhatsApp to get the meeting link.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "The college describes this counselling as confidential, held in a private room.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SubtleDivider()
                CompactActionRow(
                    title = "Message the counsellor on WhatsApp",
                    subtitle = SupportContent.COUNSELLING_WHATSAPP,
                    icon = Icons.Outlined.Chat,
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
                    title = "Email the counsellor",
                    subtitle = SupportContent.COUNSELLOR_EMAIL,
                    icon = Icons.Outlined.Email,
                    onClick = { openEmail() }
                )
            }
        }

        item(key = "wellbeing_counselling_header") {
            SectionHeader("Counselling")
        }
        item(key = "wellbeing_counselling") {
            CleanSurfaceCard {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "The centre offers confidential counselling in a private room, and " +
                            "the college's own page asks students to come with any worry, not only a " +
                            "diagnosed one. ${SupportContent.CENTRE_MOTTO}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(10.dp))
                    FactLine("Days", SupportContent.COUNSELLING_DAYS)
                    FactLine("Time", SupportContent.COUNSELLING_TIME)
                    FactLine("Room", SupportContent.COUNSELLING_ROOM)
                    FactLine("Counsellor", SupportContent.COUNSELLOR_NAME)
                    FactLine("Online sessions", "During examinations and preparation leave, on WhatsApp ${SupportContent.COUNSELLING_WHATSAPP}")
                }
            }
        }

        item(key = "wellbeing_medical_header") {
            SectionHeader("Medical room")
        }
        item(key = "wellbeing_medical") {
            CleanSurfaceCard {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "First aid and primary care for a minor illness or injury, without " +
                            "leaving the campus. The staff also guide you to a hospital when something " +
                            "needs more than the room can give.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(10.dp))
                    FactLine("Where", SupportContent.MEDICAL_ROOM_WHERE)
                    FactLine("Open", SupportContent.MEDICAL_ROOM_HOURS)
                    FactLine("Staff", SupportContent.MEDICAL_ROOM_STAFF)
                }
            }
        }

        item(key = "wellbeing_page") {
            CleanSurfaceCard {
                CompactActionRow(
                    title = "The college's well-being page",
                    subtitle = "Timings, the counsellor and the medical room, from the college itself",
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
                    subtitle = "The college posts changes to counselling timings here",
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
                text = "Timings can change during examinations. The college announces a change on its " +
                    "notice board and its website, and the app's Updates tab carries the same notices.",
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
private fun FactLine(label: String, value: String) {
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
