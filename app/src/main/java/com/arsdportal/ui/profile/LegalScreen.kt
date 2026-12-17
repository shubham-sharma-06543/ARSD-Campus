package com.arsdportal.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arsdportal.AppRoute
import com.arsdportal.R
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.theme.Spacing

/**
 * One legal page, on its own screen, read top to bottom.
 *
 * The text is written to be read: a heading per section, short paragraphs, no numbered clauses.
 * Lines starting with "## " are headings, "### " a sub-heading under one, and blank lines
 * separate paragraphs.
 */
@Composable
fun LegalScreen(title: String, body: String) {
    val blocks = remember(body) {
        body.split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(Modifier.height(2.dp))
        // Real, selectable text: a student can copy a sentence out of these pages.
        androidx.compose.foundation.text.selection.SelectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                blocks.forEach { line ->
                    if (line.startsWith("### ")) {
                        // A sub-heading: the source list under "Where does this come from".
                        Text(
                            text = line.removePrefix("### ").trim(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .semantics { heading() }
                        )
                    } else if (line.startsWith("## ")) {
                        Text(
                            text = line.removePrefix("## ").trim(),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .semantics { heading() }
                        )
                    } else {
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

/**
 * The Legal and policies list: one row per page, in the order [LegalPage] declares them.
 *
 * It is a loop, not four rows written out, so a page added to [LegalPage] appears here with no
 * change to this file. The bottom bar is not on this screen and the arrow at the top left returns
 * to You; a page opened from here returns to this list. That is his chain, in his words (Dec 17,
 * 10:26): You -> Legal and policies -> one page -> back to the list -> back to You.
 */
@Composable
fun LegalIndexScreen(onOpen: (AppRoute) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(Spacing.screen),
        verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            CleanSurfaceCard {
                LegalPage.entries.forEachIndexed { index, page ->
                    if (index > 0) SubtleDivider()
                    CompactActionRow(
                        title = stringResource(page.titleRes),
                        subtitle = stringResource(page.subtitleRes),
                        icon = page.icon,
                        onClick = { onOpen(page.route) }
                    )
                }
            }
        }
    }
}

/**
 * One legal page, found by its route.
 *
 * A route that is not on the list is a mistake in the app rather than something a student can do;
 * it says so in one line instead of showing an empty page. The test over [LegalPage] is what keeps
 * it from being reachable.
 */
@Composable
fun LegalPageScreen(route: AppRoute) {
    val page = LegalPage.of(route)
    LegalScreen(
        title = page?.let { stringResource(it.titleRes) } ?: route.title,
        body = page?.body ?: "This page has not been written yet."
    )
}
