package com.arsdportal.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arsdportal.data.ThemeFamily

/**
 * How a theme treats the boxes on a screen.
 *
 * The palette decides the colours; this decides how a card meets the page. It is the difference
 * between a theme that looks designed and one that is the same layout with a different tint.
 */
enum class SurfaceStyle {
    /** A hairline edge and the page colour behind it. Quiet, editorial, the Campus default. */
    OUTLINED,

    /** No edge, a filled container tone. Cards read as blocks of colour, the Midnight way. */
    TONAL,

    /** No edge, a soft shadow. Cards sit above the page, the Sunrise and Aurora way. */
    ELEVATED
}

/**
 * How the app's own icons are drawn. A theme with round, filled shapes reads very differently
 * from one with thin outlines, and the tab bar is the first place a student sees the difference.
 */
enum class IconStyle {
    FILLED,
    OUTLINED
}

/** The shape of the coloured header card at the top of Home. */
enum class HeroPattern {
    DIAGONAL,
    VERTICAL,
    SOLID
}

/**
 * The header card's own colours, worked out per theme rather than derived at the call site.
 *
 * The old screen tinted the text on this card with alpha over a gradient, which is exactly the
 * kind of colour that a new palette can quietly push below a readable contrast. Here the card
 * owns an opaque pair of text colours that are checked against both ends of the gradient.
 */
data class HeroStyle(
    val start: Color,
    val end: Color,
    val onHero: Color,
    val onHeroMuted: Color,
    val pattern: HeroPattern = HeroPattern.DIAGONAL
)

/**
 * One resolved theme: the whole of what changes when a student picks a different look.
 *
 * Everything a screen is allowed to care about lives here, and it is reachable through
 * [LocalArsdTheme]. A screen asks the theme for a colour or a treatment; it never decides one
 * itself, which is what makes a new theme a change in one file rather than in every screen.
 */
data class ArsdThemeSpec(
    val family: ThemeFamily,
    val dark: Boolean,
    val highContrast: Boolean,
    val colors: ColorScheme,
    val semantic: ArsdSemanticColors,
    val shapes: Shapes,
    val typography: Typography,
    val surface: SurfaceStyle,
    val hero: HeroStyle,
    val iconStyle: IconStyle = IconStyle.FILLED
) {
    /** The edge a card draws, or nothing when this theme lets the fill do the work. */
    val cardBorder: Color
        get() = when (surface) {
            SurfaceStyle.OUTLINED -> semantic.hairline
            else -> Color.Transparent
        }

    /** The fill a card draws. */
    val cardContainer: Color
        get() = when (surface) {
            SurfaceStyle.TONAL -> colors.surfaceContainerHigh
            else -> colors.surface
        }

    /** The lift a card draws. */
    val cardElevation: Dp
        get() = when (surface) {
            SurfaceStyle.ELEVATED -> 3.dp
            else -> 0.dp
        }

    /** The colour of a bar or a chip that sits on the page rather than on a card. */
    val barContainer: Color
        get() = when (surface) {
            SurfaceStyle.TONAL -> colors.surfaceContainer
            else -> colors.surface
        }

    /** True when the text on [background] is the light ink of this theme. */
    fun isLightOn(background: Color): Boolean =
        ArsdColorMath.luminance(background) < 0.45
}

/**
 * The theme in force for this part of the tree.
 *
 * Reading it is cheap and it is stable, so a screen can use it inside a default argument or a
 * modifier without recomposing more than the colour change itself.
 */
val LocalArsdTheme = staticCompositionLocalOf {
    ArsdThemes.spec(
        family = ThemeFamily.DEFAULT,
        dark = false,
        highContrast = false
    )
}
