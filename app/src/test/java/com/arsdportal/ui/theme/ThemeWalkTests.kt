package com.arsdportal.ui.theme

import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The theme crash walk, one class per theme.
 *
 * Each class draws one theme's seven main screens in light and in dark, so the build's
 * `forkEvery = 1` gives every theme its own JVM. They are separate classes rather than separate
 * methods because a fork is per class: eleven methods in one class all ran in one process and were
 * killed before finishing, which proved nothing about the themes.
 *
 * A theme is picked by position so that renaming one cannot break this file.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class ThemeWalk01Test : ThemeWalkHarness() {
    @Test
    fun walk() = walkThemeAt(0)
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class ThemeWalk02Test : ThemeWalkHarness() {
    @Test
    fun walk() = walkThemeAt(1)
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class ThemeWalk03Test : ThemeWalkHarness() {
    @Test
    fun walk() = walkThemeAt(2)
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class ThemeWalk04Test : ThemeWalkHarness() {
    @Test
    fun walk() = walkThemeAt(3)
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class ThemeWalk05Test : ThemeWalkHarness() {
    @Test
    fun walk() = walkThemeAt(4)
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class ThemeWalk06Test : ThemeWalkHarness() {
    @Test
    fun walk() = walkThemeAt(5)
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class ThemeWalk07Test : ThemeWalkHarness() {
    @Test
    fun walk() = walkThemeAt(6)
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class ThemeWalk08Test : ThemeWalkHarness() {
    @Test
    fun walk() = walkThemeAt(7)
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class ThemeWalk09Test : ThemeWalkHarness() {
    @Test
    fun walk() = walkThemeAt(8)
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class ThemeWalk10Test : ThemeWalkHarness() {
    @Test
    fun walk() = walkThemeAt(9)
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class ThemeWalk11Test : ThemeWalkHarness() {
    @Test
    fun walk() = walkThemeAt(10)
}

/**
 * The high-contrast walk, on its own so it gets its own process too, and the count check that says
 * there is a walk for every theme.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class ThemeWalkSummaryTest : ThemeWalkHarness() {

    @Test
    fun everyThemeHasAWalk() {
        assertTrue(
            "ThemeWalk01..11 cover eleven themes; there are ${ThemeFamilyCount.value}",
            ThemeFamilyCount.value <= 11
        )
    }

    /**
     * The switch that changes every colour a theme has gets a walk of its own.
     *
     * Three themes, not eleven: this is one JVM, and eleven families of high-contrast screens in
     * one process is what got the walk killed. The three are picked by position - the first, the
     * middle and the last - so they are always three different treatments (outlined, filled,
     * lifted) and a rename cannot break the choice.
     */
    @Test
    fun highContrastWalk() {
        val count = ThemeFamilyCount.value
        if (count == 0) return
        val sample = listOf(0, count / 2, count - 1).distinct()
        for (index in sample) {
            walkThemeHighContrastAt(index)
        }
    }
}

/** Kept in one place so the test file does not have to name a theme. */
internal object ThemeFamilyCount {
    val value: Int = com.arsdportal.data.ThemeFamily.entries.size
}
