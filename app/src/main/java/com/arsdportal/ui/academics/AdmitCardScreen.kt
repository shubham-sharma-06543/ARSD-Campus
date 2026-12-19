package com.arsdportal.ui.academics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arsdportal.data.AdmitCardInfo
import com.arsdportal.data.Greeting
import com.arsdportal.data.SamarthGuide
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider
import java.util.Calendar

/**
 * Exam admit cards: how students download them on DU Samarth and get them stamped at college.
 */
@Composable
fun AdmitCardScreen(
    onOpenWebPortal: (String, String, Boolean) -> Unit
) {
    val today = remember { Calendar.getInstance(Greeting.INDIA) }
    val windowOver = remember(today) { pastLastDay(today) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "admit_intro") {
            CleanSurfaceCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f)) {
                Text(
                    text = "Where admit cards come from",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .padding(bottom = 6.dp)
                        .semantics { heading() }
                )
                Text(
                    text = "Download your admit card from the DU Samarth portal, then get it stamped at college before your examination as instructed by the Examination Committee.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                SubtleDivider()
                CompactActionRow(
                    title = "Open the DU Samarth portal",
                    subtitle = "Download your admit card",
                    icon = Icons.Outlined.Language,
                    onClick = {
                        onOpenWebPortal("DU Samarth portal", SamarthGuide.PORTAL_URL, false)
                    }
                )
            }
        }

        item(key = "admit_window") {
            CleanSurfaceCard(
                containerColor = if (windowOver) {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                } else {
                    MaterialTheme.colorScheme.surface
                }
            ) {
                Text(
                    text = if (windowOver) {
                        "Stamping schedule for Nov–Dec 2026 has closed"
                    } else {
                        "Stamping admit cards"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .padding(bottom = 6.dp)
                        .semantics { heading() }
                )
                Text(
                    text = if (windowOver) {
                        "The notice of ${AdmitCardInfo.NOTICE_DATE} called each stream for stamping up to 2 December 2026. If your admit card still needs a stamp, visit the college office or Examination Committee desk."
                    } else {
                        "The notice of ${AdmitCardInfo.NOTICE_DATE} calls each stream by day. A follow-up notice on ${AdmitCardInfo.VENUE_CHANGE_DATE} moved Arts and Commerce stamping to the Commerce Department."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        item(key = "admit_schedule_header") { SectionHeader("College schedule") }
        item(key = "admit_schedule") {
            CleanSurfaceCard {
                AdmitCardInfo.SCHEDULE.forEach { slot ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                    ) {
                        Text(
                            text = slot.stream,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = slot.whenText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Venue: ${slot.venue}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (windowOver) {
                    Text(
                        text = "Dates shown for reference only — those slots have already passed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }

        item(key = "admit_notices") {
            CleanSurfaceCard {
                CompactActionRow(
                    title = "Admit card notice",
                    subtitle = AdmitCardInfo.NOTICE_DATE,
                    icon = Icons.Outlined.Description,
                    onClick = {
                        onOpenWebPortal(
                            "Examination admit card",
                            AdmitCardInfo.NOTICE_IMAGE_URL,
                            false
                        )
                    }
                )
                SubtleDivider()
                CompactActionRow(
                    title = "Venue change notice",
                    subtitle = AdmitCardInfo.VENUE_CHANGE_DATE,
                    icon = Icons.Outlined.Description,
                    onClick = {
                        onOpenWebPortal(
                            "Change of venue",
                            AdmitCardInfo.VENUE_IMAGE_URL,
                            false
                        )
                    }
                )
            }
        }
    }
}

private fun pastLastDay(today: Calendar): Boolean {
    val now = today.get(Calendar.YEAR) * 10000 +
        (today.get(Calendar.MONTH) + 1) * 100 +
        today.get(Calendar.DAY_OF_MONTH)
    val last = AdmitCardInfo.LAST_DAY_YEAR * 10000 +
        AdmitCardInfo.LAST_DAY_MONTH * 100 +
        AdmitCardInfo.LAST_DAY_DAY
    return now > last
}
