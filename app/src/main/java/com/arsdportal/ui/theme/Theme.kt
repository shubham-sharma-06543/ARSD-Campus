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
    outline = Color(0xFFCBD5E1),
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
