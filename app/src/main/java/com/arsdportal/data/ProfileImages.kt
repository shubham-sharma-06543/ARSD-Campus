package com.arsdportal.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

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
     * Fetches both pictures for the signed-in student. A picture the portal says is not there is
     * removed from the phone, so a student who has never uploaded one keeps the quiet empty
     * treatment. A fetch that could not tell leaves the saved picture alone: a phone that was
     * offline for one refresh used to delete a face that was already on it, and nothing brought it
     * back until a later refresh happened to succeed.
     */
    suspend fun refresh(ctx: Context, roll: String) = withContext(Dispatchers.IO) {
        if (roll.isBlank()) return@withContext
        // The signature is not fetched any more: the photograph is all this screen needs. Anything
        // left from an older version goes, so it does not sit on the phone unread.
        runCatching { fileFor(ctx, true).delete() }
        for (signature in listOf(false)) {
            val target = fileFor(ctx, signature)
            // TLS only: a picture is a student's face, and there is no plain-HTTP fallback left
            // anywhere in the app. A certificate the phone will not accept means no picture, said
            // plainly, rather than a picture fetched in the open.
            val outcome = fetch(urlFor(roll, signature), ctx, signature)
            if (shouldDropSavedPicture(outcome) && target.exists()) target.delete()
        }
    }

    /** What one picture fetch found. "Could not tell" is its own answer, not a "no picture". */
    internal enum class PictureFetch { Stored, NotUploaded, Unknown }

    /** Only a definite "the portal has no picture" may remove a picture already on the phone. */
    internal fun shouldDropSavedPicture(outcome: PictureFetch): Boolean =
        outcome == PictureFetch.NotUploaded

    /**
     * The outcome of a response, decided from the code and the type so it can be tested without a
     * network. A 404 is the portal saying this student uploaded nothing. A page where a picture
     * should be is the same answer: the server prints its own page instead of an image. Anything
     * else - a 500, a 403, a timeout - is the app not knowing, and that must not delete a face.
     */
    internal fun pictureOutcomeFor(code: Int, contentType: String?): PictureFetch = when {
        code == HttpURLConnection.HTTP_NOT_FOUND -> PictureFetch.NotUploaded
        code != HttpURLConnection.HTTP_OK -> PictureFetch.Unknown
        contentType.orEmpty().lowercase(Locale.US).startsWith("image/") -> PictureFetch.Stored
        // A 200 that is not an image is the app not knowing what it got. It used to be read as
        // "the portal has no picture", which deleted the face already on the phone because some
        // proxy answered with a page. Only a 404 says the student uploaded nothing.
        else -> PictureFetch.Unknown
    }

    /** Removes both pictures from the phone, for a sign-out. */
    fun forget(ctx: Context) {
        for (signature in listOf(false, true)) {
            runCatching { fileFor(ctx, signature).delete() }
        }
    }

    fun has(ctx: Context, signature: Boolean): Boolean = fileFor(ctx, signature).let {
        it.exists() && it.length() >= SealedBytes.MIN_SEALED_BYTES
    }

    /** How many redirects one picture fetch may follow. */
    private const val MAX_REDIRECTS = 4

    /** A photograph is a few hundred kilobytes; anything past this is not one. */
    private const val MAX_PICTURE_BYTES = 8_000_000

    /**
     * Whether this address may be read for a picture: HTTPS on one of the college's own hosts.
     * A picture is a face, so a redirect to anywhere else is not followed at all.
     */
    internal fun isPortalPictureAddress(url: String): Boolean {
        if (!url.startsWith("https://", ignoreCase = true)) return false
        val host = runCatching { URL(url).host }.getOrNull()?.lowercase(Locale.US) ?: return false
        return host == "arsdcollege.in" || host.endsWith(".arsdcollege.in") ||
            host == "arsdcollege.ac.in" || host.endsWith(".arsdcollege.ac.in")
    }

    private fun fetch(url: String, ctx: Context, signature: Boolean): PictureFetch {
        var conn: HttpURLConnection? = null
        return try {
            var target = url
            var hops = 0
            while (hops <= MAX_REDIRECTS) {
                // Checked on every hop, including the first. The built-in follow had no limit on
                // either the number of hops or the host, so one redirect was enough to read the
                // answer from another site and store it on the phone as the student's face.
                if (!isPortalPictureAddress(target)) return PictureFetch.Unknown
                conn = (URL(target).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "ARSD-Campus")
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val next = conn.getHeaderField("Location") ?: return PictureFetch.Unknown
                    val resolved = runCatching { URL(URL(target), next).toString() }.getOrNull()
                        ?: return PictureFetch.Unknown
                    conn.disconnect()
                    conn = null
                    if (hops >= MAX_REDIRECTS) return PictureFetch.Unknown
                    hops++
                    target = resolved
                    continue
                }
                // A missing picture comes back as a page, so the type is checked and not only
                // the code.
                val outcome = pictureOutcomeFor(code, conn.contentType)
                if (outcome != PictureFetch.Stored) return outcome
                val bytes = conn.inputStream.use { readCapped(it) } ?: return PictureFetch.Unknown
                if (bytes.isEmpty()) return PictureFetch.Unknown
                return if (store(ctx, signature, bytes)) PictureFetch.Stored else PictureFetch.Unknown
            }
            // Out of hops: the app could not tell what the portal has, which is not the same as the
            // portal saying there is no picture.
            PictureFetch.Unknown
        } catch (_: Exception) {
            PictureFetch.Unknown
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * The stream's bytes, or null once it passes [MAX_PICTURE_BYTES]. readBytes() had no cap at
     * all, so an answer that never ended would have been held in memory in full before anything
     * looked at it.
     */
    private fun readCapped(input: java.io.InputStream): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > MAX_PICTURE_BYTES) return null
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }
}
