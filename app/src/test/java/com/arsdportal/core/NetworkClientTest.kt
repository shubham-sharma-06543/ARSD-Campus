package com.arsdportal.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkClientTest {

    @Test(expected = PortalUnavailableException::class)
    fun blocksCleartextHttpGetRequests() {
        val client = NetworkClient()
        client.get("http://arsdcollege.in/Internet/Student/Login.aspx")
    }

    @Test(expected = PortalUnavailableException::class)
    fun blocksCleartextHttpPostRequests() {
        val client = NetworkClient()
        client.postForm("http://arsdcollege.in/Internet/Student/Login.aspx", emptyList(), "https://arsdcollege.in")
    }

    @Test
    fun cookieRestoreDropsExpiredAndUntrustedHosts() {
        val client = NetworkClient()
        val future = System.currentTimeMillis() + 60_000L
        val past = System.currentTimeMillis() - 60_000L
        val raw = listOf(
            "ASP.NET_SessionId=abc123|arsdcollege.in|$future",
            "stale=old|arsdcollege.in|$past",
            "evil=hack|evil.example.com|$future"
        ).joinToString(";")
        client.restoreCookies(raw)
        assertTrue(client.hasSessionCookie())
        val exported = client.serializeCookies()
        assertTrue(exported.contains("ASP.NET_SessionId=abc123"))
        assertFalse(exported.contains("stale=old"))
        assertFalse(exported.contains("evil=hack"))
        assertEquals(1, exported.split(';').filter { it.isNotBlank() }.size)
    }
}
