package com.example.android

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.model.VoiceLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "RaphaelVoice"

class VoiceController(context: Context) {

    private val appContext = context.applicationContext
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _voiceAmplitude = MutableStateFlow(0f)
    val voiceAmplitude: StateFlow<Float> = _voiceAmplitude.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _availableFemaleVoices = MutableStateFlow<List<String>>(emptyList())
    val availableFemaleVoices: StateFlow<List<String>> = _availableFemaleVoices.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<String>>(emptyList())
    val availableVoices: StateFlow<List<String>> = _availableVoices.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    init {
        initTts()
    }

    private fun initTts() {
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _isSpeaking.value = true
                            _voiceAmplitude.value = 0.65f
                        }

                        override fun onDone(utteranceId: String?) {
                            _isSpeaking.value = false
                            _voiceAmplitude.value = 0f
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _isSpeaking.value = false
                            _voiceAmplitude.value = 0f
                        }
                    })
                    val allVoices = tts?.voices
                        ?.sortedBy { it.locale.toLanguageTag() }
                        ?.map { "${it.locale.toLanguageTag()} • ${it.name}" }
                        ?.distinct()
                        ?.take(20)
                        ?: emptyList()
                    _availableVoices.value = allVoices

                    val femaleNames = tts?.voices
                        ?.filter { voice ->
                            val n = voice.name.lowercase()
                            "female" in n || "sfg" in n || "iob" in n || "ena" in n || "hia" in n
                        }
                        ?.map { "${it.locale.toLanguageTag()} • ${it.name}" }
                        ?.take(8)
                        ?: emptyList()
                    _availableFemaleVoices.value = femaleNames
                } else {
                    Log.w(TAG, "TextToSpeech initialization returned status=$status")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize TextToSpeech", e)
        }
    }

    fun isSpeechRecognitionAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(appContext)

    fun startListening(
        language: VoiceLanguage,
        onResult: (String) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (!isSpeechRecognitionAvailable()) {
            val msg = "Android Speech Recognition service is not available on this device."
            _voiceError.value = msg
            onError(msg)
            return
        }
        stopListening()
        _voiceError.value = null
        _partialTranscript.value = ""

        try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                }

                override fun onBeginningOfSpeech() {
                    _isListening.value = true
                }

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _voiceAmplitude.value = normalized
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _isListening.value = false
                    _voiceAmplitude.value = 0f
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    _voiceAmplitude.value = 0f
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                        SpeechRecognizer.ERROR_CLIENT -> "Speech client stopped"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Network error during speech recognition"
                        SpeechRecognizer.ERROR_NO_MATCH -> "No speech matched. Try speaking clearly."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected before timeout"
                        else -> "Speech recognition error ($error)"
                    }
                    _voiceError.value = msg
                    onError(msg)
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    _voiceAmplitude.value = 0f
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val transcript = matches?.firstOrNull().orEmpty().trim()
                    if (transcript.isNotEmpty()) {
                        _partialTranscript.value = transcript
                        onResult(transcript)
                    } else {
                        onError("No speech recognized.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        _partialTranscript.value = partial
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            recognizer.startListening(intent)
        } catch (e: Exception) {
            _isListening.value = false
            val msg = e.localizedMessage ?: "Failed to start speech recognizer"
            _voiceError.value = msg
            onError(msg)
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            speechRecognizer = null
            _isListening.value = false
            _voiceAmplitude.value = 0f
        }
    }

    fun speak(
        text: String,
        language: VoiceLanguage,
        preferFemale: Boolean,
        speechRate: Float,
        pitch: Float,
        selectedVoiceName: String = "",
    ) {
        val cleanText = text
            .replace(Regex("```[\\s\\S]*?```"), " code block omitted. ")
            .replace(Regex("[*#`_]"), "")
            .replace("—", ", ")
            .replace("...", ", ")
            .replace("\n\n", ". ")
            .trim()
            .take(3500)
        if (cleanText.isBlank()) return
        val engine = tts ?: return
        if (!ttsReady) return

        val locale = Locale.forLanguageTag(language.localeTag)
        engine.language = locale
        val explicitVoice = selectedVoiceName.takeIf { it.isNotBlank() }?.let { chosen ->
            val rawName = chosen.substringAfter(" • ", chosen).trim()
            engine.voices?.firstOrNull { it.name == rawName || "${it.locale.toLanguageTag()} • ${it.name}" == chosen }
        }
        if (explicitVoice != null) {
            engine.voice = explicitVoice
        } else if (preferFemale) {
            val femaleVoice = engine.voices?.firstOrNull { voice ->
                val name = voice.name.lowercase()
                voice.locale.language == locale.language &&
                    ("female" in name || "sfg" in name || "iob" in name || "ena" in name || "hia" in name)
            } ?: engine.voices?.firstOrNull { voice ->
                val name = voice.name.lowercase()
                "female" in name || "sfg" in name || "iob" in name
            }
            if (femaleVoice != null) {
                engine.voice = femaleVoice
            }
        }
        engine.setSpeechRate(speechRate.coerceIn(0.6f, 1.8f))
        engine.setPitch(pitch.coerceIn(0.6f, 1.6f))
        engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun stopSpeaking() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        } finally {
            _isSpeaking.value = false
            _voiceAmplitude.value = 0f
        }
    }

    fun release() {
        stopListening()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        } finally {
            tts = null
            ttsReady = false
        }
    }
}
