package com.arsdportal.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arsdportal.R
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.EntryLegalPage
import com.arsdportal.ui.components.EntryLegalReader
import com.arsdportal.ui.theme.Spacing

/**
 * The first screen of the app: what this is, who it is for, and one way in.
 *
 * It says in a few short lines what a student gets, that it is free and has nothing to sign up for,
 * and that it is a student's app rather than the college's. Then it offers one action, signing in,
 * and the two pages a student may want to read first.
 *
 * Everything is one scrolling column: at a large text size the words need more room than the phone
 * has, and a screen reader reads it top to bottom in the order it is written, so the button comes
 * after the few lines that explain it and before the small print.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WelcomeScreen(onSignIn: () -> Unit) {
    var legalPage by rememberSaveable { mutableStateOf<EntryLegalPage?>(null) }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screen, vertical = Spacing.screen)
                .semantics { paneTitle = "Welcome to ARSD Campus" },
            verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards)
        ) {
            BrandHeader()

            Text(
                text = stringResource(R.string.welcome_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = stringResource(R.string.welcome_intro),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground
            )

            CleanSurfaceCard {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                    PointRow(Icons.Filled.CheckCircle, stringResource(R.string.welcome_point_attendance))
                    PointRow(Icons.AutoMirrored.Filled.MenuBook, stringResource(R.string.welcome_point_academics))
                    PointRow(Icons.Filled.Notifications, stringResource(R.string.welcome_point_notices))
                }
            }

            Text(
                text = stringResource(R.string.welcome_who),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = stringResource(R.string.welcome_offline),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = onSignIn,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.touchTarget)
            ) {
                Text(stringResource(R.string.welcome_sign_in))
            }

            // The two pages a student may want to read before typing a password. They open the
            // app's own Privacy Policy and Terms, the same text About shows after signing in.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.insideCard)
            ) {
                TextButton(
                    onClick = { legalPage = EntryLegalPage.PRIVACY },
                    modifier = Modifier.heightIn(min = Spacing.touchTarget)
                ) {
                    Text(stringResource(R.string.legal_privacy))
                }
                TextButton(
                    onClick = { legalPage = EntryLegalPage.TERMS },
                    modifier = Modifier.heightIn(min = Spacing.touchTarget)
                ) {
                    Text(stringResource(R.string.legal_terms))
                }
            }
        }
    }

    legalPage?.let { page ->
        EntryLegalReader(page = page, onClose = { legalPage = null })
    }
}

/**
 * The badge and the app's name, with the one line that says whose app this is.
 *
 * At a large text size the badge moves above the name rather than squeezing it, the way the
 * sign-in screen's header already does: "ARSD Campus" was breaking in half beside a square.
 */
@Composable
private fun BrandHeader() {
    val badge: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.primary)
                .clearAndSetSemantics { },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "AR",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }
    }
    val titles: @Composable () -> Unit = {
        Column {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = stringResource(R.string.welcome_independent),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
    if (LocalDensity.current.fontScale >= 1.5f) {
        Column(Modifier.padding(top = Spacing.insideCard)) {
            badge()
            Spacer(Modifier.height(Spacing.medium))
            titles()
        }
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = Spacing.insideCard)
        ) {
            badge()
            Spacer(Modifier.width(Spacing.betweenCards))
            titles()
        }
    }
}

/**
 * One thing the app does, as a mark and a line of words.
 *
 * The row is one stop: the mark is decoration and says nothing on its own, so a reader hears the
 * sentence once instead of an unnamed icon and then the sentence.
 */
@Composable
private fun PointRow(icon: ImageVector, text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .clearAndSetSemantics { },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(Modifier.width(Spacing.betweenCards))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
