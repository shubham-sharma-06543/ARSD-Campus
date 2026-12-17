package com.arsdportal.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.os.Build
import com.arsdportal.data.AccentPalette
import com.arsdportal.data.ThemeMode

/**
 * True when the student asked the app to stop animating things.
 *
 * Anything that moves reads this through [motionMillis] rather than deciding for itself, so the
 * setting has one meaning everywhere instead of one meaning per screen.
 */
val LocalReduceMotion = staticCompositionLocalOf { false }

/**
 * True when the app is drawing its dark palette right now.
 *
 * The mode setting has three values and one of them asks the phone, so a screen that wants to show
 * an accent swatch in the colour the student will actually see cannot work it out from the setting
 * alone. The theme says so here once, and every screen reads the same answer.
 */
val LocalEffectiveDark = staticCompositionLocalOf { false }

/**
 * How long an animation may take here: the length the screen asked for, or none at all.
 *
 * A duration of zero is not a skipped animation. Compose still applies the end state on the first
 * frame, so a bar or a card lands where it belongs and simply does not travel there.
 */
@Composable
fun motionMillis(millis: Int): Int = if (LocalReduceMotion.current) 0 else millis

data class ArsdSemanticColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val hairline: Color,
    val mutedText: Color
)

private val LightSemantic = ArsdSemanticColors(
    success = Color(0xFF157347),
    onSuccess = Color(0xFFFFFFFF),
    successContainer = Color(0xFFE7F5EE),
    warning = Color(0xFF9A5B00),
    onWarning = Color(0xFFFFFFFF),
    warningContainer = Color(0xFFFFF4E0),
    hairline = Color(0xFFE1E6EF),
    mutedText = Color(0xFF536175)
)

private val DarkSemantic = ArsdSemanticColors(
    success = Color(0xFF4ADE80),
    onSuccess = Color(0xFF052E16),
    successContainer = Color(0xFF102A1E),
    warning = Color(0xFFFBBF24),
    onWarning = Color(0xFF2B1C00),
    warningContainer = Color(0xFF2D2109),
    hairline = Color(0xFF232E42),
    mutedText = Color(0xFF9AA8BC)
)

val LocalSemanticColors = staticCompositionLocalOf { LightSemantic }

private val LightScheme = lightColorScheme(
    primary = Color(0xFF163A70),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE2EAF8),
    onPrimaryContainer = Color(0xFF0C234B),
    secondary = Color(0xFF334155),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2E8F0),
    onSecondaryContainer = Color(0xFF1E293B),
    tertiary = Color(0xFF8E1B3A),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE4EA),
    onTertiaryContainer = Color(0xFF5C0C23),
    background = Color(0xFFF4F6FA),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEAEFF6),
    onSurfaceVariant = Color(0xFF475569),
    // 1.48:1 against white was too faint to see a field edge or a control boundary.
    // 3.50:1 against surface and 3.23:1 against the background meets the 3:1 non-text rule.
    outline = Color(0xFF7C8AA0),
    outlineVariant = Color(0xFFD7E0EC),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF9AC2FF),
    onPrimary = Color(0xFF091D3E),
    primaryContainer = Color(0xFF17305A),
    onPrimaryContainer = Color(0xFFDBEAFE),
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
    // 1.67:1 against the dark surface was the same problem. 3.18:1 now.
    outline = Color(0xFF5A6B82),
    outlineVariant = Color(0xFF1E293B),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF451214),
    onErrorContainer = Color(0xFFFECACA)
)

private val ArsdTypography = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp),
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

private val ArsdShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

