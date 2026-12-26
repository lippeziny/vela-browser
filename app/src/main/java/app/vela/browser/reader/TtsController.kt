// language: Kotlin, file: TtsController.kt
package app.vela.browser.reader

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class TtsController(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pendingText: String? = null
    private var pendingRate = 1f
    private var chunks: List<String> = emptyList()
    private var chunkIndex = 0
    private var totalChars = 0
    private var spokenChars = 0
    private val main = Handler(Looper.getMainLooper())

    private val _speaking = MutableStateFlow(false)
    val speaking: StateFlow<Boolean> = _speaking.asStateFlow()
    private val _progress = MutableStateFlow(0f)
    val progress: StateFlow<Float> = _progress.asStateFlow()
    private val _currentTitle = MutableStateFlow("")
    val currentTitle: StateFlow<String> = _currentTitle.asStateFlow()

    private fun initEngineIfNeeded() {
        if (tts != null) return
        tts = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                val engine = tts ?: return@TextToSpeech
                engine.language = if (Locale.getDefault().language == "pt") Locale("pt", "BR") else Locale.getDefault()
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        main.post {
                            chunkIndex++
                            if (chunkIndex < chunks.size) speakNext() else finish()
                        }
                    }
                    override fun onError(utteranceId: String?) {
                        main.post { finish() }
                    }
                    override fun onError(utteranceId: String?, errorCode: Int) {
                        main.post { finish() }
                    }
                })
                if (pendingText != null) startSpeaking()
            }
        }
    }

    fun speak(text: String, rate: Float, title: String = "") {
        pendingText = text
        pendingRate = rate
        _currentTitle.value = title
        initEngineIfNeeded()
        if (ready) startSpeaking()
    }

    private fun startSpeaking() {
        val text = pendingText?.trim().orEmpty()
        if (text.isEmpty()) {
            finish()
            return
        }
        chunks = splitIntoChunks(text)
        totalChars = text.length
        spokenChars = 0
        chunkIndex = 0
        _speaking.value = true
        _progress.value = 0f
        tts?.setSpeechRate(pendingRate.coerceIn(0.5f, 3.0f))
        speakNext()
    }

    private fun speakNext() {
        val engine = tts ?: return
        val chunk = chunks.getOrNull(chunkIndex) ?: run { finish(); return }
        _progress.value = (spokenChars.toFloat() / totalChars.coerceAtLeast(1)).coerceIn(0f, 1f)
        engine.speak(chunk, TextToSpeech.QUEUE_FLUSH, null, "vela-tts-$chunkIndex")
        spokenChars += chunk.length
    }

    fun stop() {
        tts?.stop()
        finish()
    }

    private fun finish() {
        _speaking.value = false
        chunkIndex = chunks.size
        pendingText = null
    }

    fun setRate(rate: Float) {
        pendingRate = rate
        tts?.setSpeechRate(rate.coerceIn(0.5f, 3.0f))
    }

    fun shutdown() {
        try { tts?.stop() } catch (_: Exception) {}
        try { tts?.shutdown() } catch (_: Exception) {}
        tts = null
        ready = false
        _speaking.value = false
    }

    private fun splitIntoChunks(text: String, maxChars: Int = 3000): List<String> {
        if (text.length <= maxChars) return listOf(text)
        val result = mutableListOf<String>()
        var start = 0
        while (start < text.length) {
            var end = minOf(start + maxChars, text.length)
            if (end < text.length) {
                val cut = text.lastIndexOfAny(charArrayOf('.', '!', '?', '\n'), end)
                if (cut > start + maxChars / 2) end = cut + 1
            }
            result.add(text.substring(start, end).trim())
            start = end
        }
        return result.filter { it.isNotEmpty() }
    }
}
