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

    fun fileFor(ctx: Context, signature: Boolean): File =
        File(File(ctx.filesDir, "profile"), if (signature) "signature.img" else "photo.img")

    /**
     * Fetches both pictures for the signed-in student. A picture that is not there is removed
     * from the phone, so a student who has never uploaded one keeps the quiet empty treatment.
     */
    suspend fun refresh(ctx: Context, roll: String) = withContext(Dispatchers.IO) {
        if (roll.isBlank()) return@withContext
        for (signature in listOf(false, true)) {
            val target = fileFor(ctx, signature)
            val url = urlFor(roll, signature)
            // A picture holds nothing secret, so when the college's certificate stops working the
            // picture may still be fetched over plain HTTP. Nothing else in the app may.
            val ok = fetch(url, target) ||
                (com.arsdportal.core.PortalCertificate.withoutTls(url)?.let { fetch(it, target) } ?: false)
            if (!ok && target.exists()) target.delete()
        }
    }

    fun has(ctx: Context, signature: Boolean): Boolean = fileFor(ctx, signature).let {
        it.exists() && it.length() > 0L
    }

    private fun fetch(url: String, target: File): Boolean {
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
            target.parentFile?.mkdirs()
            target.writeBytes(bytes)
            true
        } catch (_: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }
}
