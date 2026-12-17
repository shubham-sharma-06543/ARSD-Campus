package com.arsdportal.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.net.ssl.SSLHandshakeException

/**
 * Android 17 turns certificate transparency on by default for apps that target it, so a certificate
 * the phone will not accept is a state the app has to name instead of showing a general failure.
 *
 * These are the parts of that which can be checked without a phone: the verdict is told apart from
 * other TLS failures, it is said in a sentence a student can act on, and the exception in the
 * network security config covers exactly the sites the app reads its data from - read out of the
 * app's own sources, so a new host cannot be added without this test noticing.
 */
class CertificateTransparencyTest {

    private val transparencyMessage =
        "Certificate chain does not conform to required transparency policy: DOES_NOT_CONFORM"

    @Test
    fun aTransparencyVerdictIsToldApartFromEveryOtherTlsFailure() {
        val wrapped = SSLHandshakeException("Chain validation failed")
        wrapped.initCause(java.security.cert.CertificateException(transparencyMessage))
        assertTrue(isCertificateTransparencyFailure(wrapped))
        assertTrue(
            isCertificateTransparencyFailure(java.security.cert.CertificateException(transparencyMessage))
        )

        assertFalse(
            "an ordinary unknown-CA failure is not a transparency verdict",
            isCertificateTransparencyFailure(SSLHandshakeException("Trust anchor for certification path not found."))
        )
        assertFalse(isCertificateTransparencyFailure(java.io.IOException("Connection reset")))
        assertFalse(isCertificateTransparencyFailure(null))
    }

    @Test
    fun theFailureIsSaidAsNotReachedSecurelyWithARetry() {
        val plain = PlainLanguage.forFailure(CertificateProblemException("raw"))
        assertTrue(plain.contains("could not be reached securely", ignoreCase = true))
        assertTrue(plain.contains("Try again", ignoreCase = true))
        assertFalse(plain.contains(PlainLanguage.SOMETHING_WENT_WRONG))

        val transparency = PlainLanguage.forFailure(
            CertificateProblemException("raw", transparency = true)
        )
        assertTrue(transparency.contains("could not be reached securely", ignoreCase = true))
        assertTrue(transparency.contains("Try again", ignoreCase = true))
        assertTrue(transparency.contains("Android", ignoreCase = true))
    }

    @Test
    fun theExceptionCoversEverySiteTheAppReadsItsDataFrom() {
        val xml = configXml()
        val baseConfig = xml.substringAfter("<base-config").substringBefore("</base-config>")
        assertFalse(
            "certificate transparency is switched off for every host, not just the sites the app reads",
            baseConfig.contains("certificateTransparency")
        )
        assertTrue(
            "the system trust anchors the app relies on are gone",
            baseConfig.contains("<certificates src=\"system\" />")
        )
        assertTrue("plain HTTP is allowed again", baseConfig.contains("cleartextTrafficPermitted=\"false\""))

        val domainConfig = xml.substringAfter("<domain-config>").substringBefore("</domain-config>")
        assertTrue(
            "the per-domain exception is missing or is not the documented element",
            domainConfig.contains("certificateTransparency enabled=\"false\"")
        )
        assertTrue(
            "subdomains are not covered, so the portal, the photograph and exam.du.ac.in still go through CT",
            domainConfig.contains("includeSubdomains=\"true\"")
        )
        assertEquals(
            setOf("arsdcollege.in", "arsdcollege.ac.in", "du.ac.in", "uod.ac.in"),
            domainsInConfig()
        )

        val read = hostsTheAppReads()
        assertTrue("no hosts were found in the app's own sources", read.size >= 5)
        // The two the exam date sheet path reads, named so a silent rename shows up here.
        assertTrue("exam.du.ac.in is no longer read by the app", read.contains("exam.du.ac.in"))
        assertTrue("misc.exam.du.ac.in is no longer read by the app", read.contains("misc.exam.du.ac.in"))

        val sitesRead = read.filter { host -> covers(host) }
        listOf(
            "arsdcollege.in",
            "www.arsdcollege.in",
            "arsdcollege.ac.in",
            "exam.du.ac.in",
            "misc.exam.du.ac.in",
            "durslt.du.ac.in",
            "crl.du.ac.in",
            "slc.uod.ac.in"
        ).forEach { host ->
            assertTrue(
                "$host is read by the app but the certificate transparency exception does not cover it",
                sitesRead.contains(host)
            )
        }
        assertTrue("no site the app reads is covered at all", sitesRead.size >= 8)
    }

    @Test
    fun theUpdateChannelKeepsCertificateTransparency() {
        val updateHosts = hostsTheAppReads().filter { it.contains("github") }
        assertTrue("the app's own update hosts are gone; update this test", updateHosts.contains("api.github.com"))
        updateHosts.forEach { host ->
            assertFalse(
                "$host serves the app's own updates and must keep certificate transparency",
                covers(host)
            )
        }
    }

    private fun configXml(): String =
        File(repositoryRoot(), "app/src/main/res/xml/network_security_config.xml").readText()

    /** The domains the config switches certificate transparency off for. */
    private fun domainsInConfig(): Set<String> {
        val domainConfig = configXml().substringAfter("<domain-config>").substringBefore("</domain-config>")
        return Regex("""<domain[^>]*>([^<]+)</domain>""")
            .findAll(domainConfig)
            .map { it.groupValues[1].trim().lowercase() }
            .toSet()
    }

    private fun covers(host: String): Boolean {
        val h = host.lowercase().trimEnd('.')
        return domainsInConfig().any { h == it || h.endsWith(".$it") }
    }

    /** Every host the app's own code names an https address on. */
    private fun hostsTheAppReads(): Set<String> {
        val dir = File(repositoryRoot(), "app/src/main/java")
        val pattern = Regex("""https://([A-Za-z0-9._-]+)""")
        return dir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file -> pattern.findAll(file.readText()).map { it.groupValues[1].lowercase() } }
            .filter { it.contains('.') }
            .toSet()
    }

    private fun repositoryRoot(): File {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        var steps = 0
        while (dir != null && steps < 6) {
            if (File(dir, "settings.gradle.kts").isFile) return dir
            dir = dir.parentFile
            steps++
        }
        throw AssertionError("no settings.gradle.kts above ${System.getProperty("user.dir")}")
    }
}
