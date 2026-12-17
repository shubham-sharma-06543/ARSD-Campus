package com.arsdportal.core

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest

/**
 * Refuses to run a release build that was not signed by this app's own key.
 *
 * It answers one question: is the certificate this copy was signed with the one the app was
 * published with? A copy repackaged and signed with somebody else's key answers no, and the app
 * says so in one line instead of running their code against this student's record.
 *
 * What it cannot do, said plainly: it cannot stop a rooted phone from patching the check itself.
 * It raises the cost of a repackaged APK; it is not a guarantee.
 */
object InstallIntegrity {

    /** The SHA-256 of the certificate every published build is signed with. */
    private const val EXPECTED_CERT_SHA256 =
        "9124e9d3d631f48b859a4d1ed78e1f2fb99770664c692183fcaa86fe19d6f0e5"

    /** True when this copy was signed with the app's own key. Debug builds are not checked. */
    fun signedByUs(context: Context, isDebug: Boolean): Boolean {
        if (isDebug) return true
        return runCatching {
            val manager = context.packageManager
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                manager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                    .signingInfo?.apkContentsSigners
            } else {
                @Suppress("DEPRECATION")
                manager.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures
            }.orEmpty()
            if (signatures.isEmpty()) return false
            val digest = MessageDigest.getInstance("SHA-256")
            signatures.any { signature ->
                digest.reset()
                digest.digest(signature.toByteArray()).joinToString("") { "%02x".format(it) } ==
                    EXPECTED_CERT_SHA256
            }
        }.getOrDefault(false)
    }

    /** The line a student sees when the copy is not ours. It does not pretend to be technical. */
    const val MESSAGE = "This copy of ARSD Campus was not installed from the app's own release. " +
        "Install the official copy from the app's updates page to keep using it."
}
