package com.arsdportal.ui.profile

import com.arsdportal.ui.theme.ArsdIcons
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arsdportal.data.CollegeInfo
import com.arsdportal.data.CollegeLink
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.HighlightCardAlpha
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider

/**
 * The college's own information pages: admissions, research, how it is run, and its quality
 * record.
 *
 * These are links rather than copies. A bulletin, a committee or a ranking submission changes,
 * and a copy inside the app would quietly go stale in a way nobody notices. Each row says what
 * the page is for, so the list reads as a set of destinations rather than a wall of page titles.
 */
@Composable
fun AdmissionsScreen(
    onOpenWebPortal: (String, String, Boolean) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "admissions_intro") {
            Text(
                text = "The college publishes its admission bulletins, its grievance route and its " +
                    "own forms here. If you are helping someone apply, or applying again, this is " +
                    "where the college's version of it lives.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item(key = "admissions_links") {
            CollegeLinkCard(CollegeInfo.ADMISSIONS, onOpenWebPortal)
        }
        item(key = "admissions_addon_header") { SectionHeader("Add-on courses") }
        item(key = "admissions_addon") {
            CleanSurfaceCard {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "The college also runs skill courses alongside a degree. Its own " +
                            "report on them is the only place that lists them.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                SubtleDivider()
                CompactActionRow(
                    title = "Add-on courses at ARSD",
                    subtitle = "The college's report on its skill courses, as a PDF",
                    icon = ArsdIcons.Language,
                    onClick = {
                        onOpenWebPortal(
                            "Add-on courses",
                            CollegeInfo.ADD_ON_COURSES_PDF,
                            false
                        )
                    }
                )
            }
        }
    }
}

@Composable
fun ResearchScreen(
    onOpenWebPortal: (String, String, Boolean) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "research_intro") {
            CleanSurfaceCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = HighlightCardAlpha)) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "Research you can join as a student",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "PRABODH is the college's own research scheme. It gives teachers " +
                            "small funding to run a project, and it exists to bring students into " +
                            "that work: the college says it wants teachers and students from " +
                            "different departments to research together, on questions that go " +
                            "beyond the syllabus. If a teacher's project interests you, PRABODH is " +
                            "the scheme it is probably running under.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                // The one thing a student can do about PRABODH, on the card that explains it,
                // rather than as a row in a list of six where the description had to be repeated.
                SubtleDivider()
                CompactActionRow(
                    title = "Open the college's PRABODH page",
                    subtitle = "The scheme, on the college's own site",
                    icon = ArsdIcons.Language,
                    onClick = {
                        onOpenWebPortal("PRABODH", CollegeInfo.PRABODH_URL, false)
                    }
                )
            }
        }
        item(key = "research_links_header") { SectionHeader("Research at the college") }
        item(key = "research_links") {
            CollegeLinkCard(CollegeInfo.RESEARCH, onOpenWebPortal)
        }
    }
}

@Composable
fun CollegeInfoScreen(
    onOpenWebPortal: (String, String, Boolean) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "college_governance_header") { SectionHeader("How the college is run") }
        item(key = "college_governance") {
            CollegeLinkCard(CollegeInfo.GOVERNANCE, onOpenWebPortal)
        }

        item(key = "college_quality_header") { SectionHeader("Quality and ranking") }
        item(key = "college_quality_note") {
            Text(
                text = "The reports the college files about itself. If you need proof of what the " +
                    "college is, for a form or an application, it is here.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item(key = "college_quality") {
            CollegeLinkCard(CollegeInfo.QUALITY, onOpenWebPortal)
        }

        item(key = "college_alumni_header") { SectionHeader("Alumni") }
        item(key = "college_alumni") {
            CollegeLinkCard(CollegeInfo.ALUMNI, onOpenWebPortal)
        }
    }
}

/** One card of the college's pages, one row each, with the page's purpose under its name. */
@Composable
internal fun CollegeLinkCard(
    links: List<CollegeLink>,
    onOpenWebPortal: (String, String, Boolean) -> Unit
) {
    CleanSurfaceCard {
        links.forEachIndexed { index, link ->
            if (index > 0) SubtleDivider()
            CompactActionRow(
                title = link.title,
                subtitle = link.subtitle,
                icon = ArsdIcons.Language,
                onClick = { onOpenWebPortal(link.title, link.url, false) }
            )
        }
    }
}
