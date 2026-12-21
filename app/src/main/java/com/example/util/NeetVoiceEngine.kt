package com.example.util

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.ReaderVoiceLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class NeetVoiceEngine(context: Context) {

    private var tts: TextToSpeech? = null
    private var isReady = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _speakingLineIndex = MutableStateFlow(-1)
    val speakingLineIndex: StateFlow<Int> = _speakingLineIndex.asStateFlow()

    private val _speechRate = MutableStateFlow(1.0f)
    val speechRate: StateFlow<Float> = _speechRate.asStateFlow()

    private val _voiceStatus = MutableStateFlow("Preparing voice...")
    val voiceStatus: StateFlow<String> = _voiceStatus.asStateFlow()

    private var onLineCompletedCallback: ((Int) -> Unit)? = null
    private var onExplanationDoneCallback: (() -> Unit)? = null
    private var expectedExplainLastId: String = ""

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isReady = true
                setVoiceLanguage(ReaderVoiceLanguage.ENGLISH)
                _voiceStatus.value = "Voice ready"
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        val id = utteranceId.orEmpty()
                        when {
                            id.startsWith("line_") -> {
                                _isSpeaking.value = false
                                val idx = id.removePrefix("line_").toIntOrNull() ?: return
                                onLineCompletedCallback?.invoke(idx)
                            }
                            id == expectedExplainLastId && expectedExplainLastId.isNotEmpty() -> {
                                _isSpeaking.value = false
                                expectedExplainLastId = ""
                                onExplanationDoneCallback?.invoke()
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                        _voiceStatus.value = "Voice playback error"
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _isSpeaking.value = false
                        Log.w("NeetVoiceEngine", "TTS error code=$errorCode for $utteranceId")
                        _voiceStatus.value = "Voice playback error"
                    }
                })
            } else {
                isReady = false
                _voiceStatus.value = "Text-to-Speech unavailable on device"
            }
        }
    }

    /**
     * Configures the Android TTS voice for any BCP-47 language tag (e.g. hi-IN, mr-IN, ta-IN,
     * bn-IN, te-IN, es-ES, fr-FR, en-IN) with graceful fallback when a device lacks that voice pack.
     */
    fun setVoiceLanguage(language: ReaderVoiceLanguage) {
        val engine = tts ?: return
        if (!isReady) return
        val requested = Locale.forLanguageTag(language.bcp47Tag)
        val res = engine.setLanguage(requested)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            val langOnly = Locale.forLanguageTag(language.bcp47Tag.substringBefore("-"))
            val langOnlyRes = engine.setLanguage(langOnly)
            if (langOnlyRes == TextToSpeech.LANG_MISSING_DATA || langOnlyRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                val enIn = engine.setLanguage(Locale.forLanguageTag("en-IN"))
                if (enIn == TextToSpeech.LANG_MISSING_DATA || enIn == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.US)
                }
                _voiceStatus.value = "${language.displayName} voice pack not installed on device — using fallback voice"
            } else {
                _voiceStatus.value = "Voice: ${language.displayName}"
            }
        } else {
            _voiceStatus.value = "Voice: ${language.displayName}"
        }
    }

    fun cycleSpeed(): Float {
        val next = when (_speechRate.value) {
            0.85f -> 1.0f
            1.0f -> 1.25f
            else -> 0.85f
        }
        _speechRate.value = next
        tts?.setSpeechRate(next)
        return next
    }

    fun speakLine(
        index: Int,
        text: String,
        language: ReaderVoiceLanguage,
        onCompleted: (Int) -> Unit,
    ) {
        val engine = tts ?: return
        if (!isReady) {
            _voiceStatus.value = "Voice engine is still warming up..."
            return
        }
        expectedExplainLastId = ""
        onExplanationDoneCallback = null
        onLineCompletedCallback = onCompleted
        setVoiceLanguage(language)
        engine.setSpeechRate(_speechRate.value)
        _speakingLineIndex.value = index
        _isSpeaking.value = true
        val cleaned = sanitizeForSpeech(text)
        engine.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, "line_$index")
    }

    /**
     * Speaks a potentially long professor explanation cleanly by splitting on sentence
     * boundaries (including Hindi danda "।") and queueing chunks via QUEUE_ADD so Android TTS
     * never silently truncates deep explanations.
     */
    fun speakExplanation(
        text: String,
        language: ReaderVoiceLanguage,
        onDone: () -> Unit = {},
    ) {
        val engine = tts ?: return
        if (!isReady) {
            _voiceStatus.value = "Voice engine unavailable"
            return
        }
        onLineCompletedCallback = null
        onExplanationDoneCallback = onDone
        setVoiceLanguage(language)
        engine.setSpeechRate(_speechRate.value)

        val chunks = splitIntoSpeakableChunks(sanitizeForSpeech(text))
        if (chunks.isEmpty()) {
            onDone()
            return
        }
        _isSpeaking.value = true
        val batchToken = System.currentTimeMillis()
        expectedExplainLastId = "explain_${batchToken}_${chunks.lastIndex}"
        chunks.forEachIndexed { idx, chunk ->
            val mode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(chunk, mode, null, "explain_${batchToken}_$idx")
        }
    }

    fun stop() {
        onLineCompletedCallback = null
        onExplanationDoneCallback = null
        expectedExplainLastId = ""
        _isSpeaking.value = false
        tts?.stop()
    }

    fun release() {
        stop()
        tts?.shutdown()
        tts = null
    }

    private fun splitIntoSpeakableChunks(cleaned: String, maxChunkLen: Int = 380): List<String> {
        if (cleaned.isBlank()) return emptyList()
        if (cleaned.length <= maxChunkLen) return listOf(cleaned)
        val sentences = cleaned.split(Regex("(?<=[.!?।])\\s+"))
        val chunks = mutableListOf<String>()
        val current = StringBuilder()
        for (sentence in sentences) {
            val trimmed = sentence.trim()
            if (trimmed.isEmpty()) continue
            if (current.isEmpty()) {
                if (trimmed.length <= maxChunkLen) {
                    current.append(trimmed)
                } else {
                    trimmed.chunked(maxChunkLen).forEach { chunks.add(it) }
                }
            } else if (current.length + trimmed.length + 1 <= maxChunkLen) {
                current.append(' ').append(trimmed)
            } else {
                chunks.add(current.toString())
                current.clear()
                if (trimmed.length <= maxChunkLen) {
                    current.append(trimmed)
                } else {
                    trimmed.chunked(maxChunkLen).forEach { chunks.add(it) }
                }
            }
        }
        if (current.isNotEmpty()) {
            chunks.add(current.toString())
        }
        return chunks
    }

    private fun sanitizeForSpeech(raw: String): String =
        raw.replace("**", "")
            .replace("*", "")
            .replace("`", "")
            .replace("#", "")
            .replace("•", ". ")
            .replace("→", " leads to ")
            .replace("≠", " is not equal to ")
            .replace("⁻", " minus ")
            .replace(Regex("\\s+"), " ")
            .trim()
}
