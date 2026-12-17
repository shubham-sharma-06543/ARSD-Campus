package com.arsdportal.ui.onboarding

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.arsdportal.R
import com.arsdportal.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay

/**
 * Whether the opening is shown on this launch.
 *
 * It belongs to a cold start. Coming back to the app, turning the phone, or a screen that was
 * rebuilt is not a start, and a student who has just tapped a notification should not be made to
 * watch it again: those all open the app itself.
 */
object AppOpening {
    /**
     * The shortest the opening stays on screen. Anything shorter reads as a flicker between the
     * launcher icon and the app rather than as an opening; this is about as long as a person needs
     * to see the mark and the name.
     */
    const val MIN_VISIBLE_MILLIS = 400L

    /**
     * The longest it may ever hold, whatever the app is doing behind it.
     *
     * The app's own state is ready before its first frame is drawn, so today the opening always
     * leaves at [MIN_VISIBLE_MILLIS]; this cap exists so that anything loaded in front of the app
     * later can never turn the opening into a waiting room. What is still loading after it is shown
     * by the screen it belongs to, in that screen's own words.
     */
    const val MAX_VISIBLE_MILLIS = 1200L

    /** True once this process has shown it, so a second activity start does not show it again. */
    private var shownThisProcess = false

    fun shouldShow(recreating: Boolean): Boolean {
        if (recreating || shownThisProcess) return false
        shownThisProcess = true
        return true
    }
}

/**
 * The few hundred milliseconds between the launcher icon and the app.
 *
 * It carries the three things a first frame can honestly say: the college's mark, the app's name,
 * and one line about what the app does. It sits on the app's own background colour, so dark mode
 * never flashes white, and it is the same mark the system splash shows, so the handover between the
 * two is not a jump.
 *
 * It respects both of the settings that matter here. With reduce motion on there is no fade and no
 * rise: the screen simply is there, and then simply is not. At large text the words wrap and the
 * column scrolls rather than clipping, so nothing is ever cut in half.
 */
@Composable
fun AppOpeningScreen(ready: Boolean, onFinished: () -> Unit) {
    val reduceMotion = LocalReduceMotion.current
    val currentReady by rememberUpdatedState(ready)
    val startedAt = remember { SystemClock.uptimeMillis() }
    val fade = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val rise = remember { Animatable(if (reduceMotion) 0f else 1f) }

    LaunchedEffect(Unit) {
        if (!reduceMotion) {
            fade.animateTo(1f, tween(durationMillis = 220, easing = LinearOutSlowInEasing))
            rise.animateTo(0f, tween(durationMillis = 220, easing = LinearOutSlowInEasing))
        }
        // Leave at the minimum, or as soon as the app is ready if that is later, but never past the
        // cap. Checked in small steps so the moment the app is ready is the moment it leaves.
        while (true) {
            val elapsed = SystemClock.uptimeMillis() - startedAt
            if (elapsed >= AppOpening.MIN_VISIBLE_MILLIS &&
                (currentReady || elapsed >= AppOpening.MAX_VISIBLE_MILLIS)
            ) {
                break
            }
            delay(25)
        }
        if (!reduceMotion) fade.animateTo(0f, tween(durationMillis = 160, easing = LinearOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .alpha(fade.value)
            // Nothing behind this screen can be tapped while it is up, and nothing on it is a
            // control: it is a cover, not a page.
            .semantics { },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(R.drawable.arsd_college_crest),
                // The name under it says which app this is, so the mark is decoration here.
                contentDescription = null,
                modifier = Modifier
                    .size(104.dp)
                    .graphicsLayer {
                        val travel = rise.value * 12f
                        translationY = travel * density
                        alpha = 1f - (rise.value * 0.35f)
                    }
                    .clip(RoundedCornerShape(20.dp))
            )
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = 20.dp)
                    .semantics { heading() }
            )
            Text(
                text = stringResource(R.string.opening_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}
