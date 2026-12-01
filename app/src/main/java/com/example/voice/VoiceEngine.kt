package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale
import java.util.UUID

private const val TAG = "VoiceEngine"

data class VoiceEngineState(
    val isRecognitionAvailable: Boolean = false,
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val isTtsReady: Boolean = false,
    val activeVoiceName: String = "Clear Female Voice",
    val rmsNormalized: Float = 0f,
    val partialTranscript: String = "",
    val speakingMessageId: Long? = null,
    val errorMessage: String? = null
)

class VoiceEngine(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(
        VoiceEngineState(
            isRecognitionAvailable = SpeechRecognizer.isRecognitionAvailable(appContext)
        )
    )
    val state: StateFlow<VoiceEngineState> = _state.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var activeResultCallback: ((String) -> Unit)? = null

    init {
        initTextToSpeech()
    }

    private fun initTextToSpeech() {
        try {
            textToSpeech = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = textToSpeech
                    val targetLocale = Locale.getDefault()
                    val langResult = engine?.setLanguage(targetLocale)
                    val ready = langResult != TextToSpeech.LANG_MISSING_DATA &&
                        langResult != TextToSpeech.LANG_NOT_SUPPORTED

                    val selectedFemaleVoice = selectClearFemaleVoice(engine, targetLocale)
                    if (selectedFemaleVoice != null && engine != null) {
                        engine.voice = selectedFemaleVoice
                        Log.d(TAG, "Selected female TTS voice: ${selectedFemaleVoice.name}")
                    }
                    // Gentle clarity pitch adjustment for a crisp, natural female voice
                    engine?.setPitch(1.06f)

                    engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            mainHandler.post {
                                _state.update { it.copy(isSpeaking = true) }
                            }
                        }

                        override fun onDone(utteranceId: String?) {
                            mainHandler.post {
                                _state.update {
                                    it.copy(isSpeaking = false, speakingMessageId = null)
                                }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            mainHandler.post {
                                _state.update {
                                    it.copy(isSpeaking = false, speakingMessageId = null)
                                }
                            }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            mainHandler.post {
                                _state.update {
                                    it.copy(isSpeaking = false, speakingMessageId = null)
                                }
                            }
                        }
                    })
                    _state.update {
                        it.copy(
                            isTtsReady = ready,
                            activeVoiceName = "Clear Female Voice"
                        )
                    }
                } else {
                    Log.w(TAG, "TextToSpeech init failed with status=$status")
                    _state.update { it.copy(isTtsReady = false) }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize TextToSpeech", e)
            _state.update { it.copy(isTtsReady = false) }
        }
    }

    private fun selectClearFemaleVoice(engine: TextToSpeech?, locale: Locale): Voice? {
        val voices = runCatching { engine?.voices }.getOrNull() ?: return null
        val femaleHints = listOf(
            "female", "woman", "#female",
            "sfg", "iob", "iog", "tpf", "gba", "rjs", "ena", "enc", "afa", "f00",
            "samantha", "karen", "moira", "tessa", "veena", "victoria", "allison", "ava", "zoe"
        )
        val maleHints = listOf(
            "iom", "iol", "tpd", "gbb", "rjm", "enb", "daniel", "alex", "fred"
        )

        val candidates = voices.filter { voice ->
            voice.locale.language.equals(locale.language, ignoreCase = true) ||
                voice.locale.language.equals("en", ignoreCase = true)
        }.ifEmpty { voices.toList() }

        return candidates.maxByOrNull { voice ->
            val name = voice.name.lowercase(Locale.US)
            val features = voice.features?.joinToString(" ")?.lowercase(Locale.US).orEmpty()
            var score = 0
            if (voice.locale.language.equals(locale.language, ignoreCase = true)) score += 20
            if (voice.locale.country.equals(locale.country, ignoreCase = true)) score += 10
            if (!voice.isNetworkConnectionRequired) score += 15
            if (voice.quality >= Voice.QUALITY_HIGH) score += 12
            if (femaleHints.any { hint -> name.contains(hint) || features.contains(hint) }) {
                score += 100
            }
            val hasExplicitMale = (Regex("\\bmale\\b").containsMatchIn(name) ||
                Regex("\\bmale\\b").containsMatchIn(features) ||
                maleHints.any { name.contains(it) })
            if (hasExplicitMale) {
                score -= 120
            }
            score
        }
    }

    fun startListening(onFinalResult: (String) -> Unit) {
        mainHandler.post {
            stopSpeakingInternal()
            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                _state.update {
                    it.copy(
                        isRecognitionAvailable = false,
                        isListening = false,
                        errorMessage = "Speech recognition service is not available on this device."
                    )
                }
                return@post
            }

            activeResultCallback = onFinalResult
            _state.update {
                it.copy(
                    isRecognitionAvailable = true,
                    isListening = true,
                    partialTranscript = "",
                    rmsNormalized = 0f,
                    errorMessage = null
                )
            }

            try {
                speechRecognizer?.destroy()
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                    setRecognitionListener(createListener())
                }
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Unable to start SpeechRecognizer", e)
                _state.update {
                    it.copy(
                        isListening = false,
                        rmsNormalized = 0f,
                        errorMessage = e.localizedMessage ?: "Could not start microphone."
                    )
                }
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
            } catch (e: Exception) {
                Log.w(TAG, "stopListening ignored", e)
            }
            _state.update {
                it.copy(isListening = false, rmsNormalized = 0f)
            }
        }
    }

    fun speak(text: String, speechRate: Float = 1.0f, messageId: Long? = null) {
        val cleanText = text
            .replace(Regex("\\[Sample response[^\\]]*\\]"), "")
            .replace(Regex("\\(Sample response[^)]*\\)"), "")
            .replace("**", "")
            .replace("*", "")
            .replace("#", "")
            .replace("•", "")
            .trim()
        if (cleanText.isBlank()) return

        mainHandler.post {
            if (!_state.value.isTtsReady) {
                _state.update {
                    it.copy(errorMessage = "Text-to-speech engine is not ready on this device.")
                }
                return@post
            }
            textToSpeech?.setSpeechRate(speechRate.coerceIn(0.75f, 1.5f))
            textToSpeech?.setPitch(1.06f)
            val utteranceId = UUID.randomUUID().toString()
            _state.update {
                it.copy(
                    isSpeaking = true,
                    speakingMessageId = messageId,
                    errorMessage = null
                )
            }
            textToSpeech?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            stopSpeakingInternal()
        }
    }

    private fun stopSpeakingInternal() {
        try {
            textToSpeech?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "stopSpeaking failed", e)
        }
        _state.update { it.copy(isSpeaking = false, speakingMessageId = null) }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private fun createListener(): RecognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _state.update { it.copy(isListening = true, errorMessage = null) }
        }

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            _state.update { it.copy(rmsNormalized = normalized) }
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _state.update { it.copy(isListening = false, rmsNormalized = 0f) }
        }

        override fun onError(error: Int) {
            val message = when (error) {
                SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap the mic and try again."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Tap the mic when ready."
                SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech recognition network unavailable."
                SpeechRecognizer.ERROR_CLIENT -> null
                else -> "Speech recognition error ($error)."
            }
            _state.update {
                it.copy(
                    isListening = false,
                    rmsNormalized = 0f,
                    errorMessage = message
                )
            }
        }

        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val transcript = matches?.firstOrNull()?.trim().orEmpty()
            _state.update {
                it.copy(
                    isListening = false,
                    rmsNormalized = 0f,
                    partialTranscript = transcript
                )
            }
            if (transcript.isNotBlank()) {
                activeResultCallback?.invoke(transcript)
            }
            activeResultCallback = null
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (partial.isNotBlank()) {
                _state.update { it.copy(partialTranscript = partial) }
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    fun release() {
        mainHandler.post {
            try {
                speechRecognizer?.destroy()
                speechRecognizer = null
                textToSpeech?.stop()
                textToSpeech?.shutdown()
                textToSpeech = null
            } catch (e: Exception) {
                Log.w(TAG, "Error releasing VoiceEngine", e)
            }
        }
    }
}
