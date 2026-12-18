package com.arsdportal.ui.academics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PendingActions
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arsdportal.AppUiState
import com.arsdportal.data.DataFreshness
import com.arsdportal.data.MarksRow
import com.arsdportal.data.PortalParser
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.DecorativeProgressBar
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PortalStatusBanners
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.SubtleDivider
import kotlin.math.roundToInt

@Composable
internal fun MarksTab(
    state: AppUiState,
    onRefresh: () -> Unit,
    onSignInAgain: () -> Unit = {},
    onOpenWebPortal: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onOpenIaVerification: () -> Unit = {},
    onOpenResults: () -> Unit = {}
) {
    val snap = state.snapshot
    if (snap == null || (snap.marks.isEmpty() && snap.classTest.isEmpty())) {
        PullRefreshHost(isRefreshing = state.syncing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "marks_empty_banners") {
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
                item(key = "marks_empty_card") {
                    val neverRead = snap == null
                    val failed = state.syncError != null || state.sessionExpired
                    EmptyOrErrorState(
                        title = when {
                            neverRead -> "Marks are not on this phone yet"
                            failed -> "Marks could not be read just now"
                            else -> "No marks published yet"
                        },
                        body = when {
                            neverRead -> "Refresh to load your internal assessment, tutorial and class test marks from the college portal."
                            failed -> "The portal could not return your marks right now. Your saved marks are still kept here."
                            else -> "Internal assessment, tutorial, and class test marks will appear here once uploaded by your department."
                        },
                        actionLabel = "Refresh",
                        onAction = onRefresh
                    )
                }
                item(key = "marks_empty_results") {
                    CleanSurfaceCard {
                        CompactActionRow(
                            title = "SGPA and CGPA",
                            subtitle = "The result the college portal holds for you",
                            icon = Icons.Outlined.School,
                            onClick = onOpenResults
                        )
                        SubtleDivider()
                        CompactActionRow(
                            title = "IA and CA verification",
                            subtitle = "Check your internal and continuous assessment marks on Samarth",
                            icon = Icons.Outlined.PendingActions,
                            onClick = onOpenIaVerification
                        )
                    }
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
        if (count > 0 && max > 0.0) {
            Triple(PortalParser.formatMark(got), PortalParser.formatMark(max), (got / max).toFloat().coerceIn(0f, 1f))
        } else null
    }

    PullRefreshHost(isRefreshing = state.syncing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (state.syncing) {
                item(key = "marks_progress") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            }
            if (state.sessionExpired || state.isOffline || state.freshness == DataFreshness.OFFLINE || !state.syncError.isNullOrBlank() || snap.partialWarnings.isNotEmpty()) {
                item(key = "marks_banners") {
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
            item(key = "marks_results") {
                CleanSurfaceCard {
                    CompactActionRow(
                        title = "SGPA and CGPA",
                        subtitle = "The result the college portal holds for you",
                        icon = Icons.Outlined.School,
                        onClick = onOpenResults
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = "IA and CA verification",
                        subtitle = "Check your internal and continuous assessment marks on Samarth",
                        icon = Icons.Outlined.PendingActions,
                        onClick = onOpenIaVerification
                    )
                }
            }
            item(key = "marks_summary") {
                val publishedCount = mergedRows.count { (_, it) ->
                    it.ia.isNotBlank() || it.classTest.isNotBlank() || it.tu.isNotBlank() || it.assignment.isNotBlank()
                }
                CleanSurfaceCard(
                    modifier = Modifier.semantics(mergeDescendants = true) {
                        customActions = listOf(
                            CustomAccessibilityAction("Refresh marks") {
                                onRefresh()
                                true
                            }
                        )
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(end = 10.dp)
                        ) {
                            Text(
                                text = "Assessment summary",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.semantics { heading() }
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "$publishedCount of ${mergedRows.size} papers have marks",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (iaScoredTotal != null) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "${iaScoredTotal.first} / ${iaScoredTotal.second} IA",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    if (iaScoredTotal != null) {
                        Spacer(Modifier.height(10.dp))
                        DecorativeProgressBar(
                            fraction = iaScoredTotal.third,
                            isWarning = iaScoredTotal.third < 0.4f
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Overall internal assessment: ${(iaScoredTotal.third * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            val confirmStatus = snap.iaConfirmStatus
            val confirmDate = snap.iaConfirmDate
            if (confirmStatus.isNotBlank() || confirmDate.isNotBlank()) {
                val confirmed = confirmStatus.isNotBlank() && !confirmStatus.equals("nil", ignoreCase = true)
                item(key = "ia_confirm") {
                    CleanSurfaceCard(
                        containerColor = if (confirmed) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = if (confirmed) Icons.Outlined.CheckCircle else Icons.Outlined.PendingActions,
                                contentDescription = null,
                                tint = if (confirmed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = if (confirmed) {
                                        "Marks confirmed" + if (confirmDate.isNotBlank()) " on $confirmDate" else ""
                                    } else {
                                        "Marks not confirmed yet"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (confirmed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                if (!confirmed) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "The college now asks you to check these marks on the DU Samarth portal. " +
                                            "The notice of 17 December 2026 gives 21 December 2026 as the last date for " +
                                            "Semester I, III, V and VII, and says the marks become final after it. " +
                                            "ARSD Campus never confirms or changes a mark for you.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                androidx.compose.material3.OutlinedButton(
                                    onClick = onOpenIaVerification,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("How to check on Samarth")
                                }
                                Spacer(Modifier.height(4.dp))
                                androidx.compose.material3.TextButton(
                                    onClick = {
                                        onOpenWebPortal(
                                            "IA Confirmation",
                                            "https://arsdcollege.in/Internet/Student/Submit_Confirmation_Of_IA_Marks.aspx",
                                            true
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Open the college portal page")
                                }
                            }
                        }
                    }
                }
            }
            items(mergedRows, key = { it.first }) { (_, m) ->
                CleanSurfaceCard {
                    if (m.paperCode.isNotBlank()) {
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = m.paperCode,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                    Text(
                        text = m.paperName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(10.dp))
                    MarkMetricRow("Internal assessment", m.ia, m.maxIa, componentExists = m.maxIa.isNotBlank() || m.ia.isNotBlank())
                    SubtleDivider()
                    MarkMetricRow("Tutorial", m.tu, m.maxTu, componentExists = m.maxTu.isNotBlank() || m.tu.isNotBlank())
                    if (m.classTest.isNotBlank() || m.maxClassTest.isNotBlank() || m.assignment.isNotBlank() || m.maxAssignment.isNotBlank()) {
                        if (m.classTest.isNotBlank() || m.maxClassTest.isNotBlank()) {
                            SubtleDivider()
                            MarkMetricRow("Class test", m.classTest, m.maxClassTest, componentExists = m.maxClassTest.isNotBlank() || m.classTest.isNotBlank())
                        }
                        if (m.assignment.isNotBlank() || m.maxAssignment.isNotBlank()) {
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
    val numVal = PortalParser.strictDecimal(value)
    val numMax = PortalParser.strictDecimal(max)
    val formattedVal = numVal?.let { PortalParser.formatMark(it) } ?: value.trim()
    val formattedMax = numMax?.let { PortalParser.formatMark(it) } ?: max.trim()
    val shown = when {
        value.isBlank() && !componentExists -> "No ${label.lowercase()} component"
        value.isBlank() -> "Not published"
        formattedMax.isNotBlank() -> "$formattedVal / $formattedMax"
        else -> formattedVal
    }
    val ratio = if (numVal != null && numMax != null && numMax > 0.0) {
        (numVal / numMax).toFloat().coerceIn(0f, 1f)
    } else null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(vertical = 6.dp)
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val stacked = maxWidth < 300.dp
            if (stacked) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = shown,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (value.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (value.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    Text(
                        text = shown,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (value.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (value.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (ratio != null) {
            Spacer(Modifier.height(5.dp))
            DecorativeProgressBar(
                fraction = ratio,
                isWarning = ratio < 0.4f
            )
        }
    }
}
