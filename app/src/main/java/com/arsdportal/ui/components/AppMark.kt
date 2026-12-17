package com.arsdportal.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arsdportal.R
import com.arsdportal.ui.theme.Spacing

/**
 * The app's own mark: the launcher artwork, drawn from the same two shapes the icon uses.
 *
 * Before this there were three marks for one app: a square holding the letters "AR" on the welcome
 * screen, the same letters again on the sign-in screen, and the real artwork in the About card. A
 * student sees the launcher icon on their home screen before they ever open the app, so the mark
 * inside it is that same ring and chip, tinted from the theme instead of fixed to the icon's
 * colours. Nothing is added and no picture is loaded: the two drawables already in the project are
 * the whole mark.
 *
 * The mark carries no description. Every place it appears, the app's name is written next to it,
 * so describing it again would make a reader hear the name twice.
 */
@Composable
fun AppMark(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(MaterialTheme.colorScheme.primary)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_brand_ring),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.fillMaxSize()
        )
        Icon(
            painter = painterResource(R.drawable.ic_brand_chip),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * The mark, the app's name and the line under it: the top of the welcome and sign-in screens.
 *
 * Both screens drew this themselves, twice, from the same lines. One copy means the two entry
 * screens cannot drift apart, and it is the one place the mark is defined for a student who has
 * not signed in yet.
 *
 * At a large text size the mark sits above the name instead of squeezing it, which is what both
 * screens already did: "ARSD Campus" was breaking in half beside a square.
 */
@Composable
fun AppMarkHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    subtitleColor: Color = MaterialTheme.colorScheme.primary
) {
    val mark: @Composable () -> Unit = { AppMark(size = 52.dp) }
    val titles: @Composable () -> Unit = {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = subtitleColor
            )
        }
    }
    if (LocalDensity.current.fontScale >= 1.5f) {
        Column(modifier.padding(top = Spacing.insideCard)) {
            mark()
            Spacer(Modifier.height(Spacing.medium))
            titles()
        }
    } else {
        Row(
            modifier = modifier.padding(top = Spacing.insideCard),
            verticalAlignment = Alignment.CenterVertically
        ) {
            mark()
            Spacer(Modifier.width(Spacing.betweenCards))
            titles()
        }
    }
}

/**
 * The mark a screen shows when it has nothing to show: the app's ring and chip on a tinted tile.
 *
 * An empty state that is one grey sentence reads as a screen that failed to load. The same drawing
 * in every one of them says the screen is empty on purpose, and says it in the app's own shapes
 * rather than in an illustration borrowed from somewhere else. It is decoration: the sentence next
 * to it carries the fact, so the mark is invisible to a reader.
 *
 * [size] is the only difference between the mark in a whole-screen empty state and the smaller one
 * inside a card on Home, so the two are the same drawing at two sizes rather than two drawings.
 */
@Composable
fun StateMark(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp
) {
    val inset = size * 0.12f
    Box(
        modifier = modifier
            .size(size)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_brand_ring),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxSize().padding(inset)
        )
        Icon(
            painter = painterResource(R.drawable.ic_brand_chip),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxSize().padding(inset)
        )
    }
}

/**
 * One empty line inside a card: the small mark, then the sentence that says what is missing.
 *
 * The mark sits on the first line of the sentence rather than in the middle of it, so a sentence
 * that wraps at a large text size does not leave the mark floating beside its second line.
 */
@Composable
fun EmptyStateRow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        StateMark(size = 36.dp, modifier = Modifier.align(Alignment.Top))
        Spacer(Modifier.width(Spacing.betweenCards))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = color,
            modifier = Modifier
                .weight(1f)
                .align(Alignment.CenterVertically)
        )
    }
}
