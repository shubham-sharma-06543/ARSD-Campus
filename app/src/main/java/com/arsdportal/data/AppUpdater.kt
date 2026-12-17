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

sealed interface UpdateCheckResult {
    data class Available(val info: AppUpdateInfo) : UpdateCheckResult
    data class UpToDate(val latestTag: String) : UpdateCheckResult
    data object NoReleaseYet : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult

    /** GitHub refused because this address has asked too often. Not a fault of the phone. */
    data object RateLimited : UpdateCheckResult
}

sealed interface InstallLaunchResult {
    data object Launched : InstallLaunchResult
    data object NeedsUnknownSourcesPermission : InstallLaunchResult
    data class Failed(val message: String) : InstallLaunchResult
}

/**
 * A download or an install that stopped, carrying the one sentence the student gets.
 *
 * The updater used to throw a plain [IllegalStateException] with a technical message. The screen
 * then asked [com.arsdportal.core.PlainLanguage] for words and got "Something went wrong on this
 * phone", so the sentence that said what to do next (free some space, carry on from here) never
 * reached the student. A stop is therefore its own type: [message] is written for a student and is
 * shown as it stands, while the exception itself still carries nothing but that sentence.
 */
class UpdateStoppedException(
    override val message: String,
    /** The step that stopped, so the card can say where as well as why. */
    val step: UpdateStage = UpdateStage.Downloading,
    /** False when the file itself is the problem, so a resume would repeat the same failure. */
    val keepPartial: Boolean = true,
    /**
     * True for a stop that is worth another go by itself, such as a connection that dropped
     * halfway. The download carries on from where it stopped, and the student is only told about
     * it once the app has stopped trying.
     */
    val retryable: Boolean = false
) : Exception(message)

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
    val failedStep: String? = null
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

