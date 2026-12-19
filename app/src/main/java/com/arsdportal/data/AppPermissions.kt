package com.arsdportal.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Every permission this app declares, said in the student's terms.
 *
 * The list is grouped by why the permission exists rather than by how Android classifies it, and
 * each row says what it enables and what stops working without it. Nothing here says "required
 * for full functionality": a permission is either explained by what it lets the student do, or it
 * does not belong in the list.
 */
data class AppPermission(
    /** Stable key for the saved answer. Never shown. */
    val id: String,
    val title: String,
    /** What this lets the app do, in one sentence a student would use. */
    val enables: String,
    /** What stops working without it. Blank when nothing does. */
    val without: String,
    /** Why it exists, for grouping the screen. */
    val group: String,
    /** True when the student can be asked about it at all. */
    val askable: Boolean
)

enum class PermissionStatus { Granted, Missing, NotNeeded }

object AppPermissions {

    const val NOTIFICATIONS = "notifications"
    const val INSTALL_UPDATES = "install_updates"
    const val OPEN_AFTER_UPDATE = "open_after_update"
    const val BACKGROUND = "background"
    const val STORAGE = "storage"
    const val BIOMETRIC = "biometric"
    const val INTERNET = "internet"

    const val GROUP_UPDATES = "Updates"
    const val GROUP_RECORD = "Your record"
    const val GROUP_DEVICE = "This phone"

    /** In the order it is worth asking: what an update needs first. */
    val all: List<AppPermission> = listOf(
        AppPermission(
            id = NOTIFICATIONS,
            title = "Notifications",
            enables = "Lets the app tell you when an update is ready, when a class is short, and when your record changes.",
            without = "Without it nothing can be announced, so the app can only tell you things while you are looking at it.",
            group = GROUP_UPDATES,
            askable = true
        ),
        AppPermission(
            id = INSTALL_UPDATES,
            title = "Install updates from this app",
            enables = "Lets the app install the update it downloaded, instead of sending you to a browser to do it by hand.",
            without = "Without it every update ends by opening the download page in a browser.",
            group = GROUP_UPDATES,
            askable = true
        ),
        AppPermission(
            id = OPEN_AFTER_UPDATE,
            title = "Open the app when an update finishes",
            enables = "Lets the app open itself after an update, so it is there when you look instead of waiting to be found.",
            without = "Without it an update ends with a notification to tap.",
            group = GROUP_UPDATES,
            askable = true
        ),
        AppPermission(
            id = BACKGROUND,
            title = "Keep checking in the background",
            enables = "Lets the app check your attendance and marks while it is closed, so the numbers are ready when you open it.",
            without = "Without it the app only checks while it is open on your screen.",
            group = GROUP_RECORD,
            askable = true
        ),
        AppPermission(
            id = STORAGE,
            title = "Save files to your phone",
            enables = "Lets the app save a document or a PDF of your record into your Downloads.",
            without = "Without it those files can only be opened inside the app, not kept.",
            group = GROUP_DEVICE,
            askable = true
        ),
        AppPermission(
            id = BIOMETRIC,
            title = "Unlock with your fingerprint",
            enables = "Lets you open the app with the fingerprint or face this phone already uses.",
            without = "Without it the app can still be locked with a PIN you choose, or not locked at all.",
            group = GROUP_DEVICE,
            askable = false
        ),
        AppPermission(
            id = INTERNET,
            title = "Internet",
            enables = "Lets the app reach the college portal and check whether a new version exists.",
            without = "",
            group = GROUP_DEVICE,
            askable = false
        )
    )

    fun status(context: Context, id: String): PermissionStatus = when (id) {
        NOTIFICATIONS -> if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            PermissionStatus.Granted
        } else {
            granted(context, Manifest.permission.POST_NOTIFICATIONS)
        }
        INSTALL_UPDATES -> if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            PermissionStatus.Granted
        } else {
            if (runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)) {
                PermissionStatus.Granted
            } else {
                PermissionStatus.Missing
            }
        }
        OPEN_AFTER_UPDATE -> if (!UpdateInstall.hasOpenItselfSetting()) {
            PermissionStatus.NotNeeded
        } else if (UpdateInstall.canOpenItselfWhenUpdateFinishes(context)) {
            PermissionStatus.Granted
        } else {
            PermissionStatus.Missing
        }
        BACKGROUND -> if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            PermissionStatus.Granted
        } else {
            val power = context.getSystemService(PowerManager::class.java)
            if (power != null && runCatching { power.isIgnoringBatteryOptimizations(context.packageName) }
                    .getOrDefault(false)
            ) {
                PermissionStatus.Granted
            } else {
                PermissionStatus.Missing
            }
        }
        STORAGE -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // The app only asks for this on Android 9 and older, so on a newer phone there is
            // nothing to grant and saying "missing" would be a lie.
            PermissionStatus.NotNeeded
        } else {
            granted(context, Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
        BIOMETRIC, INTERNET -> PermissionStatus.Granted
        else -> PermissionStatus.NotNeeded
    }

    fun statusText(status: PermissionStatus): String = when (status) {
        PermissionStatus.Granted -> "On"
        PermissionStatus.Missing -> "Off"
        PermissionStatus.NotNeeded -> "Not needed on this phone"
    }

    private fun granted(context: Context, permission: String): PermissionStatus =
        if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
            PermissionStatus.Granted
        } else {
            PermissionStatus.Missing
        }

    /**
     * The screen that can change this one, or null when only Android's own dialog can. Every
     * intent carries the package, because without it the settings screen cannot be found and the
     * tap does nothing at all.
     */
    fun settingsIntent(context: Context, id: String): Intent? {
        val packageUri = Uri.parse("package:${context.packageName}")
        val intent = when (id) {
            NOTIFICATIONS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
            }
            INSTALL_UPDATES -> Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, packageUri)
            OPEN_AFTER_UPDATE -> UpdateInstall.openItselfSettingsIntent(context)
            BACKGROUND -> Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            STORAGE -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
            else -> null
        } ?: return null
        return intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
