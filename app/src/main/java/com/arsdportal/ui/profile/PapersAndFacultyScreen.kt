package com.arsdportal.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import com.arsdportal.AppUiState
import com.arsdportal.data.PaperDetail
import com.arsdportal.data.PaperTeacher
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SectionSwitchRow
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.theme.Spacing

/**
 * Papers and faculty: one source, two views.
 *
 * The portal gives each paper a code, a name, a type, the section he sits in, the marks it carries
 * and the teachers who take it. That is one fact about a paper and one fact about a person, and the
 * two views here are the same list read from either end - by paper, and by teacher. Nothing is
 * fetched twice and nothing is stored twice.
 *
 * This is not Marks. Marks is what the college has posted for a paper; this is who teaches it, where
 * he sits for it and what it is worth. A paper's mark is on Marks and is not repeated here.
 */
internal fun papersAndFacultyItems(
    papers: List<PaperDetail>,
    byFaculty: Boolean,
    failed: Boolean,
    onOpenStudyForPaper: ((PaperDetail) -> Unit)? = null
) {
    if (papers.isEmpty()) {
        item {
            EmptyOrErrorState(
                title = if (failed) "Your papers could not be read just now" else "No papers yet",
                // Two different facts, said differently: the portal did not answer, or it answered
                // and had nothing. The old tab knew the difference and this one had lost it.
                body = if (failed) {
                    "The next read will try again. Pull to refresh on Home, or sign in again if your session has expired."
                } else {
                    "Your papers come from the college portal. Pull to refresh on Home, or sign in again if your record has never synced."
                },
                actionLabel = null,
                onAction = null
            )
        }
    } else if (byFaculty) {
        facultyItems(papers)
    } else {
        paperItems(papers, onOpenStudyForPaper)
    }
}

/**
 * Papers keyed so that two identical rows both draw.
 *
 * The portal prints the same paper code twice when he sits it in two sections, and a lazy list with
 * a repeated key throws. The old Papers tab solved this by counting occurrences of
 * code|name|type|section, and that is carried forward here unchanged, because it was right.
 */
internal fun keyedPapers(papers: List<PaperDetail>): List<Pair<String, PaperDetail>> {
    val seen = HashMap<String, Int>()
    return papers.map { paper ->
        val base = "${paper.paperCode}|${paper.paperName}|${paper.paperType}|${paper.section}"
        val occurrence = (seen[base] ?: 0) + 1
        seen[base] = occurrence
        "$base#$occurrence" to paper
    }
}

/** Every teacher the portal names for a paper, with spacing folded so one person is one name. */
internal fun teacherNames(paper: PaperDetail): List<String> = buildList {
    if (paper.faculty.isNotBlank()) add(foldSpacing(paper.faculty))
    paper.teachers.forEach { if (it.name.isNotBlank()) add(foldSpacing(it.name)) }
}.distinct()

/** The section the portal puts him in for this paper, when it prints one. */
internal fun sectionLabel(paper: PaperDetail): String =
    paper.section.trim().takeIf { it.isNotBlank() }?.let { "Section $it" }.orEmpty()

/**
 * One paper as one sentence, in the order a person reads it: what it is, what it is called, where he
 * sits, what it is worth, and who takes it.
 *
 * Every value drawn on the card is in this sentence, so nothing on the card is visible and never
 * spoken, and a reader hears one paper as one thing rather than as five fragments.
 */
internal fun paperSpokenLine(paper: PaperDetail): String {
    val parts = ArrayList<String>()
    parts.add(paper.paperName.ifBlank { "Paper ${paper.paperCode}" })
    if (paper.paperCode.isNotBlank()) parts.add("Code ${paper.paperCode}")
    if (paper.paperType.isNotBlank()) parts.add(paper.paperType)
    if (paper.section.isNotBlank()) parts.add("Section ${paper.section}")
    val maxima = listOfNotNull(
        paper.maxTheory.trim().takeIf { it.isNotBlank() }?.let { "theory $it" },
        paper.maxPractical.trim().takeIf { it.isNotBlank() }?.let { "practical $it" },
        paper.maxIa.trim().takeIf { it.isNotBlank() }?.let { "internal assessment $it" }
    )
    if (maxima.isNotEmpty()) parts.add("maximum " + maxima.joinToString(", "))
    val teachers = teacherNames(paper)
    // A paper with no teacher is a fact about the portal, said out loud rather than left as a gap.
    parts.add(
        if (teachers.isEmpty()) "teacher not listed by the portal"
        else "taught by " + teachers.joinToString(", ")
    )
    return parts.joinToString(". ") + "."
}

