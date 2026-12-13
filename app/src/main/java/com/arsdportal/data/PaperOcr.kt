package com.arsdportal.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Reads a scanned paper with on-device text recognition.
 *
 * Every question paper in every source is a scan, and the text layer inside those files scrambles
 * the reading order, so the app renders each page itself and recognises the text. That is the only
 * way a screen reader gets clean sentences out of a paper.
 *
 * One page at a time, on a background thread, so a long paper does not exhaust memory. Nothing
 * leaves the phone: the recogniser is the bundled model.
 */
object PaperOcr {

    private const val TARGET_WIDTH_PX = 1900

    data class PageText(val pageNumber: Int, val text: String)

    suspend fun recognise(
        file: File,
        maxPages: Int = 10,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): List<PageText> = withContext(Dispatchers.Default) {
        val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        fd.use {
            val renderer = PdfRenderer(fd)
            renderer.use {
                val total = renderer.pageCount.coerceAtMost(maxPages)
                if (total <= 0) return@withContext emptyList()
                val out = ArrayList<PageText>(total)
                for (index in 0 until total) {
                    val text = renderer.openPage(index).use { page ->
                        val bitmap = renderPage(page)
                        try {
                            recogniseBitmap(bitmap)
                        } finally {
                            bitmap.recycle()
                        }
                    }
                    out.add(PageText(pageNumber = index + 1, text = tidy(text)))
                    onProgress(index + 1, total)
                }
                out
            }
        }
    }

    private fun renderPage(page: PdfRenderer.Page): Bitmap {
        val width = TARGET_WIDTH_PX
        val height = (width.toFloat() * page.height / page.width.coerceAtLeast(1)).toInt()
            .coerceIn(600, 3600)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawColor(Color.WHITE)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        return bitmap
    }

    private suspend fun recogniseBitmap(bitmap: Bitmap): String =
        suspendCancellableCoroutine { continuation ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { result ->
                    recognizer.close()
                    continuation.resume(result.text)
                }
                .addOnFailureListener { error ->
                    recognizer.close()
                    continuation.resumeWithException(error)
                }
        }

    fun tidy(raw: String): String = raw
        .lineSequence()
        .map { it.replace(Regex("\\s+"), " ").trim() }
        .filter { it.isNotEmpty() }
        .joinToString("\n")
}
