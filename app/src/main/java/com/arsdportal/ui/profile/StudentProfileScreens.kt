package com.arsdportal.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import com.arsdportal.AppUiState
import com.arsdportal.R
import com.arsdportal.data.PaperDetail
import com.arsdportal.data.Profile
import com.arsdportal.data.Snapshot
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.theme.Spacing
import androidx.compose.ui.res.stringResource

/**
 * The groups the record is read in.
 *
 * One id per group, and the same id names the screen that shows it, so a row and its destination
 * cannot drift apart: "identity" here is [RecordSectionScreen] with "identity" there.
 */
internal object RecordGroups {
    const val IDENTITY = "identity"
    const val FAMILY_CONTACT = "family_contact"
    const val ADDRESS = "address"
    const val MENTOR = "mentor"
    const val PAPERS = "papers"
}

/**
 * The rows of one group, in the order a person reads them.
 *
 * A field the portal did not fill is still a row, and it says "Not given": a row that disappears
 * leaves a student unable to tell whether the college has the fact or the app lost it.
 */
internal fun recordRows(group: String, profile: Profile?, snapshot: Snapshot?): List<Pair<String, String>> {
    val sections = recordSections(profile)
    fun rowsOf(title: String): List<Pair<String, String>> {
        val section = sections.firstOrNull { it.title == title } ?: return emptyList()
        return section.rows + section.more
    }
    return when (group) {
        RecordGroups.IDENTITY -> {
            // The portal's Hindi-script copies of the three names stay out of the record: he asked
            // for English only, and two names for one person in one list is the clutter he objects
            // to. RecordSectionsTest pins this, so a later change cannot quietly put them back.
            rowsOf("Identity")
        }
        RecordGroups.FAMILY_CONTACT -> rowsOf("Family") + rowsOf("Contact")
        RecordGroups.ADDRESS -> rowsOf("Address")
        RecordGroups.MENTOR -> {
            val mentor = snapshot?.mentor
            listOf(
                "Mentor" to recordValue(mentor?.name.orEmpty()),
                "Department" to recordValue(mentor?.department.orEmpty()),
                "Email" to recordValue(mentor?.email.orEmpty())
            )
        }
        else -> emptyList()
    }
}

/** The papers, with the facts about them the app has never shown: his section, and the maxima. */
internal fun paperFacts(papers: List<PaperDetail>): List<Pair<String, List<Pair<String, String>>>> =
    papers.map { paper ->
        val name = paper.paperName.ifBlank { "Paper ${paper.paperCode}" }
        val facts = listOf(
            "Section" to recordValue(paper.section),
            "Maximum theory marks" to recordValue(paper.maxTheory),
            "Maximum practical marks" to recordValue(paper.maxPractical),
            "Maximum internal assessment" to recordValue(paper.maxIa)
        )
        name to facts
    }

