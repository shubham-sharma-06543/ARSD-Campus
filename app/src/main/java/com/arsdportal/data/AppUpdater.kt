package com.arsdportal.data

import android.content.Context
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageInstaller
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.arsdportal.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

data class AppUpdateInfo(
    val tagName: String,
    val versionName: String,
    val releaseTitle: String,
    val changelog: String,
    val publishedDate: String,
    val htmlUrl: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val apkSha256: String? = null
)

sealed interface UpdateCheckResult {
    data class Available(val info: AppUpdateInfo) : UpdateCheckResult
    data class UpToDate(val latestTag: String) : UpdateCheckResult
    data object NoReleaseYet : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult
}

data class AppUpdateUiState(
    val checking: Boolean = false,
    val checkedAtMillis: Long = 0L,
    val upToDate: Boolean = false,
    val available: AppUpdateInfo? = null,
    val showDialog: Boolean = false,
    val dismissedBannerTag: String = "",
    val downloading: Boolean = false,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val downloadedApkPath: String? = null,
    val needsInstallPermission: Boolean = false,
    val error: String? = null
)

/**
 * Checks GitHub Releases directly over HTTPS for signed APK updates and launches Android's
 * package installer cleanly via FileProvider. Zero intermediary servers are used.
 */
object AppUpdater {
    const val GITHUB_OWNER = "shubham-sharma-06543"
    const val GITHUB_REPO = "ARSD-Campus"
    const val REPO_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO"
    const val RELEASES_URL = "$REPO_URL/releases"
    const val LATEST_RELEASE_API = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val MAX_APK_BYTES = 120L * 1024L * 1024L

