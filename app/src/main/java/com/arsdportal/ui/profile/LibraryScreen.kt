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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.arsdportal.data.LibraryInfo
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider

/**
 * The library, in the words a student who cannot see the shelves needs.
 *
 * The college library has its own site, and one part of it matters more here than any other: a
 * computer cabin for visually impaired students with ten desktops and a screen reader installed.
 * A student who does not know that cabin exists cannot use it, so it is the first thing on the
 * screen. The rules are the library's own, including the two that name students who are served
 * differently.
 */
@Composable
fun LibraryScreen(
    onOpenWebPortal: (String, String, Boolean) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "library_cabin") {
            CleanSurfaceCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f)) {
                Column(Modifier.padding(16.dp)) {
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
        }

        item(key = "library_hours_header") { SectionHeader("When it is open") }
        item(key = "library_hours") {
            CleanSurfaceCard {
                Column(Modifier.padding(16.dp)) {
                    FactRow("Circulation counter", LibraryInfo.CIRCULATION_HOURS)
                    FactRow("Reading room", LibraryInfo.READING_ROOM_HOURS)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "There are two counters. The ground floor one issues and takes back " +
                            "books for ${LibraryInfo.GROUND_FLOOR_COUNTER}. The first floor one " +
                            "covers ${LibraryInfo.FIRST_FLOOR_COUNTER}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item(key = "library_rules_header") { SectionHeader("Borrowing rules") }
        item(key = "library_rules") {
            CleanSurfaceCard {
                Column(Modifier.padding(16.dp)) {
                    LibraryInfo.RULES.forEach { rule ->
                        BulletLine(rule)
                    }
                }
            }
        }

        item(key = "library_access_header") { SectionHeader("Rules that name you") }
        item(key = "library_access") {
            CleanSurfaceCard {
                Column(Modifier.padding(16.dp)) {
                    LibraryInfo.ACCESS_RULES.forEach { rule ->
                        BulletLine(rule)
                    }
                }
            }
        }

        item(key = "library_services_header") { SectionHeader("What the library offers") }
        item(key = "library_services") {
            CleanSurfaceCard {
                Column(Modifier.padding(16.dp)) {
                    LibraryInfo.SERVICES.forEach { service ->
                        BulletLine(service)
                    }
                }
            }
        }

        item(key = "library_eresources_header") { SectionHeader("E-resources") }
        item(key = "library_eresources") {
            CleanSurfaceCard {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "The library subscribes to ${LibraryInfo.E_RESOURCES.joinToString(", ")}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "For students who are visually impaired, the college also lists " +
                            "${LibraryInfo.VISUALLY_IMPAIRED_RESOURCES.joinToString(", ")}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                SubtleDivider()
                CompactActionRow(
                    title = "Reading links for visually impaired students",
                    subtitle = "The college's own e-resources page",
                    icon = Icons.Outlined.MenuBook,
                    onClick = {
                        onOpenWebPortal(
                            "Library e-resources",
                            LibraryInfo.E_RESOURCES_PAGE,
                            false
                        )
                    }
                )
                SubtleDivider()
                CompactActionRow(
                    title = "The library's own site",
                    subtitle = "Catalogue, notices and membership",
                    icon = Icons.Outlined.Language,
                    onClick = {
                        onOpenWebPortal("ARSD Library", LibraryInfo.LIBRARY_SITE, false)
                    }
                )
            }
        }
    }
}

@Composable
internal fun FactRow(label: String, value: String) {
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
internal fun BulletLine(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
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
