package com.arsdportal.data

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.arsdportal.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import okhttp3.Request
import org.jsoup.Jsoup
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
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
) {
    fun toJsonString(): String = JSONObject().apply {
        put("tagName", tagName)
        put("versionName", versionName)
        put("releaseTitle", releaseTitle)
        put("changelog", changelog)
        put("publishedDate", publishedDate)
        put("htmlUrl", htmlUrl)
        put("apkDownloadUrl", apkDownloadUrl)
        put("apkFileName", apkFileName)
        put("apkSizeBytes", apkSizeBytes)
        put("apkSha256", apkSha256 ?: "")
    }.toString()

    companion object {
        fun fromJsonString(raw: String): AppUpdateInfo? = runCatching {
            val o = JSONObject(raw)
            val tag = o.optString("tagName").trim().ifBlank { return null }
            val ver = o.optString("versionName").trim().ifBlank { return null }
            val url = o.optString("apkDownloadUrl").trim().ifBlank { return null }
            AppUpdateInfo(
                tagName = tag,
                versionName = ver,
                releaseTitle = o.optString("releaseTitle"),
                changelog = o.optString("changelog"),
                publishedDate = o.optString("publishedDate"),
                htmlUrl = o.optString("htmlUrl"),
                apkDownloadUrl = url,
                apkFileName = o.optString("apkFileName"),
                apkSizeBytes = o.optLong("apkSizeBytes", 0L),
                apkSha256 = o.optString("apkSha256").trim().ifBlank { null }
            )
        }.getOrNull()
    }
}

/** Typed updater failure carrying student-facing wording and recovery flags. */
class UpdateActionException(
    message: String,
    val manualInstall: Boolean = false,
    val discardApk: Boolean = false,
    val retryable: Boolean = false
) : Exception(message)

sealed interface UpdateCheckResult {
    data class Available(val info: AppUpdateInfo) : UpdateCheckResult
    data class UpToDate(val latestTag: String) : UpdateCheckResult
    data object NoReleaseYet : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult
}

sealed interface InstallLaunchResult {
    /**
     * The install was handed to Android. [silent] is true when no confirmation was requested,
     * which still leaves Android free to show one when this copy was not installed by the app.
     */
    data class Launched(val silent: Boolean) : InstallLaunchResult
    data object NeedsUnknownSourcesPermission : InstallLaunchResult
    data class Failed(val message: String) : InstallLaunchResult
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
    val installing: Boolean = false,
    val manualInstallNeeded: Boolean = false,
    val manualInstallReason: String? = null,
    /** What changed in the offered release, read for the prompt so it does not need a web page. */
    val availableNotes: List<String> = emptyList(),
    /** True while that read is in flight, so the prompt can wait instead of saying it failed. */
    val availableNotesPending: Boolean = false,
    val error: String? = null,
    /** The step the update is on, so the prompt can name it instead of showing only a bar. */
    val stage: UpdateStage = UpdateStage.Idle,
    /** Bytes per second while downloading, or 0 when it cannot be measured yet. */
    val speedBytesPerSecond: Long = 0L,
    /** Seconds left at the current speed, or -1 when it cannot be estimated. */
    val etaSeconds: Long = -1L,
    /** The step that stopped, so a failure says where it stopped as well as why. */
    val failedStep: String? = null,
    /** False when the offered release published no SHA-256 for its file. */
    val checksumPublished: Boolean = true,
    /** Bytes already on disk from a download that the app closing stopped, or 0. */
    val pausedBytes: Long = 0L,
    /** True when this phone lets the app install its own update without a confirmation. */
    val installsItself: Boolean = false,
    /** True when the student asked updates to wait for Wi-Fi rather than use mobile data. */
    val wifiOnly: Boolean = false,
    /** The one release the student asked not to be shown again, or an empty string. */
    val skippedTag: String = ""
)

/** Every step an update goes through. The prompt names the step it is on. */
enum class UpdateStage {
    Idle,
    Checking,
    Downloading,
    Verifying,
    ReadyToInstall,
    Installing,
    Failed
}

/** What the update prompt's main button should do, decided from the update state alone. */
enum class UpdatePrimaryAction {
    Downloading,
    Installing,
    Install,
    RetryDownload,
    OpenReleasePage,
    Update
}

/**
 * The sentence that explains why the prompt offers the release page instead of an install.
 * It is shown for as long as the flag is set, because a re-check of the same release clears any
 * error text and would otherwise leave a button with no reason beside it.
 */
fun manualInstallNotice(manualInstallNeeded: Boolean, reason: String?): String? =
    if (!manualInstallNeeded) null
    else reason?.takeIf { it.isNotBlank() } ?: MANUAL_INSTALL_FALLBACK_NOTICE

const val MANUAL_INSTALL_FALLBACK_NOTICE: String = UpdateCopy.INSTALL_CONFLICT

/**
 * Picks the main button for the update prompt. Kept separate from the screen so it can be tested
 * without a device. An error with no usable downloaded file always offers a fresh download: the
 * installer failure messages tell the student to try again, and Install over a file that cannot
 * be installed would repeat the same failure.
 */
