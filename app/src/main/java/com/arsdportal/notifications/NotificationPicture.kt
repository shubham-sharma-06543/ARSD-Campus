package com.arsdportal.notifications

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * The picture that goes with a post, fetched so that a notification can show it the way a big app
 * does.
 *
 * A push carries a picture address, not a picture, so it has to be fetched here. Every part of that
 * is allowed to fail without costing the student the notification: a picture that is missing, slow,
 * enormous, or not a picture at all comes back as null and the notification is posted without it.
 * The bytes are read into memory up to a cap and decoded at the size it will be drawn, because a
 * phone that has just been handed a 4000-pixel photograph in a notification has spent its memory on
 * something nobody sees.
 */
internal object NotificationPicture {

    /** The widest the picture is decoded to. A notification draws it at about the screen's width. */
    const val MAX_EDGE_PX = 720

    /** Past this the picture is not shown at all: a post is not worth several megabytes of memory. */
    private const val MAX_BYTES = 3 * 1024 * 1024

    private const val TIMEOUT_MS = 4000

    /** Only an ordinary web address is fetched. A push cannot ask this phone to read a local file. */
    fun isFetchable(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val lower = url.trim().lowercase()
        return lower.startsWith("https://") || lower.startsWith("http://")
    }

    /**
     * The power of two a bitmap is subsampled by, so its longest side decodes to about [maxEdge]
     * and never much beyond it. 1 means decode as it is.
     */
    fun sampleSizeFor(width: Int, height: Int, maxEdge: Int = MAX_EDGE_PX): Int {
        if (width <= 0 || height <= 0 || maxEdge <= 0) return 1
        var sample = 1
        while (maxOf(width, height) / (sample * 2) >= maxEdge) sample *= 2
        return sample
    }

    /** The picture at [url], or null when anything at all went wrong. Never throws. */
    fun load(url: String?): Bitmap? {
        if (!isFetchable(url)) return null
        return runCatching { fetchAndDecode(url!!.trim()) }.getOrNull()
    }

    private fun fetchAndDecode(url: String): Bitmap? {
        val connection = (URL(url).openConnection() as? HttpURLConnection) ?: return null
        return try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("Accept", "image/*")
            val bytes = connection.inputStream.use { readCapped(it) } ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight)
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        } finally {
            runCatching { connection.disconnect() }
        }
    }

    /** The whole body, or null as soon as it is longer than the cap. */
    private fun readCapped(stream: InputStream): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val read = stream.read(buffer)
            if (read <= 0) break
            if (out.size() + read > MAX_BYTES) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }
}
