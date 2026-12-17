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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arsdportal.AppUiState
import com.arsdportal.data.DataFreshness
import com.arsdportal.data.MarksRow
import com.arsdportal.data.PortalParser
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PortalStatusBanners
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.theme.Spacing
import androidx.compose.ui.semantics.contentDescription

@Composable
internal fun MarksTab(
    state: AppUiState,
    onRefresh: () -> Unit,
    onSignInAgain: () -> Unit = {}
) {
    val snap = state.snapshot
    if (snap == null || (snap.marks.isEmpty() && snap.classTest.isEmpty())) {
        PullRefreshHost(isRefreshing = state.syncing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.insideCard)) {
                        PortalStatusBanners(
                            sessionExpired = state.sessionExpired,
                            isOffline = state.isOffline || state.freshness == DataFreshness.OFFLINE,
                            syncError = state.syncError,
                            onRefresh = onRefresh,
                            onSignInAgain = onSignInAgain
                        )
                    }
                }
                item {
                    val neverRead = snap == null
                    val failed = state.syncError != null || state.sessionExpired
                    EmptyOrErrorState(
                        title = when {
                            neverRead -> "Marks are not on this phone yet"
                            failed -> "Marks could not be read just now"
                            else -> "No marks published yet"
                        },
                        body = when {
                            neverRead -> "Refresh to read your marks from the college portal: internal marks, tutorials and class tests."
                            failed -> "The portal did not answer with your marks. The next read will try again, and nothing saved has been removed."
                            else -> "Your internal marks, tutorials and class tests will appear here once your department uploads them."
                        },
                        actionLabel = "Refresh",
                        onAction = onRefresh
                    )
                }
            }
        }
        return
    }

    val mergedRows = remember(snap.marks, snap.classTest) {
        val usedCtIndices = HashSet<Int>()
        val combined = ArrayList<MarksRow>(snap.marks.size + snap.classTest.size)
        snap.marks.forEach { m ->
            // A class-test row is claimed once. indexOfFirst alone handed the same row to every
            // marks row that matched it, so two papers sharing a code or a name were both shown
            // that one row's class test and assignment.
            val ctIdx = snap.classTest.withIndex().firstOrNull { (idx, ctRow) ->
                idx !in usedCtIndices && (
                    if (m.paperCode.isNotBlank() && ctRow.paperCode.isNotBlank()) {
                        ctRow.paperCode.equals(m.paperCode, ignoreCase = true)
                    } else {
                        ctRow.paperName.equals(m.paperName, ignoreCase = true)
                    }
                    )
            }?.index ?: -1
            if (ctIdx >= 0) {
                usedCtIndices.add(ctIdx)
                val ct = snap.classTest[ctIdx]
                combined.add(
                    m.copy(
                        classTest = ct.classTest,
                        maxClassTest = ct.maxClassTest,
                        assignment = ct.assignment,
                        maxAssignment = ct.maxAssignment
                    )
                )
            } else {
                combined.add(m)
            }
        }
        snap.classTest.forEachIndexed { idx, ct ->
            if (idx !in usedCtIndices) combined.add(ct)
        }
        val seen = HashMap<String, Int>()
        combined.map { row ->
            val base = "${row.paperCode}|${row.paperName}"
            val count = (seen[base] ?: 0) + 1
            seen[base] = count
            "$base#$count" to row
        }
    }

    PullRefreshHost(isRefreshing = state.syncing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
            modifier = Modifier.fillMaxSize()
        ) {
            if (state.syncing) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            }
            if (state.sessionExpired || state.isOffline || state.freshness == DataFreshness.OFFLINE || !state.syncError.isNullOrBlank() || snap.partialWarnings.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.insideCard)) {
                        PortalStatusBanners(
                            sessionExpired = state.sessionExpired,
                            isOffline = state.isOffline || state.freshness == DataFreshness.OFFLINE,
                            syncError = state.syncError,
                            partialWarnings = snap.partialWarnings,
                            onRefresh = onRefresh,
                            onSignInAgain = onSignInAgain
                        )
                    }
                }
            }
            item {
                val publishedCount = mergedRows.count { (_, it) ->
                    it.ia.isNotBlank() || it.classTest.isNotBlank() || it.tu.isNotBlank() ||
                        it.assignment.isNotBlank()
                }
                // The heading the rest of the app uses, instead of a small caption inside the card:
                // on this screen the cards were the only structure, so a reader had no sections to
                // move between.
                SectionHeader("Assessment summary")
                CleanSurfaceCard(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(end = Spacing.insideCard)
                        ) {
                            Text(
                                text = "$publishedCount of ${mergedRows.size} ${if (mergedRows.size == 1) "subject" else "subjects"} ${if (publishedCount == 1) "has" else "have"} marks",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
            // Where the numbers come from, said once. Nothing on this screen is calculated by the
            // app: every mark is the college's own figure, read from the page.
            item(key = "marks_source") {
                Text(
                    text = "These marks come from the college page. The app does not work any of them out.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {
                            contentDescription =
                                "These marks come from the college page. The app does not work any of them out."
                        }
                )
            }
            val confirmStatus = snap.iaConfirmStatus
            val confirmDate = snap.iaConfirmDate
            if (confirmStatus.isNotBlank() || confirmDate.isNotBlank()) {
                val confirmed = confirmStatus.isNotBlank() && !confirmStatus.equals("nil", ignoreCase = true)
                item(key = "ia_confirm") {
                    CleanSurfaceCard {
                        Text(
                            text = if (confirmed) {
                                "Marks confirmed" + if (confirmDate.isNotBlank()) " on $confirmDate" else ""
                            } else {
                                "Marks not confirmed yet"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = if (confirmed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!confirmed) {
                            Spacer(Modifier.height(Spacing.hairline))
                            Text(
                                text = "Open the college page to confirm them once your teachers have entered the marks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item(key = "marks_papers_hdr") { SectionHeader("Your subjects") }
            items(mergedRows, key = { it.first }) { (_, m) ->
                CleanSurfaceCard {
                    Text(
                        text = m.paperName.ifBlank {
                            if (m.paperCode.isNotBlank()) "Subject ${m.paperCode}" else "Subject"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    // The teacher the portal names for this paper, when it names one. Under the
                    // paper, where it belongs, rather than in a separate list of staff.
                    val teacher = remember(m.paperCode, snap.papers) {
                        snap.papers.firstOrNull {
                            m.paperCode.isNotBlank() && it.paperCode.equals(m.paperCode, ignoreCase = true)
                        }?.faculty?.trim().orEmpty()
                    }
                    if (teacher.isNotBlank()) {
                        Spacer(Modifier.height(Spacing.hairline))
                        Text(
                            text = teacher,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(Spacing.medium))
                    MarkMetricRow("Internal assessment", m.ia, m.maxIa)
                    SubtleDivider()
                    MarkMetricRow("Tutorial", m.tu, m.maxTu)
                    if (m.classTest.isNotBlank() || m.assignment.isNotBlank()) {
                        SubtleDivider()
                        MarkMetricRow("Class test", m.classTest, m.maxClassTest)
                        if (m.assignment.isNotBlank()) {
                            SubtleDivider()
                            MarkMetricRow("Assignment", m.assignment, m.maxAssignment)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkMetricRow(
    label: String,
    value: String,
    max: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(vertical = Spacing.small),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val formattedVal = PortalParser.strictDecimal(value)?.let { PortalParser.formatMark(it) } ?: value.trim()
        val formattedMax = PortalParser.strictDecimal(max)?.let { PortalParser.formatMark(it) } ?: max.trim()
        // A blank in the portal is a mark that has not been published, not a component that does not
        // exist. The app cannot tell the two apart from the page, so it says the one it knows.
        val shown = when {
            value.isBlank() -> "Not published"
            formattedMax.isNotBlank() -> "$formattedVal / $formattedMax"
            else -> formattedVal
        }
        Text(
            text = shown,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (value.isNotBlank()) FontWeight.Medium else FontWeight.Normal,
            color = if (value.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
