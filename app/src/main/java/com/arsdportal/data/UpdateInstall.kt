package com.arsdportal.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings

/**
 * What this phone allows when the app installs its own update.
 *
 * Two separate questions, and they are answered separately on purpose:
 *
 *  - Can Android install it without the student tapping anything? That needs the permission
 *    `UPDATE_PACKAGES_WITHOUT_USER_ACTION`, a build new enough for this Android version, and the
 *    app being the one that installed itself last time. The last of those cannot be known in
 *    advance, so the app asks for no user action and still handles the confirmation if Android
 *    decides one is needed. Guessing either way would be wrong on somebody's phone.
 *  - Can the app come back by itself afterwards? That is a full-screen notification, which
 *    Android 14 and later grant only after the student allows it.
 */
object UpdateInstall {

    const val PERMISSION_UPDATE_WITHOUT_TAP =
        "android.permission.UPDATE_PACKAGES_WITHOUT_USER_ACTION"

    /**
     * True when every condition the app can check in advance is met. Android may still ask once
     * when this copy was installed from somewhere other than the app itself, so this is never
     * treated as a promise.
     */
    fun canAskForSilentInstall(context: Context): Boolean {
        val packageManager = context.packageManager
        val declared = runCatching {
            packageManager.getPackageInfo(
                context.packageName,
                PackageManager.GET_PERMISSIONS
            ).requestedPermissions?.contains(PERMISSION_UPDATE_WITHOUT_TAP) == true
        }.getOrDefault(false)
        if (!declared) return false
        val granted = runCatching {
            packageManager.checkPermission(PERMISSION_UPDATE_WITHOUT_TAP, context.packageName) ==
                PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        if (!granted) return false
        return UpdateVersions.silentInstallAllowed(
            deviceSdk = Build.VERSION.SDK_INT,
            targetSdk = context.applicationInfo.targetSdkVersion,
            holdsPermission = true
        )
    }

    /** True when the copy on this phone was installed by this app, which is what makes it quiet. */
    fun isInstallerOfRecord(context: Context): Boolean = runCatching {
        val packageManager = context.packageManager
        val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            packageManager.getInstallSourceInfo(context.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            packageManager.getInstallerPackageName(context.packageName)
        }
        installer == context.packageName
    }.getOrDefault(false)

    /**
     * The parameters for one install session. The only difference between a quiet install and an
     * ordinary one is whether the system is asked to require a tap.
     */
    fun sessionParams(
        context: Context,
        apkBytes: Long,
        archivePackageName: String?
    ): PackageInstaller.SessionParams =
        PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setSize(apkBytes)
            if (archivePackageName == context.packageName) {
                setAppPackageName(context.packageName)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(
                    if (canAskForSilentInstall(context)) {
                        PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED
                    } else {
                        PackageInstaller.SessionParams.USER_ACTION_REQUIRED
                    }
                )
            }
        }

    /** Whether the app may bring itself to the front after an update finishes. */
    fun canOpenItselfWhenUpdateFinishes(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        return runCatching {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE)
                as? android.app.NotificationManager
            manager?.canUseFullScreenIntent() == true
        }.getOrDefault(false)
    }

    /**
     * The screen where the student allows the app to open itself. The package in the data is not
     * optional: without it the settings activity cannot be found and the tap does nothing.
     */
    fun openItselfSettingsIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return null
        return Intent(
            Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** True when this Android version has a setting for opening the app by itself at all. */
    fun hasOpenItselfSetting(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
}
