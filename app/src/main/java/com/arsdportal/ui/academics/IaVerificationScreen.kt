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
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Where a student now checks their internal assessment and continuous assessment marks.
 *
 * The college's 17 December 2026 notice moved that verification to the DU Samarth portal. The
 * notice itself is a photograph of a signed sheet, which a screen reader reads as nothing at
 * all, so the deadline and the consequence of missing it are written out here in words, and the
 * steps are the ones the portal's own screens use.
 *
 * The date is read when the screen opens, so the same screen says "three days left" before the
 * last date and "the last date has passed" after it. A deadline that has gone must never read as
 * a deadline still to come: the two call for opposite things from a student.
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
    val today = remember { Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")) }
    val passed = remember(today) { isPastDeadline(today) }
    val isDeadlineDay = remember(today) { isDeadlineDay(today) }
    val daysLeft = remember(today) { daysUntilDeadline(today) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "ia_deadline") {
            CleanSurfaceCard(
                containerColor = if (passed) {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f)
                }
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = when {
                            passed -> "The last date has passed"
                            isDeadlineDay -> "Today is the last date"
                            else -> "Last date: ${SamarthGuide.NOTICE_LAST_DATE}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = when {
                            passed ->
                                "The college's notice of ${SamarthGuide.NOTICE_DATE} set " +
                                    "${SamarthGuide.NOTICE_LAST_DATE} as the last date for checking " +
                                    "internal assessment and continuous assessment marks of " +
                                    "${SamarthGuide.NOTICE_SEMESTERS} on the DU Samarth portal. That " +
                                    "date has gone, so this is no longer something to do before a " +
                                    "deadline; it is something to raise with your teacher if a mark " +
                                    "is wrong."
                            isDeadlineDay ->
                                "Today, ${SamarthGuide.NOTICE_LAST_DATE}, is the last date the " +
                                    "college's notice of ${SamarthGuide.NOTICE_DATE} gives for " +
                                    "checking internal assessment and continuous assessment marks of " +
                                    "${SamarthGuide.NOTICE_SEMESTERS} on the DU Samarth portal. " +
                                    "Check them today."
                            else ->
                                "The college's notice of ${SamarthGuide.NOTICE_DATE} says students of " +
                                    "${SamarthGuide.NOTICE_SEMESTERS} must check their internal " +
                                    "assessment and continuous assessment marks on the DU Samarth " +
                                    "portal by ${SamarthGuide.NOTICE_LAST_DATE}."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!passed && !isDeadlineDay && daysLeft in 0..7) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (daysLeft == 1) {
                                "That is tomorrow."
                            } else {
                                "That is $daysLeft days from today."
                            },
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
        }

        item(key = "ia_consequence") {
            CleanSurfaceCard {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = if (passed) "What the notice says now" else "If you do not check in time",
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
                        text = if (passed) {
                            "If a mark is still wrong, go to the teacher who teaches that paper and ask " +
                                "what can be done now. The app cannot correct it, and it will not pretend " +
                                "the date has not passed."
                        } else {
                            "A wrong mark found after the date stays wrong. Checking takes a minute."
                        },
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

/** The last date in the college's notice, as a calendar day in the college's own timezone. */
private const val DEADLINE_YEAR = 2026
private const val DEADLINE_MONTH = 12
private const val DEADLINE_DAY = 21

private fun isDeadlineDay(today: Calendar): Boolean =
    today.get(Calendar.YEAR) == DEADLINE_YEAR &&
        today.get(Calendar.MONTH) + 1 == DEADLINE_MONTH &&
        today.get(Calendar.DAY_OF_MONTH) == DEADLINE_DAY

private fun isPastDeadline(today: Calendar): Boolean {
    val now = today.get(Calendar.YEAR) * 10000 +
        (today.get(Calendar.MONTH) + 1) * 100 +
        today.get(Calendar.DAY_OF_MONTH)
    return now > DEADLINE_YEAR * 10000 + DEADLINE_MONTH * 100 + DEADLINE_DAY
}

/** Whole days from today to the last date, counting the way a person counts. */
private fun daysUntilDeadline(today: Calendar): Int {
    val start = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        set(today.get(Calendar.YEAR), today.get(Calendar.MONTH), today.get(Calendar.DAY_OF_MONTH))
    }
    val end = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
        set(DEADLINE_YEAR, DEADLINE_MONTH - 1, DEADLINE_DAY, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val diff = end.timeInMillis - start.timeInMillis
    return (diff / (24L * 60L * 60L * 1000L)).toInt()
}