const val MANUAL_INSTALL_FALLBACK_NOTICE: String = UpdateWords.INSTALL_FROM_ELSEWHERE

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

    suspend fun checkForUpdate(
        currentVersion: String = BuildConfig.VERSION_NAME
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
                }
                try {
                    val code = conn.responseCode
                    if (code == 404) return@withContext UpdateCheckResult.NoReleaseYet
                    if (code == 403 || code == 429) {
                        return@withContext UpdateCheckResult.RateLimited
                    }
                    if (code in 502..504 && attempt == 0) {
                        delay(500L)
                        continue
                    }
                    if (code !in 200..299) {
                        return@withContext UpdateCheckResult.Failed("Could not check for updates. Try again later.")
                    }
                    val raw = conn.inputStream.use { stream ->
                        BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
                    }
                    if (!raw.trimStart().startsWith("{")) {
                        return@withContext UpdateCheckResult.Failed("Could not check for updates. Try again later.")
                    }
                    var info = parseReleaseJson(raw)
                        ?: return@withContext UpdateCheckResult.Failed("The newest version has nothing to download yet.")
                    if (info.apkSha256.isNullOrBlank()) {
                        val shaUrl = findChecksumAssetUrl(raw)
                        if (!shaUrl.isNullOrBlank()) {
                            val fetchedSha = fetchSha256ForAsset(shaUrl, info.apkFileName)
                            if (!fetchedSha.isNullOrBlank()) {
                                info = info.copy(apkSha256 = fetchedSha)
                            }
                        }
                    }
                    return@withContext if (compareVersions(info.versionName, currentVersion) > 0) {
                        UpdateCheckResult.Available(info)
                    } else {
                        UpdateCheckResult.UpToDate(info.tagName)
                    }
                } finally {
                    conn.disconnect()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                lastError = "Could not check for updates. Try again later."
                if (attempt == 0) delay(500L)
            }
        }
        UpdateCheckResult.Failed(lastError ?: "Could not check for updates. Try again later.")
    }

    /**
     * Downloads the release APK into [cacheDir]/updates/ with HTTP Range resume support,
     * automatic transient retry, strict EOF/SHA-256 verification, and Android APK/signing check.
     */
    suspend fun downloadApk(
        context: Context,
        cacheDir: File,
        info: AppUpdateInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean = { false },
        onStage: (UpdateStage) -> Unit = {}
    ): File = withContext(Dispatchers.IO) {
        val dir = File(cacheDir, "updates").apply { if (!exists()) mkdirs() }
        val safeName = info.apkFileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "arsd-campus-${info.versionName}.apk" }
        val finalFile = File(dir, safeName)
        val partFile = File(dir, "$safeName.part")
        val metaFile = File(dir, "$safeName.part.meta")

        // A download that cannot fit is stopped before it starts, with a number the student can
        // act on, instead of failing halfway with a vague storage error.
        val neededBytes = if (info.apkSizeBytes > 0L) info.apkSizeBytes + 4L * 1024L * 1024L else 0L
        if (neededBytes > 0L && dir.usableSpace in 1 until neededBytes) {
            throw UpdateStoppedException(
                UpdateWords.notEnoughSpace(formatSize(neededBytes), formatSize(dir.usableSpace)),
                step = UpdateStage.Downloading
            )
        }
        onStage(UpdateStage.Downloading)

        // Remove unrelated files from earlier releases while keeping this release's half-download.
        // The sidecar that records which file that half-download came from is kept with it: it was
        // deleted here before, which left a resumed download unable to prove that the release had
        // not changed underneath it.
        val keep = setOf(
            safeName.lowercase(Locale.US),
            "$safeName.part".lowercase(Locale.US),
            "$safeName.part.meta".lowercase(Locale.US)
        )
        dir.listFiles()?.forEach { old ->
            if (old.isFile && old.name.lowercase(Locale.US) !in keep) {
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
            if (isCancelled()) throw InterruptedException("Download cancelled.")
            try {
                downloadApkAttempt(info, partFile, metaFile, onProgress, isCancelled)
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
                partFile.delete()
                metaFile.delete()
                throw e
            } catch (e: UpdateStoppedException) {
                // A stop the app can explain keeps its own sentence. The half-download stays
                // unless the file itself is the problem, because carrying on is the useful step.
                if (!e.keepPartial) {
                    partFile.delete()
                    metaFile.delete()
                }
                // A drop halfway is worth another go on its own, from where it stopped; the
                // student hears about it only after the last try.
                if (!e.retryable || attempt >= 2 || isCancelled()) throw e
                lastError = e
                delay(700L * (attempt + 1))
            } catch (e: SecurityException) {
                partFile.delete()
                metaFile.delete()
                throw UpdateStoppedException(
                    UpdateWords.DIFFERENT_SIGNATURE,
                    step = UpdateStage.Verifying,
                    keepPartial = false
                )
            } catch (t: Throwable) {
                lastError = t
                if (attempt < 2 && !isCancelled()) {
                    delay(700L * (attempt + 1))
                }
            }
        }
        // Nothing raw reaches the card: an exception's own words are for the log.
        throw when (val failure = lastError) {
            is UpdateStoppedException -> failure
            is java.io.IOException -> UpdateStoppedException(
                UpdateWords.SERVER_REFUSED,
                step = UpdateStage.Downloading
            )
            else -> UpdateStoppedException(
                UpdateWords.DOWNLOAD_FAILED,
                step = UpdateStage.Downloading
            )
        }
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
        isCancelled: () -> Boolean
    ) {
        var existingBytes = if (partFile.exists()) partFile.length() else 0L
        val storedEtag = readResumeEtag(metaFile)
        if (existingBytes > MAX_APK_BYTES || (info.apkSizeBytes > 0L && existingBytes > info.apkSizeBytes)) {
            partFile.delete()
            metaFile.delete()
            existingBytes = 0L
        }
        var currentUrl = info.apkDownloadUrl
        var redirects = 0
        var conn: HttpURLConnection? = null
        try {
            while (true) {
                if (isCancelled()) throw InterruptedException("Download cancelled.")
                if (!currentUrl.startsWith("https://", ignoreCase = true)) {
                    throw UpdateStoppedException(
                        UpdateWords.SERVER_REFUSED,
                        step = UpdateStage.Downloading,
                        keepPartial = false
                    )
                }
                conn?.disconnect()
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS * 2
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/octet-stream")
                    setRequestProperty("User-Agent", "ARSD-Campus/${BuildConfig.VERSION_NAME}")
                    if (existingBytes > 0L) {
                        setRequestProperty("Range", "bytes=$existingBytes-")
                        // If-Range makes the server send the whole file when it changed, which is
                        // exactly what a resumed download needs to stay correct.
                        if (!storedEtag.isNullOrBlank()) setRequestProperty("If-Range", storedEtag)
                    }
                }
                val code = conn.responseCode
                if (isCancelled()) throw InterruptedException("Download cancelled.")
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")?.trim().orEmpty()
                    if (location.isBlank() || ++redirects > 5) {
                        throw UpdateStoppedException(
                            UpdateWords.SERVER_REFUSED,
                            step = UpdateStage.Downloading,
                            keepPartial = false
                        )
                    }
                    currentUrl = URL(URL(currentUrl), location).toString()
                    continue
                }
                if (code == 416 && existingBytes > 0L) {
                    // Range not satisfiable: either the file is complete or the part is stale.
                    if (info.apkSizeBytes > 0L && existingBytes == info.apkSizeBytes) {
                        onProgress(existingBytes, info.apkSizeBytes)
                        return
                    }
                    partFile.delete()
                    metaFile.delete()
                    existingBytes = 0L
                    continue
                }
                if (code == 429 || code == 503) {
                    throw UpdateStoppedException(
                        UpdateWords.SERVER_BUSY,
                        step = UpdateStage.Downloading,
                        retryable = true
                    )
                }
                if (code !in 200..299) {
                    // The college's site has nothing to do with this download, so the sentence for
                    // a page that would not load is the wrong one here.
                    throw UpdateStoppedException(
                        UpdateWords.SERVER_REFUSED,
                        step = UpdateStage.Downloading
                    )
                }

                // A 200 answer to a ranged request means the file changed on the server, so the
                // old part is dropped and this attempt starts from the beginning.
                if (code == 200 && existingBytes > 0L) {
                    partFile.delete()
                    existingBytes = 0L
                }
                val isResumed = code == 206 && existingBytes > 0L
                val appendOffset = if (isResumed) existingBytes else 0L
                val remainingLen = conn.getHeaderField("Content-Length")?.toLongOrNull()?.takeIf { it > 0L }
                val expectedTotal = when {
                    isResumed -> parseContentRangeTotal(conn.getHeaderField("Content-Range"))
                        ?: remainingLen?.plus(appendOffset)
                        ?: info.apkSizeBytes
                    remainingLen != null -> remainingLen
                    else -> info.apkSizeBytes
                }
                if (expectedTotal > MAX_APK_BYTES) {
                    throw UpdateStoppedException(
                        UpdateWords.TOO_LARGE,
                        step = UpdateStage.Downloading,
                        keepPartial = false
                    )
                }
                val etag = conn.getHeaderField("ETag")?.trim()
                if (!etag.isNullOrBlank()) writeResumeMeta(metaFile, etag)

                var totalRead = appendOffset
                onProgress(totalRead, expectedTotal)
                val buffer = ByteArray(32 * 1024)
                BufferedInputStream(conn.inputStream).use { input ->
                    FileOutputStream(partFile, isResumed).use { output ->
                        while (true) {
                            if (isCancelled()) {
                                throw InterruptedException("Download cancelled.")
                            }
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            totalRead += read
                            if (totalRead > MAX_APK_BYTES) {
                                throw UpdateStoppedException(
                                    UpdateWords.TOO_LARGE,
                                    step = UpdateStage.Downloading,
                                    keepPartial = false
                                )
                            }
                            onProgress(totalRead, expectedTotal)
                        }
                        output.flush()
                    }
                }

                if (expectedTotal > 0L && totalRead != expectedTotal) {
                    throw UpdateStoppedException(
                        // A read of zero formats as an empty size, so the zero case is its own
                        // sentence rather than "stopped at  of 12.3 MB".
                        if (totalRead <= 0L) {
                            UpdateWords.STOPPED_BEFORE_ANYTHING
                        } else {
                            UpdateWords.stoppedPartWay(
                                formatSize(totalRead),
                                formatSize(expectedTotal)
                            )
                        },
                        step = UpdateStage.Downloading,
                        retryable = true
                    )
                }
                return
            }
        } finally {
            conn?.disconnect()
        }
    }

    /** The ETag of the file a partial download came from, or null when there is none. */
    private fun readResumeEtag(metaFile: File): String? = runCatching {
        if (!metaFile.exists()) return@runCatching null
        metaFile.readText().trim().takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun writeResumeMeta(metaFile: File, etag: String) {
        runCatching { metaFile.writeText(etag) }
    }

    /**
     * Checks a file that is already on this phone before it goes to the installer.
     *
     * A download restored from a previous run is a file like any other: it can have been replaced,
     * truncated or emptied while the app was not running. The checks the download path runs are run
     * here too, so no file reaches the installer unverified, restored or not.
     *
     * Returns null when the file is good, or the sentence to show when it is not.
     */
    fun verifyReadyApk(context: Context, apkFile: File, info: AppUpdateInfo): String? =
        runCatching { verifyApkFile(context, apkFile, info) }.exceptionOrNull()?.let { failure ->
            (failure as? UpdateStoppedException)?.message ?: UpdateWords.INSTALL_STOPPED
        }

    private fun verifyApkFile(context: Context, apkFile: File, info: AppUpdateInfo) {
        if (!apkFile.exists() || apkFile.length() < 4L) {
            throw UpdateStoppedException(UpdateWords.NO_FILE, step = UpdateStage.Verifying)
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
            throw UpdateStoppedException(
                UpdateWords.NOT_AN_UPDATE,
                step = UpdateStage.Verifying,
                keepPartial = false
            )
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
                throw UpdateStoppedException(
                    UpdateWords.CHANGED_ON_THE_WAY,
                    step = UpdateStage.Verifying,
                    keepPartial = false
                )
            }
        }

        // Verify Android package metadata & signing certificate compatibility when PackageManager parses the archive.
        val pm = context.packageManager
        val archiveInfo = readPackageArchiveInfo(pm, apkFile.absolutePath)
            ?: throw UpdateStoppedException(
                UpdateWords.UNREADABLE,
                step = UpdateStage.Verifying,
                keepPartial = false
            )
        val pkgName = archiveInfo.packageName
        if (pkgName != "com.arsdportal" && pkgName != context.packageName) {
            apkFile.delete()
            throw UpdateStoppedException(
                UpdateWords.NOT_OURS,
                step = UpdateStage.Verifying,
                keepPartial = false
            )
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
            // Android refuses a rollback of an installed app, so this is caught here, in words a
            // student can read, instead of being handed to the system and coming back as a code.
            if (archiveVer < installedVer) {
                throw UpdateStoppedException(
                    UpdateWords.OLDER,
                    step = UpdateStage.Verifying,
                    keepPartial = false
                )
            }
            val installedCerts = extractSignerDigests(installedInfo)
            val archiveCerts = extractSignerDigests(archiveInfo)
            if (installedCerts.isNotEmpty() && archiveCerts.isNotEmpty() && installedCerts != archiveCerts) {
                throw UpdateStoppedException(
                    UpdateWords.DIFFERENT_SIGNATURE,
                    step = UpdateStage.Verifying,
                    keepPartial = false
                )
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
                return@withContext InstallLaunchResult.Failed(UpdateWords.NO_FILE)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                // The card shows this step with its own button and its own sentence. Opening the
                // phone's page from here dropped the student on a settings screen with nothing
                // saying what they were there to allow.
                return@withContext InstallLaunchResult.NeedsUnknownSourcesPermission
            }

            UpdateInstallState.reset()
            val installer = context.packageManager.packageInstaller
            var session: PackageInstaller.Session? = null
            var sessionId = -1
            try {
                val archivePkg = readPackageArchiveInfo(context.packageManager, apkFile.absolutePath)?.packageName
                val params = PackageInstaller.SessionParams(
                    PackageInstaller.SessionParams.MODE_FULL_INSTALL
                ).apply {
                    setSize(apkFile.length())
                    if (archivePkg == context.packageName) {
                        setAppPackageName(context.packageName)
                    }
                }
                sessionId = installer.createSession(params)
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
                InstallLaunchResult.Launched
            } catch (e: CancellationException) {
                runCatching { session?.abandon() }
                if (sessionId != -1) runCatching { installer.abandonSession(sessionId) }
                throw e
            } catch (error: Exception) {
                runCatching { session?.abandon() }
                if (sessionId != -1) runCatching { installer.abandonSession(sessionId) }
                // The system's own message for a failed session names a code, not a next step.
                CrashLog.recordStep(context, "install-session", error.toString())
                UpdateInstallState.reportFailure(UpdateWords.INSTALL_FAILED)
                InstallLaunchResult.Failed(UpdateWords.INSTALL_FAILED)
            }
        }

    /**
     * The phone's own page for letting this app install its updates, opened only when the student
     * taps the button that says so. The per-app page is where the switch lives on Android 8 and
     * later; the security page is the older phones' way in, and the second try when a phone's
     * settings app has no such page.
     */
    fun openInstallPermissionSetting(context: Context) {
        val perApp = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val opened = runCatching { context.startActivity(perApp) }.isSuccess
        if (!opened) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SECURITY_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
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
            runCatching {
                // Read the change list as it was at the release tag, so a later edit to a past
                // entry cannot change what an older version's prompt shows.
                val url = if (tagName.isBlank()) CHANGELOG_RAW_URL else changelogRawUrlForTag(tagName)
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "ARSD-Campus/${BuildConfig.VERSION_NAME}")
                }
                try {
                    if (conn.responseCode !in 200..299) return@runCatching emptyList()
                    val text = conn.inputStream.bufferedReader().use { it.readText() }
                    val wanted = normalizeVersionString(versionName)
                    val body = ChangelogNotes.parse(text)
                        .firstOrNull { normalizeVersionString(it.first) == wanted }
                        ?.second
                        ?: return@runCatching emptyList()
                    plainNotes(body, "", limit = limit, maxLineLength = null)
                } finally {
                    conn.disconnect()
                }
            }.getOrDefault(emptyList())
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
            changelog = body.ifBlank { UpdateWords.NO_CHANGES_LISTED },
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
            val published = text.lineSequence().mapNotNull { line ->
                val parts = line.trim().split(Regex("\\s+"))
                if (parts.size < 2) return@mapNotNull null
                val hash = parts[0].trim().lowercase(Locale.US)
                val file = parts[1].trim().removePrefix("*")
                if (hash.matches(Regex("[0-9a-f]{64}"))) hash to file else null
            }.toList()
            // The line for this release's own file wins. A list with a single update in it is also
            // unambiguous. Anything else is left alone: a hash taken from a different file would
            // fail the check and tell the student the download had been changed on the way.
            published.firstOrNull { it.second.equals(apkFileName, ignoreCase = true) }?.first
                ?: published.filter { it.second.endsWith(".apk", ignoreCase = true) }
                    .singleOrNull()
                    ?.first
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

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

    /**
     * How far a download has got, in whole quarters.
     *
     * The card announces this and not the exact percentage. A download reports its progress
     * several times a second, and a screen reader that said every one of those numbers would talk
     * over everything else on the phone, including the sentence it was in the middle of.
     */
    fun progressQuarter(fraction: Float): Int {
        val f = fraction.coerceIn(0f, 1f)
        return when {
            f >= 0.999f -> 100
            f >= 0.75f -> 75
            f >= 0.5f -> 50
            f >= 0.25f -> 25
            else -> 0
        }
    }

    /** How much longer a download needs, or nothing when it cannot be estimated. */
    fun formatEta(seconds: Long): String = when {
        seconds <= 0L -> ""
        seconds < 5L -> "a few seconds left"
        seconds < 60L -> "about $seconds seconds left"
        seconds < 3600L -> "about ${seconds / 60L} minutes left"
        else -> "about ${seconds / 3600L} hours left"
    }

}
