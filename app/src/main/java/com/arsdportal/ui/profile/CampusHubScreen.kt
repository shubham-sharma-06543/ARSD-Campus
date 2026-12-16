package com.arsdportal.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.arsdportal.R
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.theme.Spacing

/**
 * The college's pages, in one place.
 *
 * These were five rows on the You tab. Five rows about the campus is not what a student opens his
 * own record for, so they are one row there and one screen here: the tab does two jobs, and this
 * screen does the third.
 */
@Composable
fun CampusHubScreen(
    onOpenCampusLinks: () -> Unit,
    onOpenHelpDesk: () -> Unit,
    onOpenScholarships: () -> Unit,
    onOpenSocieties: () -> Unit,
    onOpenCampusPictures: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(Spacing.screen),
        verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            CleanSurfaceCard {
                CompactActionRow(
                    title = stringResource(R.string.you_services_title),
                    subtitle = stringResource(R.string.you_services_subtitle),
                    icon = Icons.Filled.AccountBalance,
                    onClick = onOpenCampusLinks
                )
                SubtleDivider()
                CompactActionRow(
                    title = stringResource(R.string.you_helpdesk_title),
                    subtitle = stringResource(R.string.you_helpdesk_subtitle),
                    icon = Icons.Filled.Call,
                    onClick = onOpenHelpDesk
                )
                SubtleDivider()
                CompactActionRow(
                    title = stringResource(R.string.you_scholarships_title),
                    subtitle = stringResource(R.string.you_scholarships_subtitle),
                    icon = Icons.Filled.School,
                    onClick = onOpenScholarships
                )
                SubtleDivider()
                CompactActionRow(
                    title = stringResource(R.string.you_societies_title),
                    subtitle = stringResource(R.string.you_societies_subtitle),
                    icon = Icons.Filled.Groups,
                    onClick = onOpenSocieties
                )
                SubtleDivider()
                CompactActionRow(
                    title = stringResource(R.string.you_pictures_title),
                    subtitle = stringResource(R.string.you_pictures_subtitle),
                    icon = Icons.Filled.Star,
                    onClick = onOpenCampusPictures
                )
            }
        }
    }
}
