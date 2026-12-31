package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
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

    private val _isBanglaVoiceMissing = MutableStateFlow(false)
    val isBanglaVoiceMissing: StateFlow<Boolean> = _isBanglaVoiceMissing.asStateFlow()

    private val _ttsStatusMessage = MutableStateFlow("Initializing voice engine…")
    val ttsStatusMessage: StateFlow<String> = _ttsStatusMessage.asStateFlow()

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
            checkBanglaAvailability()
        } else {
            ttsReady = false
            _ttsStatusMessage.value = "TTS engine unavailable on this device."
        }
    }

    fun checkBanglaAvailability() {
        val engine = tts ?: return
        if (!ttsReady) return
        val bd = engine.isLanguageAvailable(Locale.forLanguageTag("bn-BD"))
        val ind = engine.isLanguageAvailable(Locale.forLanguageTag("bn-IN"))
        val hasBangla = bd >= TextToSpeech.LANG_AVAILABLE || ind >= TextToSpeech.LANG_AVAILABLE
        _isBanglaVoiceMissing.value = !hasBangla
        _ttsStatusMessage.value = if (hasBangla) {
            val tag = if (bd >= TextToSpeech.LANG_AVAILABLE) "bn-BD" else "bn-IN"
            "Voice ready · Bangla ($tag) & Multilingual active"
        } else {
            "Bangla voice pack missing · Install via TTS Settings"
        }
    }

    fun openTtsSettings(): Boolean {
        val candidates = listOf(
            Intent("com.android.settings.TTS_SETTINGS"),
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val launched = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (launched) return true
        }
        return false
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
        pitch: Float = 1.25f,
        rate: Float = 1.0f
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        mainHandler.post {
            val engine = tts ?: return@post
            if (!ttsReady) return@post

            val targetLocales = resolveLocaleCandidates(clean, languageCode)
            var activeLocale: Locale? = null
            for (candidate in targetLocales) {
                val res = engine.setLanguage(candidate)
                if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                    activeLocale = candidate
                    break
                }
            }

            if (activeLocale == null) {
                val needsBangla = targetLocales.any { it.language == "bn" }
                if (needsBangla) {
                    _isBanglaVoiceMissing.value = true
                    _ttsStatusMessage.value = "Bangla voice pack missing · Install via TTS Settings"
                }
                engine.language = Locale.US
                activeLocale = Locale.US
            } else if (activeLocale.language == "bn") {
                _isBanglaVoiceMissing.value = false
                _ttsStatusMessage.value = "Speaking in Bangla (${activeLocale.toLanguageTag()})"
            } else {
                _ttsStatusMessage.value = "Speaking in ${activeLocale.displayLanguage} (${activeLocale.toLanguageTag()})"
            }

            // Pick the best matching female voice on the device for a cute tone.
            runCatching {
                val bestVoice = pickBestFemaleVoice(engine.voices.orEmpty(), activeLocale)
                if (bestVoice != null) {
                    engine.voice = bestVoice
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

    private fun resolveLocaleCandidates(text: String, hintCode: String): List<Locale> {
        val hasBengali = text.any { it in '\u0980'..'\u09FF' }
        val hasDevanagari = text.any { it in '\u0900'..'\u097F' }
        val hasJapanese = text.any { it in '\u3040'..'\u30FF' || it in '\u4E00'..'\u9FFF' }
        val hasKorean = text.any { it in '\uAC00'..'\uD7AF' }
        val hasArabic = text.any { it in '\u0600'..'\u06FF' }
        val hasCyrillic = text.any { it in '\u0400'..'\u04FF' }
        val hasThai = text.any { it in '\u0E00'..'\u0E7F' }

        val list = mutableListOf<Locale>()
        when {
            hasBengali -> {
                list.add(Locale.forLanguageTag("bn-BD"))
                list.add(Locale.forLanguageTag("bn-IN"))
            }
            hasDevanagari -> list.add(Locale.forLanguageTag("hi-IN"))
            hasJapanese -> list.add(Locale.forLanguageTag("ja-JP"))
            hasKorean -> list.add(Locale.forLanguageTag("ko-KR"))
            hasArabic -> {
                list.add(Locale.forLanguageTag("ar-SA"))
                list.add(Locale.forLanguageTag("ar-EG"))
            }
            hasCyrillic -> list.add(Locale.forLanguageTag("ru-RU"))
            hasThai -> list.add(Locale.forLanguageTag("th-TH"))
            hintCode.isNotBlank() && hintCode != "auto" -> {
                val parsed = Locale.forLanguageTag(hintCode)
                list.add(parsed)
                if (parsed.language == "bn") {
                    list.add(Locale.forLanguageTag("bn-BD"))
                    list.add(Locale.forLanguageTag("bn-IN"))
                }
            }
            else -> list.add(Locale.forLanguageTag("en-US"))
        }
        if (list.none { it.language == "en" }) {
            list.add(Locale.US)
        }
        return list
    }

    private fun pickBestFemaleVoice(voices: Set<Voice>, targetLocale: Locale): Voice? {
        val femaleHints = listOf(
            "female", "woman", "sfg", "iom", "iol", "tpf", "bna", "bnb",
            "bn-bd-x-ban", "bn-in-x-bnf", "hi-in-x-hia", "hi-in-x-hic",
            "en-us-x-sfg", "en-us-x-tpf", "en-us-x-iob", "en-gb-x-gba",
            "ja-jp-x-jab", "enf", "hif", "jaf", "#female"
        )
        val maleHints = listOf("male", "man", "bar", "iom-local" /* keep generic neutral */)

        return voices
            .filter { it.locale.language.equals(targetLocale.language, ignoreCase = true) }
            .maxByOrNull { voice ->
                var score = 0
                val lowerName = voice.name.lowercase(Locale.ROOT)
                val lowerFeatures = voice.features.joinToString(" ").lowercase(Locale.ROOT)
                if (voice.locale.country.equals(targetLocale.country, ignoreCase = true)) {
                    score += 40
                }
                if (femaleHints.any { lowerName.contains(it) || lowerFeatures.contains(it) }) {
                    score += 100
                }
                if (lowerName.contains("-male") || lowerName.contains("#male") || lowerFeatures.contains("male")) {
                    if (!lowerName.contains("female") && !lowerFeatures.contains("female")) {
                        score -= 80
                    }
                }
                if (maleHints.any { it == "male" && lowerName.contains("male") && !lowerName.contains("female") }) {
                    score -= 40
                }
                if (!voice.isNetworkConnectionRequired) {
                    score += 15
                }
                score += (voice.quality / 50)
                score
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
