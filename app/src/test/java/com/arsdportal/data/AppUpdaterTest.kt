package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun versionComparisonHandlesSemanticAndShortTags() {
        assertTrue(AppUpdater.compareVersions("v1.0.1", "1.0") > 0)
        assertTrue(AppUpdater.compareVersions("v1.1", "1.0") > 0)
        assertTrue(AppUpdater.compareVersions("2.0", "1.9.9") > 0)
        assertEquals(0, AppUpdater.compareVersions("v1.0", "1.0.0"))
        assertEquals(0, AppUpdater.compareVersions("V1.0", "1.0"))
        assertTrue(AppUpdater.compareVersions("1.0", "1.1") < 0)
    }

    @Test
    fun parsesLatestReleaseJsonAndSelectsReleaseApk() {
        val sampleJson = """
            {
              "tag_name": "v1.1",
              "name": "ARSD Campus v1.1 — Faster Sync",
              "draft": false,
              "published_at": "2026-12-20T10:15:00Z",
              "html_url": "https://github.com/shubham-sharma-06543/ARSD-Campus/releases/tag/v1.1",
              "body": "## What's New\n- **Auto Timetable** improved\n- Faster [notices](https://example.com) sync",
              "assets": [
                {
                  "name": "SHA256SUMS.txt",
                  "size": 128,
                  "browser_download_url": "https://github.com/shubham-sharma-06543/ARSD-Campus/releases/download/v1.1/SHA256SUMS.txt"
                },
                {
                  "name": "ARSD-Campus-v1.1-release.apk",
                  "size": 9102400,
                  "digest": "sha256:0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
                  "browser_download_url": "https://github.com/shubham-sharma-06543/ARSD-Campus/releases/download/v1.1/ARSD-Campus-v1.1-release.apk"
                }
              ]
            }
        """.trimIndent()

        val info = AppUpdater.parseReleaseJson(sampleJson)
        assertNotNull(info)
        requireNotNull(info)
        assertEquals("v1.1", info.tagName)
        assertEquals("1.1", info.versionName)
        assertEquals("ARSD-Campus-v1.1-release.apk", info.apkFileName)
        assertEquals(9102400L, info.apkSizeBytes)
        assertEquals("2026-12-20", info.publishedDate)
        assertEquals(
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
            info.apkSha256
        )
        assertTrue(info.changelog.contains("What's New"))
        assertTrue(info.changelog.contains("Auto Timetable improved"))
        assertTrue(info.changelog.contains("Faster notices sync"))
    }

    @Test
    fun rejectsDraftOrNonHttpsApkAssets() {
        val nonHttps = """
            {
              "tag_name": "v1.2",
              "draft": false,
              "assets": [
                {
                  "name": "app-release.apk",
                  "size": 1000,
                  "browser_download_url": "http://example.com/app-release.apk"
                }
              ]
            }
        """.trimIndent()
        assertNull(AppUpdater.parseReleaseJson(nonHttps))

        val draftRelease = """
            {
              "tag_name": "v1.2",
              "draft": true,
              "assets": [
                {
                  "name": "app-release.apk",
                  "size": 1000,
                  "browser_download_url": "https://github.com/example/app-release.apk"
                }
              ]
            }
        """.trimIndent()
        assertNull(AppUpdater.parseReleaseJson(draftRelease))
    }

    @Test
    fun prefersSignedReleaseApkOverUnsignedAndDebugAndSerializesCleanly() {
        val multiAssetJson = """
            {
              "tag_name": "v2.4.0",
              "name": "ARSD Campus v2.4.0",
              "draft": false,
              "published_at": "2026-12-14T08:00:00Z",
              "html_url": "https://github.com/shubham-sharma-06543/ARSD-Campus/releases/tag/v2.4.0",
              "body": "## Highlights\n- Faster updates",
              "assets": [
                {
                  "name": "ARSD-Campus-v2.4.0-debug.apk",
                  "size": 8000000,
                  "browser_download_url": "https://github.com/shubham-sharma-06543/ARSD-Campus/releases/download/v2.4.0/ARSD-Campus-v2.4.0-debug.apk"
                },
                {
                  "name": "ARSD-Campus-v2.4.0-release-unsigned.apk",
                  "size": 8100000,
                  "browser_download_url": "https://github.com/shubham-sharma-06543/ARSD-Campus/releases/download/v2.4.0/ARSD-Campus-v2.4.0-release-unsigned.apk"
                },
                {
                  "name": "ARSD-Campus-v2.4.0-release.apk",
                  "size": 8200000,
                  "digest": "sha256:abcdef0123456789abcdef0123456789abcdef0123456789abcdef01234567",
                  "browser_download_url": "https://github.com/shubham-sharma-06543/ARSD-Campus/releases/download/v2.4.0/ARSD-Campus-v2.4.0-release.apk"
                }
              ]
            }
        """.trimIndent()
        val parsed = AppUpdater.parseReleaseJson(multiAssetJson)
        assertNotNull(parsed)
        requireNotNull(parsed)
        assertEquals("ARSD-Campus-v2.4.0-release.apk", parsed.apkFileName)

        val roundTrip = AppUpdateInfo.fromJsonString(parsed.toJsonString())
        assertEquals(parsed, roundTrip)
    }

    @Test
    fun readsTheTotalSizeFromAContentRangeHeader() {
        assertEquals(9177519L, AppUpdater.parseContentRangeTotal("bytes 100-9177518/9177519"))
        assertEquals(500L, AppUpdater.parseContentRangeTotal("bytes 0-99/500"))
        assertNull(AppUpdater.parseContentRangeTotal("bytes 0-99/*"))
        assertNull(AppUpdater.parseContentRangeTotal(null))
        assertNull(AppUpdater.parseContentRangeTotal(""))
        assertNull(AppUpdater.parseContentRangeTotal("nonsense"))
    }

    @Test
    fun formatsSpeedAndTimeLeftForAReader() {
        assertEquals("", AppUpdater.formatSpeed(0))
        assertEquals("2 KB a second", AppUpdater.formatSpeed(2048))
        assertEquals("1.5 MB a second", AppUpdater.formatSpeed(1572864))
        assertEquals("", AppUpdater.formatEta(0))
        assertEquals("a few seconds left", AppUpdater.formatEta(3))
        assertEquals("about 12 seconds left", AppUpdater.formatEta(12))
        assertEquals("about 3 minutes left", AppUpdater.formatEta(180))
    }

    @Test
    fun theCheckingSentenceSaysWhatHappensAndNoTechnicalWord() {
        val published = AppUpdater.checksumSentence(true)
        val unpublished = AppUpdater.checksumSentence(false)
        assertTrue(published.contains("checks the download"))
        assertTrue(unpublished.contains("checks the download"))
        listOf("SHA", "checksum", "certificate", "signature").forEach { word ->
            assertTrue("published text mentions $word", !published.contains(word, ignoreCase = true))
            assertTrue("unpublished text mentions $word", !unpublished.contains(word, ignoreCase = true))
        }
    }

    @Test
    fun expandedAssetsFallbackPrefersReleaseApkAndBuildsUrls() {
        val html = """
            <div>
              <a href="/shubham-sharma-06543/ARSD-Campus/releases/download/v2.5.36/app-debug.apk">debug</a>
              <a href="/shubham-sharma-06543/ARSD-Campus/releases/download/v2.5.36/ARSD-Campus-v2.5.36-release.apk">release</a>
            </div>
        """.trimIndent()
        val info = AppUpdater.parseExpandedAssetsHtml("v2.5.36", "2.5.36", html)
        assertNotNull(info)
        assertEquals("ARSD-Campus-v2.5.36-release.apk", info!!.apkFileName)
        assertEquals(
            "https://github.com/shubham-sharma-06543/ARSD-Campus/releases/download/v2.5.36/ARSD-Campus-v2.5.36-release.apk",
            info.apkDownloadUrl
        )
        assertEquals("https://github.com/shubham-sharma-06543/ARSD-Campus/releases/tag/v2.5.36", info.htmlUrl)
    }

    @Test
    fun updateActionExceptionCarriesRecoveryFlagsAndPreservesVersionCompare() {
        val err = UpdateActionException(
            message = "This update has a different signature.",
            manualInstall = true,
            discardApk = true,
            retryable = false
        )
        assertEquals("This update has a different signature.", err.message)
        assertTrue(err.manualInstall)
        assertTrue(err.discardApk)
        assertFalse(err.retryable)

        assertTrue(AppUpdater.compareVersions("4.1.0", "4.0.0") > 0)
        assertEquals(0, AppUpdater.compareVersions("4.1.0", "4.1.0"))
        assertTrue(AppUpdater.compareVersions("4.0.9", "4.1.0") < 0)
    }
}
