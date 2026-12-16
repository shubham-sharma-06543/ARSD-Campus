package com.arsdportal.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.arsdportal.R
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.theme.Spacing

/**
 * About and the legal pages, one screen behind one row.
 *
 * On the You tab these were five rows into five screens of the same kind of text - a paragraph about the
 * app, and four paragraphs about what it does not promise. Five rows for one destination is what made
 * that tab feel longer than it is. The five are here, in one list, and the You tab has one row instead.
 */
@Composable
fun AboutAndLegalScreen(
    onOpenAbout: () -> Unit,
    onOpenCredits: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenDisclaimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    data class Entry(val title: String, val subtitle: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val onClick: () -> Unit)

    val entries = listOf(
        Entry(
            stringResource(R.string.you_about_title),
            stringResource(R.string.you_about_subtitle),
            Icons.Filled.Info,
            onOpenAbout
        ),
        Entry(
            stringResource(R.string.you_credits_title),
            stringResource(R.string.you_credits_subtitle),
            Icons.Filled.Groups,
            onOpenCredits
        ),
        Entry(
            stringResource(R.string.you_privacy_title),
            stringResource(R.string.you_privacy_subtitle),
            Icons.Filled.PrivacyTip,
            onOpenPrivacy
        ),
        Entry(
            stringResource(R.string.you_terms_title),
            stringResource(R.string.you_terms_subtitle),
            Icons.Filled.Rule,
            onOpenTerms
        ),
        Entry(
            stringResource(R.string.you_disclaimer_title),
            stringResource(R.string.you_disclaimer_subtitle),
            Icons.Filled.Description,
            onOpenDisclaimer
        )
    )

    LazyColumn(
        contentPadding = PaddingValues(Spacing.screen),
        verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
        modifier = modifier.fillMaxSize()
    ) {
        item { SectionHeader(stringResource(R.string.you_section_about)) }
        item {
            CleanSurfaceCard {
                entries.forEachIndexed { index, entry ->
                    if (index > 0) SubtleDivider()
                    CompactActionRow(
                        title = entry.title,
                        subtitle = entry.subtitle,
                        icon = entry.icon,
                        onClick = entry.onClick
                    )
                }
            }
        }
    }
}
