package com.arsdportal.ui.theme

import com.arsdportal.data.AccentPalette
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The contrast contract for every theme the app offers.
 *
 * A theme is only worth offering if a student can read it, so this walks every accent in both
 * modes and checks the pairs that actually meet on screen: a label on its own button, a label on
 * its own container, an accent used as a link on the page behind it, and the neutral roles the
 * true-black and high-contrast layers replace. The thresholds are WCAG 2.1: 4.5:1 for text, 3:1
 * for a border or a card edge.
 *
 * It is plain arithmetic on ARGB longs, so it runs without an Android runtime and fails in the
 * build rather than in a student's hands.
 */
class BrandColoursTest {

    private val textMinimum = 4.5
    private val edgeMinimum = 3.0

    // The surfaces every accent is drawn on, from Theme.kt.
    private val lightBackground = 0xFFF4F6FA
    private val lightSurface = 0xFFFFFFFF
    private val darkBackground = 0xFF0B111B
    private val darkSurface = 0xFF121B28

    @Test
    fun everyAccentHasBothModes() {
        val accents = AccentPalette.entries
        assertTrue(
            "light palette missing an accent",
            BrandColours.all().map { it.first }.toSet() == accents.toSet()
        )
        assertTrue(
            "dark palette missing an accent",
            BrandColours.allDark().map { it.first }.toSet() == accents.toSet()
        )
    }

    @Test
    fun lightOnColoursCarryTheirOwnFill() {
        for ((accent, roles) in BrandColours.all()) {
            assertPair("$accent onPrimary/primary", roles.onPrimary, roles.primary)
            assertPair("$accent onPrimaryContainer/primaryContainer", roles.onPrimaryContainer, roles.primaryContainer)
            assertPair("$accent onTertiary/tertiary", roles.onTertiary, roles.tertiary)
            assertPair("$accent onTertiaryContainer/tertiaryContainer", roles.onTertiaryContainer, roles.tertiaryContainer)
        }
    }

    @Test
    fun darkOnColoursCarryTheirOwnFill() {
        for ((accent, roles) in BrandColours.allDark()) {
            assertPair("$accent onPrimary/primary", roles.onPrimary, roles.primary)
            assertPair("$accent onPrimaryContainer/primaryContainer", roles.onPrimaryContainer, roles.primaryContainer)
            assertPair("$accent onTertiary/tertiary", roles.onTertiary, roles.tertiary)
            assertPair("$accent onTertiaryContainer/tertiaryContainer", roles.onTertiaryContainer, roles.tertiaryContainer)
        }
    }

    /** A primary is also a link and a filled button, so it has to read on the page behind it. */
    @Test
    fun lightAccentsReadOnThePage() {
        for ((accent, roles) in BrandColours.all()) {
            assertPair("$accent primary on background", roles.primary, lightBackground)
            assertPair("$accent primary on surface", roles.primary, lightSurface)
            assertPair("$accent tertiary on background", roles.tertiary, lightBackground)
        }
    }

    @Test
    fun darkAccentsReadOnThePage() {
        for ((accent, roles) in BrandColours.allDark()) {
            assertPair("$accent primary on background", roles.primary, darkBackground)
            assertPair("$accent primary on surface", roles.primary, darkSurface)
            assertPair("$accent tertiary on background", roles.tertiary, darkBackground)
        }
    }

    /**
     * High contrast keeps the accent and replaces the neutrals, so the accent has to survive the
     * extremes it now sits on: white in light mode, black in dark mode.
     */
    @Test
    fun accentsSurviveHighContrast() {
        for ((accent, roles) in BrandColours.all()) {
            assertPair("$accent primary on high-contrast white", roles.primary, 0xFFFFFFFF)
        }
        for ((accent, roles) in BrandColours.allDark()) {
            assertPair("$accent primary on high-contrast black", roles.primary, 0xFF000000)
        }
    }

    @Test
    fun trueBlackStaysReadable() {
        assertAtLeast("body text on black", AmoledColours.onSurface, AmoledColours.background, 15.0)
        assertAtLeast("secondary text on black", AmoledColours.onSurfaceVariant, AmoledColours.background, textMinimum)
        assertAtLeast("field outline on black", AmoledColours.outline, AmoledColours.background, textMinimum)
        assertAtLeast("card edge on black", AmoledColours.outlineVariant, AmoledColours.background, edgeMinimum)
        assertAtLeast(
            "secondary text on a raised card",
            AmoledColours.onSurfaceVariant,
            AmoledColours.surfaceVariant,
            textMinimum
        )
    }

    @Test
    fun highContrastNeutralsPass() {
        // The values withHighContrast writes, in both modes.
        assertAtLeast("light body text", 0xFF000000, 0xFFFFFFFF, 15.0)
        assertAtLeast("light secondary text", 0xFF1E293B, 0xFFF1F5F9, textMinimum)
        assertAtLeast("light field outline", 0xFF475569, 0xFFFFFFFF, textMinimum)
        assertAtLeast("light card edge", 0xFF64748B, 0xFFFFFFFF, edgeMinimum)
        assertAtLeast("dark body text", 0xFFFFFFFF, 0xFF0A0E14, 15.0)
        assertAtLeast("dark secondary text", 0xFFE2E8F0, 0xFF141B26, textMinimum)
        assertAtLeast("dark field outline", 0xFF94A3B8, 0xFF0A0E14, textMinimum)
        assertAtLeast("dark card edge", 0xFF64748B, 0xFF0A0E14, edgeMinimum)
    }

    private fun assertPair(what: String, foreground: Long, background: Long) =
        assertAtLeast(what, foreground, background, textMinimum)

    private fun assertAtLeast(what: String, foreground: Long, background: Long, minimum: Double) {
        val ratio = BrandColours.contrast(foreground, background)
        assertTrue(
            "$what is %.2f:1, below the %.1f:1 this theme promises".format(ratio, minimum),
            ratio >= minimum
        )
    }
}
