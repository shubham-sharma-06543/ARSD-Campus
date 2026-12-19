package com.arsdportal.ui.academics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import com.arsdportal.data.Greeting
import com.arsdportal.data.SamarthGuide
import com.arsdportal.data.SamarthGuide.DeadlinePhase
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider
import java.util.Calendar
import java.util.Locale

/**
 * Accessible text and step-by-step guide for verifying IA & CA marks on DU Samarth.
 *
 * Uses [SamarthGuide] date helpers in Indian college time so the status copy adapts accurately
 * before, on, and after the deadline without presenting an expired date as upcoming.
 */
@Composable
fun IaVerificationScreen(
    studentSemester: String,
    onOpenWebPortal: (String, String, Boolean) -> Unit
) {
    val appliesToMe = remember(studentSemester) {
        val s = studentSemester.trim().trim('.').uppercase(Locale.US)
        s == "I" || s == "III" || s == "V" || s == "VII" ||
            s == "1" || s == "3" || s == "5" || s == "7"
    }
    val today = remember { Calendar.getInstance(Greeting.INDIA) }
    val phase = remember(today) { SamarthGuide.deadlinePhase(today) }
    val daysLeft = remember(today) { SamarthGuide.daysUntilDeadline(today) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "ia_deadline") {
            CleanSurfaceCard(
                containerColor = if (phase == DeadlinePhase.PASSED) {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f)
                }
            ) {
                Text(
                    text = when (phase) {
                        DeadlinePhase.PASSED -> "The last date has passed"
                        DeadlinePhase.TODAY -> "Today is the last date"
                        DeadlinePhase.BEFORE -> "Last date: ${SamarthGuide.NOTICE_LAST_DATE}"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = when (phase) {
                        DeadlinePhase.PASSED ->
                            "The college's notice of ${SamarthGuide.NOTICE_DATE} set " +
                                "${SamarthGuide.NOTICE_LAST_DATE} as the last date for checking " +
                                "internal assessment and continuous assessment marks of " +
                                "${SamarthGuide.NOTICE_SEMESTERS} on the DU Samarth portal. Since that date " +
                                "has passed, contact your subject teacher directly if a mark still needs review."
                        DeadlinePhase.TODAY ->
                            "Today, ${SamarthGuide.NOTICE_LAST_DATE}, is the last date in the " +
                                "${SamarthGuide.NOTICE_DATE} notice for checking IA and CA marks of " +
                                "${SamarthGuide.NOTICE_SEMESTERS} on DU Samarth. Check them today."
                        DeadlinePhase.BEFORE ->
                            "The college's notice of ${SamarthGuide.NOTICE_DATE} asks students of " +
                                "${SamarthGuide.NOTICE_SEMESTERS} to verify their internal " +
                                "assessment and continuous assessment marks on DU Samarth by ${SamarthGuide.NOTICE_LAST_DATE}."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (phase == DeadlinePhase.BEFORE && daysLeft in 1..7) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (daysLeft == 1) "That is tomorrow." else "That is $daysLeft days from today.",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (appliesToMe) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "This applies to you: your portal record says Semester $studentSemester.",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        item(key = "ia_consequence") {
            CleanSurfaceCard {
                Text(
                    text = if (phase == DeadlinePhase.PASSED) "What the notice states" else "Why checking on time matters",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "A student who does not report a discrepancy before the deadline is taken to accept the uploaded marks, and marks become final once uploaded.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (phase == DeadlinePhase.PASSED) {
                        "If a mark is still wrong, speak with the teacher who teaches that paper as soon as possible."
                    } else {
                        "Checking on DU Samarth takes a minute."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item(key = "ia_steps_header") {
            SectionHeader("How to check on DU Samarth")
        }
        item(key = "ia_steps") {
            CleanSurfaceCard {
                SamarthGuide.STEPS.forEachIndexed { index, step ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                    ) {
                        Text(
                            text = "${index + 1}.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(24.dp)
                        )
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                SubtleDivider()
                CompactActionRow(
                    title = "Open the DU Samarth portal",
                    subtitle = "Sign in and follow Component-wise Result",
                    icon = Icons.Outlined.Language,
                    onClick = {
                        onOpenWebPortal("DU Samarth portal", SamarthGuide.PORTAL_URL, false)
                    }
                )
            }
        }

        item(key = "ia_notice") {
            CleanSurfaceCard {
                CompactActionRow(
                    title = "Open the original notice",
                    subtitle = "${SamarthGuide.NOTICE_DATE} · College announcement scan",
                    icon = Icons.Outlined.Description,
                    onClick = {
                        onOpenWebPortal(
                            "Verification of IA and CA marks",
                            SamarthGuide.NOTICE_IMAGE_URL,
                            false
                        )
                    }
                )
            }
        }

        item(key = "ia_where_marks") {
            Text(
                text = "Internal marks shown inside ARSD Campus come from the college portal, while final verification against university records happens on DU Samarth.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            )
        }
    }
}
