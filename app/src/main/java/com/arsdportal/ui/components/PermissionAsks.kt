package com.arsdportal.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/**
 * The three things this app actually needs, asked one at a time.
 *
 * Each ask says in plain words why the app wants it before the system's own screen appears, and a
 * decline is a real answer: nothing is asked again in this visit, and the You tab keeps saying
 * what is missing and what it costs. On the next open, anything still missing is asked for again.
 */
@Composable
fun PermissionAsks(
    signedIn: Boolean,
    onAskNotifications: () -> Unit
) {
    if (!signedIn) return
    val context = LocalContext.current
    var answered by rememberSaveable { mutableStateOf(listOf<String>()) }
    var resumeTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    data class Ask(val key: String, val title: String, val reason: String, val grant: () -> Unit)

    val asks = remember(context, resumeTick) {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                add(
                    Ask(
                        key = "notifications",
                        title = "Notifications",
                        reason = "So the app can tell you when the college posts something new.",
                        grant = onAskNotifications
                    )
                )
            }
            val power = context.getSystemService(PowerManager::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
                power != null && !power.isIgnoringBatteryOptimizations(context.packageName)
            ) {
                add(
                    Ask(
                        key = "battery",
                        title = "Keep the background check running",
                        reason = "So the background check keeps running and you are not left with old data.",
                        grant = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                                        .setData(Uri.parse("package:" + context.packageName))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    )
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                runCatching { !context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
            ) {
                add(
                    Ask(
                        key = "install",
                        title = "Install the next version",
                        reason = "So the app can install the next version for you.",
                        grant = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                                        .setData(Uri.parse("package:" + context.packageName))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    )
                )
            }
        }
    }

    val next = asks.firstOrNull { it.key !in answered }
    if (next != null) {
        AlertDialog(
            onDismissRequest = { answered = answered + next.key },
            title = { Text(next.title) },
            text = { Text(next.reason) },
            confirmButton = {
                TextButton(
                    onClick = {
                        answered = answered + next.key
                        next.grant()
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Allow") }
            },
            dismissButton = {
                TextButton(
                    onClick = { answered = answered + next.key },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Not now") }
            }
        )
    }
}
