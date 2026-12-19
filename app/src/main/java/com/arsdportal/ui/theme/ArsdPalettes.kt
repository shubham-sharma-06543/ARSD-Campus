package com.arsdportal.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arsdportal.data.ThemeFamily
import com.arsdportal.ui.theme.ArsdColorMath.BODY_TEXT
import com.arsdportal.ui.theme.ArsdColorMath.LARGE_TEXT
import com.arsdportal.ui.theme.ArsdColorMath.ENHANCED_TEXT
import com.arsdportal.ui.theme.ArsdColorMath.contrast
import com.arsdportal.ui.theme.ArsdColorMath.ensureContrast
import com.arsdportal.ui.theme.ArsdColorMath.hsl
import com.arsdportal.ui.theme.ArsdColorMath.inkOn
import com.arsdportal.ui.theme.ArsdColorMath.luminance

/**
 * Every theme in the app, and the machine that turns one into a resolved [ArsdThemeSpec].
 *
 * Two kinds of theme live here. Campus is written out colour by colour, because it is the look
 * the app has shipped with and it must not drift by a single shade. Every other theme is a set of
 * seeds (a hue and a saturation for the accent, the second accent, the third accent and the
 * neutrals) plus a handful of traits: corner radii, type weight, how a card meets the page, and
 * the shape of the header card. The palette is derived from those seeds by the tone recipe below,
 * which is the same idea as Material's tonal palettes: fixed tones for each role, and every pair
 * of text and background forced through the contrast check before it is allowed into the theme.
 *
 * Adding a theme later is a seed set and a traits line. No screen changes, because no screen
 * reads a colour that is not in the spec.
 */
object ArsdThemes {

    // ---------------------------------------------------------------- Campus, unchanged