fun primaryUpdateAction(
    downloading: Boolean,
    installing: Boolean,
    manualInstallNeeded: Boolean,
    apkReady: Boolean,
    hasError: Boolean
): UpdatePrimaryAction = when {
    downloading -> UpdatePrimaryAction.Downloading
    installing -> UpdatePrimaryAction.Installing
    // The phone's copy of the app came from somewhere else, so no download of this release can
    // install over it. Offer the release page, where a browser can install it once.
    manualInstallNeeded -> UpdatePrimaryAction.OpenReleasePage
    apkReady -> UpdatePrimaryAction.Install
    hasError -> UpdatePrimaryAction.RetryDownload
    else -> UpdatePrimaryAction.Update
}

/**
 * Checks GitHub Releases directly over HTTPS, supports resumable downloads with retries,
 * validates SHA-256 & APK signing certificates, and installs via PackageInstaller sessions.
 */
object AppUpdater {
    const val GITHUB_OWNER = "shubham-sharma-06543"
    const val GITHUB_REPO = "ARSD-Campus"
    const val REPO_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO"
    const val RELEASES_URL = "$REPO_URL/releases"
    const val LATEST_RELEASE_API = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 25_000
    private const val MAX_APK_BYTES = 120L * 1024L * 1024L

    /** How many redirects one download may follow before it gives up. */
    private const val MAX_REDIRECTS = 5

    /** One block of the file at a time, small enough to keep progress moving on a slow line. */
    private const val DOWNLOAD_BUFFER_BYTES = 32 * 1024

    private const val DOWNLOAD_CANCELLED = "Download cancelled."

    @Volatile private var cachedReleaseEtag: String? = null
    @Volatile private var cachedReleaseJson: String? = null

    suspend fun checkForUpdate(
        currentVersion: String = BuildConfig.VERSION_NAME,
        context: Context? = null
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        var lastError: String? = null
        for (attempt in 0..1) {
            try {
                val conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                    setRequestProperty("User-Agent", "ARSD-Campus/${BuildConfig.VERSION_NAME}")
                    val etag = storedReleaseEtag(context)
                    if (!etag.isNullOrBlank() && !storedReleaseJson(context).isNullOrBlank()) {
                        setRequestProperty("If-None-Match", etag)
                    }
                }
                try {
                    val code = conn.responseCode
                    if (code == 304) {
                        val cached = storedReleaseJson(context)
                        if (!cached.isNullOrBlank()) {
                            return@withContext evaluateReleaseJson(cached, currentVersion)
                        }
                    }
                    if (code == 404) return@withContext UpdateCheckResult.NoReleaseYet
                    if (code == 403 || code == 429) {
                        // Campus Wi-Fi shares one IP across students and can hit GitHub API limits;
                        // fall back to GitHub's non-API release redirect & asset list.
                        val webFallback = checkViaReleasesRedirect(currentVersion)
                        if (webFallback != null) return@withContext webFallback
                        return@withContext UpdateCheckResult.Failed(UpdateCopy.CHECK_FAILED)
                    }
                    if (code in 502..504 && attempt == 0) {
                        delay(500L)
                        continue
                    }
                    if (code !in 200..299) {
                        return@withContext UpdateCheckResult.Failed(UpdateCopy.CHECK_FAILED)
                    }
                    val raw = conn.inputStream.use { readBoundedText(it, MAX_JSON_BYTES) }
                        ?: return@withContext UpdateCheckResult.Failed(UpdateCopy.CHECK_FAILED)
                    if (!raw.trimStart().startsWith("{")) {
                        return@withContext UpdateCheckResult.Failed(UpdateCopy.CHECK_FAILED)
                    }
                    conn.getHeaderField("ETag")?.trim()?.takeIf { it.isNotBlank() }?.let { etag ->
                        rememberReleaseResponse(context, etag, raw)
                    }
                    return@withContext evaluateReleaseJson(raw, currentVersion)
                } finally {
                    conn.disconnect()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                lastError = UpdateCopy.CHECK_FAILED
                if (attempt == 0) delay(500L)
            }
        }
        checkViaReleasesRedirect(currentVersion)?.let { return@withContext it }
        UpdateCheckResult.Failed(lastError ?: UpdateCopy.CHECK_FAILED)
    }

    private fun evaluateReleaseJson(raw: String, currentVersion: String): UpdateCheckResult {
        val release = runCatching { JSONObject(raw) }.getOrNull()
            ?: return UpdateCheckResult.Failed(UpdateCopy.CHECK_FAILED)
        // A tag this cannot read has to say so. Reporting "up to date" here is exactly how a
        // release with an unexpected tag name would stop every future update in silence.
        var info = parseReleaseJson(raw)
            ?: return UpdateCheckResult.Failed(
                if (UpdateVersions.normalize(release.optString("tag_name")).isBlank()) {
                    UpdateCopy.UNREADABLE_RELEASE
                } else {
                    UpdateCopy.NO_FILE_YET
                }
            )
        if (info.apkSha256.isNullOrBlank()) {
            val shaUrl = findChecksumAssetUrl(raw)
            if (!shaUrl.isNullOrBlank()) {
                val fetchedSha = fetchSha256ForAsset(shaUrl, info.apkFileName)
                if (!fetchedSha.isNullOrBlank()) {
                    info = info.copy(apkSha256 = fetchedSha)
                }
            }
        }
        return if (compareVersions(info.versionName, currentVersion) > 0) {
            UpdateCheckResult.Available(info)
        } else {
            UpdateCheckResult.UpToDate(info.tagName)
        }
    }

