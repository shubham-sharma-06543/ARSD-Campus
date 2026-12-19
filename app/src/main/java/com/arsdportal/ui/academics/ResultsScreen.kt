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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arsdportal.AppUiState
import com.arsdportal.data.ResultSemester
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.CompactDropdownSelector
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PortalStatusBanners
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The student's SGPA and CGPA, read directly from the college portal.
 *
 * The portal leaves the obtained SGPA and CGPA empty until results are published; blank fields stay
 * blank so an unpublished semester is never misread as zero.
 */
@Composable
fun ResultsScreen(
    state: AppUiState,
    onLoad: (String?) -> Unit,
    onSelectPart: (String) -> Unit,
    onOpenWebPortal: (String, String, Boolean) -> Unit,
    onSignInAgain: () -> Unit = {}
) {
    val results = state.results
    var partMenuOpen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(results?.fetchedAt, state.signedIn) {
        val stale = results == null ||
            System.currentTimeMillis() - results.fetchedAt > FRESH_FOR_MILLIS
        if (stale && !state.resultsLoading) onLoad(results?.part)
    }

    val partOptions = remember(results?.partOptions) {
        results?.partOptions.orEmpty().filter { it.isNotBlank() }
    }
    val activePart = results?.part.orEmpty()

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (state.sessionExpired || (results != null && state.resultsProblem != null) || state.isOffline) {
            item(key = "results_banners") {
                PortalStatusBanners(
                    sessionExpired = state.sessionExpired,
                    isOffline = state.isOffline,
                    syncError = if (results != null) state.resultsProblem else null,
                    onRefresh = { onLoad(activePart.ifBlank { null }) },
                    onSignInAgain = onSignInAgain
                )
            }
        }

        if (state.resultsLoading && results == null) {
            item(key = "results_loading") {
                CleanSurfaceCard {
                    Text(
                        text = "Reading your SGPA and CGPA from the college portal…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
            }
        }

        if (results == null && !state.resultsLoading) {
            item(key = "results_nothing") {
                EmptyOrErrorState(
                    title = if (state.resultsProblem != null) {
                        "Results could not be read"
                    } else {
                        "Results are not on this phone yet"
                    },
                    body = state.resultsProblem
                        ?: "Read your SGPA and CGPA from the college portal. Blank fields stay blank until the college publishes your result.",
                    actionLabel = "Try again",
                    onAction = { onLoad(null) }
                )
            }
        }

        if (results != null) {
            if (results.recognised) {
                item(key = "results_header") {
                    CleanSurfaceCard {
                        Text(
                            text = results.courseName.ifBlank { results.courseCode }.ifBlank { "Your course" },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = buildString {
                                append("Exam session ")
                                append(results.examSession.ifBlank { "not listed" })
                                if (results.collegeRoll.isNotBlank()) {
                                    append(" · College roll ")
                                    append(results.collegeRoll)
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (partOptions.size > 1) {
                            Spacer(Modifier.height(12.dp))
                            CompactDropdownSelector(
                                activeLabel = "Part ${activePart.ifBlank { partOptions.first() }}",
                                options = partOptions.map { it to "Part $it" },
                                selectedKey = activePart.ifBlank { partOptions.first() },
                                onSelect = { onSelectPart(it) },
                                accessibilityLabel = "Choose the part whose results you want",
                                expanded = partMenuOpen,
                                onExpandedChange = { partMenuOpen = it }
                            )
                        }
                    }
                }

                item(key = "results_cgpa") {
                    CleanSurfaceCard {
                        Text(
                            text = "CGPA for Part ${activePart.ifBlank { results.part }}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (results.obtainedCgpa.isNotBlank()) {
                                buildString {
                                    append(results.obtainedCgpa)
                                    if (results.maxCgpa.isNotBlank()) append(" out of ${results.maxCgpa}")
                                }
                            } else {
                                "Not recorded on the portal yet"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (results.obtainedCgpa.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (results.obtainedCgpa.isNotBlank()) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "The college keeps CGPA year by year, not per semester.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item(key = "results_sgpa_header") {
                    SectionHeader("SGPA by semester")
                }

                if (results.semesters.isEmpty()) {
                    item(key = "results_semesters_empty") {
                        CleanSurfaceCard {
                            Text(
                                text = "The portal did not list a semester for this part.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    results.semesters.forEach { semester ->
                        item(key = "results_sem_${semester.semester}") {
                            SemesterCard(semester)
                        }
                    }
                }
            }

            if (!results.recognised) {
                item(key = "results_unreadable") {
                    ResultStatusNote(
                        title = "The portal answered, but not with your result page",
                        body = "The page returned is not recognised as your result sheet, so nothing is treated as a zero. Try refreshing later or open the portal page directly below."
                    )
                }
            } else if (!results.hasAnyResult) {
                item(key = "results_none_yet") {
                    ResultStatusNote(
                        title = "No result has been published for you yet",
                        body = "The college portal leaves your SGPA and CGPA blank until results are uploaded. Blank values never display as zero."
                    )
                }
            }

            item(key = "results_actions") {
                CleanSurfaceCard {
                    CompactActionRow(
                        title = "Open result page on portal",
                        subtitle = "The college's own page, signed in as you",
                        icon = Icons.Outlined.Language,
                        onClick = {
                            onOpenWebPortal(
                                "Result Entry (SGPA and CGPA)",
                                PORTAL_RESULT_URL,
                                true
                            )
                        }
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = "Refresh from portal",
                        subtitle = if (results.fetchedAt > 0L) {
                            "Last read ${formatReadTime(results.fetchedAt)}"
                        } else {
                            "Not read yet"
                        },
                        icon = Icons.Outlined.Refresh,
                        showsChevron = false,
                        onClick = { onLoad(activePart.ifBlank { null }) }
                    )
                }
            }

            item(key = "results_footnote") {
                Text(
                    text = "These figures come straight from your college portal. ARSD Campus only displays them and never writes to the result form.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun SemesterCard(semester: ResultSemester) {
    CleanSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Semester ${semester.semester}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            Text(
                text = if (semester.published) {
                    buildString {
                        append(semester.obtainedSgpa)
                        if (semester.maxSgpa.isNotBlank()) append(" / ${semester.maxSgpa}")
                    }
                } else {
                    "Not published yet"
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (semester.published) FontWeight.SemiBold else FontWeight.Normal,
                color = if (semester.published) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (semester.published) {
                "SGPA" + if (semester.maxSgpa.isNotBlank()) ", out of ${semester.maxSgpa}" else ""
            } else {
                "The portal has no SGPA for this semester yet."
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ResultStatusNote(title: String, body: String) {
    CleanSurfaceCard {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun formatReadTime(millis: Long): String =
    SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(millis))

private const val FRESH_FOR_MILLIS = 24L * 60L * 60L * 1000L
private const val PORTAL_RESULT_URL = "https://arsdcollege.in/Internet/Student/STD_Result_Entry.aspx"