    private val CampusLight = lightColorScheme(
        primary = Color(0xFF1F4780),
        onPrimary = Color(0xFFFDFCF9),
        primaryContainer = Color(0xFFE3EAF5),
        onPrimaryContainer = Color(0xFF132C52),
        inversePrimary = Color(0xFF9AC2FF),
        secondary = Color(0xFF425166),
        onSecondary = Color(0xFFFDFCF9),
        secondaryContainer = Color(0xFFE6E3DB),
        onSecondaryContainer = Color(0xFF232C3B),
        tertiary = Color(0xFF8C2643),
        onTertiary = Color(0xFFFDFCF9),
        tertiaryContainer = Color(0xFFFCE6EB),
        onTertiaryContainer = Color(0xFF581125),
        background = Color(0xFFF2EFE9),
        onBackground = Color(0xFF1E242E),
        surface = Color(0xFFFAF8F4),
        onSurface = Color(0xFF1E242E),
        surfaceVariant = Color(0xFFE9E5DC),
        onSurfaceVariant = Color(0xFF4B5563),
        surfaceTint = Color(0xFF1F4780),
        surfaceBright = Color(0xFFFFFDFA),
        surfaceDim = Color(0xFFE9E5DC),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF6F3ED),
        surfaceContainer = Color(0xFFF2EFE9),
        surfaceContainerHigh = Color(0xFFECE8E0),
        surfaceContainerHighest = Color(0xFFE6E1D7),
        inverseSurface = Color(0xFF1E242E),
        inverseOnSurface = Color(0xFFF2EFE9),
        error = Color(0xFFB32626),
        onError = Color(0xFFFDFCF9),
        errorContainer = Color(0xFFF9E2E2),
        onErrorContainer = Color(0xFF7F1D1D),
        outline = Color(0xFF8A8478),
        outlineVariant = Color(0xFFDCD7CC),
        scrim = Color(0xFF000000)
    )

    private val CampusDark = darkColorScheme(
        primary = Color(0xFF9AC2FF),
        onPrimary = Color(0xFF091D3E),
        primaryContainer = Color(0xFF17305A),
        onPrimaryContainer = Color(0xFFDBEAFE),
        inversePrimary = Color(0xFF1F4780),
        secondary = Color(0xFF94A3B8),
        onSecondary = Color(0xFF1E293B),
        secondaryContainer = Color(0xFF1E293B),
        onSecondaryContainer = Color(0xFFE2E8F0),
        tertiary = Color(0xFFFDA4AF),
        onTertiary = Color(0xFF4C0519),
        tertiaryContainer = Color(0xFF6B142C),
        onTertiaryContainer = Color(0xFFFFE4E6),
        background = Color(0xFF0B111B),
        onBackground = Color(0xFFF1F5F9),
        surface = Color(0xFF121B28),
        onSurface = Color(0xFFF1F5F9),
        surfaceVariant = Color(0xFF1A2536),
        onSurfaceVariant = Color(0xFFB2BFCE),
        surfaceTint = Color(0xFF9AC2FF),
        surfaceBright = Color(0xFF2A3648),
        surfaceDim = Color(0xFF0B111B),
        surfaceContainerLowest = Color(0xFF070C14),
        surfaceContainerLow = Color(0xFF0F1724),
        surfaceContainer = Color(0xFF121B28),
        surfaceContainerHigh = Color(0xFF18222F),
        surfaceContainerHighest = Color(0xFF1E2937),
        inverseSurface = Color(0xFFF1F5F9),
        inverseOnSurface = Color(0xFF121B28),
        error = Color(0xFFF87171),
        onError = Color(0xFF450A0A),
        errorContainer = Color(0xFF451214),
        onErrorContainer = Color(0xFFFECACA),
        outline = Color(0xFF8B98A9),
        outlineVariant = Color(0xFF1E293B),
        scrim = Color(0xFF000000)
    )

    private val CampusLightSemantic = ArsdSemanticColors(
        success = Color(0xFF166942),
        onSuccess = Color(0xFFFDFCF9),
        successContainer = Color(0xFFE4F2EA),
        warning = Color(0xFF915500),
        onWarning = Color(0xFFFDFCF9),
        warningContainer = Color(0xFFFAF0DA),
        hairline = Color(0xFFE2DDD3),
        mutedText = Color(0xFF56606F)
    )

    private val CampusDarkSemantic = ArsdSemanticColors(
        success = Color(0xFF4ADE80),
        onSuccess = Color(0xFF052E16),
        successContainer = Color(0xFF102A1E),
        warning = Color(0xFFFBBF24),
        onWarning = Color(0xFF2B1C00),
        warningContainer = Color(0xFF2D2109),
        hairline = Color(0xFF232E42),
        mutedText = Color(0xFF9AA8BC)
    )

    // ---------------------------------------------------------------- the other themes' seeds

    /**
     * The four hues a theme is built from, and the few tones it wants differently from the
     * standard recipe. A theme that needs nothing special only writes the hues.
     */
    private data class Seeds(
        val primary: Float,
        val primarySat: Float,
        val secondary: Float,
        val secondarySat: Float,
        val tertiary: Float,
        val tertiarySat: Float,
        val neutral: Float,
        val neutralSat: Float,
        val successHue: Float = 152f,
        val successSat: Float = 0.52f,
        val warningHue: Float = 32f,
        val warningSat: Float = 0.86f,
        /** Light-mode page tone. Paper and cream sit below a stark white. */
        val lightPage: Float = 0.965f,
        /** Dark-mode page tone. */
        val darkPage: Float = 0.075f,
        /** Where the accent sits in light mode. */
        val lightAccent: Float = 0.34f,
        /** Where the accent sits in dark mode. */
        val darkAccent: Float = 0.78f,
        /** How hard the text is pushed past the readable floor. Calm themes sit at the floor. */
        val textFloor: Double = ENHANCED_TEXT,
        /**
         * How far apart the page, the cards and the bars sit in tone. A quiet theme keeps them
         * close so the screen is one calm field; a bold one spreads them out.
         */
        val spread: Float = 1f
    )

    private fun seedsOf(family: ThemeFamily): Seeds = when (family) {
        ThemeFamily.CAMPUS -> Seeds(218f, 0.58f, 216f, 0.20f, 344f, 0.57f, 38f, 0.11f)
        ThemeFamily.MONSOON -> Seeds(
            210f, 0.30f, 205f, 0.14f, 190f, 0.22f, 214f, 0.08f,
            successHue = 168f, successSat = 0.34f, warningHue = 34f, warningSat = 0.62f,
            lightPage = 0.955f, darkPage = 0.12f, lightAccent = 0.34f, darkAccent = 0.76f,
            textFloor = BODY_TEXT
        )
        ThemeFamily.INDIGO -> Seeds(248f, 0.58f, 238f, 0.26f, 282f, 0.44f, 246f, 0.06f)
        ThemeFamily.MARIGOLD -> Seeds(38f, 0.86f, 24f, 0.45f, 352f, 0.45f, 40f, 0.15f)
        ThemeFamily.PAPER -> Seeds(
            24f, 0.45f, 32f, 0.18f, 350f, 0.35f, 36f, 0.16f,
            successHue = 140f, successSat = 0.45f, warningHue = 30f, warningSat = 0.80f,
            lightPage = 0.945f, darkPage = 0.105f, lightAccent = 0.30f, darkAccent = 0.76f,
            textFloor = BODY_TEXT, spread = 0.8f
        )
        ThemeFamily.SANDSTONE -> Seeds(
            32f, 0.38f, 26f, 0.20f, 14f, 0.28f, 36f, 0.11f,
            successHue = 160f, successSat = 0.30f, warningHue = 40f, warningSat = 0.55f,
            lightPage = 0.905f, darkPage = 0.15f, lightAccent = 0.34f, darkAccent = 0.74f,
            textFloor = BODY_TEXT, spread = 0.45f
        )
        ThemeFamily.SAFFRON -> Seeds(
            34f, 0.80f, 26f, 0.42f, 14f, 0.52f, 30f, 0.11f,
            successHue = 88f, successSat = 0.40f, warningHue = 26f, warningSat = 0.85f,
            lightPage = 0.95f, darkPage = 0.09f, lightAccent = 0.33f, darkAccent = 0.76f,
            textFloor = BODY_TEXT, spread = 0.9f
        )
        ThemeFamily.INK -> Seeds(220f, 0.04f, 220f, 0.03f, 220f, 0.05f, 220f, 0.02f)
        ThemeFamily.PEACOCK -> Seeds(158f, 0.52f, 140f, 0.22f, 88f, 0.34f, 152f, 0.07f)
        ThemeFamily.ROSE -> Seeds(342f, 0.56f, 322f, 0.26f, 8f, 0.42f, 342f, 0.07f)
        // Wallpaper takes its colours from the phone, so its seeds are only the fallback.
        ThemeFamily.MY_COLOURS -> Seeds(218f, 0.58f, 216f, 0.20f, 344f, 0.57f, 38f, 0.11f)
    }

    private fun shapesOf(extraSmall: Int, small: Int, medium: Int, large: Int, extraLarge: Int) =
        Shapes(
            extraSmall = RoundedCornerShape(extraSmall.dp),
            small = RoundedCornerShape(small.dp),
            medium = RoundedCornerShape(medium.dp),
            large = RoundedCornerShape(large.dp),
            extraLarge = RoundedCornerShape(extraLarge.dp)
        )

    /**
     * The same text sizes in every theme, so nothing shrinks when a student changes the look.
     * Only weight and tracking change: that is enough to make a theme feel different without
     * making any theme harder to read.
     */
    private fun typographyOf(
        display: FontWeight,
        title: FontWeight,
        tracking: Float,
        labelTracking: Float = 0.4f
    ) = Typography(
        displaySmall = TextStyle(fontSize = 28.sp, fontWeight = display, lineHeight = 34.sp, letterSpacing = tracking.sp),
        headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = display, lineHeight = 30.sp, letterSpacing = (tracking * 0.7f).sp),
        headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = display, lineHeight = 28.sp, letterSpacing = (tracking * 0.5f).sp),
        titleLarge = TextStyle(fontSize = 20.sp, fontWeight = title, lineHeight = 26.sp, letterSpacing = (tracking * 0.4f).sp),
        titleMedium = TextStyle(fontSize = 16.sp, fontWeight = title, lineHeight = 22.sp),
        titleSmall = TextStyle(fontSize = 14.sp, fontWeight = title, lineHeight = 20.sp),
        bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, lineHeight = 20.sp),
        bodySmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal, lineHeight = 16.sp),
        labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
        labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp),
        labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp, letterSpacing = labelTracking.sp)
    )

    private val CampusTypography = Typography(
        displaySmall = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp, letterSpacing = (-0.3).sp),
        headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp, letterSpacing = (-0.2).sp),
        headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp, letterSpacing = (-0.15).sp),
        titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp),
        titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
        titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
        bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, lineHeight = 20.sp),
        bodySmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal, lineHeight = 16.sp),
        labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
        labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp),
        labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp, letterSpacing = 0.4.sp)
    )

    private val CampusShapes = shapesOf(6, 8, 12, 14, 16)

    private data class Traits(
        val shapes: Shapes,
        val typography: Typography,
        val surface: SurfaceStyle,
        val heroPattern: HeroPattern,
        val icons: IconStyle = IconStyle.FILLED
    )

    private fun traitsOf(family: ThemeFamily): Traits = when (family) {
        // The default keeps the app's existing geometry and type exactly.
        ThemeFamily.CAMPUS -> Traits(CampusShapes, CampusTypography, SurfaceStyle.OUTLINED, HeroPattern.DIAGONAL)
        ThemeFamily.MONSOON -> Traits(
            shapesOf(4, 10, 16, 20, 24),
            typographyOf(FontWeight.Bold, FontWeight.SemiBold, tracking = -0.4f),
            SurfaceStyle.TONAL,
            HeroPattern.DIAGONAL,
            IconStyle.OUTLINED
        )
        ThemeFamily.INDIGO -> Traits(
            shapesOf(8, 14, 20, 26, 30),
            typographyOf(FontWeight.ExtraBold, FontWeight.Bold, tracking = -0.2f),
            SurfaceStyle.ELEVATED,
            HeroPattern.DIAGONAL
        )
        ThemeFamily.MARIGOLD -> Traits(
            shapesOf(6, 12, 18, 22, 26),
            typographyOf(FontWeight.Bold, FontWeight.SemiBold, tracking = 0.2f, labelTracking = 0.6f),
            SurfaceStyle.ELEVATED,
            HeroPattern.DIAGONAL,
            IconStyle.OUTLINED
        )
        // Parchment: the warm paper comfort theme. Medium-weight titles rather than bold, because
        // heavy ink on cream is the thing that glares; no pure white anywhere in the palette.
        ThemeFamily.PAPER -> Traits(
            shapesOf(4, 8, 10, 12, 14),
            typographyOf(FontWeight.Medium, FontWeight.Medium, tracking = 0.3f, labelTracking = 0.5f),
            SurfaceStyle.OUTLINED,
            HeroPattern.DIAGONAL,
            IconStyle.OUTLINED
        )
        // Dusk: surfaces close together in tone, muted accent, text at the readable floor.
        ThemeFamily.SANDSTONE -> Traits(
            shapesOf(6, 10, 14, 16, 18),
            typographyOf(FontWeight.Medium, FontWeight.Medium, tracking = 0.2f, labelTracking = 0.5f),
            SurfaceStyle.TONAL,
            HeroPattern.VERTICAL,
            IconStyle.OUTLINED
        )
        // Ember: warm night theme, no blue anywhere.
        ThemeFamily.SAFFRON -> Traits(
            shapesOf(8, 12, 18, 20, 24),
            typographyOf(FontWeight.SemiBold, FontWeight.SemiBold, tracking = 0.1f),
            SurfaceStyle.TONAL,
            HeroPattern.DIAGONAL
        )
        ThemeFamily.INK -> Traits(
            shapesOf(2, 4, 8, 10, 12),
            typographyOf(FontWeight.SemiBold, FontWeight.SemiBold, tracking = 0.4f, labelTracking = 0.8f),
            SurfaceStyle.OUTLINED,
            HeroPattern.SOLID
        )
        ThemeFamily.PEACOCK -> Traits(
            shapesOf(6, 10, 14, 18, 22),
            typographyOf(FontWeight.Bold, FontWeight.SemiBold, tracking = -0.1f),
            SurfaceStyle.TONAL,
            HeroPattern.VERTICAL,
            IconStyle.OUTLINED
        )
        ThemeFamily.ROSE -> Traits(
            shapesOf(8, 12, 18, 24, 28),
            typographyOf(FontWeight.Bold, FontWeight.Bold, tracking = 0.3f, labelTracking = 0.6f),
            SurfaceStyle.ELEVATED,
            HeroPattern.DIAGONAL
        )
        ThemeFamily.MY_COLOURS -> Traits(
            shapesOf(6, 10, 16, 20, 24),
            typographyOf(FontWeight.Bold, FontWeight.SemiBold, tracking = -0.2f),
            SurfaceStyle.TONAL,
            HeroPattern.DIAGONAL,
            IconStyle.OUTLINED
        )
    }

    // ---------------------------------------------------------------- the tone recipe

    /**
     * One appearance of a generated theme.
     *
     * Tones are fixed per role, the way Material assigns tones from its tonal palettes: the page
     * sits near the top of the neutral range in light mode and near the bottom in dark mode, and
     * the accent sits at the tone that carries text on that page. Every text role is then pushed
     * through [inkOn] against the surface it actually sits on, so a seed that lands badly (a
     * yellow accent, say) still produces readable text instead of a pretty failure.
     */
    private fun generated(seeds: Seeds, dark: Boolean): ColorScheme {
        val page = if (dark) seeds.darkPage else seeds.lightPage
        val step = if (dark) 1f else -1f

        val spread = seeds.spread
        val background = hsl(seeds.neutral, seeds.neutralSat, page)
        val surface = hsl(seeds.neutral, seeds.neutralSat * 0.75f, page + 0.025f * -step * spread)
        val surfaceVariant = hsl(seeds.neutral, seeds.neutralSat, page + 0.075f * -step * spread)
        val surfaceLowest = hsl(seeds.neutral, seeds.neutralSat * 0.6f, page + 0.04f * -step * spread)
        val surfaceLow = hsl(seeds.neutral, seeds.neutralSat * 0.7f, page + 0.015f * -step * spread)
        val surfaceHigh = hsl(seeds.neutral, seeds.neutralSat, page + 0.035f * step * spread)
        val surfaceHighest = hsl(seeds.neutral, seeds.neutralSat, page + 0.07f * step * spread)

        val onSurface = inkOn(surface, preferLight = dark, minimum = seeds.textFloor)
        val onBackground = inkOn(background, preferLight = dark, minimum = seeds.textFloor)
        val onSurfaceVariant = inkOn(surfaceVariant, preferLight = dark, minimum = BODY_TEXT)

        val accentTone = if (dark) seeds.darkAccent else seeds.lightAccent
        val primary = ensureAcross(
            hsl(seeds.primary, seeds.primarySat * if (dark) 0.82f else 1f, accentTone),
            listOf(surface, background),
            BODY_TEXT
        )
        val onPrimary = inkOn(primary, preferLight = luminance(primary) < 0.45, minimum = BODY_TEXT)
        val primaryContainer = hsl(seeds.primary, seeds.primarySat * 0.45f, if (dark) 0.26f else 0.90f)
        val onPrimaryContainer = inkOn(primaryContainer, preferLight = dark, minimum = BODY_TEXT)
        val inversePrimary = hsl(seeds.primary, seeds.primarySat * 0.6f, if (dark) 0.78f else 0.30f)

        val secondary = ensureAcross(
            hsl(seeds.secondary, seeds.secondarySat * if (dark) 0.9f else 1f, if (dark) 0.74f else 0.42f),
            listOf(surface, background),
            BODY_TEXT
        )
        val onSecondary = inkOn(secondary, preferLight = luminance(secondary) < 0.45, minimum = BODY_TEXT)
        val secondaryContainer = hsl(seeds.secondary, seeds.secondarySat * 0.5f, if (dark) 0.26f else 0.91f)
        val onSecondaryContainer = inkOn(secondaryContainer, preferLight = dark, minimum = BODY_TEXT)

        val tertiary = ensureAcross(
            hsl(seeds.tertiary, seeds.tertiarySat * if (dark) 0.9f else 1f, if (dark) 0.74f else 0.37f),
            listOf(surface, background),
            BODY_TEXT
        )
        val onTertiary = inkOn(tertiary, preferLight = luminance(tertiary) < 0.45, minimum = BODY_TEXT)
        val tertiaryContainer = hsl(seeds.tertiary, seeds.tertiarySat * 0.5f, if (dark) 0.28f else 0.91f)
        val onTertiaryContainer = inkOn(tertiaryContainer, preferLight = dark, minimum = BODY_TEXT)

        val errorBase = hsl(6f, 0.70f, if (dark) 0.72f else 0.40f)
        val error = ensureAcross(errorBase, listOf(surface, background), BODY_TEXT)
        val onError = inkOn(error, preferLight = luminance(error) < 0.45, minimum = BODY_TEXT)
        val errorContainer = hsl(6f, 0.50f, if (dark) 0.26f else 0.93f)
        val onErrorContainer = inkOn(errorContainer, preferLight = dark, minimum = BODY_TEXT)

        val outline = ensureAcross(
            hsl(seeds.neutral, seeds.neutralSat * 1.6f, if (dark) 0.50f else 0.64f),
            listOf(surface, background),
            LARGE_TEXT
        )
        val outlineVariant = hsl(seeds.neutral, seeds.neutralSat, if (dark) 0.24f else 0.86f)

        val inverseSurface = hsl(seeds.neutral, seeds.neutralSat, if (dark) 0.92f else 0.16f)
        val inverseOnSurface = inkOn(inverseSurface, preferLight = !dark, minimum = BODY_TEXT)

        return if (dark) {
            darkColorScheme(
                primary = primary, onPrimary = onPrimary,
                primaryContainer = primaryContainer, onPrimaryContainer = onPrimaryContainer,
                inversePrimary = inversePrimary,
                secondary = secondary, onSecondary = onSecondary,
                secondaryContainer = secondaryContainer, onSecondaryContainer = onSecondaryContainer,
                tertiary = tertiary, onTertiary = onTertiary,
                tertiaryContainer = tertiaryContainer, onTertiaryContainer = onTertiaryContainer,
                background = background, onBackground = onBackground,
                surface = surface, onSurface = onSurface,
                surfaceVariant = surfaceVariant, onSurfaceVariant = onSurfaceVariant,
                surfaceTint = primary,
                surfaceBright = surfaceHighest, surfaceDim = background,
                surfaceContainerLowest = surfaceLowest, surfaceContainerLow = surfaceLow,
                surfaceContainer = surface, surfaceContainerHigh = surfaceHigh,
                surfaceContainerHighest = surfaceHighest,
                inverseSurface = inverseSurface, inverseOnSurface = inverseOnSurface,
                error = error, onError = onError,
                errorContainer = errorContainer, onErrorContainer = onErrorContainer,
                outline = outline, outlineVariant = outlineVariant,
                scrim = Color.Black
            )
        } else {
            lightColorScheme(
                primary = primary, onPrimary = onPrimary,
                primaryContainer = primaryContainer, onPrimaryContainer = onPrimaryContainer,
                inversePrimary = inversePrimary,
                secondary = secondary, onSecondary = onSecondary,
                secondaryContainer = secondaryContainer, onSecondaryContainer = onSecondaryContainer,
                tertiary = tertiary, onTertiary = onTertiary,
                tertiaryContainer = tertiaryContainer, onTertiaryContainer = onTertiaryContainer,
                background = background, onBackground = onBackground,
                surface = surface, onSurface = onSurface,
                surfaceVariant = surfaceVariant, onSurfaceVariant = onSurfaceVariant,
                surfaceTint = primary,
                surfaceBright = surfaceLowest, surfaceDim = surfaceVariant,
                surfaceContainerLowest = surfaceLowest, surfaceContainerLow = surfaceLow,
                surfaceContainer = background, surfaceContainerHigh = surfaceHigh,
                surfaceContainerHighest = surfaceHighest,
                inverseSurface = inverseSurface, inverseOnSurface = inverseOnSurface,
                error = error, onError = onError,
                errorContainer = errorContainer, onErrorContainer = onErrorContainer,
                outline = outline, outlineVariant = outlineVariant,
                scrim = Color.Black
            )
        }
    }

    // ---------------------------------------------------------------- semantic colours

    /**
     * Success and warning, derived from the same seeds so they belong to the theme rather than
     * being pasted in. Both are checked as text on the page, on a card, and on their own container,
     * which are the three places the app puts them.
     */
    private fun semanticFor(scheme: ColorScheme, dark: Boolean, seeds: Seeds, family: ThemeFamily): ArsdSemanticColors {
        if (family == ThemeFamily.CAMPUS) {
            return if (dark) CampusDarkSemantic else CampusLightSemantic
        }
        val surface = scheme.surface
        val successTone = if (dark) 0.70f else 0.34f
        val warningTone = if (dark) 0.76f else 0.35f
        val successContainer = hsl(seeds.successHue, seeds.successSat * 0.35f, if (dark) 0.24f else 0.92f)
        val warningContainer = hsl(seeds.warningHue, seeds.warningSat * 0.35f, if (dark) 0.24f else 0.93f)
        // The badge in the app draws the colour on its own container, so that pair is checked too,
        // alongside the page and a card, because all three are places this colour is used as text.
        val success = ensureAcross(
            hsl(seeds.successHue, seeds.successSat, successTone),
            listOf(surface, scheme.background, successContainer),
            BODY_TEXT
        )
        val warning = ensureAcross(
            hsl(seeds.warningHue, seeds.warningSat, warningTone),
            listOf(surface, scheme.background, warningContainer),
            BODY_TEXT
        )
        return ArsdSemanticColors(
            success = success,
            onSuccess = inkOn(success, preferLight = luminance(success) < 0.45, minimum = BODY_TEXT),
            successContainer = successContainer,
            warning = warning,
            onWarning = inkOn(warning, preferLight = luminance(warning) < 0.45, minimum = BODY_TEXT),
            warningContainer = warningContainer,
            hairline = hsl(seeds.neutral, seeds.neutralSat * 1.2f, if (dark) 0.22f else 0.87f),
            mutedText = inkOn(surface, preferLight = dark, minimum = BODY_TEXT)
        )
    }

    // ---------------------------------------------------------------- the header card

    /**
     * The coloured card at the top of Home.
     *
     * Each theme names its own two ends, and the text on it is chosen against the harder of the
     * two rather than tinted with alpha, so the words stay readable on both ends of the gradient.
     */
    private fun heroFor(
        family: ThemeFamily,
        scheme: ColorScheme,
        dark: Boolean,
        highContrast: Boolean
    ): HeroStyle {
        val pattern = traitsOf(family).heroPattern
        val start: Color
        val end: Color
        when (family) {
            ThemeFamily.CAMPUS -> {
                // Exactly today's card: the accent, easing towards the page behind it.
                start = scheme.primary
                end = ArsdColorMath.mix(scheme.primary, scheme.background, 0.14f)
            }
            ThemeFamily.MONSOON -> {
                start = hsl(212f, 0.28f, if (dark) 0.20f else 0.24f)
                end = hsl(206f, 0.24f, if (dark) 0.26f else 0.32f)
            }
            ThemeFamily.INDIGO -> {
                start = hsl(250f, 0.55f, if (dark) 0.20f else 0.26f)
                end = hsl(276f, 0.50f, if (dark) 0.26f else 0.33f)
            }
            ThemeFamily.MARIGOLD -> {
                start = hsl(40f, 0.85f, if (dark) 0.30f else 0.36f)
                end = hsl(22f, 0.78f, if (dark) 0.36f else 0.44f)
            }
            ThemeFamily.PAPER -> {
                start = hsl(28f, 0.38f, if (dark) 0.20f else 0.26f)
                end = hsl(20f, 0.34f, if (dark) 0.28f else 0.34f)
            }
            ThemeFamily.SANDSTONE -> {
                start = hsl(34f, 0.34f, if (dark) 0.22f else 0.26f)
                end = hsl(24f, 0.30f, if (dark) 0.28f else 0.34f)
            }
            ThemeFamily.SAFFRON -> {
                start = hsl(36f, 0.72f, if (dark) 0.16f else 0.20f)
                end = hsl(26f, 0.62f, if (dark) 0.22f else 0.28f)
            }
            ThemeFamily.INK -> {
                val tone = if (dark) 0.20f else 0.13f
                start = hsl(220f, 0.03f, tone)
                end = hsl(220f, 0.03f, tone)
            }
            ThemeFamily.PEACOCK -> {
                start = hsl(160f, 0.46f, if (dark) 0.18f else 0.22f)
                end = hsl(176f, 0.40f, if (dark) 0.24f else 0.30f)
            }
            ThemeFamily.ROSE -> {
                start = hsl(344f, 0.48f, if (dark) 0.22f else 0.26f)
                end = hsl(318f, 0.42f, if (dark) 0.28f else 0.34f)
            }
            ThemeFamily.MY_COLOURS -> {
                start = ensureContrast(scheme.primary, scheme.background, BODY_TEXT)
                end = ArsdColorMath.mix(start, scheme.background, 0.18f)
            }
        }
        // A gradient can land in the band where neither white nor black ink reaches the target on
        // both ends: bright marigold was exactly that, 4.18:1 at one end and no darker ink that
        // passed at the other. So the card is deepened, in its own hue, until a light ink clears
        // the target on both ends. High contrast asks for 7:1, which deepens it further rather
        // than leaving the card exactly as it was - the bug that made the switch do nothing here.
        val target = if (highContrast) ENHANCED_TEXT else BODY_TEXT
        var deepStart = start
        var deepEnd = end
        var steps = 0
        while (steps < 24 && !(contrast(Color.White, deepStart) >= target && contrast(Color.White, deepEnd) >= target)) {
            deepStart = hsl(
                ArsdColorMath.hueOf(deepStart),
                ArsdColorMath.saturationOf(deepStart),
                (ArsdColorMath.lightnessOf(deepStart) - 0.02f).coerceAtLeast(0f)
            )
            deepEnd = hsl(
                ArsdColorMath.hueOf(deepEnd),
                ArsdColorMath.saturationOf(deepEnd),
                (ArsdColorMath.lightnessOf(deepEnd) - 0.02f).coerceAtLeast(0f)
            )
            steps++
        }
        val onHero = inkAcross(listOf(deepStart, deepEnd), preferLight = true, minimum = target)
        // The quieter line under the greeting is still text, so it clears the body floor on both
        // ends of the gradient, not just on the one it happens to sit over.
        var onHeroMuted = ArsdColorMath.mix(onHero, deepStart, 0.16f)
        repeat(4) {
            for (background in listOf(deepStart, deepEnd)) {
                onHeroMuted = ensureContrast(onHeroMuted, background, BODY_TEXT)
            }
        }
        return HeroStyle(
            start = deepStart,
            end = deepEnd,
            onHero = onHero,
            onHeroMuted = onHeroMuted,
            pattern = pattern
        )
    }

    /**
     * [color] pushed until it passes on every one of [backgrounds].
     *
     * The page, a card and a container sit at different tones, so a colour checked against the
     * card alone can be a hair short on the page behind it. This repeats the correction until the
     * colour clears all of them, which matters most at the 3:1 edge of a control where the margin
     * is thin by design.
     */
    private fun ensureAcross(color: Color, backgrounds: List<Color>, minimum: Double): Color {
        var current = color
        repeat(4) {
            for (background in backgrounds) {
                current = ensureContrast(current, background, minimum)
            }
        }
        return current
    }

    /** One ink that passes on every one of [backgrounds]. */
    private fun inkAcross(backgrounds: List<Color>, preferLight: Boolean, minimum: Double): Color {
        val light = hsl(0f, 0f, 0.99f)
        val dark = hsl(0f, 0f, 0.09f)
        val lightOk = backgrounds.all { contrast(light, it) >= minimum }
        val darkOk = backgrounds.all { contrast(dark, it) >= minimum }
        return when {
            lightOk && darkOk -> if (preferLight) light else dark
            lightOk -> light
            darkOk -> dark
            else -> if (backgrounds.minOf { contrast(light, it) } >= backgrounds.minOf { contrast(dark, it) }) light else dark
        }
    }

    // ---------------------------------------------------------------- high contrast

    /**
     * The high-contrast switch, applied to whatever theme is chosen: pure black or pure white
     * behind the text, stronger rules, and an accent dark or light enough to stay legible.
     */
    private fun highContrast(base: ColorScheme, dark: Boolean): ColorScheme {
        val page = if (dark) Color(0xFF000000) else Color(0xFFFFFFFF)
        val card = if (dark) Color(0xFF0A0E14) else Color(0xFFFFFFFF)
        val variant = if (dark) Color(0xFF141B26) else Color(0xFFF1F5F9)
        val onPage = if (dark) Color(0xFFFFFFFF) else Color(0xFF000000)
        val onVariant = if (dark) Color(0xFFE2E8F0) else Color(0xFF1E293B)
        val accent = if (dark) {
            ensureContrast(base.primary, page, ENHANCED_TEXT)
        } else {
            ensureContrast(base.primary, page, ENHANCED_TEXT)
        }
        return base.copy(
            primary = accent,
            onPrimary = inkOn(accent, preferLight = luminance(accent) < 0.45, minimum = BODY_TEXT),
            background = page,
            onBackground = onPage,
            surface = card,
            onSurface = onPage,
            surfaceVariant = variant,
            onSurfaceVariant = onVariant,
            surfaceContainerLowest = page,
            surfaceContainerLow = page,
            surfaceContainer = card,
            surfaceContainerHigh = variant,
            surfaceContainerHighest = variant,
            surfaceBright = page,
            surfaceDim = variant,
            outline = if (dark) Color(0xFF94A3B8) else Color(0xFF475569),
            outlineVariant = if (dark) Color(0xFF64748B) else Color(0xFF64748B),
            tertiary = ensureContrast(base.tertiary, card, BODY_TEXT),
            error = ensureContrast(base.error, card, BODY_TEXT)
        )
    }

    private fun highContrastSemantic(semantic: ArsdSemanticColors, dark: Boolean): ArsdSemanticColors =
        semantic.copy(
            success = ensureContrast(semantic.success, if (dark) Color.Black else Color.White, BODY_TEXT),
            warning = ensureContrast(semantic.warning, if (dark) Color.Black else Color.White, BODY_TEXT),
            hairline = if (dark) Color(0xFF64748B) else Color(0xFF475569),
            mutedText = if (dark) Color(0xFFE2E8F0) else Color(0xFF1E293B)
        )

    // ---------------------------------------------------------------- the entry point

    /**
     * The theme a screen draws with.
     *
     * [dynamic] is the scheme Android builds from the student's wallpaper. It is passed in by the
     * theme entry point, which is the only place that can see the Context and check the Android
     * version; when it is null, the Wallpaper theme falls back to the Campus palette rather than
     * to a made-up one.
     */
    fun spec(
        family: ThemeFamily,
        dark: Boolean,
        highContrast: Boolean,
        dynamic: ColorScheme? = null
    ): ArsdThemeSpec {
        val seeds = seedsOf(family)
        val traits = traitsOf(family)
        val base: ColorScheme = when {
            family == ThemeFamily.MY_COLOURS && dynamic != null -> dynamic
            family == ThemeFamily.CAMPUS -> if (dark) CampusDark else CampusLight
            else -> generated(seeds, dark)
        }
        val colors = if (highContrast) highContrast(base, dark) else base
        val semantic = if (highContrast) {
            highContrastSemantic(semanticFor(base, dark, seeds, family), dark)
        } else {
            semanticFor(base, dark, seeds, family)
        }
        val hero = heroFor(family, colors, dark, highContrast)
        return ArsdThemeSpec(
            family = family,
            dark = dark,
            highContrast = highContrast,
            colors = colors,
            semantic = semantic,
            shapes = traits.shapes,
            typography = traits.typography,
            surface = traits.surface,
            hero = hero,
            iconStyle = traits.icons
        )
    }

    /** Every theme the picker offers, in the order it offers them. */
    val families: List<ThemeFamily> = ThemeFamily.entries
}