/** Every paper he is registered for: what it is, where he sits, what it is worth, who takes it. */
internal fun LazyListScope.paperItems(
    papers: List<PaperDetail>,
    onOpenStudyForPaper: ((PaperDetail) -> Unit)? = null
) {
    item { SectionHeader("Your papers (${papers.size})") }
    items(keyedPapers(papers), key = { it.first }) { (_, paper) ->
        CleanSurfaceCard {
            Column(
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = paperSpokenLine(paper)
                }
            ) {
            Text(
                text = paper.paperName.ifBlank { "Paper ${paper.paperCode}" },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            val meta = listOf(paper.paperCode, paper.paperType, sectionLabel(paper))
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            if (meta.isNotBlank()) {
                Spacer(Modifier.height(Spacing.tight))
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val maxima = listOfNotNull(
                paper.maxTheory.trim().takeIf { it.isNotBlank() }?.let { "Theory $it" },
                paper.maxPractical.trim().takeIf { it.isNotBlank() }?.let { "Practical $it" },
                paper.maxIa.trim().takeIf { it.isNotBlank() }?.let { "IA $it" }
            )
            if (maxima.isNotEmpty()) {
                Spacer(Modifier.height(Spacing.hairline))
                Text(
                    text = "Maximum marks: " + maxima.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(Spacing.tight))
            val teachers = teacherNames(paper)
            Text(
                text = if (teachers.isEmpty()) {
                    "Teacher not listed by the portal"
                } else {
                    "Taught by " + teachers.joinToString(", ")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (teachers.isEmpty()) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
            }
            if (onOpenStudyForPaper != null) {
                // The one action a paper has: the material for it. Its own stop, because a card that
                // holds an action cannot be a single stop without hiding the action inside it.
                SubtleDivider()
                CompactActionRow(
                    title = "Notes & past papers",
                    subtitle = "Opens Study with this paper's name in the search field",
                    showsChevron = false,
                    onClick = { onOpenStudyForPaper(paper) }
                )
            }
        }
    }
}

/** One teacher, and the papers they take, each with the section they mark for. */
internal data class FacultyGroup(
    val name: String,
    val papers: List<PaperDetail>,
    val sections: List<String>
)

/**
 * The same teachers, grouped by person, with the papers each one takes.
 *
 * One person, however the portal spelled them: the name is folded through [foldSpacing], so
 * "Dr. A  Sharma" and "Dr. A Sharma" are one entry rather than two. The section a teacher marks for
 * is read from the paper's teacher entry when the portal prints it, which is data the app parsed and
 * never showed.
 */
internal fun facultyGroups(papers: List<PaperDetail>): List<FacultyGroup> {
    val byName = LinkedHashMap<String, MutableList<PaperDetail>>()
    val sectionsByName = LinkedHashMap<String, MutableSet<String>>()
    papers.forEach { paper ->
        val names = teacherNames(paper)
        if (names.isEmpty()) {
            byName.getOrPut("Not named by the portal") { mutableListOf() }.add(paper)
        } else {
            names.forEach { name ->
                byName.getOrPut(name) { mutableListOf() }.add(paper)
                paper.teachers
                    .filter { foldSpacing(it.name) == name && it.section.isNotBlank() }
                    .forEach { teacher: PaperTeacher ->
                        sectionsByName.getOrPut(name) { mutableSetOf() }.add(teacher.section.trim())
                    }
            }
        }
    }
    return byName.map { (name, taught) ->
        FacultyGroup(
            name = name,
            papers = taught,
            sections = sectionsByName[name]?.toList().orEmpty()
        )
    }
}

/** The Faculty view: each teacher, how many papers they take, which, and which sections. */
internal fun LazyListScope.facultyItems(papers: List<PaperDetail>) {
    val groups = facultyGroups(papers)
    item { SectionHeader("Faculty (${groups.size})") }
    items(groups, key = { "fac_" + it.name }) { group ->
        CleanSurfaceCard(
            modifier = Modifier.clearAndSetSemantics {
                contentDescription = buildString {
                    append(group.name)
                    append(". ")
                    append(if (group.papers.size == 1) "1 paper" else "${group.papers.size} papers")
                    if (group.sections.isNotEmpty()) {
                        append(", section " + group.sections.joinToString(", "))
                    }
                    append(". ")
                    append(
                        group.papers.joinToString("; ") { paper ->
                            paper.paperName.ifBlank { "Paper ${paper.paperCode}" } +
                                sectionLabel(paper).let { if (it.isBlank()) "" else ", $it" }
                        }
                    )
                }
            }
        ) {
            Text(
                text = group.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(Spacing.tight))
            Text(
                text = buildString {
                    append(if (group.papers.size == 1) "1 paper" else "${group.papers.size} papers")
                    if (group.sections.isNotEmpty()) {
                        append(" · section " + group.sections.joinToString(", "))
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            group.papers.forEach { paper ->
                Spacer(Modifier.height(Spacing.tight))
                val section = sectionLabel(paper)
                Text(
                    text = paper.paperName.ifBlank { "Paper ${paper.paperCode}" } +
                        if (section.isBlank()) "" else " · $section",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

/**
 * A name with its runs of spaces folded to one, and the ends trimmed.
 *
 * The portal writes the same teacher as "Dr. A  Sharma" on one paper and "Dr. A Sharma" on another.
 * Both views key on this, so one person is one card and one paper is counted once. Only spacing is
 * folded: case and punctuation are left as the portal prints them, because a change there could join
 * two different people.
 */
private fun foldSpacing(raw: String): String = raw.trim().replace(Regex("\\s+"), " ")

/**
 * The two views as a screen of their own, with their own switch.
 *
 * The You tab draws the same items under its own header; this wrapper keeps the screen reachable on
 * its own, so nothing that opens it has to know how the tab is laid out.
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
        SectionSwitchRow(
            labels = listOf("Papers", "Faculty"),
            selectedIndex = if (byFaculty) 1 else 0,
            onSelect = { byFaculty = it == 1 }
        )
        LazyColumn(
            contentPadding = PaddingValues(Spacing.screen),
            verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
            modifier = Modifier.fillMaxSize()
        ) {
            papersAndFacultyItems(
                papers = papers,
                byFaculty = byFaculty,
                failed = state.syncError != null || state.sessionExpired
            )
        }
    }
}
