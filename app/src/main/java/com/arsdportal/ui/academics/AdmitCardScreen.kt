package com.arsdportal.ui.academics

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
import com.arsdportal.data.SamarthGuide
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider
import java.util.Calendar
import java.util.TimeZone

/**
 * The examination admit card: where it comes from, and the stamping the college called for.
 *
 * Both notices about the stamping are photographs of signed sheets, and both dates have passed.
 * A schedule that is over must not read as a schedule to come, so the screen checks the date and
 * says which one it is. What is left after the window is a question, and the screen answers it
 * with the committee the college names rather than with an invented helpline.
 */
@Composable
fun AdmitCardScreen(
    onOpenWebPortal: (String, String, Boolean) -> Unit
) {
    val today = remember { Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")) }
    val windowOver = remember(today) { pastLastDay(today) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "admit_where") {
            CleanSurfaceCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f)) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "Your admit card comes from the DU Samarth portal",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Download it there, then have it stamped by the college as the " +
                            "college's own notice asks. An admit card the college has not verified " +
                            "and stamped is not enough to sit the examination.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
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

        item(key = "admit_status") {
            CleanSurfaceCard {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = if (windowOver) {
                            "The stamping days the college announced have passed"
                        } else {
                            "The college is stamping admit cards"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (windowOver) {
                            "The notice of ${AdmitCardInfo.NOTICE_DATE} called each stream on its own " +
                                "day, and the last of those days was 2 December 2026. If your admit " +
                                "card was never stamped, go to the Examination Committee or the " +
                                "college office and ask what to do now. The college's committees page " +
                                "names the Examination Committee's convenor."
                        } else {
                            "The notice of ${AdmitCardInfo.NOTICE_DATE} calls each stream on its own " +
                                "day, at the venue below. A second notice on " +
                                "${AdmitCardInfo.VENUE_CHANGE_DATE} changed the venue for Arts and " +
                                "Commerce to the Commerce Department."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        item(key = "admit_schedule_header") { SectionHeader("The college's schedule") }
        item(key = "admit_schedule") {
            CleanSurfaceCard {
                Column(Modifier.padding(16.dp)) {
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
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "These days have gone. They are here so you can see what the " +
                                "college asked for and when, not as something still to come.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item(key = "admit_notices") {
            CleanSurfaceCard {
                CompactActionRow(
                    title = "The admit card notice",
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
                    title = "The venue change notice",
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
