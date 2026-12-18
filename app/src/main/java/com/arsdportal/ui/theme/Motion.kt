package com.arsdportal.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/**
 * Whether the phone has been asked to calm animations down.
 *
 * Android's "Remove animations" accessibility setting turns the animator and transition scales to
 * zero, which is the switch a student who gets motion sick or loses focus in moving screens uses.
 * Anything this app animates asks here first and takes the short path when it is on.
 *
 * Read on every resume, because the setting can be changed while the app is in the background and
 * coming back to an app that still animates would be the one moment the setting seemed ignored.
 */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var reduce by remember { mutableStateOf(reduceMotionEnabled(context)) }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                reduce = reduceMotionEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return reduce
}

/** The raw setting, for code that cannot be a composable. */
fun reduceMotionEnabled(context: Context): Boolean {
    val resolver = context.contentResolver
    val animator = runCatching {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }.getOrDefault(1f)
    val transition = runCatching {
        Settings.Global.getFloat(resolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f)
    }.getOrDefault(1f)
    return animator == 0f || transition == 0f
}

/**
 * How long an animation should take: the length it was designed at, or nothing at all.
 *
 * Every animation this app adds asks here, so "remove animations" in Android's accessibility
 * settings really removes them rather than shortening them. Nothing is lost when it returns zero:
 * no state, no content and no announcement depends on an animation finishing.
 */
@Composable
fun motionMillis(designed: Int): Int = if (rememberReduceMotion()) 0 else designed

