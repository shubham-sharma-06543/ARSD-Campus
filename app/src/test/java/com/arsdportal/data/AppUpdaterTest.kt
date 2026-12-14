package com.arsdportal.data

import org.junit.Assert.assertEquals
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
}
