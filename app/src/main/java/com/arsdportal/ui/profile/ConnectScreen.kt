package com.arsdportal.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import com.arsdportal.R
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.theme.Spacing

// The three addresses the About screen already opens, read from there rather than retyped, plus the
// Instagram handle he gave. GitHub is the profile, which is the page About opens, not this repository.
private const val CONNECT_LINKEDIN = "https://www.linkedin.com/in/shubham-sharma-fullstack/"
private const val CONNECT_GITHUB = "https://github.com/shubham-sharma-06543"
private const val CONNECT_PORTFOLIO = "https://shubham-sharma-06543.github.io/"
private const val CONNECT_INSTAGRAM = "https://www.instagram.com/btw.shubh.544/"

/**
 * His own links, on one screen.
 *
 * One row per destination, naming the service with the handle or the address underneath, so he knows
 * what he is about to open before he opens it. Every row leaves the app through the system handler,
 * and the screen says so once. The Telegram channel is not here: its address is in neither this
 * repository nor the app's feed, so it waits for a confirmed URL rather than being guessed.
 */
@Composable
fun ConnectScreen() {
    LazyColumn(
        contentPadding = PaddingValues(Spacing.screen),
        verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Column {
                Text(
                    text = stringResource(R.string.you_connect_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(Spacing.betweenCards))
                CleanSurfaceCard {
                    ConnectRow(
                        service = "Email",
                        shown = "shubham.ss06543@gmail.com",
                        url = com.arsdportal.data.LegalContent.DEVELOPER_EMAIL
                    )
                    SubtleDivider()
                    ConnectRow(
                        service = "LinkedIn",
                        shown = "in/shubham-sharma-fullstack",
                        url = CONNECT_LINKEDIN
                    )
                    SubtleDivider()
                    ConnectRow(
                        service = "GitHub",
                        shown = "github.com/shubham-sharma-06543",
                        url = CONNECT_GITHUB
                    )
                    SubtleDivider()
                    ConnectRow(
                        service = "Portfolio",
                        shown = "shubham-sharma-06543.github.io",
                        url = CONNECT_PORTFOLIO
                    )
                    SubtleDivider()
                    ConnectRow(
                        service = "Instagram",
                        shown = "@btw.shubh.544",
                        url = CONNECT_INSTAGRAM
                    )
                }
            }
        }
    }
}

/** One destination, named, with what it will open underneath. No icon-only rows. */
@Composable
private fun ConnectRow(service: String, shown: String, url: String) {
    val uriHandler = LocalUriHandler.current
    CompactActionRow(
        title = service,
        subtitle = shown,
        // No chevron: a chevron promises a screen inside the app, and this leaves it.
        showsChevron = false,
        onClick = { runCatching { uriHandler.openUri(url) } }
    )
}
