package com.example.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class VoiceSpeechController(
    private val context: Context,
    private val onResultText: (String) -> Unit,
    private val onPartialText: (String) -> Unit = {},
    private val onErrorMessage: (String) -> Unit = {}
) {
    private var recognizer: SpeechRecognizer? = null
    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    val isAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening() {
        if (_isListening.value) {
            stopListening()
            return
        }
        if (!isAvailable) {
            onErrorMessage("On-device speech recognition isn't available on this device.")
            return
        }
        runCatching {
            val sr = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also { instance ->
                instance.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _isListening.value = true
                    }

                    override fun onBeginningOfSpeech() {
                        _isListening.value = true
                    }

                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        _isListening.value = false
                    }

                    override fun onError(error: Int) {
                        _isListening.value = false
                        val message = when (error) {
                            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                            SpeechRecognizer.ERROR_NETWORK,
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech recognition needs a network connection."
                            SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that — try speaking again."
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                            else -> "Voice input stopped."
                        }
                        if (error != SpeechRecognizer.ERROR_CLIENT) {
                            onErrorMessage(message)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        _isListening.value = false
                        val match = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                        if (match.isNotEmpty()) {
                            onResultText(match)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                        if (partial.isNotEmpty()) {
                            onPartialText(partial)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
                recognizer = instance
            }

            val intent = buildRecognizerIntent(Locale.getDefault())
            _isListening.value = true
            sr.startListening(intent)
        }.onFailure {
            _isListening.value = false
            onErrorMessage("Unable to start microphone input.")
        }
    }

    fun stopListening() {
        runCatching { recognizer?.stopListening() }
        _isListening.value = false
    }

    fun destroy() {
        runCatching {
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
        _isListening.value = false
    }

    companion object {
        fun buildRecognizerIntent(locale: Locale = Locale.getDefault()): Intent =
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale.toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your prompt...")
            }
    }
}

class RelayTtsController(
    context: Context
) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var ready = false

    private val _speakingMessageId = MutableStateFlow<String?>(null)
    val speakingMessageId: StateFlow<String?> = _speakingMessageId.asStateFlow()

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val engine = tts ?: return
            val langResult = engine.setLanguage(Locale.getDefault())
            ready = langResult != TextToSpeech.LANG_MISSING_DATA &&
                langResult != TextToSpeech.LANG_NOT_SUPPORTED
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _speakingMessageId.value = utteranceId
                }

                override fun onDone(utteranceId: String?) {
                    if (_speakingMessageId.value == utteranceId) {
                        _speakingMessageId.value = null
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    if (_speakingMessageId.value == utteranceId) {
                        _speakingMessageId.value = null
                    }
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    if (_speakingMessageId.value == utteranceId) {
                        _speakingMessageId.value = null
                    }
                }
            })
        }
    }

    fun toggleSpeak(messageId: String, rawText: String): Boolean {
        val engine = tts ?: return false
        if (_speakingMessageId.value == messageId) {
            stop()
            return true
        }
        if (!ready) {
            return false
        }
        val cleanText = cleanMarkdownForSpeech(rawText)
        if (cleanText.isBlank()) return false
        engine.stop()
        _speakingMessageId.value = messageId
        val result = engine.speak(cleanText.take(3800), TextToSpeech.QUEUE_FLUSH, null, messageId)
        if (result != TextToSpeech.SUCCESS) {
            _speakingMessageId.value = null
            return false
        }
        return true
    }

    fun stop() {
        runCatching { tts?.stop() }
        _speakingMessageId.value = null
    }

    fun shutdown() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
        ready = false
    }

    private fun cleanMarkdownForSpeech(input: String): String =
        input
            .replace(Regex("```[\\s\\S]*?```"), " code block omitted. ")
            .replace(Regex("[#*_`>\\[\\]]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
}
