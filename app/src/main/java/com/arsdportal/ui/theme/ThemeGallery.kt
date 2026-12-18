package com.arsdportal.ui.theme

import com.arsdportal.ui.theme.ArsdIcons
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arsdportal.data.DaylightTheme
import com.arsdportal.data.Greeting
import com.arsdportal.data.ThemeFamily
import com.arsdportal.data.ThemeMode

/**
 * The theme picker.
 *
 * Every theme is shown as itself: the card is drawn with that theme's own palette, corners, type
 * weight and card treatment, so the choice is made by looking at the real thing rather than at a
 * colour dot. The preview is a picture, not a screen, so it is cleared from the accessibility tree
 * and the card carries a written description of the theme instead.
 *
 * Choosing a theme applies it at once, and the app's own message line says so, which a screen
 * reader announces. Nothing here needs a confirm button: a theme is one tap to undo.
 */
@Composable
fun ThemeGalleryScreen(
    currentFamily: ThemeFamily,
    themeMode: ThemeMode,
    highContrast: Boolean,
    autoTheme: Boolean = false,
    onSelectFamily: (ThemeFamily) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSetHighContrast: (Boolean) -> Unit,
    onSetAutoTheme: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Pick a look. It changes as soon as you tap it, and every theme keeps the same " +
                "text sizes, the same controls and the same readable contrast.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Auto decides light or dark from the clock, and nothing else. It is off unless a student
        // turns it on, so a theme they chose is never changed under them.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Light by day, dark by night",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (autoTheme) {
                        "On. ${DaylightTheme.describe(Greeting.minutesNow())}. It changes while the " +
                            "app is open, and it only decides light or dark, never the theme."
                    } else {
                        "Off. Light from 7 in the morning until 6 in the evening, dark after that."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = autoTheme,
                onCheckedChange = onSetAutoTheme,
                modifier = Modifier.semantics {
                    contentDescription = "Light by day, dark by night"
                    stateDescription = if (autoTheme) "On" else "Off"
                }
            )
        }

        Text(
            text = "Light or dark",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() }
        )
        ThemeModeRow(
            themeMode = themeMode,
            onSelectThemeMode = onSelectThemeMode,
            enabled = !autoTheme
        )
        if (autoTheme) {
            Text(
                text = "These three are off while the day/night switch is on, so a choice here " +
                    "cannot be undone a minute later. Turn the switch off to set one by hand.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "High contrast",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Stronger text and edges in whichever theme you pick.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = highContrast,
                onCheckedChange = onSetHighContrast,
                modifier = Modifier.semantics {
                    contentDescription = "High contrast"
                }
            )
        }

        Text(
            text = "Themes",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .padding(top = 4.dp)
                .semantics { heading() }
        )

        ArsdThemes.families.forEach { family ->
            val spec = remember(family, dark, highContrast) {
                val dynamic = if (family.needsWallpaper && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    runCatching {
                        if (dark) {
                            androidx.compose.material3.dynamicDarkColorScheme(context)
                        } else {
                            androidx.compose.material3.dynamicLightColorScheme(context)
                        }
                    }.getOrNull()
                } else {
                    null
                }
                ArsdThemes.spec(family, dark, highContrast, dynamic)
            }
            ThemeChoiceCard(
                family = family,
                spec = spec,
                selected = family == currentFamily,
                onSelect = { onSelectFamily(family) }
            )
        }

        Text(
            text = "Themes are checked for contrast every time the app is built, in light and in " +
                "dark, so no theme can ship with text that is hard to read.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )
    }
    }
}

/**
 * System, Light, Dark, as three chips.
 *
 * Shared with Settings so the same three choices read the same way in both places, and so a change
 * to one is a change to the other.
 */
