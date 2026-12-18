package com.arsdportal.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arsdportal.data.ThemeMode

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
    success = Color(0xFF166942),
    onSuccess = Color(0xFFFDFCF9),
    successContainer = Color(0xFFE4F2EA),
    warning = Color(0xFF915500),
    onWarning = Color(0xFFFDFCF9),
    warningContainer = Color(0xFFFAF0DA),
    hairline = Color(0xFFE2DDD3),
    mutedText = Color(0xFF56606F)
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

// Warm, low-glare paper neutrals for Light mode so long reading sessions stay gentle on the eyes;
// users who want stark white/black maximum contrast can enable High Contrast in Settings.
private val LightScheme = lightColorScheme(
    primary = Color(0xFF1F4780),
    onPrimary = Color(0xFFFDFCF9),
    primaryContainer = Color(0xFFE3EAF5),
    onPrimaryContainer = Color(0xFF132C52),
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
    outline = Color(0xFFC8C3B8),
    outlineVariant = Color(0xFFDCD7CC),
    error = Color(0xFFB32626),
    onError = Color(0xFFFDFCF9),
    errorContainer = Color(0xFFF9E2E2),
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
    outline = Color(0xFF334155),
    outlineVariant = Color(0xFF1E293B),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF451214),
    onErrorContainer = Color(0xFFFECACA)
)

private val ArsdTypography = Typography(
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
    highContrast: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val scheme = when {
        isDark && highContrast -> DarkScheme.copy(
            background = Color(0xFF000000),
            surface = Color(0xFF0A0E14),
            surfaceVariant = Color(0xFF141B26),
            onBackground = Color(0xFFFFFFFF),
            onSurface = Color(0xFFFFFFFF),
            onSurfaceVariant = Color(0xFFE2E8F0),
            outline = Color(0xFF94A3B8),
            outlineVariant = Color(0xFF64748B),
            primary = Color(0xFFBFDBFE),
            tertiary = Color(0xFFFECDD3),
            error = Color(0xFFFCA5A5)
        )
        !isDark && highContrast -> LightScheme.copy(
            background = Color(0xFFFFFFFF),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFF1F5F9),
            onBackground = Color(0xFF000000),
            onSurface = Color(0xFF000000),
            onSurfaceVariant = Color(0xFF1E293B),
            outline = Color(0xFF475569),
            outlineVariant = Color(0xFF64748B),
            primary = Color(0xFF0F295C),
            tertiary = Color(0xFF6E0F2A),
            error = Color(0xFF991B1B)
        )
        isDark -> DarkScheme
        else -> LightScheme
    }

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
        MaterialTheme(
            colorScheme = scheme,
            typography = ArsdTypography,
            shapes = ArsdShapes,
            content = content
        )
    }
}
