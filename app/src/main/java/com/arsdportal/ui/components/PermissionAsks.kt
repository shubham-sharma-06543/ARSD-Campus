package com.arsdportal.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * The three things this app actually needs, asked one at a time.
 *
 * Each ask says in plain words why the app wants it before the system's own screen appears, and a
 * decline is a real answer: nothing is asked again in this visit, and the You tab keeps saying
 * what is missing and what it costs. On the next open, anything still missing is asked for again.
 *
 * Notifications are the exception to "as soon as the student is signed in": a student who has just
 * typed a password has nothing to be notified about yet, and a refusal is remembered. That ask
 * waits for [recordReady], which is the moment there is something the app could actually tell them.
 */
@Composable
fun PermissionAsks(
    signedIn: Boolean,
    recordReady: Boolean,
    onAskNotifications: () -> Unit
) {
    if (!signedIn) return
    val context = LocalContext.current
    var answered by rememberSaveable { mutableStateOf(listOf<String>()) }

    data class Ask(val key: String, val title: String, val reason: String, val grant: () -> Unit)

    val asks = buildList {
        if (recordReady &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            add(
                Ask(
                    key = "notifications",
                    title = "Notifications",
                    reason = "One line now and then, when the college posts a notice or your attendance changes.",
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
                    title = "Let reminders arrive on time",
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
            !context.packageManager.canRequestPackageInstalls()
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
                    }
                ) { Text("Allow") }
            },
            dismissButton = {
                TextButton(onClick = { answered = answered + next.key }) { Text("Not now") }
            }
        )
    }
}
