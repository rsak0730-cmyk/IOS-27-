package com.example.liquidlauncher.ai

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

object OGVoiceAssistantEngine {

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private val scope = CoroutineScope(Dispatchers.Main + Job())

    private val _isWakeWordListening = MutableStateFlow(false)
    val isWakeWordListening = _isWakeWordListening.asStateFlow()

    private val _isActiveCommandListening = MutableStateFlow(false)
    val isActiveCommandListening = _isActiveCommandListening.asStateFlow()

    private val _liveTranscript = MutableStateFlow("")
    val liveTranscript = _liveTranscript.asStateFlow()

    private val _voiceAmplitude = MutableStateFlow(0f)
    val voiceAmplitude = _voiceAmplitude.asStateFlow()

    private var onWakeTriggeredCallback: ((String) -> Unit)? = null

    fun initTts(context: Context) {
        if (tts != null) return
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
                tts?.setSpeechRate(1.04f)
            }
        }
    }

    fun speak(text: String) {
        val cleanText = text.replace(Regex("[*#`•]"), "").trim()
        tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "og_utterance")
    }

    fun stopSpeaking() {
        tts?.stop()
    }

    /**
     * Starts passive "Hey OG" wake-word loop (Gemini-style).
     */
    fun startWakeWordLoop(context: Context, onWakeDetected: (initialCommand: String) -> Unit) {
        onWakeTriggeredCallback = onWakeDetected
        if (!SpeechRecognizer.isRecognitionAvailable(context)) return
        _isWakeWordListening.value = true
        beginRecognitionSession(context, activeMode = false)
    }

    /**
     * Starts active voice capture when the user taps the mic or says "Hey OG".
     */
    fun startActiveListening(context: Context, onFinalQuery: (String) -> Unit) {
        stopSpeaking()
        onWakeTriggeredCallback = onFinalQuery
        _isActiveCommandListening.value = true
        beginRecognitionSession(context, activeMode = true)
    }

    private fun beginRecognitionSession(context: Context, activeMode: Boolean) {
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {
                    _voiceAmplitude.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                }
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    _voiceAmplitude.value = 0f
                }

                override fun onError(error: Int) {
                    _voiceAmplitude.value = 0f
                    if (activeMode) {
                        _isActiveCommandListening.value = false
                    }
                    if (_isWakeWordListening.value) {
                        scope.launch {
                            delay(600L)
                            beginRecognitionSession(context, activeMode = false)
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim() ?: ""

                    if (activeMode) {
                        _isActiveCommandListening.value = false
                        _liveTranscript.value = spoken
                        if (spoken.isNotBlank()) {
                            onWakeTriggeredCallback?.invoke(spoken)
                        }
                        if (_isWakeWordListening.value) {
                            scope.launch {
                                delay(1200L)
                                beginRecognitionSession(context, activeMode = false)
                            }
                        }
                    } else {
                        val lower = spoken.lowercase()
                        if ("hey og" in lower || "ok og" in lower || lower == "og") {
                            val trailingCommand = lower
                                .substringAfter("og")
                                .trim()
                            onWakeTriggeredCallback?.invoke(trailingCommand)
                        }
                        if (_isWakeWordListening.value) {
                            scope.launch {
                                delay(400L)
                                beginRecognitionSession(context, activeMode = false)
                            }
                        }
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull() ?: return
                    if (activeMode) {
                        _liveTranscript.value = partial
                    } else if (partial.lowercase().contains("hey og")) {
                        onWakeTriggeredCallback?.invoke("")
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        runCatching { speechRecognizer?.startListening(intent) }
    }

    fun stopAll() {
        _isWakeWordListening.value = false
        _isActiveCommandListening.value = false
        speechRecognizer?.destroy()
        speechRecognizer = null
    }
}