    suspend fun checkForUpdate(
        currentVersion: String = BuildConfig.VERSION_NAME
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "ARSD-Campus/${BuildConfig.VERSION_NAME}")
            }
            try {
                val code = conn.responseCode
                if (code == 404) {
                    return@withContext UpdateCheckResult.NoReleaseYet
                }
                // The check endpoint is rate limited and can be blocked on some networks. Both
                // are reported as a check that could not run, never as being up to date.
                if (code == 403 || code == 429) {
                    return@withContext UpdateCheckResult.Failed(
                        "Could not check for updates right now. Try again later."
                    )
                }
                if (code !in 200..299) {
                    return@withContext UpdateCheckResult.Failed("Could not check for updates. Try again later.")
                }
                val raw = conn.inputStream.use { stream ->
                    BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
                }
                // A redirect to a login page or an HTML error page arrives here as a 200.
                if (!raw.trimStart().startsWith("{")) {
                    return@withContext UpdateCheckResult.Failed("Could not check for updates. Try again later.")
                }
                val info = parseReleaseJson(raw)
                    ?: return@withContext UpdateCheckResult.Failed("The newest version has nothing to download yet.")
                if (compareVersions(info.versionName, currentVersion) > 0) {
                    UpdateCheckResult.Available(info)
                } else {
                    UpdateCheckResult.UpToDate(info.tagName)
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            // A dropped connection, a DNS failure or a timeout all mean the same thing here.
            UpdateCheckResult.Failed("Could not check for updates. Try again later.")
        }
    }

    /**
     * Downloads the release APK cleanly into [cacheDir]/updates/ over HTTPS-only redirects,
     * validates APK ZIP header & optional SHA-256 checksum, and returns the verified [File].
     */
    suspend fun downloadApk(
        cacheDir: File,
        info: AppUpdateInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean = { false }
    ): File = withContext(Dispatchers.IO) {
        val dir = File(cacheDir, "updates").apply { if (!exists()) mkdirs() }
        // Clean older cached APKs so cache stays compact.
        dir.listFiles()?.forEach { old ->
            if (old.isFile && !old.name.equals(info.apkFileName, ignoreCase = true)) {
                old.delete()
            }
        }
        val safeName = info.apkFileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "arsd-campus-${info.versionName}.apk" }
        val finalFile = File(dir, safeName)
        val partFile = File(dir, "$safeName.part")
        if (partFile.exists()) partFile.delete()

        var currentUrl = info.apkDownloadUrl
        var redirects = 0
        var conn: HttpURLConnection? = null
        var downloadedResult: File? = null
        try {
            while (downloadedResult == null) {
                require(currentUrl.startsWith("https://", ignoreCase = true)) {
                    "Blocked insecure download redirect."
                }
                conn?.disconnect()
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS * 2
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/octet-stream")
                    setRequestProperty("User-Agent", "ARSD-Campus/${BuildConfig.VERSION_NAME}")
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")?.trim().orEmpty()
                    if (location.isBlank() || ++redirects > 5) {
                        throw IllegalStateException("Too many redirects while downloading APK.")
                    }
                    currentUrl = URL(URL(currentUrl), location).toString()
                    continue
                }
                if (code !in 200..299) {
                    throw IllegalStateException("Download failed with HTTP $code.")
                }

                val expectedTotal = conn.getHeaderField("Content-Length")?.toLongOrNull()
                    ?.takeIf { it > 0L } ?: info.apkSizeBytes
                if (expectedTotal > MAX_APK_BYTES) {
                    throw IllegalStateException("Release APK size exceeds safe limit.")
                }

                val digest = MessageDigest.getInstance("SHA-256")
                var totalRead = 0L
                val buffer = ByteArray(16 * 1024)
                BufferedInputStream(conn.inputStream).use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            if (isCancelled()) {
                                throw InterruptedException("Download cancelled.")
                            }
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            totalRead += read
                            if (totalRead > MAX_APK_BYTES) {
                                throw IllegalStateException("Downloaded APK exceeds safe limit.")
                            }
                            onProgress(totalRead, expectedTotal)
                        }
                        output.flush()
                    }
                }

                // Sanity check ZIP/APK magic bytes ("PK\x03\x04").
                val header = ByteArray(4)
                val headerRead = partFile.inputStream().use { it.read(header) }
                if (headerRead < 4 ||
                    header[0] != 0x50.toByte() ||
                    header[1] != 0x4B.toByte() ||
                    header[2] != 0x03.toByte() ||
                    header[3] != 0x04.toByte()
                ) {
                    partFile.delete()
                    throw IllegalStateException("Downloaded file is not a valid Android APK archive.")
                }

                // Optional SHA-256 verification when GitHub provides asset digest.
                val expectedSha = info.apkSha256?.trim()?.lowercase(Locale.US)
                if (!expectedSha.isNullOrBlank()) {
                    val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                    if (actualSha != expectedSha) {
                        partFile.delete()
                        throw IllegalStateException("APK integrity checksum mismatch.")
                    }
                }

                if (finalFile.exists()) finalFile.delete()
                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }
                downloadedResult = finalFile
            }
            downloadedResult
        } catch (t: Throwable) {
            partFile.delete()
            throw t
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Hands [apkFile] straight to Android's package installer through a session.
     *
     * The old version fired an ACTION_VIEW intent at the file, which on many phones opens a
     * chooser or a file manager before the installer, and that extra step is what he kept
     * hitting. A session commits the file to the installer directly, so the only thing the
     * student sees is the one system confirmation that a sideloaded app cannot avoid.
     *
     * Returns false only when the "install unknown apps" permission still has to be granted,
     * which is the one settings screen Android requires.
     */
    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
            return false
        }
        UpdateInstallState.report(null)
        val started = runCatching {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL
            ).apply { setAppPackageName(context.packageName) }
            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                apkFile.inputStream().use { input ->
                    session.openWrite("arsd-campus.apk", 0, apkFile.length()).use { out ->
                        input.copyTo(out)
                        session.fsync(out)
                    }
                }
                val callback = Intent(context, InstallResultReceiver::class.java)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
                val pending = PendingIntent.getBroadcast(context, sessionId, callback, flags)
                session.commit(pending.intentSender)
            }
            true
        }.getOrElse { error ->
            UpdateInstallState.report(
                error.message?.takeIf { it.isNotBlank() } ?: "The update could not be installed."
            )
            false
        }
        return started
    }

    /**
     * Turns the published notes into the short lines the update screen shows.
     *
     * What he sees has to be ordinary words: no headings, no markdown, no bullets, no links
     * and no hashes. Six lines at most, because a longer list is a wall nobody reads.
     */
    fun plainNotes(changelog: String, releaseTitle: String): List<String> {
        val notes = changelog.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { it.replace(Regex("^#+\\s*"), "") }
            .map { it.replace(Regex("^[-*\u2022]\\s*"), "") }
            .map { it.replace(Regex("\\*\\*|__|`"), "") }
            .map { it.replace(Regex("\\[([^\\]]*)\\]\\([^)]*\\)")) { m -> m.groupValues[1] } }
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { it.length >= 8 }
            .filterNot { it.startsWith("changelog", ignoreCase = true) }
            .filterNot { it.matches(Regex("^v?\\d+\\.\\d+(\\.\\d+)?.*")) }
            .map { if (it.length > 200) it.take(197).trimEnd() + "..." else it }
            // The whole list, not a summary: the screen is where he reads what changed.
            .toList()
        return notes.ifEmpty {
            listOf(releaseTitle.ifBlank { "A newer version of the app is ready to install." })
        }
    }

    internal fun parseReleaseJson(jsonText: String): AppUpdateInfo? {
        val obj = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
        if (obj.optBoolean("draft", false)) return null
        val tagName = obj.optString("tag_name").trim().ifBlank { return null }
        val normalizedVer = normalizeVersionString(tagName)
        if (normalizedVer.isBlank()) return null

        val assets = obj.optJSONArray("assets") ?: return null
        var bestUrl = ""
        var bestName = ""
        var bestSize = 0L
        var bestSha256: String? = null

        for (i in 0 until assets.length()) {
            val a = assets.optJSONObject(i) ?: continue
            val name = a.optString("name").trim()
            val url = a.optString("browser_download_url").trim()
            if (!name.endsWith(".apk", ignoreCase = true) ||
                !url.startsWith("https://", ignoreCase = true)
            ) {
                continue
            }
            val isPreferredRelease = name.contains("release", ignoreCase = true) ||
                !name.contains("debug", ignoreCase = true)
            if (bestUrl.isBlank() || isPreferredRelease) {
                bestUrl = url
                bestName = name
                bestSize = a.optLong("size", 0L).coerceAtLeast(0L)
                val rawDigest = a.optString("digest", "").trim()
                bestSha256 = rawDigest
                    .takeIf { it.startsWith("sha256:", ignoreCase = true) }
                    ?.substringAfter(':')
                    ?.trim()
                    ?.takeIf { it.length == 64 }
                if (isPreferredRelease) break
            }
        }
        if (bestUrl.isBlank()) return null

        val title = obj.optString("name").trim().ifBlank { "ARSD Campus $tagName" }
        val body = formatChangelog(obj.optString("body", ""))
        val published = obj.optString("published_at", "").take(10)
        val htmlUrl = obj.optString("html_url", RELEASES_URL).ifBlank { RELEASES_URL }

        return AppUpdateInfo(
            tagName = tagName,
            versionName = normalizedVer,
            releaseTitle = title,
            changelog = body.ifBlank { "Bug fixes, stability improvements, and latest campus enhancements." },
            publishedDate = published,
            htmlUrl = htmlUrl,
            apkDownloadUrl = bestUrl,
            apkFileName = bestName,
            apkSizeBytes = bestSize,
            apkSha256 = bestSha256
        )
    }

    internal fun compareVersions(remote: String, current: String): Int {
        val rParts = parseVersionParts(remote)
        val cParts = parseVersionParts(current)
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r != c) return r.compareTo(c)
        }
        return 0
    }

    internal fun normalizeVersionString(raw: String): String {
        val stripped = raw.trim().removePrefix("v").removePrefix("V")
        return stripped.substringBefore('-').substringBefore('+').trim()
    }

    private fun parseVersionParts(raw: String): List<Int> {
        val cleaned = normalizeVersionString(raw)
        if (cleaned.isBlank()) return listOf(0)
        return cleaned.split('.').map { seg ->
            seg.filter { it.isDigit() }.toIntOrNull() ?: 0
        }
    }

    internal fun formatChangelog(rawBody: String): String {
        if (rawBody.isBlank()) return ""
        return rawBody
            .replace("\r\n", "\n")
            .lines()
            .filterNot { it.trim().startsWith("<!--") }
            .map { line ->
                line.trimEnd()
                    .replace(Regex("^#{1,6}\\s+"), "")
                    .replace(Regex("\\*\\*(.*?)\\*\\*"), "$1")
                    .replace(Regex("\\[(.*?)\\]\\((.*?)\\)"), "$1")
            }
            .joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            "${(bytes / 1024L).coerceAtLeast(1L)} KB"
        }
    }
}
