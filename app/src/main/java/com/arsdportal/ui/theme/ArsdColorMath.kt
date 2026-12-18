package com.arsdportal.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * The colour arithmetic every theme is built on.
 *
 * Two jobs. First, contrast that can be measured: WCAG 2.1 relative luminance and the contrast
 * ratio between two colours, the same numbers a screen reader user's low-vision check would use.
 * Second, the small amount of colour theory needed to build a palette from a seed colour without
 * pulling in a library: HSL in, HSL out, and an ink that is guaranteed to be readable on a given
 * background.
 *
 * Every colour a theme puts on screen is passed through [inkOn] or [ensureContrast] here, so a
 * theme cannot ship with text that fails its own background. The test in ThemeContrastTest reads
 * the finished palettes back and proves it.
 */
object ArsdColorMath {

    /** WCAG AA for body text. */
    const val BODY_TEXT = 4.5

    /** WCAG AA for large text and for the edges of controls. */
    const val LARGE_TEXT = 3.0

    /** WCAG AAA for body text, used where a theme can afford it. */
    const val ENHANCED_TEXT = 7.0

    // ---------------------------------------------------------------- HSL

    /** A colour from hue (degrees), saturation and lightness (both 0..1). */
    fun hsl(hue: Float, saturation: Float, lightness: Float, alpha: Float = 1f): Color {
        val h = ((hue % 360f) + 360f) % 360f
        val s = saturation.coerceIn(0f, 1f)
        val l = lightness.coerceIn(0f, 1f)
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val rgb = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(
            red = (rgb.first + m).coerceIn(0f, 1f),
            green = (rgb.second + m).coerceIn(0f, 1f),
            blue = (rgb.third + m).coerceIn(0f, 1f),
            alpha = alpha
        )
    }

    /** Hue in degrees, 0..360. */
    fun hueOf(color: Color): Float {
        val r = color.red
        val g = color.green
        val b = color.blue
        val hi = max(r, max(g, b))
        val lo = min(r, min(g, b))
        if (hi == lo) return 0f
        val d = hi - lo
        val h = when (hi) {
            r -> 60f * (((g - b) / d) % 6f)
            g -> 60f * (((b - r) / d) + 2f)
            else -> 60f * (((r - g) / d) + 4f)
        }
        return (h + 360f) % 360f
    }

    fun saturationOf(color: Color): Float {
        val r = color.red
        val g = color.green
        val b = color.blue
        val hi = max(r, max(g, b))
        val lo = min(r, min(g, b))
        val l = (hi + lo) / 2f
        if (hi == lo) return 0f
        val d = hi - lo
        return if (l > 0.5f) d / (2f - hi - lo) else d / (hi + lo)
    }

    fun lightnessOf(color: Color): Float {
        val hi = max(color.red, max(color.green, color.blue))
        val lo = min(color.red, min(color.green, color.blue))
        return (hi + lo) / 2f
    }

    /** The same hue and saturation, a different lightness. */
    fun withLightness(color: Color, lightness: Float): Color =
        hsl(hueOf(color), saturationOf(color), lightness, color.alpha)

    /** The same colour mixed towards [toward] by [amount] (0 keeps it, 1 is the target). */
    fun mix(color: Color, toward: Color, amount: Float): Color {
        val a = amount.coerceIn(0f, 1f)
        return Color(
            red = color.red + (toward.red - color.red) * a,
            green = color.green + (toward.green - color.green) * a,
            blue = color.blue + (toward.blue - color.blue) * a,
            alpha = color.alpha + (toward.alpha - color.alpha) * a
        )
    }

    // ---------------------------------------------------------------- contrast

    private fun channel(value: Float): Double {
        val c = value.toDouble()
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    /** WCAG 2.1 relative luminance, 0 (black) to 1 (white). */
    fun luminance(color: Color): Double =
        0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)

    /** WCAG 2.1 contrast ratio between two opaque colours, 1..21. */
    fun contrast(first: Color, second: Color): Double {
        val a = luminance(first)
        val b = luminance(second)
        val hi = max(a, b)
        val lo = min(a, b)
        return (hi + 0.05) / (lo + 0.05)
    }

    /**
     * An ink that reads on [background]: a near-white or a near-black that keeps the hue of the
     * palette instead of a flat grey. [preferLight] picks which one to keep when both would pass;
     * when only one passes, that one wins regardless.
     */
    fun inkOn(
        background: Color,
        preferLight: Boolean,
        minimum: Double = BODY_TEXT,
        hue: Float = hueOf(background),
        saturation: Float = 0.06f
    ): Color {
        val light = hsl(hue, saturation * 0.5f, 0.99f)
        val dark = hsl(hue, saturation, 0.09f)
        val lightRatio = contrast(light, background)
        val darkRatio = contrast(dark, background)
        val lightPasses = lightRatio >= minimum
        val darkPasses = darkRatio >= minimum
        return when {
            lightPasses && darkPasses -> if (preferLight) light else dark
            lightPasses -> light
            darkPasses -> dark
            // A mid-tone background can beat both tinted inks; plain white or black always wins.
            else -> if (lightRatio >= darkRatio) Color.White else Color.Black
        }
    }

    /**
     * [foreground] pushed away from [background] until it reaches [minimum], keeping its hue and
     * saturation. Used for roles that have to stay recognisably themselves, such as a brand accent
     * used as text on a page.
     */
    fun ensureContrast(foreground: Color, background: Color, minimum: Double): Color {
        if (contrast(foreground, background) >= minimum) return foreground
        val hue = hueOf(foreground)
        val saturation = saturationOf(foreground)
        val start = lightnessOf(foreground)
        // Move away from the background: darker on a light page, lighter on a dark one.
        val goDarker = luminance(background) > 0.4
        for (step in 1..60) {
            val delta = step * 0.015f
            val lightness = if (goDarker) start - delta else start + delta
            if (lightness < 0f || lightness > 1f) break
            val candidate = hsl(hue, saturation, lightness, foreground.alpha)
            if (contrast(candidate, background) >= minimum) return candidate
        }
        // Saturation can be the thing in the way, so the last pass gives it up rather than the hue.
        for (step in 1..40) {
            val lightness = if (goDarker) (start - step * 0.02f) else (start + step * 0.02f)
            if (lightness < 0f || lightness > 1f) break
            val candidate = hsl(hue, saturation * 0.6f, lightness, foreground.alpha)
            if (contrast(candidate, background) >= minimum) return candidate
        }
        return inkOn(background, preferLight = !goDarker, minimum = minimum)
    }

    /**
     * A surface tint that is [background] moved a little towards [accent]: the tonal steps a
     * Material palette uses for its containers, so every theme has them rather than inheriting
     * the baseline purple.
     */
    fun tinted(background: Color, accent: Color, amount: Float): Color =
        mix(background, accent, amount)
}
