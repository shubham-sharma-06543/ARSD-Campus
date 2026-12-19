package com.arsdportal.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arsdportal.data.CommitteesInfo
import com.arsdportal.data.FacilitiesInfo
import com.arsdportal.data.LibraryInfo
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.SearchBarField
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider

private enum class CampusGuideTab(val label: String) {
    LIBRARY("Library"),
    FACILITIES("Facilities"),
    COMMITTEES("Committees")
}

/**
 * Consolidated guide to the ARSD Library, Campus & Accessibility Facilities, and Committees & Cells.
 * Combines three reference views under one entry so the You tab stays uncluttered.
 */
@Composable
fun CampusGuideScreen(
    onOpenWebPortal: (String, String, Boolean) -> Unit
) {
    var activeTab by rememberSaveable { mutableStateOf(CampusGuideTab.LIBRARY) }
    var committeeQuery by rememberSaveable { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CampusGuideTab.entries.forEach { tab ->
                val selected = activeTab == tab
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { activeTab = tab }
                        ),
                    shape = MaterialTheme.shapes.small,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }
        SubtleDivider()

        when (activeTab) {
            CampusGuideTab.LIBRARY -> LibraryGuideBody(onOpenWebPortal)
            CampusGuideTab.FACILITIES -> FacilitiesGuideBody(onOpenWebPortal)
            CampusGuideTab.COMMITTEES -> CommitteesGuideBody(
                query = committeeQuery,
                onQueryChange = { committeeQuery = it },
                onOpenWebPortal = onOpenWebPortal
            )
        }
    }
}

@Composable
private fun LibraryGuideBody(
    onOpenWebPortal: (String, String, Boolean) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "library_cabin") {
            CleanSurfaceCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f)) {
                Text(
                    text = "Computer cabin for visually impaired students",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = LibraryInfo.DIVYANGJAN_CABIN,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Ask at the library counter for the cabin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item(key = "library_hours_header") { SectionHeader("When it is open") }
        item(key = "library_hours") {
            CleanSurfaceCard {
                GuideFactRow("Circulation counter", LibraryInfo.CIRCULATION_HOURS)
                GuideFactRow("Reading room", LibraryInfo.READING_ROOM_HOURS)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Ground floor counter: ${LibraryInfo.GROUND_FLOOR_COUNTER}. First floor counter: ${LibraryInfo.FIRST_FLOOR_COUNTER}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item(key = "library_rules_header") { SectionHeader("Borrowing rules") }
        item(key = "library_rules") {
            CleanSurfaceCard {
                LibraryInfo.RULES.forEach { GuideBulletLine(it) }
                Spacer(Modifier.height(6.dp))
                LibraryInfo.ACCESS_RULES.forEach { GuideBulletLine(it) }
            }
        }

        item(key = "library_services_header") { SectionHeader("Reading rooms & e-resources") }
        item(key = "library_services") {
            CleanSurfaceCard {
                LibraryInfo.SERVICES.forEach { GuideBulletLine(it) }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Subscribed databases: ${LibraryInfo.E_RESOURCES.joinToString(", ")}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Accessible reading platforms: ${LibraryInfo.VISUALLY_IMPAIRED_RESOURCES.joinToString(", ")}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item(key = "library_pages") {
            CleanSurfaceCard {
                CompactActionRow(
                    title = "College library website",
                    subtitle = "Services, catalogues & notices on library.arsdcollege.ac.in",
                    icon = Icons.AutoMirrored.Outlined.MenuBook,
                    onClick = { onOpenWebPortal("ARSD Library", LibraryInfo.LIBRARY_SITE, false) }
                )
                SubtleDivider()
                CompactActionRow(
                    title = "Library e-resources",
                    subtitle = "Subscribed portals and links on arsdcollege.ac.in",
                    icon = Icons.Outlined.Language,
                    onClick = { onOpenWebPortal("Library e-resources", LibraryInfo.E_RESOURCES_PAGE, false) }
                )
            }
        }
    }
}

@Composable
private fun FacilitiesGuideBody(
    onOpenWebPortal: (String, String, Boolean) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "facilities_access_header") { SectionHeader("Accessibility on campus") }
        item(key = "facilities_access") {
            CleanSurfaceCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f)) {
                Text(
                    text = "Accessibility facilities listed by the college",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(8.dp))
                FacilitiesInfo.ACCESSIBILITY.forEach { GuideBulletLine(it) }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "See the Library tab for details on the NVDA computer cabin and accessible books.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item(key = "facilities_campus_header") { SectionHeader("Campus infrastructure") }
        item(key = "facilities_campus") {
            CleanSurfaceCard {
                FacilitiesInfo.CAMPUS.forEach { GuideBulletLine(it) }
            }
        }

        item(key = "facilities_page") {
            CleanSurfaceCard {
                CompactActionRow(
                    title = "College facilities page",
                    subtitle = "Official campus overview on arsdcollege.ac.in",
                    icon = Icons.Outlined.Language,
                    onClick = { onOpenWebPortal("Facilities", FacilitiesInfo.PAGE_URL, false) }
                )
            }
        }
    }
}

@Composable
private fun CommitteesGuideBody(
    query: String,
    onQueryChange: (String) -> Unit,
    onOpenWebPortal: (String, String, Boolean) -> Unit
) {
    val trimmed = query.trim()
    val filtered = remember(trimmed) {
        if (trimmed.isEmpty()) {
            CommitteesInfo.COMMITTEES
        } else {
            CommitteesInfo.COMMITTEES.filter {
                it.name.contains(trimmed, ignoreCase = true) ||
                    it.convenor.contains(trimmed, ignoreCase = true)
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "committees_search") {
            SearchBarField(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = "Search committee or convenor",
                clearDescription = "Clear committee search",
                modifier = Modifier.fillMaxWidth()
            )
        }

        item(key = "committees_intro") {
            Text(
                text = "College committees and cells with their listed convenors. The official committees page on arsdcollege.ac.in always reflects any recent updates.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        items(filtered, key = { "${it.name}_${it.convenor}" }) { committee ->
            CleanSurfaceCard {
                Text(
                    text = committee.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Convenor: ${committee.convenor}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item(key = "committees_page") {
            CleanSurfaceCard {
                CompactActionRow(
                    title = "Official committees page",
                    subtitle = "Open the full list on arsdcollege.ac.in",
                    icon = Icons.Outlined.Language,
                    onClick = { onOpenWebPortal("Committees", CommitteesInfo.PAGE_URL, false) }
                )
            }
        }
    }
}

@Composable
private fun GuideFactRow(label: String, value: String) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun GuideBulletLine(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
    ) {
        Text(
            text = "•",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(end = 8.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
