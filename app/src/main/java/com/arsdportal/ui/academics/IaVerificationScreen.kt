package com.arsdportal.ui.academics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.arsdportal.data.SamarthGuide
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider
import java.util.Locale

/**
 * Where a student now checks their internal assessment and continuous assessment marks.
 *
 * The college's 17 December 2026 notice moved that verification to the DU Samarth portal. The
 * notice itself is a photograph of a signed sheet, which a screen reader reads as nothing at
 * all, so the deadline and the consequence of missing it are written out here in words, and the
 * steps are the ones the portal's own screens use.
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

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "ia_deadline") {
            CleanSurfaceCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f)) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "Last date: ${SamarthGuide.NOTICE_LAST_DATE}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "The college's notice of ${SamarthGuide.NOTICE_DATE} says students of " +
                            "${SamarthGuide.NOTICE_SEMESTERS} must check their internal assessment and " +
                            "continuous assessment marks on the DU Samarth portal.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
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
        }

        item(key = "ia_consequence") {
            CleanSurfaceCard {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "If you do not check",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "The notice says that a student who does not verify in time is taken to " +
                            "have no discrepancy, that the marks become final once uploaded, and that no " +
                            "change is considered after the date under any circumstances.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "A wrong mark found after the date stays wrong. Checking takes a minute.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item(key = "ia_steps_header") {
            SectionHeader("How to check, step by step")
        }
        item(key = "ia_steps") {
            CleanSurfaceCard {
                Column(Modifier.padding(16.dp)) {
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
                }
                SubtleDivider()
                CompactActionRow(
                    title = "Open the DU Samarth portal",
                    subtitle = "Sign in, then follow the steps above",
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
                    title = "The college's notice",
                    subtitle = "17 December 2026, as the college posted it",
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
                text = "The marks shown in this app are the ones the college portal publishes. " +
                    "Samarth is a separate system run by the University, and it is the one that " +
                    "counts for these semesters.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            )
        }
    }
}
