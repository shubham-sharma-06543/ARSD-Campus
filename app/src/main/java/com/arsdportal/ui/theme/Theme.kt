package com.arsdportal.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.arsdportal.data.ThemeFamily
import com.arsdportal.data.ThemeMode

/**
 * The colours that are not one of Material's roles but that the app's own components need.
 *
 * They belong to the theme like every other colour: a screen reads them from
 * [LocalSemanticColors] instead of inventing a green, and each theme checks its own pairs.
 */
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

val LocalSemanticColors = staticCompositionLocalOf { CampusSemanticLight }

internal val CampusSemanticLight = ArsdSemanticColors(
    success = Color(0xFF166942),
    onSuccess = Color(0xFFFDFCF9),
    successContainer = Color(0xFFE4F2EA),
    warning = Color(0xFF915500),
    onWarning = Color(0xFFFDFCF9),
    warningContainer = Color(0xFFFAF0DA),
    hairline = Color(0xFFE2DDD3),
    mutedText = Color(0xFF56606F)
)

internal val CampusSemanticDark = ArsdSemanticColors(
    success = Color(0xFF4ADE80),
    onSuccess = Color(0xFF052E16),
    successContainer = Color(0xFF102A1E),
    warning = Color(0xFFFBBF24),
    onWarning = Color(0xFF2B1C00),
    warningContainer = Color(0xFF2D2109),
    hairline = Color(0xFF232E42),
    mutedText = Color(0xFF9AA8BC)
)

/**
 * The app's theme, in one place.
 *
 * Three choices make a theme: which look ([family]), light or dark ([themeMode]), and whether the
 * high-contrast switch is on. [ArsdThemes] turns those into one [ArsdThemeSpec] and this composable
 * hands it to the tree, so a screen reads a colour from the theme rather than deciding one.
 *
 * The Wallpaper theme asks Android for the palette it built from the student's wallpaper. That is
 * an Android 12 feature, so the version is checked here, once, and an older phone quietly gets the
 * Campus palette instead of a theme that cannot be built.
 */
@Composable
fun ArsdCampusTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    highContrast: Boolean = false,
    family: ThemeFamily = ThemeFamily.DEFAULT,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val context = LocalContext.current
    val dynamic = remember(family, dark) {
        if (family.needsWallpaper && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }.getOrNull()
        } else {
            null
        }
    }

    val spec = remember(family, dark, highContrast, dynamic) {
        ArsdThemes.spec(
            family = family,
            dark = dark,
            highContrast = highContrast,
            dynamic = dynamic
        )
    }

    CompositionLocalProvider(
        LocalSemanticColors provides spec.semantic,
        LocalArsdTheme provides spec,
        // The default ink for any text that does not name a colour. Material's default is
        // black, which is right by accident in a light theme and invisible in a dark one, and
        // it only bites content that is not inside a Surface. The theme provides it instead,
        // so every screen is readable whether or not it remembers to wrap itself.
        LocalContentColor provides spec.colors.onBackground,
        LocalTextStyle provides spec.typography.bodyMedium
    ) {
        MaterialTheme(
            colorScheme = spec.colors,
            typography = spec.typography,
            shapes = spec.shapes,
            content = content
        )
    }
}
