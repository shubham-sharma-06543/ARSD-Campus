package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * When the app may start an update download without saying what it costs.
 *
 * Thirteen megabytes on campus Wi-Fi is nothing and on a student's data pack is real money, so
 * the only case that needs no words is a connection that is not metered. Everything else names
 * the cost before the download starts.
 */
class UpdateNetworkTest {

    @Test
    fun onWifiNothingIsAsked() {
        assertEquals(
            DownloadNetworkGate.Allowed,
            downloadNetworkGate(metered = false, wifiOnly = false)
        )
        // Waiting for Wi-Fi only ever makes a difference on a metered connection.
        assertEquals(
            DownloadNetworkGate.Allowed,
            downloadNetworkGate(metered = false, wifiOnly = true)
        )
    }

    @Test
    fun onMobileDataTheCostIsNamedBeforeStarting() {
        assertEquals(
            DownloadNetworkGate.AskAboutData,
            downloadNetworkGate(metered = true, wifiOnly = false)
        )
    }

    @Test
    fun waitingForWifiOnlyWhenTheStudentAskedForIt() {
        assertEquals(
            DownloadNetworkGate.WaitingForWifi,
            downloadNetworkGate(metered = true, wifiOnly = true)
        )
    }

    @Test
    fun theWarningSaysHowMuchDataItWillUse() {
        assertTrue(UpdateCopy.meteredWarning("13.2 MB").contains("13.2 MB"))
        assertTrue(UpdateCopy.meteredWarning("13.2 MB").contains("mobile data"))
        // A release that published no size still says what the download uses.
        assertTrue(UpdateCopy.meteredWarning("").contains("mobile data"))
    }
}
