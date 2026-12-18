package com.arsdportal.ui.profile

import com.arsdportal.ui.theme.ArsdIcons
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.arsdportal.data.CommitteesInfo
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider

/**
 * Every committee, cell and society the college lists, with the convenor it names.
 *
 * The app already had five of these as separate pages and nothing for the rest, so a student who
 * needed the Women Development Cell, the North East society, SPARDHA or H.O.P.E. had no way to
 * find out who runs it. The list is the college's own, in the college's order, because a student
 * looking for the cell that handles their problem should be able to find it rather than trust a
 * shortlist somebody else made.
 */
@Composable
fun CommitteesScreen(
    onOpenWebPortal: (String, String, Boolean) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "committees_intro") {
            Text(
                text = "The college lists ${CommitteesInfo.COMMITTEES.size} committees, cells and " +
                    "societies, each with a convenor. If something has gone wrong and you do not " +
                    "know who to tell, the cell that handles it is on this list.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item(key = "committees_header") { SectionHeader("The college's list") }

        // One card with a row per committee, rather than a card per committee. The list is the
        // college's own and stays in its order, but thirty-seven separate cards meant thirty-seven
        // cards' worth of padding to scroll through and two separate TalkBack stops - the name,
        // then the convenor - for each one. Merged into a single node, a row is one swipe and
        // reads as "Grievance Redressal Cell, Convenor: Prof. Vikas Kumar".
        item(key = "committees_list") {
            CleanSurfaceCard {
                CommitteesInfo.COMMITTEES.forEachIndexed { index, committee ->
                    if (index > 0) SubtleDivider()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) { heading() }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = committee.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Convenor: ${committee.convenor}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item(key = "committees_page") {
            CleanSurfaceCard {
                CompactActionRow(
                    title = "The college's committees page",
                    subtitle = "The same list, on the college's own site",
                    icon = ArsdIcons.Language,
                    onClick = {
                        onOpenWebPortal("Committees", CommitteesInfo.PAGE_URL, false)
                    }
                )
            }
        }
    }
}
