package com.arsdportal.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * The student's photograph and signature, as the portal prints them on the mandatory details
 * page. The server prints the same tag whatever the student's upload state is, so the markup
 * cannot say whether a picture exists. The fetch decides: a 200 with an image type is shown, and
 * a 404 means the student has not uploaded one, which is not an error and shows no warning.
 *
 * A face and a signature are as private as anything the app holds, so on the phone they are kept
 * as AES-256-GCM ciphertext under a key that lives in the Android keystore and never leaves it.
 * The file on disk is the 12-byte nonce followed by the sealed bytes.
 */
object ProfileImages {

    // The mandatory details page writes the picture as "../../Photo/<roll>_Photo.jpg", which
    // resolves against /Internet/Student/ to https://arsdcollege.in/Photo/... . Read from the
    // portal on 15 Dec 2026: /Photo/24_10001_Photo.jpg answered 200 image/jpeg, while the same
    // name under /Internet/Photo/ answered 404, which is why a student who had uploaded both saw
    // neither in the app.
    private const val BASE = "https://arsdcollege.in/Photo/"

    private const val KEY_ALIAS = "arsd_profile_pictures_v1"

    /** The file name the portal uses: the roll number with the slash written as an underscore. */
    fun urlFor(roll: String, signature: Boolean): String {
        val name = roll.trim().replace('/', '_')
        return BASE + name + if (signature) "_Signature.jpg" else "_Photo.jpg"
    }

    /**
     * Where the picture lives on the phone. The bytes there are ciphertext, not an image, so the
     * file is never a picture another app can open.
     */
    fun fileFor(ctx: Context, signature: Boolean): File =
        File(File(ctx.filesDir, "profile"), if (signature) "signature.enc" else "photo.enc")

    /** The picture's bytes, decrypted, or null when there is no picture. */
    fun readBytes(ctx: Context, signature: Boolean): ByteArray? = runCatching {
        val file = fileFor(ctx, signature)
        if (!file.exists() || file.length() < SealedBytes.MIN_SEALED_BYTES) return null
        SealedBytes.open(KEY_ALIAS, file.readBytes())
    }.getOrNull()

    /**
     * Seals the bytes and puts them in place of any older picture. Returns false when the phone
     * will not produce a usable key, in which case nothing is written rather than a picture kept
     * in the open.
     */
    internal fun store(ctx: Context, signature: Boolean, bytes: ByteArray): Boolean = runCatching {
        val sealed = SealedBytes.seal(KEY_ALIAS, bytes) ?: return false
        val file = fileFor(ctx, signature)
        file.parentFile?.mkdirs()
        val staged = File(file.parentFile, file.name + ".new")
        staged.writeBytes(sealed)
        if (file.exists()) file.delete()
        staged.renameTo(file)
    }.getOrDefault(false)

    /**
     * Fetches both pictures for the signed-in student. A picture that is not there is removed
     * from the phone, so a student who has never uploaded one keeps the quiet empty treatment.
     */
    suspend fun refresh(ctx: Context, roll: String) = withContext(Dispatchers.IO) {
        if (roll.isBlank()) return@withContext
        // The signature is not fetched any more: the photograph is all this screen needs. Anything
        // left from an older version goes, so it does not sit on the phone unread.
        runCatching { fileFor(ctx, true).delete() }
        for (signature in listOf(false)) {
            coroutineContext.ensureActive()
            val target = fileFor(ctx, signature)
            // TLS only: a picture is a student's face, and there is no plain-HTTP fallback left
            // anywhere in the app. Only delete an existing cached photo when the portal explicitly
            // says there is no photo (e.g. 404), never on a transient offline/network error.
            when (fetch(urlFor(roll, signature), ctx, signature)) {
                FetchStatus.NOT_FOUND -> if (target.exists()) target.delete()
                FetchStatus.OK, FetchStatus.TRANSIENT_ERROR -> Unit
            }
        }
    }

    private enum class FetchStatus { OK, NOT_FOUND, TRANSIENT_ERROR }

    /** Removes both pictures from the phone, for a sign-out. */
    fun forget(ctx: Context) {
        for (signature in listOf(false, true)) {
            runCatching { fileFor(ctx, signature).delete() }
        }
    }

    fun has(ctx: Context, signature: Boolean): Boolean = fileFor(ctx, signature).let {
        it.exists() && it.length() >= SealedBytes.MIN_SEALED_BYTES
    }

    private suspend fun fetch(url: String, ctx: Context, signature: Boolean): FetchStatus {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 20_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "ARSD-Campus")
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND || code == HttpURLConnection.HTTP_GONE) {
                return FetchStatus.NOT_FOUND
            }
            if (code != HttpURLConnection.HTTP_OK) return FetchStatus.TRANSIENT_ERROR
            // A missing picture comes back as a page, so the type is checked and not only the code.
            if (!conn.contentType.orEmpty().lowercase().startsWith("image/")) return FetchStatus.NOT_FOUND
            val declaredLength = conn.getHeaderField("Content-Length")?.trim()?.toLongOrNull()
                ?: conn.contentLength.toLong()
            if (declaredLength > MAX_IMAGE_BYTES) return FetchStatus.TRANSIENT_ERROR
            val bytes = readBounded(conn.inputStream, MAX_IMAGE_BYTES) ?: return FetchStatus.TRANSIENT_ERROR
            if (bytes.isEmpty()) return FetchStatus.TRANSIENT_ERROR
            kotlin.coroutines.coroutineContext.ensureActive()
            if (store(ctx, signature, bytes)) FetchStatus.OK else FetchStatus.TRANSIENT_ERROR
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            FetchStatus.TRANSIENT_ERROR
        } finally {
            conn?.disconnect()
        }
    }

    private const val MAX_IMAGE_BYTES = 5 * 1024 * 1024

    private fun readBounded(stream: java.io.InputStream, maxBytes: Int): ByteArray? {
        val buf = ByteArray(8192)
        val out = java.io.ByteArrayOutputStream()
        stream.use { input ->
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                if (out.size() + n > maxBytes) return null
                out.write(buf, 0, n)
            }
        }
        return out.toByteArray()
    }
}
