package com.arsdportal.ui.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.arsdportal.data.AppPermissions
import com.arsdportal.data.PermissionBook
import com.arsdportal.data.SecureStore

/**
 * One permission at a time, explained before the phone's own screen appears.
 *
 * Android shows its dialog at most twice; after that only a setting can change the answer, so the
 * asking never stops but the mechanism does. Each answer is remembered with a timestamp, a
 * decline is a real answer that is not asked again in the same visit, and the Permissions list in
 * Settings keeps saying what is off and what it costs.
 */
@Composable
fun PermissionAsks(
    signedIn: Boolean,
    onAskNotifications: () -> Unit
) {
    if (!signedIn) return
    val context = LocalContext.current
    val store = remember(context) { runCatching { SecureStore(context) }.getOrNull() }
    // Answered in this visit of the app. Never asked twice in one visit, whatever the answer.
    var answeredThisVisit by rememberSaveable { mutableStateOf(listOf<String>()) }
    var resumeTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val next = remember(context, resumeTick, answeredThisVisit, store) {
        val current = store ?: return@remember null
        PermissionBook.nextAsk(context, current, answeredThisVisit)
    }
    if (next == null) return

    val finish: (Boolean) -> Unit = { allowed ->
        answeredThisVisit = answeredThisVisit + next.id
        store?.let { PermissionBook.record(it, next.id, allowed) }
    }

    AlertDialog(
        onDismissRequest = { finish(false) },
        title = {
            Text(
                text = next.title,
                modifier = Modifier.semantics { heading() }
            )
        },
        text = {
            Text(
                text = if (next.without.isBlank()) {
                    next.enables
                } else {
                    next.enables + "\n\n" + next.without
                }
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    finish(true)
                    if (next.id == AppPermissions.NOTIFICATIONS &&
                        store != null && PermissionBook.canUseSystemDialog(store, next.id)
                    ) {
                        // The phone's own dialog, counted, because after two of them it will not
                        // appear again and the setting is the only way left.
                        PermissionBook.noteSystemAsk(store, next.id)
                        onAskNotifications()
                    } else {
                        // Only a setting can grant this one, so the app opens it rather than
                        // asking a question Android will not answer.
                        AppPermissions.settingsIntent(context, next.id)?.let { intent ->
                            runCatching { context.startActivity(intent) }
                        }
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Allow") }
        },
        dismissButton = {
            TextButton(
                onClick = { finish(false) },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Not now") }
        }
    )
}
