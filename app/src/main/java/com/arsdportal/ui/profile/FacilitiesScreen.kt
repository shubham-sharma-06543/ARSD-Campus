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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.arsdportal.data.FacilitiesInfo
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.HighlightCardAlpha
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider

/**
 * The campus and what it has, with the accessibility facilities first.
 *
 * For a student who uses a wheelchair or a white cane, the question "can I get into that room"
 * comes before every other fact about a college building, so the college's own accessibility list
 * sits at the top rather than at the bottom of a paragraph.
 */
@Composable
fun FacilitiesScreen(
    onOpenWebPortal: (String, String, Boolean) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Where the college is, as a labelled fact under the title, the same shape the Medical
        // room takes on the Wellbeing screen. Read on its own it says what it means, and a screen
        // reader announces it as "Where, Ring Road, Dhaula Kuan" rather than as the eighth of
        // eight campus bullets.
        item(key = "facilities_where") {
            CleanSurfaceCard {
                Column(Modifier.padding(16.dp)) {
                    FactRow("Where", FacilitiesInfo.LOCATION)
                }
            }
        }

        item(key = "facilities_access_header") { SectionHeader("Accessibility on campus") }
        item(key = "facilities_access") {
            CleanSurfaceCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = HighlightCardAlpha)) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "The college lists these facilities for students with disabilities.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(Modifier.height(8.dp))
                    FacilitiesInfo.ACCESSIBILITY.forEach { item ->
                        BulletLine(item)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "The library's teaching aids and its computer cabin for visually " +
                            "impaired students are described on the library screen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item(key = "facilities_campus_header") { SectionHeader("The campus") }
        item(key = "facilities_campus") {
            CleanSurfaceCard {
                CampusGroup("Indoors", FacilitiesInfo.INDOORS)
                SubtleDivider()
                CampusGroup("Outdoors", FacilitiesInfo.OUTDOORS)
                SubtleDivider()
                Text(
                    text = FacilitiesInfo.ROOMS_POINTER,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }

        item(key = "facilities_page") {
            CleanSurfaceCard {
                CompactActionRow(
                    title = "The college's facilities page",
                    subtitle = "The campus and its facilities, from the college itself",
                    icon = ArsdIcons.Language,
                    onClick = {
                        onOpenWebPortal("Facilities", FacilitiesInfo.PAGE_URL, false)
                    }
                )
            }
        }
    }
}

/**
 * One group of campus facilities: a short plain heading, then the items under it.
 *
 * Two groups, not eight headings: a screen reader user hears the heading once and then the things
 * in it, and a heading over a single item is more structure to hold than it is worth.
 */
@Composable
private fun CampusGroup(heading: String, items: List<String>) {
    Column(Modifier.padding(16.dp)) {
        Text(
            text = heading,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(Modifier.height(4.dp))
        items.forEach { BulletLine(it) }
    }
}
