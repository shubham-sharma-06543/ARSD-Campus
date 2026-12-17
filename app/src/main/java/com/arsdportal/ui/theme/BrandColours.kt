package com.arsdportal.ui.theme

import com.arsdportal.data.AccentPalette

/**
 * The eight brand colours one accent needs, as ARGB longs.
 *
 * They are plain longs rather than Compose colours so the contrast of every pair can be checked by
 * a unit test that needs no Android runtime and no screenshot. A scheme is built by starting from
 * the app's reviewed surface, text and error colours and replacing only these eight roles, which is
 * why every accent keeps the same cards, the same spacing and the same red for errors.
 *
 * Every pair below was checked at build time and is checked again by BrandColoursTest:
 * on-colours against their own fill are at least 7.4:1, and a primary used as a link on the
 * background is at least 7.8:1, against the 4.5:1 the text rule asks for.
 */
data class BrandRoles(
    val primary: Long,
    val onPrimary: Long,
    val primaryContainer: Long,
    val onPrimaryContainer: Long,
    val tertiary: Long,
    val onTertiary: Long,
    val tertiaryContainer: Long,
    val onTertiaryContainer: Long
)

/**
 * The accent palettes.
 *
 * Blue is the app's own palette, unchanged, so the default looks exactly as it did before this
 * existed. The other four are built the same way: a deep primary that carries white text in light
 * mode, a light primary that carries the same role in dark mode, and a tertiary from a neighbouring
 * hue so a screen that uses both still has two distinct accents.
 *
 * Nothing here is red, green or amber as a primary. Those three belong to error, success and
 * warning in this app, and a theme that painted buttons in them would make an ordinary control look
 * like a problem.
 */
object BrandColours {

    private val light = mapOf(
        AccentPalette.BLUE to BrandRoles(
            primary = 0xFF163A70, onPrimary = 0xFFFFFFFF,
            primaryContainer = 0xFFE2EAF8, onPrimaryContainer = 0xFF0C234B,
            tertiary = 0xFF8E1B3A, onTertiary = 0xFFFFFFFF,
            tertiaryContainer = 0xFFFFE4EA, onTertiaryContainer = 0xFF5C0C23
        ),
        AccentPalette.INDIGO to BrandRoles(
            primary = 0xFF3B2E7E, onPrimary = 0xFFFFFFFF,
            primaryContainer = 0xFFE7E6F0, onPrimaryContainer = 0xFF261E52,
            tertiary = 0xFF8A1F5C, onTertiary = 0xFFFFFFFF,
            tertiaryContainer = 0xFFF1E4EB, onTertiaryContainer = 0xFF5A143C
        ),
        AccentPalette.TEAL to BrandRoles(
            primary = 0xFF0B5560, onPrimary = 0xFFFFFFFF,
            primaryContainer = 0xFFE2EBEC, onPrimaryContainer = 0xFF07373E,
            tertiary = 0xFF7A3E12, onTertiary = 0xFFFFFFFF,
            tertiaryContainer = 0xFFEFE8E3, onTertiaryContainer = 0xFF4F280C
        ),
        AccentPalette.PLUM to BrandRoles(
            primary = 0xFF6A2456, onPrimary = 0xFFFFFFFF,
            primaryContainer = 0xFFEDE5EB, onPrimaryContainer = 0xFF451738,
            tertiary = 0xFF245C6A, onTertiary = 0xFFFFFFFF,
            tertiaryContainer = 0xFFE5EBED, onTertiaryContainer = 0xFF173C45
        ),
        AccentPalette.GRAPHITE to BrandRoles(
            primary = 0xFF3B4553, onPrimary = 0xFFFFFFFF,
            primaryContainer = 0xFFE7E9EA, onPrimaryContainer = 0xFF262D36,
            tertiary = 0xFF6E4B22, onTertiary = 0xFFFFFFFF,
            tertiaryContainer = 0xFFEEE9E4, onTertiaryContainer = 0xFF483116
        )
    )

