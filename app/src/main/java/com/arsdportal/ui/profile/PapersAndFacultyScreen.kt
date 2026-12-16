package com.arsdportal.ui.profile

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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.arsdportal.AppUiState
import com.arsdportal.data.PaperDetail
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.theme.Spacing

/**
 * Papers and faculty: one source, two views.
 *
 * The portal gives each paper a code, a name, a type and the teachers who take it. That is one fact
 * about a paper and one fact about a person, and the two views here are the same list read from either
 * end - by paper, and by teacher. Nothing is fetched twice and nothing is stored twice.
 *
 * This is not Marks. Marks is what the college has posted for a paper; this is who teaches it and what
 * it is called. A paper's mark is on Marks and is not repeated here.
 */
@Composable
fun PapersAndFacultyScreen(
    state: AppUiState,
    modifier: Modifier = Modifier
) {
    val papers = state.snapshot?.papers.orEmpty().filter {
        it.paperCode.isNotBlank() || it.paperName.isNotBlank()
    }
    var byFaculty by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        // The same two-way switch the Study tab uses: two destinations, each a full list, chosen
        // rather than stacked.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.betweenCards, vertical = Spacing.insideCard),
            horizontalArrangement = Arrangement.spacedBy(Spacing.insideCard)
        ) {
            if (byFaculty) {
                OutlinedButton(onClick = { byFaculty = false }, modifier = Modifier.weight(1f)) {
                    Text("Papers")
                }
                Button(onClick = { byFaculty = true }, modifier = Modifier.weight(1f)) {
                    Text("Faculty")
                }
            } else {
                Button(onClick = { byFaculty = false }, modifier = Modifier.weight(1f)) {
                    Text("Papers")
                }
                OutlinedButton(onClick = { byFaculty = true }, modifier = Modifier.weight(1f)) {
                    Text("Faculty")
                }
            }
        }

        if (papers.isEmpty()) {
            EmptyOrErrorState(
                title = "No papers yet",
                body = "Your papers come from the college portal. Pull to refresh on Home, or sign in " +
                    "again if your record has never synced.",
                actionLabel = null,
                onAction = null
            )
        } else if (byFaculty) {
            FacultyList(papers)
        } else {
            PaperList(papers)
        }
    }
}

/** Every paper he is registered for, with the teacher the portal names for it. */
@Composable
private fun PaperList(papers: List<PaperDetail>) {
    LazyColumn(
        contentPadding = PaddingValues(Spacing.screen),
        verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
        modifier = Modifier.fillMaxSize()
    ) {
        item { SectionHeader("Your papers (${papers.size})") }
        items(papers, key = { it.paperCode.ifBlank { it.paperName } }) { paper ->
            CleanSurfaceCard(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                Text(
                    text = paper.paperName.ifBlank { "Paper ${paper.paperCode}" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(Spacing.tight))
                val line = listOf(paper.paperCode, paper.paperType)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                if (line.isNotBlank()) {
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val teacher = paper.faculty.trim().ifBlank {
                    paper.teachers.joinToString(", ") { it.name }.trim()
                }
                if (teacher.isNotBlank()) {
                    Spacer(Modifier.height(Spacing.tight))
                    Text(
                        text = teacher,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

/** The same teachers, grouped by person, with the papers each one takes. */
@Composable
private fun FacultyList(papers: List<PaperDetail>) {
    // One person, however the portal spelled them, keyed on the name with spacing folded so
    // "Dr. A  Sharma" and "Dr. A Sharma" are one entry rather than two.
    val byName = LinkedHashMap<String, MutableList<PaperDetail>>()
    papers.forEach { paper ->
        val names = buildList {
            if (paper.faculty.isNotBlank()) add(foldSpacing(paper.faculty))
            paper.teachers.forEach { if (it.name.isNotBlank()) add(foldSpacing(it.name)) }
        }.distinct()
        if (names.isEmpty()) {
            byName.getOrPut("Not named by the portal") { mutableListOf() }.add(paper)
        } else {
            names.forEach { name -> byName.getOrPut(name) { mutableListOf() }.add(paper) }
        }
    }
    LazyColumn(
        contentPadding = PaddingValues(Spacing.screen),
        verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
        modifier = Modifier.fillMaxSize()
    ) {
        item { SectionHeader("Faculty (${byName.size})") }
        items(byName.entries.toList(), key = { it.key }) { (name, taught) ->
            CleanSurfaceCard(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(Spacing.tight))
                Text(
                    text = if (taught.size == 1) "1 paper" else "${taught.size} papers",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                taught.forEach { paper ->
                    Spacer(Modifier.height(Spacing.tight))
                    Text(
                        text = paper.paperName.ifBlank { "Paper ${paper.paperCode}" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

/**
 * A name with its runs of spaces folded to one, and the ends trimmed.
 *
 * The portal writes the same teacher as "Dr. A  Sharma" on one paper and "Dr. A Sharma" on another.
 * The Faculty view keys on this, so one person is one card and one paper is counted once. Only
 * spacing is folded: case and punctuation are left as the portal prints them, because a change
 * there could join two different people.
 */
private fun foldSpacing(raw: String): String = raw.trim().replace(Regex("\\s+"), " ")
