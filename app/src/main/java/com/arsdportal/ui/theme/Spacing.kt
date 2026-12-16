package com.arsdportal.ui.theme

import androidx.compose.ui.unit.dp

/**
 * The spacing scale the whole app uses.
 *
 * Screens sit on a 16dp margin, cards are 12dp apart, and things inside a card are 8dp apart,
 * with 4dp for a label sitting directly above its value. A screen that needs a gap picks one of
 * these rather than a number of its own, so every screen has the same rhythm.
 */
object Spacing {
    /** Between a screen edge and its content. */
    val screen = 16.dp

    /** Between two cards on a screen. */
    val betweenCards = 12.dp

    /** Inside a card, between its blocks. */
    val insideCard = 8.dp

    /** Between a label and the value it belongs to. */
    val tight = 4.dp

    /** The smallest gap used, for chips and inline pairs. */
    val hairline = 2.dp

    /** A gap between a label and its stepper, where tight is too close and insideCard too wide. */
    val small = 6.dp

    /** Inside a compact block, where insideCard would crowd it. */
    val medium = 10.dp

    /**
     * The least height a row, a button or a tab should have: 52dp, which is what the app's primary
     * buttons already set for themselves and what a row keeps even when its text is small. The
     * accessibility audit's floor is 48dp, so this clears it with room. One number, so a screen never
     * has to choose between a row that is 52 and a button that is 48.
     */
    val touchTarget = 52.dp

    /** A shortcut tile's least height, so a two-line label does not shrink it. */
    val tile = 76.dp
}
