package com.arsdportal.ui.theme

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.arsdportal.data.ThemeFamily
import com.arsdportal.data.ThemeMode
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.Duration

/**
 * The colour text actually gets, not the colour the palette says it should.
 *
 * A theme can be perfect and a screen still be unreadable: Material's default ink is black, and a
 * Text that names no colour and sits outside a Surface gets black whatever the theme is. In a
 * light theme that looks correct by accident; in a dark theme it is invisible. The contrast test
 * cannot catch it, because it compares the palette with itself rather than with what gets drawn.
 *
 * This test asks the question the picture asked: in a dark theme, what colour does plain text come
 * out as, and does it read against the page behind it? It reads the ink inside a real composition,
 * with a real Text under it, in every theme, in both appearances.
 *
 * Two decisions in how it runs:
 *
 * - No Compose test rule. The rule reaches "idle" through Espresso's process-wide idling registry,
 *   and this test proved to be the one that hangs when something else in the same JVM leaves a
 *   composition behind: three tests burned their full sixty seconds waiting for an idle that never
 *   came, while the same three passed in a class of their own. Composition here is driven directly
 *   and bounded, the way the theme crash walk drives it, so this class depends on nothing but
 *   itself and a screen is never blamed for another test's leftovers.
 * - A fresh activity per theme, so the assertion is about one composition per theme rather than
 *   about whether a state change happened to recompose in time. If app code ever loops on its own
 *   recomposition, this still hangs, which is the signal we want.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ThemeInkTest {

    /** What one theme draws: the ink for bare text, the page behind it, and the same inside a card. */
    private class Drawn(
        val family: String,
        val plainInk: Color,
        val page: Color,
        val cardInk: Color,
        val card: Color
    )

    private fun drawOne(family: ThemeFamily, mode: ThemeMode, highContrast: Boolean): Drawn {
        var plainInk: Color? = null
        var page: Color? = null
        var cardInk: Color? = null
        var card: Color? = null

        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            ArsdCampusTheme(themeMode = mode, highContrast = highContrast, family = family) {
                // Read where a screen's bare text sits: directly in the theme, on the page.
                plainInk = LocalContentColor.current
                page = MaterialTheme.colorScheme.background
                Box(Modifier.fillMaxSize()) {
                    Text("Plain text that names no colour", modifier = Modifier.padding(16.dp))
                    Surface {
                        // And where most text really sits: inside a card, which Material inks.
                        cardInk = LocalContentColor.current
                        card = MaterialTheme.colorScheme.surface
                        Text("Text on a card", modifier = Modifier.padding(16.dp))
                    }
                }
            }
        }
        val looper = Shadows.shadowOf(Looper.getMainLooper())
        looper.idle()
        looper.idleFor(Duration.ofMillis(250))

        return Drawn(
            family = family.label,
            plainInk = plainInk ?: error("${family.label}: the theme never composed"),
            page = page ?: error("${family.label}: the theme never composed"),
            cardInk = cardInk ?: error("${family.label}: the card never composed"),
            card = card ?: error("${family.label}: the card never composed")
        )
    }

    private fun assertEveryThemeReads(mode: ThemeMode, highContrast: Boolean, minimum: Double) {
        val where = "${if (mode == ThemeMode.DARK) "dark" else "light"}" +
            "${if (highContrast) ", high contrast" else ""}"
        for (entry in ThemeFamily.entries) {
            val drawn = drawOne(entry, mode, highContrast)
            val plain = ArsdColorMath.contrast(drawn.plainInk, drawn.page)
            val onCard = ArsdColorMath.contrast(drawn.cardInk, drawn.card)
            println(
                "THEME-INK|${drawn.family}|$where|plain=%.2f:1 card=%.2f:1".format(plain, onCard)
            )
            assertTrue(
                "${drawn.family} ($where): plain text is drawn in ${drawn.plainInk} on a " +
                    "${drawn.page} page, %.2f:1".format(plain),
                plain >= minimum
            )
            assertTrue(
                "${drawn.family} ($where): text on a card is drawn in ${drawn.cardInk} on a " +
                    "${drawn.card} card, %.2f:1".format(onCard),
                onCard >= minimum
            )
        }
    }

    /** The bug that was seen in a picture: plain text in a dark theme must not be black. */
    @Test
    fun plainTextInADarkThemeReadsAgainstThePage() {
        assertEveryThemeReads(ThemeMode.DARK, highContrast = false, minimum = ArsdColorMath.BODY_TEXT)
    }

    @Test
    fun plainTextInALightThemeReadsAgainstThePage() {
        assertEveryThemeReads(ThemeMode.LIGHT, highContrast = false, minimum = ArsdColorMath.BODY_TEXT)
    }

    /** High contrast changes the page; the ink has to follow it. */
    @Test
    fun plainTextFollowsHighContrast() {
        assertEveryThemeReads(
            ThemeMode.DARK,
            highContrast = true,
            minimum = ArsdColorMath.ENHANCED_TEXT
        )
    }
}
