package com.arsdportal.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import com.arsdportal.data.ThemeFamily
import com.arsdportal.data.ThemeMode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The colour text actually gets, not the colour the palette says it should.
 *
 * A theme can be perfect and a screen still be unreadable: Material's default ink is black, and a
 * Text that names no colour and sits outside a Surface gets black whatever the theme is. In a
 * light theme that looks correct by accident; in a dark theme it is invisible. The contrast test
 * cannot catch it, because it compares the palette with itself rather than with what gets drawn.
 *
 * This test asks the question the picture asked: in a dark theme, what colour does plain text come
 * out as, and does it read against the page behind it?
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ThemeInkTest {

    @get:Rule
    val rule = createComposeRule()

    /**
     * One composition, driven through every theme by state: a Compose test rule allows one
     * setContent per test, and switching the family inside the composition is closer to what a
     * student does anyway.
     */
    private fun assertInkReads(mode: ThemeMode, highContrast: Boolean, minimum: Double) {
        var family by mutableStateOf(ThemeFamily.entries.first())
        var ink: Color? = null
        var page: Color? = null
        rule.setContent {
            ArsdCampusTheme(themeMode = mode, highContrast = highContrast, family = family) {
                ink = LocalContentColor.current
                page = androidx.compose.material3.MaterialTheme.colorScheme.background
            }
        }
        rule.waitForIdle()
        for (entry in ThemeFamily.entries) {
            family = entry
            rule.waitForIdle()
            val ratio = ArsdColorMath.contrast(ink ?: Color.Black, page ?: Color.White)
            assertTrue(
                "${entry.label} (${if (mode == ThemeMode.DARK) "dark" else "light"}" +
                    "${if (highContrast) ", high contrast" else ""}): plain text is drawn in " +
                    "$ink on a $page page, %.2f:1".format(ratio),
                ratio >= minimum
            )
        }
    }

    /** The bug that was seen in a picture: plain text in a dark theme must not be black. */
    @Test
    fun plainTextInADarkThemeReadsAgainstThePage() {
        assertInkReads(ThemeMode.DARK, highContrast = false, minimum = ArsdColorMath.BODY_TEXT)
    }

    @Test
    fun plainTextInALightThemeReadsAgainstThePage() {
        assertInkReads(ThemeMode.LIGHT, highContrast = false, minimum = ArsdColorMath.BODY_TEXT)
    }

    /** High contrast changes the page; the ink has to follow it. */
    @Test
    fun plainTextFollowsHighContrast() {
        assertInkReads(ThemeMode.DARK, highContrast = true, minimum = ArsdColorMath.ENHANCED_TEXT)
    }
}