@Composable
fun ArsdCampusTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Which accent the app paints its primary and tertiary roles with. */
    accent: AccentPalette = AccentPalette.BLUE,
    /** True-black surfaces for an OLED panel. Only changes the neutral roles. */
    amoledBlack: Boolean = false,
    /** Take the palette from the wallpaper. Android 12 and above only; ignored below. */
    dynamicColour: Boolean = false,
    highContrast: Boolean = false,
    /**
     * The app's own text-size setting, a multiplier on the phone's font scale. 1 means exactly
     * what the phone asks for, which is what every call site that does not pass this gets.
     */
    textScale: Float = 1f,
    /** True when the student asked for no animation. */
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    // The chain, in the order the rules say: a palette first, then the AMOLED surface if the
    // student asked for it, then high contrast last so it always wins whatever is underneath.
    val context = LocalContext.current
    // The version test sits in the condition that guards the call, not in a variable beside it:
    // that is the shape the lint check can follow, and a release does not ship past a lint error.
    val baseScheme: ColorScheme = when {
        dynamicColour && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        isDark -> DarkScheme.withAccent(BrandColours.dark(accent))
        else -> LightScheme.withAccent(BrandColours.light(accent))
    }
    val surfaced = if (isDark && amoledBlack) baseScheme.withAmoledSurfaces() else baseScheme
    val scheme = if (highContrast) surfaced.withHighContrast(isDark) else surfaced

    val semantic = when {
        isDark && highContrast -> DarkSemantic.copy(
            success = Color(0xFF86EFAC),
            warning = Color(0xFFFDE047),
            hairline = Color(0xFF64748B),
            mutedText = Color(0xFFE2E8F0)
        )
        !isDark && highContrast -> LightSemantic.copy(
            success = Color(0xFF0D5935),
            warning = Color(0xFF7A4400),
            hairline = Color(0xFF475569),
            mutedText = Color(0xFF1E293B)
        )
        isDark -> DarkSemantic
        else -> LightSemantic
    }

    CompositionLocalProvider(LocalSemanticColors provides semantic) {
        // The phone's own font scale stays in charge of how big text is. This setting multiplies
        // it, so turning it up on a phone that is already large adds rather than replaces, and
        // turning it down can never make the app smaller than the student asked the whole phone
        // to be. The cap keeps a doubled system scale plus this setting from reaching sizes the
        // layouts were never checked at.
        val baseDensity = LocalDensity.current
        val scaledDensity = remember(baseDensity, textScale) {
            val system = baseDensity.fontScale
            val wanted = (system * textScale).coerceAtMost(MAX_EFFECTIVE_FONT_SCALE)
            Density(density = baseDensity.density, fontScale = maxOf(system, wanted))
        }
        CompositionLocalProvider(
            LocalReduceMotion provides reduceMotion,
            LocalEffectiveDark provides isDark,
            LocalDensity provides scaledDensity
        ) {
            MaterialTheme(
                colorScheme = scheme,
                typography = ArsdTypography,
                shapes = ArsdShapes,
                content = content
            )
        }
    }
}

/**
 * The largest the app will draw text, as a multiple of the phone's own font scale.
 *
 * The screens are checked at twice the system size (the render tests draw at fontScale 2), and
 * the app's own setting can add to that. Beyond this the bottom bar, the cards and the long
 * setting sentences start to break rather than grow.
 */
private const val MAX_EFFECTIVE_FONT_SCALE = 2.4f

/**
 * Puts one accent's eight brand colours into a scheme that already has the app's surfaces, text,
 * error, shapes and spacing.
 *
 * Only these roles move, which is what keeps every accent looking like this app rather than like a
 * different one: the cards, the dividers, the red for a problem and the green for a good number are
 * the same in all five.
 */
private fun ColorScheme.withAccent(roles: BrandRoles): ColorScheme = copy(
    primary = Color(roles.primary),
    onPrimary = Color(roles.onPrimary),
    primaryContainer = Color(roles.primaryContainer),
    onPrimaryContainer = Color(roles.onPrimaryContainer),
    tertiary = Color(roles.tertiary),
    onTertiary = Color(roles.onTertiary),
    tertiaryContainer = Color(roles.tertiaryContainer),
    onTertiaryContainer = Color(roles.onTertiaryContainer)
)

/**
 * True black behind every card, with the borders lifted so a card edge is still visible.
 *
 * On an OLED panel a black pixel is off, which is the point of this setting. The cost is that a
 * surface can no longer separate itself from the page by being slightly lighter, so the outline and
 * the card border carry that job instead and both are held above the 3:1 the non-text rule asks
 * for against pure black.
 */
private fun ColorScheme.withAmoledSurfaces(): ColorScheme = copy(
    background = Color(AmoledColours.background),
    surface = Color(AmoledColours.surface),
    surfaceVariant = Color(AmoledColours.surfaceVariant),
    onBackground = Color(AmoledColours.onBackground),
    onSurface = Color(AmoledColours.onSurface),
    onSurfaceVariant = Color(AmoledColours.onSurfaceVariant),
    outline = Color(AmoledColours.outline),
    outlineVariant = Color(AmoledColours.outlineVariant)
)

/**
 * The last word: high contrast overrides whatever palette is underneath.
 *
 * It keeps the accent's primary and containers, because a student who chose teal still wants to
 * recognise their app, and it takes the surfaces, the text, the borders and the error colour to
 * their extremes. The accent primaries are all at least 8:1 against these backgrounds, so nothing
 * that was readable before becomes unreadable here.
 */
private fun ColorScheme.withHighContrast(isDark: Boolean): ColorScheme = if (isDark) copy(
    background = Color(0xFF000000),
    surface = Color(0xFF0A0E14),
    surfaceVariant = Color(0xFF141B26),
    onBackground = Color(0xFFFFFFFF),
    onSurface = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFFE2E8F0),
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFF64748B),
    error = Color(0xFFFCA5A5)
) else copy(
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF1F5F9),
    onBackground = Color(0xFF000000),
    onSurface = Color(0xFF000000),
    onSurfaceVariant = Color(0xFF1E293B),
    outline = Color(0xFF475569),
    outlineVariant = Color(0xFF64748B),
    error = Color(0xFF991B1B)
)
