package com.arsdportal.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * What the connection the phone is on means for a download.
 *
 * A whole update is about thirteen megabytes. On campus Wi-Fi that is nothing; on a student's
 * mobile data it is a real cost that they should choose knowingly. The app does not decide for
 * them: it says what the download will use and lets them go ahead, and a switch in Settings lets
 * them say once that updates should wait for Wi-Fi instead.
 */
enum class DownloadNetworkGate {
    /** On Wi-Fi, or on a connection that costs nothing extra. Nothing to ask. */
    Allowed,

    /** On mobile data: say what it will use, and let the tap be the choice. */
    AskAboutData,

    /** On mobile data and the student asked updates to wait for Wi-Fi. */
    WaitingForWifi
}

/** The one rule, kept separate from the screen so it can be tested without a phone. */
fun downloadNetworkGate(metered: Boolean, wifiOnly: Boolean): DownloadNetworkGate = when {
    !metered -> DownloadNetworkGate.Allowed
    wifiOnly -> DownloadNetworkGate.WaitingForWifi
    else -> DownloadNetworkGate.AskAboutData
}

object UpdateNetwork {

    /**
     * True when the connection in use is one the student pays for by the megabyte. A phone with
     * no connection at all answers false: the check for an update has already said there is no
     * internet, and a download cannot start without one.
     */
    fun isMetered(context: Context): Boolean = runCatching {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val capabilities = manager?.activeNetwork?.let { manager.getNetworkCapabilities(it) }
        capabilities != null &&
            !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }.getOrDefault(false)
}
