package com.arsdportal.data

import com.arsdportal.core.NetworkClient
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The app speaks TLS and nothing else. These tests hold the two places that would have to change
 * for a plain request to come back: the platform rule the app ships, and the client that makes
 * the requests.
 */
class PublicFallbackTest {

    private fun source(path: String): File {
        val candidates = listOf(
            File(path),
            File("../app/$path"),
            File("app/$path")
        )
        return candidates.firstOrNull { it.exists() } ?: candidates.first()
    }

    @Test
    fun theShippedNetworkRuleForbidsCleartextEverywhere() {
        val file = source("src/main/res/xml/network_security_config.xml")
        assertTrue("the network rule is missing at ${file.absolutePath}", file.exists())
        val text = file.readText()
        assertTrue(
            "cleartext must be refused for every host",
            text.contains("cleartextTrafficPermitted=\"false\"")
        )
        assertFalse(
            "no host may be given a cleartext exception",
            text.contains("cleartextTrafficPermitted=\"true\"")
        )
    }

    @Test
    fun theClientHasNoWayToMakeAPlainRequest() {
        val plain = NetworkClient::class.java.methods.filter { method ->
            method.name.contains("Plain", ignoreCase = true) ||
                method.name.contains("Insecure", ignoreCase = true)
        }
        assertTrue("a plain-HTTP request method is back: $plain", plain.isEmpty())
    }
}
