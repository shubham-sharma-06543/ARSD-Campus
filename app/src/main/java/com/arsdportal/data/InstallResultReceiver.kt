package com.arsdportal.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import com.arsdportal.notifications.ArsdAlerts
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File

sealed interface UpdateInstallStatus {
    data object Idle : UpdateInstallStatus
    data object PendingUserAction : UpdateInstallStatus
    data object Success : UpdateInstallStatus
    /**
     * [discardApk] is true when the downloaded file itself is unusable, so a new download is the
     * only useful next step. [manualInstall] is true when the phone's copy of the app came from a
     * different source: downloading the same release again cannot fix that, so the prompt stops
     * offering an install and points at the release page instead.
     */
    data class Failed(
        val message: String,
        val discardApk: Boolean = false,
        val manualInstall: Boolean = false
    ) : UpdateInstallStatus
}

/**
 * Receives PackageInstaller session callbacks for in-app updates, handles Android 14/15
 * background activity launch restrictions with a notification fallback, and cleans up
 * cached APK files once installation completes.
 */
class InstallResultReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT) as? Intent
                }
                if (confirm == null) {
                    UpdateInstallState.reportFailure(UpdateWords.INSTALLER_UNAVAILABLE)
                    return
                }
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                UpdateInstallState.reportPending()
                val opened = runCatching {
                    context.startActivity(confirm)
                    true
                }.getOrDefault(false)
                if (!opened) {
                    ArsdAlerts.notifyUpdateActionRequired(
                        context = context,
                        title = "Confirm ARSD Campus update",
                        body = "Tap to finish installing the downloaded update.",
                        confirmIntent = confirm
                    )
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                UpdateInstallState.cleanPendingApk(context)
                UpdateInstallState.reportSuccess()
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                UpdateInstallState.reportFailure(UpdateWords.INSTALL_CANCELLED)
            }

            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                UpdateInstallState.reportFailure(
                    UpdateWords.INSTALL_FROM_ELSEWHERE,
                    manualInstall = true
                )
            }

            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                UpdateInstallState.reportFailure(UpdateWords.NOT_ENOUGH_SPACE_TO_INSTALL)
            }

            PackageInstaller.STATUS_FAILURE_INVALID,
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> {
                UpdateInstallState.reportFailure(
                    UpdateWords.INSTALL_UNUSABLE,
                    discardApk = true
                )
            }

            else -> {
                val detail = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty().trim()
                // The phone's own words for a failed install name a status code. They belong in
                // the log, where they help, and not on the card, where they do not.
                if (detail.isNotBlank()) {
                    android.util.Log.w("InstallResultReceiver", "the install said: $detail")
                }
                UpdateInstallState.reportFailure(UpdateWords.INSTALL_FAILED)
            }
        }
    }
}

/** Shared observable status for PackageInstaller sessions. */
object UpdateInstallState {
    val status = MutableStateFlow<UpdateInstallStatus>(UpdateInstallStatus.Idle)

    fun reset() {
        status.value = UpdateInstallStatus.Idle
    }

    fun reportPending() {
        status.value = UpdateInstallStatus.PendingUserAction
    }

    fun reportSuccess() {
        status.value = UpdateInstallStatus.Success
    }

    fun reportFailure(message: String, discardApk: Boolean = false, manualInstall: Boolean = false) {
        status.value = UpdateInstallStatus.Failed(message, discardApk, manualInstall)
    }

    fun cleanPendingApk(context: Context) {
        runCatching {
            val dir = File(context.applicationContext.cacheDir, "updates")
            dir.listFiles()?.forEach { it.delete() }
        }
        runCatching {
            SecureStore(context.applicationContext).pendingUpdateJson = ""
        }
    }
}
