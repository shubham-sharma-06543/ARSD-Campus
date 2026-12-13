package com.arsdportal.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The tail end of an update install.
 *
 * The installer hands control back here twice: once to ask the student to confirm, which is
 * the single system screen an update is allowed to show, and once when the install finishes.
 * A failure is kept here so the update screen can say what happened and offer one retry,
 * rather than the student being left wondering whether the tap registered.
 */
class InstallResultReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT) as? Intent ?: return
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(confirm) }
                    .onFailure { UpdateInstallState.report("The installer could not open. Try again.") }
            }
            PackageInstaller.STATUS_SUCCESS -> UpdateInstallState.report(null)
            else -> {
                val detail = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
                UpdateInstallState.report(
                    detail.ifBlank { "The update could not be installed." }
                )
            }
        }
    }
}

/** Holds the last install failure so the update screen can show it and offer a retry. */
object UpdateInstallState {
    val failure = MutableStateFlow<String?>(null)

    fun report(message: String?) {
        failure.value = message
    }
}
