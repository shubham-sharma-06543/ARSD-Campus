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

    /** The least height a row or tile should have to stay comfortable to tap. */
    val touchTarget = 52.dp

    /** A shortcut tile's least height, so a two-line label does not shrink it. */
    val tile = 76.dp
}