    /**
     * Fallback when GitHub's REST API is rate-limited on shared campus Wi-Fi: reads the latest
     * release tag from `releases/latest` HTTP redirect and parses its expanded asset fragment.
     */
    internal fun checkViaReleasesRedirect(currentVersion: String): UpdateCheckResult? = runCatching {
        val conn = (URL("$RELEASES_URL/latest").openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            requestMethod = "GET"
            setRequestProperty("User-Agent", "ARSD-Campus/${BuildConfig.VERSION_NAME}")
        }
        val location = try {
            val code = conn.responseCode
            if (code !in 300..399) return@runCatching null
            conn.getHeaderField("Location")?.trim().orEmpty()
        } finally {
            conn.disconnect()
        }
        if (!location.contains("/releases/tag/")) return@runCatching null
        val tagName = location.substringAfterLast("/releases/tag/").substringBefore('?').trim('/')
        val versionName = normalizeVersionString(tagName)
        if (tagName.isBlank() || versionName.isBlank()) return@runCatching null
        if (compareVersions(versionName, currentVersion) <= 0) {
            return@runCatching UpdateCheckResult.UpToDate(tagName)
        }
        val expandedUrl = "$RELEASES_URL/expanded_assets/$tagName"
        val expandedHtml = fetchSmallText(expandedUrl) ?: return@runCatching null
        val info = parseExpandedAssetsHtml(tagName, versionName, expandedHtml) ?: return@runCatching null
        UpdateCheckResult.Available(info)
    }.getOrNull()

    internal fun parseExpandedAssetsHtml(
        tagName: String,
        versionName: String,
        html: String
    ): AppUpdateInfo? {
        val doc = Jsoup.parse(html, REPO_URL)
        val links = doc.select("a[href]").mapNotNull { el ->
            val href = el.attr("href").trim()
            val abs = when {
                href.startsWith("https://", ignoreCase = true) -> href
                href.startsWith("/") -> "https://github.com$href"
                else -> return@mapNotNull null
            }
            val fileName = abs.substringAfterLast('/').substringBefore('?')
            abs to fileName
        }
        val apkCandidates = links.filter { (_, name) -> name.endsWith(".apk", ignoreCase = true) }
        val chosen = apkCandidates.maxByOrNull { (_, name) ->
            when {
                name.contains("unsigned", ignoreCase = true) -> 0
                name.contains("debug", ignoreCase = true) -> 1
                name.contains("release", ignoreCase = true) -> 3
                else -> 2
            }
        } ?: return null
        val shaAssetUrl = links.firstOrNull { (_, name) -> name.equals("SHA256SUMS.txt", ignoreCase = true) }?.first
        val sha = if (!shaAssetUrl.isNullOrBlank()) fetchSha256ForAsset(shaAssetUrl, chosen.second) else null
        return AppUpdateInfo(
            tagName = tagName,
            versionName = versionName,
            releaseTitle = "ARSD Campus $tagName",
            // No release notes are read on this path, and making some up would put invented words
            // under "what changed". The app's own change list fills this in instead.
            changelog = "",
            publishedDate = "",
            htmlUrl = "$RELEASES_URL/tag/$tagName",
            apkDownloadUrl = chosen.first,
            apkFileName = chosen.second,
            apkSizeBytes = 0L,
            apkSha256 = sha
        )
    }

