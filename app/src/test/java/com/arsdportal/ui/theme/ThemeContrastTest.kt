package com.arsdportal.ui.theme

import androidx.compose.ui.graphics.Color
import com.arsdportal.data.ThemeFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The promise the theme system makes: every theme is readable.
 *
 * This walks every theme, in light and dark, with the high-contrast switch off and on, and checks
 * each pair of colours the app actually puts on top of one another. WCAG AA is the floor: 4.5:1
 * for text, 3:1 for the edge of a control. A theme that fails here does not ship, and a new theme
 * cannot be added without passing the same check.
 *
 * The point of a test rather than a promise is that the numbers are measured from the finished
 * palette, not from the intent behind it: a seed colour that looked fine in a design tool still
 * has to survive this.
 */
class ThemeContrastTest {

    private data class Pair(val what: String, val foreground: Color, val background: Color, val minimum: Double)

    private fun textPairs(spec: ArsdThemeSpec): List<Pair> {
        val c = spec.colors
        val s = spec.semantic
        val h = spec.hero
        val body = ArsdColorMath.BODY_TEXT
        return listOf(
            Pair("onPrimary on primary", c.onPrimary, c.primary, body),
            Pair("onSecondary on secondary", c.onSecondary, c.secondary, body),
            Pair("onTertiary on tertiary", c.onTertiary, c.tertiary, body),
            Pair("onPrimaryContainer on primaryContainer", c.onPrimaryContainer, c.primaryContainer, body),
            Pair("onSecondaryContainer on secondaryContainer", c.onSecondaryContainer, c.secondaryContainer, body),
            Pair("onTertiaryContainer on tertiaryContainer", c.onTertiaryContainer, c.tertiaryContainer, body),
            Pair("onBackground on background", c.onBackground, c.background, body),
            Pair("onSurface on surface", c.onSurface, c.surface, body),
            Pair("onSurface on background", c.onSurface, c.background, body),
            Pair("onSurfaceVariant on surfaceVariant", c.onSurfaceVariant, c.surfaceVariant, body),
            Pair("onSurfaceVariant on surface", c.onSurfaceVariant, c.surface, body),
            Pair("onSurface on surfaceVariant", c.onSurface, c.surfaceVariant, body),
            Pair("onSurface on surfaceContainerHigh", c.onSurface, c.surfaceContainerHigh, body),
            Pair("onSurface on surfaceContainerHighest", c.onSurface, c.surfaceContainerHighest, body),
            Pair("onSurfaceVariant on surfaceContainerHigh", c.onSurfaceVariant, c.surfaceContainerHigh, body),
            Pair("onError on error", c.onError, c.error, body),
            Pair("onErrorContainer on errorContainer", c.onErrorContainer, c.errorContainer, body),
            // Accents used as text on a page or a card.
            Pair("primary on surface", c.primary, c.surface, body),
            Pair("primary on background", c.primary, c.background, body),
            Pair("secondary on surface", c.secondary, c.surface, body),
            Pair("tertiary on surface", c.tertiary, c.surface, body),
            Pair("error on surface", c.error, c.surface, body),
            // The app's own status colours, in the three places it uses them.
            Pair("success on surface", s.success, c.surface, body),
            Pair("warning on surface", s.warning, c.surface, body),
            Pair("success on successContainer", s.success, s.successContainer, body),
            Pair("warning on warningContainer", s.warning, s.warningContainer, body),
            Pair("onSurface on successContainer", c.onSurface, s.successContainer, body),
            Pair("onSurface on warningContainer", c.onSurface, s.warningContainer, body),
            // The header card, checked at both ends of its gradient.
            Pair("hero text on gradient start", h.onHero, h.start, body),
            Pair("hero text on gradient end", h.onHero, h.end, body),
            Pair("hero muted text on gradient start", h.onHeroMuted, h.start, body),
            Pair("hero muted text on gradient end", h.onHeroMuted, h.end, body),
            // Inverse surfaces, used by snackbars and tooltips.
            Pair("inverseOnSurface on inverseSurface", c.inverseOnSurface, c.inverseSurface, body),
            // Edges that identify a control.
            Pair("outline on surface", c.outline, c.surface, ArsdColorMath.LARGE_TEXT),
            Pair("outline on background", c.outline, c.background, ArsdColorMath.LARGE_TEXT),
            Pair("primary on surface (control edge)", c.primary, c.surface, ArsdColorMath.LARGE_TEXT)
        )
    }

