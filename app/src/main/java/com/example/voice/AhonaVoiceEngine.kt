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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.math.abs

class AhonaVoiceEngine(
    private val context: Context,
    private val onSpeechResult: (String) -> Unit,
    private val onSpeechError: (String) -> Unit,
    private val onListeningChanged: (Boolean) -> Unit,
    private val onSpeakingChanged: (Boolean) -> Unit
) : TextToSpeech.OnInitListener {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var isListeningInternal = false

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private var pulseRunnable: Runnable? = null

    init {
        mainHandler.post {
            tts = TextToSpeech(context.applicationContext, this)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    mainHandler.post {
                        onSpeakingChanged(true)
                        startSpeakingPulse()
                    }
                }

                override fun onDone(utteranceId: String?) {
                    mainHandler.post {
                        stopSpeakingPulse()
                        onSpeakingChanged(false)
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    mainHandler.post {
                        stopSpeakingPulse()
                        onSpeakingChanged(false)
                    }
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    mainHandler.post {
                        stopSpeakingPulse()
                        onSpeakingChanged(false)
                    }
                }
            })
        }
    }

    fun isSpeechRecognitionAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(languageTag: String = "auto") {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                onSpeechError("Speech recognition service is unavailable on this device. You can type below.")
                return@post
            }
            stopSpeaking()
            destroyRecognizer()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListeningInternal = true
                    _partialText.value = ""
                    onListeningChanged(true)
                }

                override fun onBeginningOfSpeech() {
                    _amplitude.value = 0.25f
                }

                override fun onRmsChanged(rmsdB: Float) {
                    // Typical rmsdB ranges from -2 to 10; normalize softly to 0..1
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _amplitude.value = normalized
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _amplitude.value = 0.1f
                }

                override fun onError(error: Int) {
                    isListeningInternal = false
                    _amplitude.value = 0f
                    onListeningChanged(false)
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Network issue during speech recognition."
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap the eye to try again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech engine busy. Try again."
                        else -> "Voice input error ($error)."
                    }
                    onSpeechError(msg)
                }

                override fun onResults(results: Bundle?) {
                    isListeningInternal = false
                    _amplitude.value = 0f
                    onListeningChanged(false)
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val spoken = matches?.firstOrNull()?.trim().orEmpty()
                    _partialText.value = ""
                    if (spoken.isNotBlank()) {
                        onSpeechResult(spoken)
                    } else {
                        onSpeechError("No speech recognized.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (text.isNotBlank()) {
                        _partialText.value = text
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                if (languageTag != "auto" && languageTag.isNotBlank()) {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                } else {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                }
            }
            runCatching { recognizer.startListening(intent) }
                .onFailure {
                    isListeningInternal = false
                    onListeningChanged(false)
                    onSpeechError("Could not start microphone: ${it.localizedMessage}")
                }
        }
    }

    fun stopListening() {
        mainHandler.post {
            if (isListeningInternal) {
                runCatching { speechRecognizer?.stopListening() }
                isListeningInternal = false
                _amplitude.value = 0f
                onListeningChanged(false)
            }
        }
    }

    fun speak(
        text: String,
        languageCode: String,
        pitch: Float,
        rate: Float
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        mainHandler.post {
            val engine = tts ?: return@post
            if (!ttsReady) return@post

            val locale = resolveLocale(clean, languageCode)
            val langResult = engine.setLanguage(locale)
            if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.language = Locale.US
            }

            // Pick a soft female voice matching the locale when available on device.
            runCatching {
                val voices = engine.voices.orEmpty()
                val femaleCandidate = voices.firstOrNull { voice ->
                    voice.locale.language == engine.voice?.locale?.language &&
                        (voice.name.contains("female", ignoreCase = true) ||
                            voice.name.contains("sfg", ignoreCase = true) ||
                            voice.name.contains("iom", ignoreCase = true) ||
                            voice.name.contains("iol", ignoreCase = true) ||
                            voice.name.contains("tpf", ignoreCase = true) ||
                            voice.name.contains("bna", ignoreCase = true) ||
                            voice.name.contains("enf", ignoreCase = true))
                }
                if (femaleCandidate != null) {
                    engine.voice = femaleCandidate
                }
            }

            engine.setPitch(pitch.coerceIn(0.6f, 1.8f))
            engine.setSpeechRate(rate.coerceIn(0.6f, 1.6f))
            engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "ahona_${System.nanoTime()}")
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            runCatching { tts?.stop() }
            stopSpeakingPulse()
            onSpeakingChanged(false)
        }
    }

    private fun resolveLocale(text: String, hintCode: String): Locale {
        // Detect script automatically so Bangla/Hindi/Japanese always sound natural.
        val hasBengali = text.any { it in '\u0980'..'\u09FF' }
        val hasDevanagari = text.any { it in '\u0900'..'\u097F' }
        val hasJapanese = text.any { it in '\u3040'..'\u30FF' || it in '\u4E00'..'\u9FFF' }
        val hasArabic = text.any { it in '\u0600'..'\u06FF' }
        return when {
            hasBengali -> Locale.forLanguageTag("bn-BD")
            hasDevanagari -> Locale.forLanguageTag("hi-IN")
            hasJapanese -> Locale.JAPANESE
            hasArabic -> Locale.forLanguageTag("ar-SA")
            hintCode.isNotBlank() && hintCode != "auto" -> Locale.forLanguageTag(hintCode)
            else -> Locale.getDefault()
        }
    }

    private fun startSpeakingPulse() {
        stopSpeakingPulse()
        var phase = 0.0
        val runnable = object : Runnable {
            override fun run() {
                phase += 0.42
                val primary = abs(kotlin.math.sin(phase)).toFloat()
                val harmonic = abs(kotlin.math.sin(phase * 2.3)).toFloat()
                _amplitude.value = (0.35f + 0.45f * primary + 0.2f * harmonic).coerceIn(0f, 1f)
                mainHandler.postDelayed(this, 60L)
            }
        }
        pulseRunnable = runnable
        mainHandler.post(runnable)
    }

    private fun stopSpeakingPulse() {
        pulseRunnable?.let { mainHandler.removeCallbacks(it) }
        pulseRunnable = null
        _amplitude.value = 0f
    }

    private fun destroyRecognizer() {
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
    }

    fun release() {
        mainHandler.post {
            stopSpeakingPulse()
            destroyRecognizer()
            runCatching {
                tts?.stop()
                tts?.shutdown()
            }
            tts = null
        }
    }
}