@Composable
fun ThemeModeRow(
    themeMode: ThemeMode,
    onSelectThemeMode: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    // Three options stacked, each as wide as the screen, rather than three chips in a row.
    // A chip cannot shrink its text, so at a large font the row squeezed "Dark" into one letter
    // per line. A stacked option takes whatever width its words need, at any font size, and its
    // tick and its label never compete for the same space.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ThemeMode.entries.forEach { mode ->
            val selected = mode == themeMode
            val label = if (mode == ThemeMode.SYSTEM) "Follow phone" else mode.label
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .selectable(
                        selected = selected,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = { onSelectThemeMode(mode) }
                    )
                    .semantics {
                        contentDescription = label
                        stateDescription = if (selected) "Selected" else "Not selected"
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (selected) ArsdIcons.Check else ArsdIcons.Circle,
                    contentDescription = null,
                    tint = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (enabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * One theme in the list: a live picture of it, its name, and what it is in words.
 *
 * The whole card is one radio button. Its label is the theme's name plus the sentence that
 * describes it, and its state says whether it is the theme in use, so a student who cannot see
 * the picture is choosing from the same information as one who can.
 */
@Composable
private fun ThemeChoiceCard(
    family: ThemeFamily,
    spec: ArsdThemeSpec,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val reduceMotion = rememberReduceMotion()
    val border by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else LocalArsdTheme.current.semantic.hairline,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 180),
        label = "themeCardBorder"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 2.dp else 1.dp,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 180),
        label = "themeCardBorderWidth"
    )

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(borderWidth, border),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onSelect
            )
            .semantics(mergeDescendants = true) {
                contentDescription = "${family.label}. ${family.meaning}"
                stateDescription = if (selected) "Selected" else "Not selected"
            }
    ) {
        Column(Modifier.padding(12.dp)) {
            ThemePreview(spec = spec, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = family.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (selected) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = ArsdIcons.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "In use",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = family.meaning,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * A small picture of the app in a theme: its header card, one of its cards, a chip and an accent
 * bar. Drawn from the theme's own spec, so it cannot drift from what the app will actually look
 * like. Cleared from the accessibility tree, because it is a picture of text rather than content.
 */
@Composable
private fun ThemePreview(spec: ArsdThemeSpec, modifier: Modifier = Modifier) {
    CompositionLocalProvider(LocalSemanticColors provides spec.semantic) {
        MaterialTheme(
            colorScheme = spec.colors,
            typography = spec.typography,
            shapes = spec.shapes
        ) {
            val heroBrush = when (spec.hero.pattern) {
                HeroPattern.SOLID -> Brush.linearGradient(listOf(spec.hero.start, spec.hero.start))
                HeroPattern.VERTICAL -> Brush.verticalGradient(listOf(spec.hero.start, spec.hero.end))
                HeroPattern.DIAGONAL -> Brush.linearGradient(listOf(spec.hero.start, spec.hero.end))
            }
            Column(
                modifier = modifier
                    .clip(spec.shapes.medium)
                    .background(spec.colors.background)
                    .clearAndSetSemantics { }
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(heroBrush)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Column {
                        Text(
                            text = "Atma Ram Sanatan Dharma College",
                            style = MaterialTheme.typography.labelSmall,
                            color = spec.hero.onHeroMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Good morning, Shubham",
                            style = MaterialTheme.typography.titleSmall,
                            color = spec.hero.onHero,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Column(
                    Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = spec.shapes.small,
                        color = spec.cardContainer,
                        border = if (spec.surface == SurfaceStyle.OUTLINED) {
                            BorderStroke(1.dp, spec.semantic.hairline)
                        } else {
                            null
                        },
                        shadowElevation = spec.cardElevation,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(8.dp)) {
                            Text(
                                text = "Attendance 82%",
                                style = MaterialTheme.typography.titleSmall,
                                color = spec.colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Above your 67% target",
                                style = MaterialTheme.typography.bodySmall,
                                color = spec.colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PreviewPill(
                            text = "Paper 1",
                            container = spec.colors.primaryContainer,
                            content = spec.colors.onPrimaryContainer,
                            shape = spec.shapes.extraSmall
                        )
                        PreviewPill(
                            text = "Safe",
                            container = spec.semantic.successContainer,
                            content = spec.semantic.success,
                            shape = spec.shapes.extraSmall
                        )
                        PreviewPill(
                            text = "Low",
                            container = spec.semantic.warningContainer,
                            content = spec.semantic.warning,
                            shape = spec.shapes.extraSmall
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(percent = 50),
                        color = spec.colors.primary,
                        modifier = Modifier
                            .width(96.dp)
                            .height(22.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Refresh",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = spec.colors.onPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewPill(text: String, container: Color, content: Color, shape: androidx.compose.ui.graphics.Shape) {
    Surface(shape = shape, color = container) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = content,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

/**
 * Every theme as a named chip, for Settings: the whole set visible at once, one tap to switch.
 *
 * Each chip carries its theme's name as text, so the choice never depends on telling two coloured
 * dots apart, and the chip says whether it is the theme in use.
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
fun ThemeSwatchRow(
    currentFamily: ThemeFamily,
    onSelectFamily: (ThemeFamily) -> Unit,
    modifier: Modifier = Modifier
) {
    val current = LocalArsdTheme.current
    // Wraps, never scrolls sideways. Five families do not fit across a phone, and a row that
    // scrolls leaves the last chip half off the edge with no sign that there is more - a chip a
    // finger can scroll to but a screen reader announces as simply the end of the row.
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ArsdThemes.families.forEach { family ->
            val selected = family == currentFamily
            val spec = remember(family, current.dark, current.highContrast) {
                ArsdThemes.spec(family, current.dark, current.highContrast)
            }
            Surface(
                shape = RoundedCornerShape(percent = 50),
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else current.semantic.hairline
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = { onSelectFamily(family) }
                    )
                    .semantics {
                        contentDescription = "${family.label} theme"
                        stateDescription = if (selected) "Selected" else "Not selected"
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(14.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(spec.colors.primary)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = family.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * The palette button in the app's top bar. One tap opens the picker; its label says what it does
 * rather than naming the icon.
 */
@Composable
fun ThemePaletteButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(RoundedCornerShape(percent = 50))
            .clickable(
                role = Role.Button,
                onClickLabel = "Opens the theme picker",
                onClick = onClick
            )
            .semantics { contentDescription = "Change theme" },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = ArsdIcons.Palette,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface
        )
    }
}
