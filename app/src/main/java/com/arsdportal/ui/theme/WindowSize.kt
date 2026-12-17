package com.arsdportal.ui.theme

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration

/**
 * The width at which the app stops being a phone and starts using the space beside the content.
 *
 * 600dp is the smallest width Material calls a tablet, and it is also where a 360dp-wide list
 * leaves a second pane of usable width next to it. Everything narrower keeps the one column the
 * app has always drawn, so the phone is untouched.
 */
const val TWO_PANE_MIN_WIDTH_DP = 600

/**
 * The widest a single column of reading is allowed to get.
 *
 * On a tablet a card stretched to 1000dp puts a line of text across the whole glass, and the eye
 * loses the line on the way back. The app already capped this at 600dp for every screen; a screen
 * that stays one column keeps a cap, it is just a wider one, and it is centred so the column does
 * not sit against one edge.
 */
const val READING_COLUMN_MAX_WIDTH_DP = 720

/** True when the app has the width to show two panes side by side. */
@Composable
fun isWideLayout(): Boolean = LocalConfiguration.current.screenWidthDp >= TWO_PANE_MIN_WIDTH_DP

/**
 * True when the window is short enough that a tall single column would have to scroll for a fact
 * that a second pane could show without scrolling.
 *
 * A phone held sideways is 891dp wide and 411dp tall: wide enough for two panes, and too short for
 * one column that stacks a list and a detail. A tablet propped up in landscape is 1280 by 800 and
 * has the height for either. This is what separates the two.
 */
@Composable
fun isShortWindow(): Boolean = LocalConfiguration.current.screenHeightDp < 480
