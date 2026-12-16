package com.arsdportal.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.TextButton
import androidx.compose.ui.semantics.heading
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import com.arsdportal.AppUiState
import com.arsdportal.R
import com.arsdportal.data.PaperDetail
import com.arsdportal.data.Profile
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.theme.Spacing
import androidx.compose.ui.res.stringResource

/**
 * The Student Profile half: one row into his whole record, then the two things that are his to do.
 *
 * Five rows used to open five screens of the same kind of thing - Identity, Family and contact,
 * Address, Mentor, and the facts about his papers. Two rows that lead to the same kind of screen are
 * one row into one screen with the two inside, so the tab has one row for his record and the record
 * screen carries the groups.
 */
internal fun LazyListScope.studentProfileItems(
    state: AppUiState,
    onOpenDetails: () -> Unit,
    onOpenActions: () -> Unit
) {
    val snapshot = state.snapshot
    item {
        SectionHeader("Your record")
        CleanSurfaceCard {
            CompactActionRow(
                title = "My Profile",
                subtitle = "Name, roll numbers, course, family, contact, address, mentor and papers",
                icon = Icons.Filled.Person,
                onClick = onOpenDetails
            )
            // Nothing to act on and nothing to say: the row is absent rather than a dead end. When
            // there is a record, one row opens the two portal pages that are his to fill in.
            if (snapshot != null) {
                SubtleDivider()
                CompactActionRow(
                    title = "Your actions",
                    subtitle = "The college portal pages that are yours to fill in",
                    onClick = onOpenActions
                )
            }
        }
    }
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

/**
 * His whole record, full screen: the four groups of fields, then the mentor, then the facts about his
 * papers that no other screen shows.
 *
 * It was five screens of the same kind of thing, which made the tab five rows longer for no new
 * information. One screen, headings inside it, one stop per field.
 */
@Composable
fun RecordDetailsScreen(state: AppUiState, onMessage: (String) -> Unit = {}) {
    val clipboard = LocalClipboardManager.current
    val copyField: (String, String) -> Unit = { label, value ->
        clipboard.setText(AnnotatedString(value))
        onMessage("Copied $label")
    }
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
        item {
            CleanSurfaceCard {
                RecordContent(
                    sections = recordSections(profile),
                    heading = stringResource(R.string.you_record_copy_hint),
                    onCopy = copyField
                )
                // The signature is one image and belongs with the identity it proves, not in a card
                // of its own: a card with one picture in it is the nearly-empty card to avoid.
                val signature = rememberProfileBitmap(state.hasSignature, signature = true)
                if (signature != null) {
                    SectionHeader(title = "Signature", spaceAbove = Spacing.betweenCards)
                    Image(
                        bitmap = signature,
                        contentDescription = "Your signature as the college holds it",
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                        modifier = Modifier.height(56.dp)
                    )
                }
            }
        }
        val mentor = snapshot?.mentor
        if (mentor != null && mentor.name.isNotBlank()) {
            item {
                CleanSurfaceCard {
                    SectionHeader(title = "Mentor", spaceAbove = Spacing.insideCard)
                    RecordRows(
                        rows = listOf(
                            "Mentor" to recordValue(mentor.name),
                            "Department" to recordValue(mentor.department),
                            "Email" to recordValue(mentor.email)
                        ),
                        onCopy = copyField
                    )
                    // It opens a mail composer addressed to him and stops there. The row says so in
                    // the words a reader hears, so nobody has to wonder whether tapping it sends.
                    if (mentor.email.isNotBlank()) {
                        SubtleDivider()
                        val uriHandler = LocalUriHandler.current
                        CompactActionRow(
                            title = "Email ${mentor.name}",
                            subtitle = "Opens a mail composer addressed to your mentor. Nothing is sent from this app.",
                            showsChevron = false,
                            onClick = {
                                runCatching { uriHandler.openUri("mailto:${mentor.email.trim()}") }
                            }
                        )
                    }
                }
            }
        }
        if (papers.isNotEmpty()) {
            item {
                SectionHeader(title = "Your papers")
            }
            items(papers) { paper ->
                CleanSurfaceCard(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                    Text(
                        text = paper.paperName.ifBlank { "Paper ${paper.paperCode}" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val facts = paperFacts(paper)
                    if (facts.isNotBlank()) {
                        Spacer(Modifier.height(Spacing.tight))
                        Text(
                            text = facts,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/** One line of the facts about a paper: his section, and the marks it carries. */
internal fun paperFacts(paper: PaperDetail): String = listOfNotNull(
    paper.section.trim().takeIf { it.isNotBlank() }?.let { "Section $it" },
    paper.maxTheory.trim().takeIf { it.isNotBlank() }?.let { "theory $it" },
    paper.maxPractical.trim().takeIf { it.isNotBlank() }?.let { "practical $it" },
    paper.maxIa.trim().takeIf { it.isNotBlank() }?.let { "internal assessment $it" }
).joinToString(" · ")

/** A titled group of fields, drawn the way the record draws its own groups. */
@Composable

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

/**
 * The record, drawn as headings and fields, in one scroll.
 *
 * It is here rather than in a screen because two callers draw it: the record screen and the render
 * harness that pictures it. [onCopy] is what the older version of this tab did and what he liked -
 * a field is tapped to copy it, and the tap says so.
 */
@Composable
internal fun RecordContent(
    sections: List<RecordSection>,
    heading: String? = null,
    onCopy: ((String, String) -> Unit)? = null
) {
    if (heading != null) {
        Text(
            text = heading,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(Spacing.insideCard))
    }
    sections.forEachIndexed { sectionIdx, section ->
        // One heading style for the whole app, and the air above it comes with the heading rather
        // than from a spacer here, so a group in a card and a section on a screen look the same.
        SectionHeader(
            title = section.title,
            spaceAbove = if (sectionIdx == 0) Spacing.insideCard else Spacing.betweenCards
        )
        RecordRows(section.rows, onCopy)
        if (section.more.isNotEmpty()) {
            var open by rememberSaveable { mutableStateOf(false) }
            Spacer(Modifier.height(Spacing.small))
            TextButton(onClick = { open = !open }) {
                Text(
                    if (open) stringResource(R.string.you_hide_more)
                    else stringResource(R.string.you_show_more, section.more.size)
                )
            }
            if (open) RecordRows(section.more, onCopy)
        }
    }
}

private fun RecordRows(rows: List<Pair<String, String>>, onCopy: ((String, String) -> Unit)? = null) {
    rows.forEachIndexed { idx, (label, value) ->
        if (idx > 0) SubtleDivider()
        Column(
            Modifier
                .fillMaxWidth()
                .then(
                    if (onCopy != null) {
                        // Tap a field to copy it. A roll number is something he copies, not
                        // something he reads out, and the label says what the tap does.
                        Modifier.clickable(onClickLabel = "Copy $label") { onCopy(label, value) }
                    } else {
                        Modifier
                    }
                )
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
