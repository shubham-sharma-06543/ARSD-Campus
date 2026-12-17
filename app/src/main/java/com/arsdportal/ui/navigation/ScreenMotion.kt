package com.arsdportal.ui.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.arsdportal.AppRoute
import com.arsdportal.PrimaryTab
import com.arsdportal.ui.theme.LocalReduceMotion

/**
 * How a screen change moves, decided from where the app was and where it is going.
 *
 * There are three kinds of change and each one moves in its own direction, so the movement itself
 * says what happened: a tab change comes in from the side the student is heading towards, going
 * into a screen rises from below, and coming back out of one settles from above. Nothing here
 * depends on a screen; it is worked out from the route alone, which is why it can be tested
 * without drawing anything.
 */
internal enum class ScreenChangeKind { TAB, PUSH, POP }

internal data class ScreenMotion(
    val kind: ScreenChangeKind,
    /** -1 when the new tab sits to the left of the old one, +1 to the right, 0 when unknown. */
    val sideways: Int,
    val durationMillis: Int
) {
    companion object {
        /** Long enough to read as movement, short enough that a tap feels answered at once. */
        const val DURATION_MILLIS = 220

        /** How far a tab's screen travels in, in dp. Small on purpose: this is a hint, not a slide. */
        const val SIDEWAYS_DP = 14f

        /** How far an inner screen rises or settles, in dp. */
        const val RISE_DP = 18f

        private val tabOrder = PrimaryTab.entries

        fun between(previous: AppRoute?, next: AppRoute, previousDepth: Int, nextDepth: Int): ScreenMotion {
            if (previous == null || previous == next) {
                return ScreenMotion(ScreenChangeKind.TAB, 0, DURATION_MILLIS)
            }
            // The stack is the honest signal for going in and coming back out, whichever tab the
            // screen belongs to: a document opened from Home is a screen opened over Home, not a
            // sideways move to another tab.
            if (nextDepth > previousDepth) return ScreenMotion(ScreenChangeKind.PUSH, 0, DURATION_MILLIS)
            if (nextDepth < previousDepth) return ScreenMotion(ScreenChangeKind.POP, 0, DURATION_MILLIS)
            // The same depth and a different tab is a tab change, and it has a direction.
            val previousTab = previous.parentTab
            val nextTab = next.parentTab
            if (previousTab != nextTab) {
                val from = tabOrder.indexOf(previousTab)
                val to = tabOrder.indexOf(nextTab)
                val sideways = when {
                    from < 0 || to < 0 || from == to -> 0
                    to > from -> 1
                    else -> -1
                }
                return ScreenMotion(ScreenChangeKind.TAB, sideways, DURATION_MILLIS)
            }
            // Same depth and the same tab: one screen replaced by another, which reads as going in.
            return ScreenMotion(ScreenChangeKind.PUSH, 0, DURATION_MILLIS)
        }
    }
}

/**
 * Draws one screen at a time and moves it into place.
 *
 * The app used to change screens with no movement at all, which read as a jump cut. A crossfade is
 * the obvious fix and the wrong one here: it draws the screen being left and the screen arriving on
 * top of each other for a moment, and a tap or a focus landing in that window hits a screen that is
 * already leaving. Both screens are also read as one by a screen reader. So the outgoing screen is
 * never drawn: the new screen arrives from where it came from, over the app's own background.
 *
 * With reduce motion on, the change is a plain swap on the first frame - no travel, no fade, nothing
 * that can be read as a moving picture.
 */
@Composable
internal fun ScreenMotionHost(
    route: AppRoute,
    backStackDepth: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    var previous by remember { mutableStateOf<AppRoute?>(null) }
    var previousDepth by remember { mutableStateOf(backStackDepth) }
    // The motion is worked out once per route, before the first frame of the new screen is drawn, so
    // that frame is already at the start of the movement instead of flashing in at the end of it.
    val motion = remember(route) { ScreenMotion.between(previous, route, previousDepth, backStackDepth) }
    SideEffect {
        previous = route
        previousDepth = backStackDepth
    }

    key(route) {
        val progress = remember { Animatable(if (reduceMotion) 1f else 0f) }
        if (!reduceMotion) {
            LaunchedEffect(Unit) {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = motion.durationMillis,
                        easing = LinearOutSlowInEasing
                    )
                )
            }
        }
        val travelled = 1f - progress.value
        val shiftX = when (motion.kind) {
            ScreenChangeKind.TAB -> motion.sideways * ScreenMotion.SIDEWAYS_DP * travelled
            else -> 0f
        }
        val shiftY = when (motion.kind) {
            ScreenChangeKind.PUSH -> ScreenMotion.RISE_DP * travelled
            ScreenChangeKind.POP -> -ScreenMotion.RISE_DP * travelled
            ScreenChangeKind.TAB -> 0f
        }
        Box(
            modifier = modifier.graphicsLayer {
                alpha = progress.value
                translationX = shiftX * density
                translationY = shiftY * density
            }
        ) {
            content()
        }
    }
}
