package com.arsdportal.ui.components

import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

class SpeechReaderHolder(
    private val context: android.content.Context
) {
    var isSpeaking by mutableStateOf(false)
        private set
    var isReady by mutableStateOf(false)
        private set

    private var tts: TextToSpeech? = null
    private var pendingText: String? = null

    private fun ensureEngine() {
        if (tts != null) return
        val appCtx = context.applicationContext
        tts = TextToSpeech(appCtx) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                val chosen = Locale("en", "IN")
                val res = engine.setLanguage(chosen)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.getDefault())
                }
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        isSpeaking = true
                    }

                    override fun onDone(utteranceId: String?) {
                        if (utteranceId == LAST_CHUNK_ID) {
                            isSpeaking = false
                        }
                    }

                    @Deprecated("Required for older Android APIs")
                    override fun onError(utteranceId: String?) {
                        isSpeaking = false
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        isSpeaking = false
                    }
                })
                isReady = true
                pendingText?.let { queued ->
                    pendingText = null
                    speakInternal(queued)
                }
            }
        }
    }

    fun speak(rawText: String) {
        val cleaned = rawText.replace(Regex("\\s+"), " ").trim()
        if (cleaned.isBlank()) return
        ensureEngine()
        if (!isReady) {
            pendingText = cleaned
            isSpeaking = true
            return
        }
        speakInternal(cleaned)
    }

    private fun speakInternal(cleaned: String) {
        val engine = tts ?: return
        val maxLen = TextToSpeech.getMaxSpeechInputLength().coerceIn(500, 3500)
        val chunks = ArrayList<String>()
        var idx = 0
        while (idx < cleaned.length) {
            var end = (idx + maxLen).coerceAtMost(cleaned.length)
            if (end < cleaned.length) {
                val breakAt = cleaned.lastIndexOf(' ', end)
                if (breakAt > idx + 120) end = breakAt
            }
            chunks.add(cleaned.substring(idx, end).trim())
            idx = end
        }
        if (chunks.isEmpty()) return
        isSpeaking = true
        chunks.forEachIndexed { i, chunk ->
            val mode = if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val uid = if (i == chunks.lastIndex) LAST_CHUNK_ID else "chunk_$i"
            engine.speak(chunk, mode, null, uid)
        }
    }

    fun stop() {
        pendingText = null
        isSpeaking = false
        runCatching { tts?.stop() }
    }

    fun release() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
        isReady = false
    }

    companion object {
        private const val LAST_CHUNK_ID = "arsd_tts_end"
    }
}

@Composable
fun rememberSpeechReader(): SpeechReaderHolder {
    val context = LocalContext.current
    val holder = remember(context) { SpeechReaderHolder(context) }
    DisposableEffect(holder) {
        onDispose { holder.release() }
    }
    return holder
}
