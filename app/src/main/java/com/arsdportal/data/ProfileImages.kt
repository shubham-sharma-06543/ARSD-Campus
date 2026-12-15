package com.arsdportal.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * The student's photograph and signature, as the portal prints them on the mandatory details
 * page. The server prints the same tag whatever the student's upload state is, so the markup
 * cannot say whether a picture exists. The fetch decides: a 200 with an image type is shown, and
 * a 404 means the student has not uploaded one, which is not an error and shows no warning.
 */
object ProfileImages {

    // The mandatory details page writes the picture as "../../Photo/<roll>_Photo.jpg", which
    // resolves against /Internet/Student/ to https://arsdcollege.in/Photo/... . Read from the
    // portal on 15 Dec 2026: /Photo/24_10001_Photo.jpg answered 200 image/jpeg, while the same
    // name under /Internet/Photo/ answered 404, which is why a student who had uploaded both saw
    // neither in the app.
    private const val BASE = "https://arsdcollege.in/Photo/"

    /** The file name the portal uses: the roll number with the slash written as an underscore. */
    fun urlFor(roll: String, signature: Boolean): String {
        val name = roll.trim().replace('/', '_')
        return BASE + name + if (signature) "_Signature.jpg" else "_Photo.jpg"
    }

    /**
     * Where the picture lives on the phone. It is a student's face and signature, so it is stored
     * encrypted, with the same master key the rest of the private store uses, and read back only
     * by this app.
     */
    fun fileFor(ctx: Context, signature: Boolean): File =
        File(File(ctx.filesDir, "profile"), if (signature) "signature.enc" else "photo.enc")

    /** The picture's bytes, decrypted, or null when there is no picture. */
    fun readBytes(ctx: Context, signature: Boolean): ByteArray? = runCatching {
        val file = fileFor(ctx, signature)
        if (!file.exists() || file.length() == 0L) return null
        val key = com.arsdportal.data.SecureStore.masterKey(ctx)
        val encrypted = androidx.security.crypto.EncryptedFile.Builder(
            file,
            ctx,
            key,
            androidx.security.crypto.EncryptedFile.FileEncryptionScheme.AES256_GCM_HKDF_4KB
        ).build()
        encrypted.openFileInput().use { it.readBytes() }
    }.getOrNull()

    private fun writeBytes(ctx: Context, signature: Boolean, bytes: ByteArray) {
        val file = fileFor(ctx, signature)
        file.parentFile?.mkdirs()
        if (file.exists()) file.delete()
        val key = com.arsdportal.data.SecureStore.masterKey(ctx)
        val encrypted = androidx.security.crypto.EncryptedFile.Builder(
            file,
            ctx,
            key,
            androidx.security.crypto.EncryptedFile.FileEncryptionScheme.AES256_GCM_HKDF_4KB
        ).build()
        encrypted.openFileOutput().use { it.write(bytes) }
    }

    /**
     * Fetches both pictures for the signed-in student. A picture that is not there is removed
     * from the phone, so a student who has never uploaded one keeps the quiet empty treatment.
     */
    suspend fun refresh(ctx: Context, roll: String) = withContext(Dispatchers.IO) {
        if (roll.isBlank()) return@withContext
        for (signature in listOf(false, true)) {
            val target = fileFor(ctx, signature)
            val url = urlFor(roll, signature)
            // TLS only: a picture is a student's face, and there is no plain-HTTP fallback left
            // anywhere in the app. A certificate the phone will not accept means no picture, said
            // plainly, rather than a picture fetched in the open.
            val ok = fetch(url, ctx, signature)
            if (!ok && target.exists()) target.delete()
        }
    }

    /** Removes both pictures from the phone, for a sign-out. */
    fun forget(ctx: Context) {
        for (signature in listOf(false, true)) {
            runCatching { fileFor(ctx, signature).delete() }
        }
    }

    fun has(ctx: Context, signature: Boolean): Boolean = fileFor(ctx, signature).let {
        it.exists() && it.length() > 0L
    }

    private fun fetch(url: String, ctx: Context, signature: Boolean): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 20_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "ARSD-Campus")
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return false
            // A missing picture comes back as a page, so the type is checked and not only the code.
            if (!conn.contentType.orEmpty().lowercase().startsWith("image/")) return false
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return false
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.isEmpty()) return false
            writeBytes(ctx, signature, bytes)
            target.writeBytes(bytes)
            true
        } catch (_: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }
}
