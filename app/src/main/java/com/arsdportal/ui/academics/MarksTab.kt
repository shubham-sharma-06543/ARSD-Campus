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
import com.arsdportal.ui.components.SubtleDivider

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
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            neverRead -> "Read your record from the college portal to see internal assessment, tutorial and class test marks."
                            failed -> "The portal did not answer with your marks. The next read will try again, and nothing saved has been removed."
                            else -> "Internal assessment, tutorial, and class test marks will appear here once uploaded by your department."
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
            val ctIdx = snap.classTest.indexOfFirst { ctRow ->
                if (m.paperCode.isNotBlank() && ctRow.paperCode.isNotBlank()) {
                    ctRow.paperCode.equals(m.paperCode, ignoreCase = true)
                } else {
                    ctRow.paperName.equals(m.paperName, ignoreCase = true)
                }
            }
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

    val iaScoredTotal = remember(mergedRows) {
        var got = 0.0
        var max = 0.0
        var count = 0
        mergedRows.forEach { (_, r) ->
            val v = PortalParser.strictDecimal(r.ia)
            val m = PortalParser.strictDecimal(r.maxIa)
            if (v != null && m != null && m > 0.0) {
                got += v
                max += m
                count++
            }
        }
        if (count > 0 && max > 0.0) PortalParser.formatMark(got) to PortalParser.formatMark(max) else null
    }

    PullRefreshHost(isRefreshing = state.syncing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (state.syncing) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            }
            if (state.sessionExpired || state.isOffline || state.freshness == DataFreshness.OFFLINE || !state.syncError.isNullOrBlank() || snap.partialWarnings.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    it.ia.isNotBlank() || it.classTest.isNotBlank() || it.tu.isNotBlank()
                }
                CleanSurfaceCard(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            Text(
                                text = "Assessment summary",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$publishedCount of ${mergedRows.size} ${if (mergedRows.size == 1) "paper" else "papers"} ${if (publishedCount == 1) "has" else "have"} marks",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (iaScoredTotal != null) {
                            Text(
                                text = "${iaScoredTotal.first} of ${iaScoredTotal.second} internal assessment marks",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
            // Where the numbers come from, said once. Nothing on this screen is calculated by the
            // app: every mark is the college's own figure, read from the page.
            item(key = "marks_source") {
                Text(
                    text = "Marks are read from the college page. The app calculates none of them.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {
                            contentDescription =
                                "Marks are read from the college page. The app calculates none of them."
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
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Open the college page to confirm them once your teachers have entered the marks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            items(mergedRows, key = { it.first }) { (_, m) ->
                CleanSurfaceCard {
                    Text(
                        text = m.paperName,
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
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = teacher,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    MarkMetricRow("Internal assessment", m.ia, m.maxIa, componentExists = m.maxIa.isNotBlank() || m.ia.isNotBlank())
                    SubtleDivider()
                    MarkMetricRow("Tutorial", m.tu, m.maxTu, componentExists = m.maxTu.isNotBlank() || m.tu.isNotBlank())
                    if (m.classTest.isNotBlank() || m.assignment.isNotBlank()) {
                        SubtleDivider()
                        MarkMetricRow("Class test", m.classTest, m.maxClassTest, componentExists = m.maxClassTest.isNotBlank() || m.classTest.isNotBlank())
                        if (m.assignment.isNotBlank()) {
                            SubtleDivider()
                            MarkMetricRow("Assignment", m.assignment, m.maxAssignment, componentExists = m.maxAssignment.isNotBlank() || m.assignment.isNotBlank())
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
    max: String,
    // A paper with no internal assessment component at all is not a paper whose marks are
    // missing. The portal prints nothing for such a component, so "not published" would tell
    // him the college is late with marks that will never exist.
    componentExists: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val formattedVal = PortalParser.strictDecimal(value)?.let { PortalParser.formatMark(it) } ?: value.trim()
        val formattedMax = PortalParser.strictDecimal(max)?.let { PortalParser.formatMark(it) } ?: max.trim()
        val shown = when {
            value.isBlank() && !componentExists -> "No ${label.lowercase()} component for this paper"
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