/** The Student Profile half: one row per group of the record, then the two things that are his to do. */
internal fun LazyListScope.studentProfileItems(
    state: AppUiState,
    onOpenGroup: (String) -> Unit,
    onOpenWebPortal: (String, String, Boolean) -> Unit
) {
    val snapshot = state.snapshot
    val profile = snapshot?.profile
    item {
        CleanSurfaceCard {
            CompactActionRow(
                title = "Identity",
                subtitle = "Name, roll numbers, course, semester, date of birth, and the names in Hindi",
                icon = Icons.Filled.Person,
                onClick = { onOpenGroup(RecordGroups.IDENTITY) }
            )
            SubtleDivider()
            CompactActionRow(
                title = "Family and contact",
                subtitle = "Parents, your phone numbers and your email addresses",
                icon = Icons.Filled.Call,
                onClick = { onOpenGroup(RecordGroups.FAMILY_CONTACT) }
            )
            SubtleDivider()
            CompactActionRow(
                title = "Address",
                subtitle = "Local and correspondence address, home state, admission category",
                icon = Icons.Filled.Home,
                onClick = { onOpenGroup(RecordGroups.ADDRESS) }
            )
            val mentor = snapshot?.mentor
            if (mentor != null && mentor.name.isNotBlank()) {
                SubtleDivider()
                CompactActionRow(
                    title = "Mentor",
                    subtitle = mentor.name,
                    icon = Icons.Filled.Person,
                    onClick = { onOpenGroup(RecordGroups.MENTOR) }
                )
            }
            SubtleDivider()
            CompactActionRow(
                title = "Your papers: section and maximum marks",
                subtitle = "The section the portal puts you in for each paper, and the marks each paper carries",
                icon = Icons.Filled.Description,
                onClick = { onOpenGroup(RecordGroups.PAPERS) }
            )
        }
    }

    // Nothing to do and nothing to say: the group is absent rather than a card of grey rows.
    if (snapshot != null) {
        item {
            SectionHeader("Your actions")
            CleanSurfaceCard {
                val status = snapshot.iaConfirmStatus.trim()
                CompactActionRow(
                    title = stringResource(R.string.you_ia_title),
                    // The portal's own words, and "Nil" when the portal says Nil. This row never
                    // reads like a submit: the app does not confirm marks on his behalf.
                    subtitle = if (status.isBlank()) {
                        stringResource(R.string.you_ia_subtitle_unknown)
                    } else {
                        stringResource(R.string.you_ia_subtitle, status)
                    },
                    icon = Icons.Filled.Assignment,
                    onClick = {
                        onOpenWebPortal(
                            "Internal assessment confirmation",
                            IA_CONFIRM_URL,
                            true
                        )
                    }
                )
                SubtleDivider()
                CompactActionRow(
                    title = stringResource(R.string.you_tentative_title),
                    subtitle = stringResource(R.string.you_tentative_subtitle),
                    icon = Icons.Filled.Assignment,
                    onClick = {
                        onOpenWebPortal(
                            "Tentative exam form",
                            TENTATIVE_FORM_URL,
                            true
                        )
                    }
                )
            }
        }
    }
}

// The two pages on the college's own portal that are a student's to fill in. The app reads them and
// does not write to them: no request the app makes is anything but a GET.
private const val IA_CONFIRM_URL =
    "https://arsdcollege.in/Internet/Student/Submit_Confirmation_Of_IA_Marks.aspx"
private const val TENTATIVE_FORM_URL =
    "https://arsdcollege.in/Internet/Student/Std_Tentative_Exam_Form_New.aspx"

