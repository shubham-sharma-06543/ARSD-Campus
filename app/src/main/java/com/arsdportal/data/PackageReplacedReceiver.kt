package com.arsdportal.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.arsdportal.MainActivity
import com.arsdportal.notifications.ArsdAlerts

/**
 * Android stops the app when its package is replaced, so an update ends with the student back
 * on the home screen with nothing open. This receiver is delivered once after the new version is
 * in place: it opens the app again, and where the system refuses that, it leaves a notification
 * that opens the app when tapped, so there is always a clear next step.
 *
 * The relaunch itself is a background activity start, which newer Android versions can refuse.
 * That is why the notification path exists rather than being a fallback nobody expects.
 */
class PackageReplacedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        UpdateInstallState.cleanPendingApk(context)
        val versionName = installedVersionName(context)
        // Which release is on the phone now. If a later release ever forgets to raise its own
        // version, the check finds this tag and says so instead of offering the same update in a
        // loop, which is the one failure that would look like the app updating itself forever.
        runCatching {
            if (versionName.isNotBlank()) {
                SecureStore(context).updateInstalledTag = "v$versionName"
            }
        }
        // Android 10+ silently drops background startActivity from a BroadcastReceiver without throwing.
        val opened = if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) {
            runCatching {
                context.startActivity(
                    Intent(context, MainActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                        )
                    }
                )
                true
            }.getOrDefault(false)
        } else {
            false
        }
        if (!opened) {
            val store = runCatching { SecureStore(context) }.getOrNull()
            val wantsIt = store?.updateOpenItself ?: true
            ArsdAlerts.notifyUpdateFinished(
                context = context,
                versionName = versionName,
                openItself = wantsIt && UpdateInstall.canOpenItselfWhenUpdateFinishes(context)
            )
        }
    }

    /** The version that is installed now, or an empty string when the system will not say. */
    internal fun installedVersionName(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }.getOrDefault("")
}