    @Test
    fun everyThemeIsReadableInLightAndDark() {
        val failures = ArrayList<String>()
        var checked = 0
        for (family in ThemeFamily.entries) {
            for (dark in listOf(false, true)) {
                for (highContrast in listOf(false, true)) {
                    val spec = ArsdThemes.spec(family, dark = dark, highContrast = highContrast)
                    val label = "${family.label} (${if (dark) "dark" else "light"}${if (highContrast) ", high contrast" else ""})"
                    for (pair in textPairs(spec)) {
                        checked++
                        val ratio = ArsdColorMath.contrast(pair.foreground, pair.background)
                        if (ratio + 0.01 < pair.minimum) {
                            failures += "$label: ${pair.what} is %.2f:1, needs %.1f:1"
                                .format(ratio, pair.minimum)
                        }
                    }
                }
            }
        }
        assertTrue("Checked $checked colour pairs", checked > 300)
        assertTrue(
            "These theme colours are below the readable contrast floor:\n" + failures.joinToString("\n"),
            failures.isEmpty()
        )
    }

    /** Every theme is a real look, not the same palette under a different name. */
    @Test
    fun themesAreDistinct() {
        val primaries = ThemeFamily.entries.associateWith {
            ArsdThemes.spec(it, dark = false, highContrast = false).colors.primary
        }
        val distinct = primaries.values.distinct().size
        assertTrue("Themes should not share an accent colour", distinct >= ThemeFamily.entries.size - 2)

        val radii = ThemeFamily.entries.associateWith {
            ArsdThemes.spec(it, dark = false, highContrast = false).shapes.medium
        }
        assertTrue("Themes should not all share one corner radius", radii.values.distinct().size >= 3)

        val treatments = ThemeFamily.entries.map {
            ArsdThemes.spec(it, dark = false, highContrast = false).surface
        }.distinct()
        assertTrue("Themes should use more than one surface treatment", treatments.size >= 2)
    }

    /** The default theme is the one the app has always had, so nothing moves on an update. */
    @Test
    fun defaultThemeIsCampus() {
        assertEquals(ThemeFamily.CAMPUS, ThemeFamily.DEFAULT)
        val spec = ArsdThemes.spec(ThemeFamily.CAMPUS, dark = false, highContrast = false)
        assertEquals(Color(0xFF1F4780), spec.colors.primary)
        assertEquals(Color(0xFFF2EFE9), spec.colors.background)
        assertEquals(Color(0xFFFAF8F4), spec.colors.surface)
        assertEquals(SurfaceStyle.OUTLINED, spec.surface)
    }

    /** A stored id survives a round trip, and an unknown one falls back instead of crashing. */
    @Test
    fun storedThemeIdRoundTrips() {
        for (family in ThemeFamily.entries) {
            assertEquals(family, ThemeFamily.fromId(family.id))
        }
        assertEquals(ThemeFamily.DEFAULT, ThemeFamily.fromId(null))
        assertEquals(ThemeFamily.DEFAULT, ThemeFamily.fromId("a theme that never existed"))
    }

    /** Text sizes do not change with the theme: a theme may change weight, never the scale. */
    @Test
    fun everyThemeKeepsTheSameTextSizes() {
        val reference = ArsdThemes.spec(ThemeFamily.CAMPUS, dark = false, highContrast = false).typography
        for (family in ThemeFamily.entries) {
            val type = ArsdThemes.spec(family, dark = false, highContrast = false).typography
            assertEquals("$family bodyLarge size", reference.bodyLarge.fontSize, type.bodyLarge.fontSize)
            assertEquals("$family bodyMedium size", reference.bodyMedium.fontSize, type.bodyMedium.fontSize)
            assertEquals("$family titleLarge size", reference.titleLarge.fontSize, type.titleLarge.fontSize)
            assertEquals("$family labelSmall size", reference.labelSmall.fontSize, type.labelSmall.fontSize)
            assertEquals("$family headlineSmall line height", reference.headlineSmall.lineHeight, type.headlineSmall.lineHeight)
        }
    }

    /** A theme never lowers a text size below the size the app shipped with. */
    @Test
    fun noThemeShrinksText() {
        for (family in ThemeFamily.entries) {
            val type = ArsdThemes.spec(family, dark = true, highContrast = false).typography
            assertTrue("$family body text must stay at least 14sp", type.bodyMedium.fontSize.value >= 14f)
            assertTrue("$family small text must stay at least 12sp", type.bodySmall.fontSize.value >= 12f)
        }
    }
}