/** One group of the record, full screen, with every row and no truncation. */
@Composable
fun RecordSectionScreen(
    group: String,
    state: AppUiState
) {
    val snapshot = state.snapshot
    val profile = snapshot?.profile
    val papers = snapshot?.papers.orEmpty().filter {
        it.paperCode.isNotBlank() || it.paperName.isNotBlank()
    }
    LazyColumn(
        contentPadding = PaddingValues(Spacing.screen),
        verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
        modifier = Modifier.fillMaxSize()
    ) {
        if (group == RecordGroups.PAPERS) {
            if (papers.isEmpty()) {
                item {
                    Text(
                        text = "No papers have been synced yet, so there is nothing to show here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            // No key: two papers can carry the same name, and a repeated key crashes the list.
            items(paperFacts(papers)) { (name, facts) ->
                CleanSurfaceCard(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    facts.forEach { (label, value) ->
                        Spacer(Modifier.height(Spacing.tight))
                        Text(
                            text = "$label: $value",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            val rows = recordRows(group, profile, snapshot)
            item {
                CleanSurfaceCard {
                    RecordRows(rows)
                }
            }
            if (group == RecordGroups.IDENTITY) {
                // The signature used to live in the record dialog, which this screen replaced. It
                // is part of the identity the college holds, so it stays with the identity fields.
                val signature = rememberProfileBitmap(state.hasSignature, signature = true)
                if (signature != null) {
                    item {
                        CleanSurfaceCard {
                            Text(
                                text = "Signature on record",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(Spacing.tight))
                            Image(
                                bitmap = signature,
                                contentDescription = "Your signature as the college holds it",
                                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                modifier = Modifier.height(56.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun RecordContent(sections: List<RecordSection>) {
    sections.forEachIndexed { sectionIdx, section ->
        if (sectionIdx > 0) Spacer(Modifier.height(Spacing.betweenCards))
        Text(
            text = section.title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(Modifier.height(Spacing.tight))
        RecordRows(section.rows)
        if (section.more.isNotEmpty()) {
            var open by rememberSaveable { mutableStateOf(false) }
            Spacer(Modifier.height(Spacing.small))
            TextButton(onClick = { open = !open }) {
                Text(
                    if (open) stringResource(R.string.you_hide_more)
                    else stringResource(R.string.you_show_more, section.more.size)
                )
            }
            if (open) RecordRows(section.more)
        }
    }
}

private fun RecordRows(rows: List<Pair<String, String>>) {
    rows.forEachIndexed { idx, (label, value) ->
        if (idx > 0) SubtleDivider()
        Column(
            Modifier
                .fillMaxWidth()
                .padding(vertical = Spacing.insideCard)
                // One stop per field. Drawn as two texts, a screen reader read the label and then
                // the value as two separate swipes, and the field felt repeated. It is one fact,
                // so it is one node, read as "Name, Shubham Sharma".
                .clearAndSetSemantics { contentDescription = "$label, $value" }
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = if (value == NOT_GIVEN) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/** One section of the record: what a student needs first, and the rest under a second group. */
internal data class RecordSection(
    val title: String,
    val rows: List<Pair<String, String>>,
    val more: List<Pair<String, String>>
)

/**
 * A portal token is not a value a person should read. The parser already refuses these, and this
 * is the second line of defence where the record is drawn: a field the student has not filled
 * says so in plain English, and the field itself stays visible because another student may have
 * a real value there.
 */
internal fun recordValue(raw: String): String =
    if (raw.isBlank() || com.arsdportal.data.PortalParser.isPlaceholder(raw)) "Not given" else raw.trim()

internal const val NOT_GIVEN = "Not given"

internal fun recordSections(p: com.arsdportal.data.Profile?): List<RecordSection> {
    if (p == null) return emptyList()
    // The fields a student opens this for stay on the section even when one is empty: a missing
    // name or roll is something to notice, not something to tuck away.
    fun primary(label: String, value: String): Pair<String, String> = label to recordValue(value)
    fun secondary(label: String, value: String): Pair<String, String> = label to recordValue(value)

    fun section(
        title: String,
        primaryRows: List<Pair<String, String>>,
        rest: List<Pair<String, String>>
    ): RecordSection {
        // A field that carries nothing moves to the second group; one that carries something
        // stays where a student looks for it.
        val (filled, empty) = rest.partition { it.second != NOT_GIVEN }
        return RecordSection(title, primaryRows + filled, empty)
    }

    return listOf(
        section(
            "Identity",
            listOf(
                primary("College name", "Atma Ram Sanatan Dharma College"),
                primary("Student name", p.name),
                primary("College roll number", p.collegeRoll),
                primary("Course", p.courseName),
                primary("Semester", p.semester),
                primary("Date of birth", p.dateOfBirth)
            ),
            listOf(
                secondary("Exam roll number", p.examRoll),
                secondary("Enrolment number", p.enrolment),
                secondary("Course code", p.courseCode),
                secondary("Part", p.part),
                secondary("Exam type", p.examType),
                secondary("Gender", p.gender)
            )
        ),
        section(
            "Family",
            emptyList(),
            listOf(
                secondary("Father's name", p.fathersName),
                secondary("Mother's name", p.motherName),
            )
        ),
        section(
            "Contact",
            listOf(
                primary("Student mobile number", p.studentMobile.ifBlank { p.mobile }),
                primary("Student email address", p.studentEmailPersonal.ifBlank { p.email })
            ),
            listOf(
                secondary("College email address", p.collegeEmail),
                secondary("Father's mobile number", p.fatherMobile),
                secondary("Father's email address", p.fatherEmail)
            )
        ),
        section(
            "Address",
            emptyList(),
            listOf(
                secondary("Local address", p.address),
                secondary("Correspondence address", p.correspondenceAddress),
                secondary("Home state", p.homeState),
                secondary("Admission category", p.admissionCategory.ifBlank { p.category })
            )
        )
    )
}