    private fun fetchSmallText(url: String): String? = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            requestMethod = "GET"
            setRequestProperty("User-Agent", "ARSD-Campus/${BuildConfig.VERSION_NAME}")
        }
        try {
            if (conn.responseCode !in 200..299) null
            else conn.inputStream.use { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    /**
     * Downloads the release APK into [cacheDir]/updates/ with HTTP Range resume support,
     * automatic transient retry, strict EOF/SHA-256 verification, and Android APK/signing check.
     */
    suspend fun downloadApk(
        context: Context,
        cacheDir: File,
        info: AppUpdateInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        cancelToken: UpdateCancelToken = UpdateCancelToken(),
        onStage: (UpdateStage) -> Unit = {}
    ): File = withContext(Dispatchers.IO) {
        val dir = File(cacheDir, "updates").apply { if (!exists()) mkdirs() }
        val safeName = downloadName(info)
        val finalFile = File(dir, safeName)
        val partFile = File(dir, "$safeName.part")
        val metaFile = File(dir, "$safeName.part.meta")

        // A download that cannot fit is stopped before it starts, with a number the student can
        // act on, instead of failing halfway with a vague storage error.
        // The file is kept here and then handed to the system installer, which keeps its own
        // copy while it works. A phone with room for only one copy used to download the whole
        // file and then fail at the install, so both copies are counted before anything starts.
        val neededBytes = if (info.apkSizeBytes > 0L) {
            info.apkSizeBytes * 2L + 8L * 1024L * 1024L
        } else {
            0L
        }
        if (neededBytes > 0L && dir.usableSpace in 1 until neededBytes) {
            throw UpdateActionException(
                UpdateCopy.needsSpaceForDownload(
                    formatSize(neededBytes),
                    formatSize(dir.usableSpace)
                )
            )
        }
        onStage(UpdateStage.Downloading)

        // Remove unrelated files from earlier releases while keeping this release's .part and .part.meta for resume.
        dir.listFiles()?.forEach { old ->
            if (old.isFile &&
                !old.name.equals(safeName, ignoreCase = true) &&
                !old.name.equals("$safeName.part", ignoreCase = true) &&
                !old.name.equals("$safeName.part.meta", ignoreCase = true)
            ) {
                old.delete()
            }
        }

        // Reuse already verified final APK if present and valid.
        if (finalFile.exists() && finalFile.length() > 0L) {
            onStage(UpdateStage.Verifying)
            val reusedOk = runCatching {
                verifyApkFile(context, finalFile, info)
                true
            }.getOrDefault(false)
            if (reusedOk) {
                onStage(UpdateStage.ReadyToInstall)
                return@withContext finalFile
            }
            finalFile.delete()
        }

        var lastError: Throwable? = null
        for (attempt in 0..2) {
            if (cancelToken.isCancelled) throw InterruptedException(DOWNLOAD_CANCELLED)
            try {
                downloadApkAttempt(info, partFile, metaFile, onProgress, cancelToken)
                onStage(UpdateStage.Verifying)
                verifyApkFile(context, partFile, info)
                if (finalFile.exists()) finalFile.delete()
                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }
                metaFile.delete()
                onStage(UpdateStage.ReadyToInstall)
                return@withContext finalFile
            } catch (e: CancellationException) {
                throw e
            } catch (e: InterruptedException) {
                // Stopped on purpose rather than failed. The part file and the record of which
                // file it came from stay on disk, so the next tap carries on from here instead of
                // pulling the whole update again over a slow campus connection.
                throw e
            } catch (e: UpdateActionException) {
                if (e.discardApk) {
                    partFile.delete()
                    metaFile.delete()
                }
                if (!e.retryable) throw e
                lastError = e
                if (attempt < 2 && !cancelToken.isCancelled) {
                    delay(retryDelayMillis(attempt))
                }
            } catch (e: SecurityException) {
                partFile.delete()
                metaFile.delete()
                throw e
            } catch (e: IllegalArgumentException) {
                partFile.delete()
                metaFile.delete()
                throw e
            } catch (t: Throwable) {
                lastError = t
                if (attempt < 2 && !cancelToken.isCancelled) {
                    delay(retryDelayMillis(attempt))
                }
            }
        }
        throw (lastError ?: IllegalStateException("Could not download update APK."))
    }

    /**
     * One attempt at the download. A half-downloaded file is kept together with the ETag of the
     * file it came from, so a resumed request can prove the release has not changed underneath it
     * and a changed file restarts from zero instead of being stitched together from two versions.
     */
    private fun downloadApkAttempt(
        info: AppUpdateInfo,
        partFile: File,
        metaFile: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        cancelToken: UpdateCancelToken
    ) {
        var existingBytes = resumeStart(
            existingBytes = if (partFile.exists()) partFile.length() else 0L,
            expectedTotalBytes = info.apkSizeBytes
        )
        if (existingBytes == 0L && partFile.exists()) {
            // A part file this big cannot belong to this release, so it is thrown away rather
            // than appended to.
            partFile.delete()
            metaFile.delete()
        }
        var storedEtag = readResumeEtag(metaFile)
        var currentUrl = info.apkDownloadUrl
        var redirects = 0

        fun fetchOnce(url: String): DownloadHop {
            if (cancelToken.isCancelled) throw InterruptedException(DOWNLOAD_CANCELLED)
            require(url.startsWith("https://", ignoreCase = true)) {
                "Blocked insecure download redirect."
            }
            // Read once here: the two are changed later by this same function, and a request
            // has to be built from the values as they are at the moment it is sent.
            val resumeFrom = existingBytes
            val resumeEtag = storedEtag.orEmpty()
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/octet-stream")
                .header("User-Agent", "ARSD-Campus/${BuildConfig.VERSION_NAME}")
                .apply {
                    if (resumeFrom > 0L) {
                        header("Range", "bytes=$resumeFrom-")
                        // If-Range makes the server send the whole file when it changed, which is
                        // exactly what a resumed download needs to stay correct.
                        if (resumeEtag.isNotBlank()) header("If-Range", resumeEtag)
                    }
                }
                .build()
            val call = UpdateHttp.client.newCall(request)
            cancelToken.attach(call)
            try {
                call.execute().use { response ->
                    val code = response.code
                    if (code in 300..399) {
                        val location = response.header("Location")?.trim().orEmpty()
                        if (location.isBlank()) {
                            throw UpdateActionException(UpdateCopy.DOWNLOAD_FAILED, retryable = true)
                        }
                        return DownloadHop.Redirect(URL(URL(url), location).toString())
                    }
                    if (code == 416 && existingBytes > 0L) {
                        // Range not satisfiable: either the file is complete or the part is stale.
                        if (info.apkSizeBytes > 0L && existingBytes == info.apkSizeBytes) {
                            onProgress(existingBytes, info.apkSizeBytes)
                            return DownloadHop.Done
                        }
                        partFile.delete()
                        metaFile.delete()
                        existingBytes = 0L
                        return DownloadHop.Restart
                    }
                    if (code == 429 || code == 503) {
                        // The server is asking for a moment, so the retry waits and comes back.
                        throw UpdateActionException(UpdateCopy.DOWNLOAD_BUSY, retryable = true)
                    }
                    if (code !in 200..299) {
                        throw UpdateActionException(UpdateCopy.DOWNLOAD_FAILED, retryable = true)
                    }
                    // A 200 answer to a ranged request means the file changed on the server, so
                    // the old part and its ETag are dropped and this attempt starts from zero.
                    if (code == 200 && existingBytes > 0L) {
                        partFile.delete()
                        metaFile.delete()
                        existingBytes = 0L
                        return DownloadHop.Restart
                    }
                    val body = response.body
                        ?: throw UpdateActionException(UpdateCopy.DOWNLOAD_FAILED, retryable = true)
                    val isResumed = code == 206 && existingBytes > 0L
                    val appendOffset = if (isResumed) existingBytes else 0L
                    val remainingLen = body.contentLength().takeIf { it > 0L }
                    val expectedTotal = when {
                        isResumed -> parseContentRangeTotal(response.header("Content-Range"))
                            ?: remainingLen?.plus(appendOffset)
                            ?: info.apkSizeBytes
                        remainingLen != null -> remainingLen
                        else -> info.apkSizeBytes
                    }
                    if (expectedTotal > MAX_APK_BYTES) {
                        throw UpdateActionException(UpdateCopy.DOWNLOAD_TOO_BIG)
                    }
                    response.header("ETag")?.trim()?.takeIf { it.isNotBlank() }?.let { etag ->
                        storedEtag = etag
                        writeResumeMeta(metaFile, etag)
                    }

                    var totalRead = appendOffset
                    onProgress(totalRead, expectedTotal)
                    val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                    try {
                        body.byteStream().use { input ->
                            FileOutputStream(partFile, isResumed).use { output ->
                                while (true) {
                                    if (cancelToken.isCancelled) {
                                        throw InterruptedException(DOWNLOAD_CANCELLED)
                                    }
                                    val read = input.read(buffer)
                                    if (read <= 0) break
                                    output.write(buffer, 0, read)
                                    totalRead += read
                                    if (totalRead > MAX_APK_BYTES) {
                                        throw IllegalStateException(UpdateCopy.DOWNLOAD_TOO_BIG)
                                    }
                                    onProgress(totalRead, expectedTotal)
                                }
                                output.flush()
                            }
                        }
                    } catch (e: IOException) {
                        // A stop closes the socket, which arrives here as a failed read. That is
                        // the stop the student asked for, not a download that went wrong.
                        if (cancelToken.isCancelled) throw InterruptedException(DOWNLOAD_CANCELLED)
                        throw e
                    }

                    if (expectedTotal > 0L && totalRead != expectedTotal) {
                        throw UpdateActionException(
                            UpdateCopy.stoppedAt(formatSize(totalRead), formatSize(expectedTotal)),
                            retryable = true
                        )
                    }
                    return DownloadHop.Done
                }
            } catch (e: IOException) {
                if (cancelToken.isCancelled) throw InterruptedException(DOWNLOAD_CANCELLED)
                throw e
            } finally {
                cancelToken.detach(call)
            }
        }

        while (true) {
            when (val hop = fetchOnce(currentUrl)) {
                DownloadHop.Done -> return
                DownloadHop.Restart -> Unit
                is DownloadHop.Redirect -> {
                    if (++redirects > MAX_REDIRECTS) {
                        throw UpdateActionException(UpdateCopy.DOWNLOAD_FAILED, retryable = true)
                    }
                    currentUrl = hop.url
                }
            }
        }
    }

    /** What one request of a download did, so the loop around it knows whether to go again. */
    private sealed interface DownloadHop {
        data object Done : DownloadHop
        data object Restart : DownloadHop
        data class Redirect(val url: String) : DownloadHop
    }

    /**
     * Where a download should carry on from. A part file larger than the file being downloaded,
     * or larger than this app should ever receive, cannot belong to this release: it is thrown
     * away instead of being appended to, which would produce a file that fails its check later.
     */
    internal fun resumeStart(
        existingBytes: Long,
        expectedTotalBytes: Long,
        maxBytes: Long = MAX_APK_BYTES
    ): Long {
        if (existingBytes <= 0L) return 0L
        if (existingBytes > maxBytes) return 0L
        if (expectedTotalBytes > 0L && existingBytes > expectedTotalBytes) return 0L
        return existingBytes
    }

    /**
     * How long to wait before trying the same download again: one second, then two, then four,
     * and never longer than eight. A server that said how long to wait is obeyed when the answer
     * is short enough to be worth waiting for.
     */
    internal fun retryDelayMillis(attempt: Int, retryAfterSeconds: Long? = null): Long {
        val asked = retryAfterSeconds?.takeIf { it in 1L..30L }?.times(1000L)
        if (asked != null) return asked
        return (1000L shl attempt.coerceIn(0, 3)).coerceAtMost(8_000L)
    }

    /** The ETag of the file a partial download came from, or null when there is none. */
    private fun readResumeEtag(metaFile: File): String? = runCatching {
        if (!metaFile.exists()) return@runCatching null
        metaFile.readText().trim().takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun writeResumeMeta(metaFile: File, etag: String) {
        runCatching { metaFile.writeText(etag) }
    }

    private fun verifyApkFile(context: Context, apkFile: File, info: AppUpdateInfo) {
        if (!apkFile.exists() || apkFile.length() < 4L) {
            throw UpdateActionException(UpdateCopy.DOWNLOAD_NOT_A_FILE, discardApk = true)
        }
        val header = ByteArray(4)
        val headerRead = apkFile.inputStream().use { it.read(header) }
        if (headerRead < 4 ||
            header[0] != 0x50.toByte() ||
            header[1] != 0x4B.toByte() ||
            header[2] != 0x03.toByte() ||
            header[3] != 0x04.toByte()
        ) {
            apkFile.delete()
            throw UpdateActionException(UpdateCopy.DOWNLOAD_NOT_A_FILE, discardApk = true)
        }

        val expectedSha = info.apkSha256?.trim()?.lowercase(Locale.US)
        if (!expectedSha.isNullOrBlank()) {
            val digest = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(32 * 1024)
            apkFile.inputStream().use { input ->
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    digest.update(buf, 0, n)
                }
            }
            val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
            if (actualSha != expectedSha) {
                apkFile.delete()
                throw UpdateActionException(UpdateCopy.DOWNLOAD_CHANGED, discardApk = true)
            }
        }

        // Verify Android package metadata & signing certificate compatibility when PackageManager parses the archive.
        val pm = context.packageManager
        val archiveInfo = readPackageArchiveInfo(pm, apkFile.absolutePath)
            ?: throw UpdateActionException(UpdateCopy.DOWNLOAD_NOT_A_FILE, discardApk = true)
        val pkgName = archiveInfo.packageName
        if (pkgName != "com.arsdportal" && pkgName != context.packageName) {
            apkFile.delete()
            throw UpdateActionException(UpdateCopy.DOWNLOAD_WRONG_APP, discardApk = true)
        }
        val expectedVer = normalizeVersionString(info.versionName)
        val archiveVerName = normalizeVersionString(archiveInfo.versionName.orEmpty())
        if (expectedSha.isNullOrBlank() && expectedVer.isNotBlank() && archiveVerName.isNotBlank() &&
            compareVersions(archiveVerName, expectedVer) < 0
        ) {
            apkFile.delete()
            throw UpdateActionException(UpdateCopy.DOWNLOAD_OLDER, discardApk = true)
        }

        val installedInfo = readInstalledPackageInfo(pm, context.packageName)
        if (installedInfo != null && pkgName == context.packageName) {
            val installedVer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                installedInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                installedInfo.versionCode.toLong()
            }
            val archiveVer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                archiveInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                archiveInfo.versionCode.toLong()
            }
            if (archiveVer < installedVer) {
                throw UpdateActionException(UpdateCopy.DOWNLOAD_OLDER, discardApk = true)
            }
            val installedCerts = extractSignerDigests(installedInfo)
            val archiveCerts = extractSignerDigests(archiveInfo)
            if (installedCerts.isNotEmpty() && (archiveCerts.isEmpty() || installedCerts != archiveCerts)) {
                throw UpdateActionException(UpdateCopy.INSTALL_CONFLICT, manualInstall = true)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun readPackageArchiveInfo(pm: PackageManager, path: String): PackageInfo? {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(path, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getPackageArchiveInfo(path, flags)
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun readInstalledPackageInfo(pm: PackageManager, pkg: String): PackageInfo? {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getPackageInfo(pkg, flags)
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun extractSignerDigests(info: PackageInfo): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            info.signatures
        } ?: return emptySet()
        return sigs.mapNotNull { sig ->
            runCatching {
                MessageDigest.getInstance("SHA-256")
                    .digest(sig.toByteArray())
                    .joinToString("") { "%02x".format(it) }
            }.getOrNull()
        }.toSet()
    }

    /**
     * Streams [apkFile] into a PackageInstaller session on Dispatchers.IO, abandoning
     * leaked sessions on error and distinguishing unknown-sources permission from errors.
     */
    suspend fun launchApkInstaller(context: Context, apkFile: File): InstallLaunchResult =
        withContext(Dispatchers.IO) {
            if (!apkFile.exists() || apkFile.length() <= 0L) {
                return@withContext InstallLaunchResult.Failed(UpdateCopy.FILE_GONE)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(settingsIntent)
                return@withContext InstallLaunchResult.NeedsUnknownSourcesPermission
            }

            UpdateInstallState.reset()
            val installer = context.packageManager.packageInstaller
            var session: PackageInstaller.Session? = null
            var sessionId = -1
            try {
                val archivePkg = readPackageArchiveInfo(context.packageManager, apkFile.absolutePath)?.packageName
                // Ask for a quiet install wherever this phone allows one. Android still shows its
                // own confirmation when this copy was not installed by the app, and that answer
                // arrives as STATUS_PENDING_USER_ACTION, so nothing here depends on guessing.
                val quiet = UpdateInstall.canAskForSilentInstall(context)
                sessionId = installer.createSession(
                    UpdateInstall.sessionParams(context, apkFile.length(), archivePkg)
                )
                val activeSession = installer.openSession(sessionId)
                session = activeSession
                apkFile.inputStream().use { input ->
                    activeSession.openWrite("arsd-campus.apk", 0, apkFile.length()).use { out ->
                        input.copyTo(out)
                        activeSession.fsync(out)
                    }
                }
                val callback = Intent(context, InstallResultReceiver::class.java)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
                val pending = PendingIntent.getBroadcast(context, sessionId, callback, flags)
                UpdateInstallState.reportPending()
                activeSession.commit(pending.intentSender)
                activeSession.close()
                session = null
                InstallLaunchResult.Launched(silent = quiet)
            } catch (e: CancellationException) {
                runCatching { session?.abandon() }
                if (sessionId != -1) runCatching { installer.abandonSession(sessionId) }
                throw e
            } catch (error: Exception) {
                runCatching { session?.abandon() }
                if (sessionId != -1) runCatching { installer.abandonSession(sessionId) }
                val msg = error.message?.takeIf { it.isNotBlank() } ?: UpdateCopy.INSTALL_FAILED
                UpdateInstallState.reportFailure(msg)
                InstallLaunchResult.Failed(msg)
            }
        }

    /**
     * Ten lines is the most the update dialog shows. A long release cannot push the install button
     * off the screen, and the full list is still in the app's own change list.
     */
    const val MAX_PLAIN_NOTES = 10

    /** The change list as it stood at one release tag. */
    fun changelogRawUrlForTag(tagName: String): String =
        "https://raw.githubusercontent.com/$GITHUB_OWNER/$GITHUB_REPO/" +
            tagName.trim().trim('/') + "/docs/CHANGELOG.md"

    /** The change list the app itself ships, readable without the GitHub API. */
    const val CHANGELOG_RAW_URL =
        "https://raw.githubusercontent.com/$GITHUB_OWNER/$GITHUB_REPO/main/docs/CHANGELOG.md"

    fun plainNotes(
        changelog: String,
        releaseTitle: String,
        limit: Int? = MAX_PLAIN_NOTES,
        maxLineLength: Int? = 200
    ): List<String> {
        val notes = changelog.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { it.replace(Regex("^#+\\s*"), "") }
            .map { it.replace(Regex("^[-*\u2022]\\s*"), "") }
            .map { it.replace(Regex("\\*\\*|__|`"), "") }
            .map { it.replace(Regex("\\[([^\\]]*)\\]\\([^)]*\\)")) { m -> m.groupValues[1] } }
            .map { it.replace(Regex("\\s+"), " ").trim() }
            // Emphasis that survived the stripping above, as in "**Full Changelog**: ..." where
            // the bullet rule eats one star and leaves another.
            .map { it.trim('*', '_', '`', '-', '\u2022', ' ') }
            .filter { it.length >= 8 }
            .filterNot { it.startsWith("changelog", ignoreCase = true) }
            // A line that is only a link says nothing a reader can use here, and the update
            // prompt used to show one as the whole change list.
            .filterNot { it.matches(Regex("^https?://\\S+$")) }
            .filterNot { it.startsWith("full changelog", ignoreCase = true) }
            .filterNot { it.startsWith("what's changed", ignoreCase = true) }
            .filterNot { it.matches(Regex("^v?\\d+\\.\\d+(\\.\\d+)?.*")) }
            // A prompt that scrolls has no reason to cut a sentence short.
            .map { line ->
                if (maxLineLength == null || line.length <= maxLineLength) line
                else line.take(maxLineLength - 3).trimEnd() + "..."
            }
            .toList()
        val shown = if (limit == null) notes else notes.take(limit)
        return shown.ifEmpty {
            listOf(releaseTitle.ifBlank { "A newer version of the app is ready to install." })
        }
    }

    /**
     * Reads the change list for one version from the copy the project publishes, so the update
     * prompt can show what changed instead of pointing at a web page. Returns nothing when the
     * file cannot be read; the caller then says so rather than showing a link.
     */
    suspend fun fetchNotesForVersion(
        versionName: String,
        limit: Int? = null,
        tagName: String = ""
    ): List<String> =
        withContext(Dispatchers.IO) {
            try {
                val url = if (tagName.isBlank()) CHANGELOG_RAW_URL else changelogRawUrlForTag(tagName)
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "ARSD-Campus/${BuildConfig.VERSION_NAME}")
                }
                try {
                    if (conn.responseCode !in 200..299) return@withContext emptyList()
                    val text = conn.inputStream.use { readBoundedText(it, MAX_JSON_BYTES) } ?: return@withContext emptyList()
                    val wanted = normalizeVersionString(versionName)
                    val body = ChangelogNotes.parse(text)
                        .firstOrNull { normalizeVersionString(it.first) == wanted }
                        ?.second
                        ?: return@withContext emptyList()
                    plainNotes(body, "", limit = limit, maxLineLength = null)
                } finally {
                    conn.disconnect()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                emptyList()
            }
        }

    private const val MAX_JSON_BYTES = 2 * 1024 * 1024

    private fun readBoundedText(stream: java.io.InputStream, maxBytes: Int): String? {
        val buf = ByteArray(8192)
        val out = java.io.ByteArrayOutputStream()
        while (true) {
            val n = stream.read(buf)
            if (n < 0) break
            if (out.size() + n > maxBytes) return null
            out.write(buf, 0, n)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    internal fun parseReleaseJson(jsonText: String): AppUpdateInfo? {
        val obj = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
        if (obj.optBoolean("draft", false)) return null
        val tagName = obj.optString("tag_name").trim().ifBlank { return null }
        val normalizedVer = normalizeVersionString(tagName)
        if (normalizedVer.isBlank()) return null

        val assets = obj.optJSONArray("assets") ?: return null
        var bestScore = -1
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
            val score = when {
                name.contains("unsigned", ignoreCase = true) -> 0
                name.contains("debug", ignoreCase = true) -> 1
                name.contains("release", ignoreCase = true) -> 3
                else -> 2
            }
            if (score > bestScore) {
                bestScore = score
                bestUrl = url
                bestName = name
                bestSize = a.optLong("size", 0L).coerceAtLeast(0L)
                val rawDigest = a.optString("digest", "").trim()
                bestSha256 = rawDigest
                    .takeIf { it.startsWith("sha256:", ignoreCase = true) }
                    ?.substringAfter(':')
                    ?.trim()
                    ?.takeIf { it.length == 64 }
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

    private fun findChecksumAssetUrl(jsonText: String): String? {
        val obj = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
        val assets = obj.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val a = assets.optJSONObject(i) ?: continue
            val name = a.optString("name").trim()
            val url = a.optString("browser_download_url").trim()
            if (name.equals("SHA256SUMS.txt", ignoreCase = true) &&
                url.startsWith("https://", ignoreCase = true)
            ) {
                return url
            }
        }
        return null
    }

    private fun fetchSha256ForAsset(url: String, apkFileName: String): String? = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            requestMethod = "GET"
            setRequestProperty("User-Agent", "ARSD-Campus/${BuildConfig.VERSION_NAME}")
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            val text = conn.inputStream.use { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText() }
            val parsed = text.lineSequence().mapNotNull { line ->
                val parts = line.trim().split(Regex("\\s+"))
                if (parts.size >= 2) {
                    val hash = parts[0].trim().lowercase(Locale.US)
                    val file = parts[1].trim().removePrefix("*")
                    if (hash.matches(Regex("[0-9a-f]{64}"))) hash to file else null
                } else null
            }.toList()
            parsed.firstOrNull { (_, file) ->
                file.equals(apkFileName, ignoreCase = true) ||
                    file.substringAfterLast('/').equals(apkFileName, ignoreCase = true)
            }?.first ?: parsed.singleOrNull { (_, file) ->
                file.endsWith(".apk", ignoreCase = true)
            }?.first
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    /**
     * Whether the student has asked not to be shown this exact release again. Skipping is per
     * release on purpose: a newer one is still offered, so skipping can never silence updates.
     */
    fun isSkipped(tagName: String, skippedTag: String): Boolean =
        tagName.isNotBlank() && tagName.equals(skippedTag.trim(), ignoreCase = true)

    internal fun compareVersions(remote: String, current: String): Int =
        UpdateVersions.compare(remote, current)

    internal fun normalizeVersionString(raw: String): String = UpdateVersions.normalize(raw)

    /**
     * The name a downloaded file is given. One function, so the download, the restart that
     * resumes it and the cleanup after it all look for the same file.
     */
    internal fun downloadName(info: AppUpdateInfo): String {
        val baseName = info.apkFileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "arsd-campus.apk" }
        val verTag = UpdateVersions.normalize(info.versionName)
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
        return if (verTag.isNotBlank() && !baseName.contains(verTag)) "v${verTag}_$baseName" else baseName
    }

    /** The half-downloaded file for [info], so a closed app can carry on where it stopped. */
    fun partFileFor(cacheDir: File, info: AppUpdateInfo): File =
        File(File(cacheDir, "updates"), downloadName(info) + ".part")

    /**
     * The last release answer is kept on disk as well as in memory. GitHub counts every check
     * against a limit shared by a whole campus network, and a cold start that cannot ask "has
     * this changed?" spends one of those for nothing.
     */
    private fun storedReleaseEtag(context: Context?): String? =
        context?.let { runCatching { SecureStore(it).updateReleaseEtag }.getOrNull() }
            ?.takeIf { it.isNotBlank() }
            ?: cachedReleaseEtag

    private fun storedReleaseJson(context: Context?): String? =
        context?.let { runCatching { SecureStore(it).updateReleaseJson }.getOrNull() }
            ?.takeIf { it.isNotBlank() }
            ?: cachedReleaseJson

    private fun rememberReleaseResponse(context: Context?, etag: String, json: String) {
        cachedReleaseEtag = etag
        cachedReleaseJson = json
        if (context == null) return
        runCatching {
            val store = SecureStore(context)
            store.updateReleaseEtag = etag
            store.updateReleaseJson = json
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

    /**
     * The total size from a Content-Range header such as "bytes 100-999/1000". A resumed download
     * reads this so the progress bar shows the whole file rather than the rest of it.
     */
    internal fun parseContentRangeTotal(header: String?): Long? {
        val raw = header?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val afterSlash = raw.substringAfterLast('/', missingDelimiterValue = "").trim()
        if (afterSlash.isEmpty() || afterSlash == "*") return null
        return afterSlash.toLongOrNull()?.takeIf { it > 0L }
    }

    /** A download speed a reader can use, or nothing when there is nothing to measure yet. */
    fun formatSpeed(bytesPerSecond: Long): String = when {
        bytesPerSecond <= 0L -> ""
        bytesPerSecond >= 1024L * 1024L ->
            String.format(Locale.US, "%.1f MB a second", bytesPerSecond / (1024.0 * 1024.0))
        bytesPerSecond >= 1024L -> "${bytesPerSecond / 1024L} KB a second"
        else -> "$bytesPerSecond bytes a second"
    }

    /** How much longer a download needs, or nothing when it cannot be estimated. */
    fun formatEta(seconds: Long): String = when {
        seconds <= 0L -> ""
        seconds < 5L -> "a few seconds left"
        seconds < 60L -> "about $seconds seconds left"
        seconds < 3600L -> "about ${seconds / 60L} minutes left"
        else -> "about ${seconds / 3600L} hours left"
    }

    /** What the prompt says it checks before installing, worded for what the release published. */
    fun checksumSentence(published: Boolean): String = if (published) {
        "The app checks the download against the published release file check before installing it, so a file that arrived broken or was changed on the way will not install."
    } else {
        "The app checks the download before installing it, so a file that arrived broken or was changed on the way will not install."
    }
}