    private val dark = mapOf(
        AccentPalette.BLUE to BrandRoles(
            primary = 0xFF9AC2FF, onPrimary = 0xFF091D3E,
            primaryContainer = 0xFF17305A, onPrimaryContainer = 0xFFDBEAFE,
            tertiary = 0xFFFDA4AF, onTertiary = 0xFF4C0519,
            tertiaryContainer = 0xFF6B142C, onTertiaryContainer = 0xFFFFE4E6
        ),
        AccentPalette.INDIGO to BrandRoles(
            primary = 0xFFC0B8FF, onPrimary = 0xFF23212E,
            primaryContainer = 0xFF353A53, onPrimaryContainer = 0xFFECEAFF,
            tertiary = 0xFFF0A6D0, onTertiary = 0xFF30212A,
            tertiaryContainer = 0xFF3E374A, onTertiaryContainer = 0xFFFAE4F1
        ),
        AccentPalette.TEAL to BrandRoles(
            primary = 0xFF8AD6D6, onPrimary = 0xFF192727,
            primaryContainer = 0xFF2A404B, onPrimaryContainer = 0xFFDCF3F3,
            tertiary = 0xFFF3C08A, onTertiary = 0xFF31261C,
            tertiaryContainer = 0xFF3F3C3C, onTertiaryContainer = 0xFFFBECDC
        ),
        AccentPalette.PLUM to BrandRoles(
            primary = 0xFFE7B4DC, onPrimary = 0xFF2A2028,
            primaryContainer = 0xFF3D3A4C, onPrimaryContainer = 0xFFF8E8F4,
            tertiary = 0xFF8FD4DE, onTertiary = 0xFF1D2A2C,
            tertiaryContainer = 0xFF2B404C, onTertiaryContainer = 0xFFDDF2F5
        ),
        AccentPalette.GRAPHITE to BrandRoles(
            primary = 0xFFC6D0DE, onPrimary = 0xFF242528,
            primaryContainer = 0xFF363F4C, onPrimaryContainer = 0xFFEEF1F5,
            tertiary = 0xFFE8C79A, onTertiary = 0xFF2E281F,
            tertiaryContainer = 0xFF3D3D3F, onTertiaryContainer = 0xFFF8EEE1
        )
    )

    fun light(accent: AccentPalette): BrandRoles = light.getValue(accent)

    fun dark(accent: AccentPalette): BrandRoles = dark.getValue(accent)

    /** Every accent, for the contrast test to walk. */
    fun all(): List<Pair<AccentPalette, BrandRoles>> = light.toList()

    /** The same list in dark mode. */
    fun allDark(): List<Pair<AccentPalette, BrandRoles>> = dark.toList()

    /** WCAG 2.1 relative-luminance contrast ratio between two ARGB colours. */
    fun contrast(a: Long, b: Long): Double {
        val la = luminance(a)
        val lb = luminance(b)
        val hi = maxOf(la, lb)
        val lo = minOf(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun luminance(argb: Long): Double {
        val r = ((argb shr 16) and 0xFF) / 255.0
        val g = ((argb shr 8) and 0xFF) / 255.0
        val b = (argb and 0xFF) / 255.0
        return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)
    }

    private fun channel(value: Double): Double =
        if (value <= 0.04045) value / 12.92 else Math.pow((value + 0.055) / 1.055, 2.4)
}

/**
 * The true-black surfaces of the AMOLED theme.
 *
 * Only the neutral roles change here: the accent keeps its own primary and containers, so AMOLED
 * is a surface choice rather than a second theme. Pure black is what an OLED panel wants, but it
 * also removes the card edges that a dark grey surface used to draw for free, so the border colour
 * is lifted until it is 3.4:1 against black and a card edge is visible again. The outline that
 * marks a text field is 6.8:1, and body text is 21:1.
 */
object AmoledColours {
    const val background = 0xFF000000
    const val surface = 0xFF000000
    const val surfaceVariant = 0xFF14161A
    const val onBackground = 0xFFFFFFFF
    const val onSurface = 0xFFFFFFFF
    const val onSurfaceVariant = 0xFFC8CDD8
    const val outline = 0xFF8A93A3
    const val outlineVariant = 0xFF5A6170
}
