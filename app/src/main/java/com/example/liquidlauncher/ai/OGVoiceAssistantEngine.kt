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
    private var silenceTimeoutJob: Job? = null

    private val _isActiveCommandListening = MutableStateFlow(false)
    val isActiveCommandListening = _isActiveCommandListening.asStateFlow()

    private val _liveTranscript = MutableStateFlow("")
    val liveTranscript = _liveTranscript.asStateFlow()

    private val _voiceAmplitude = MutableStateFlow(0f)
    val voiceAmplitude = _voiceAmplitude.asStateFlow()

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
     * One-shot voice capture with automatic 5-second silence shutoff so the mic never stays stuck ON.
     */
    fun startActiveListening(context: Context, onFinalQuery: (String) -> Unit) {
        stopListening()
        stopSpeaking()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) return

        _isActiveCommandListening.value = true
        _liveTranscript.value = ""

        // Hard auto-disable timer if no sound or action occurs within 5 seconds
        silenceTimeoutJob?.cancel()
        silenceTimeoutJob = scope.launch {
            delay(5000L)
            if (_isActiveCommandListening.value && _liveTranscript.value.isBlank()) {
                stopListening()
            }
        }

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {
                    silenceTimeoutJob?.cancel()
                }
                override fun onRmsChanged(rmsdB: Float) {
                    _voiceAmplitude.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                }
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    _voiceAmplitude.value = 0f
                }

                override fun onError(error: Int) {
                    stopListening()
                }

                override fun onResults(results: Bundle?) {
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim() ?: ""
                    stopListening()
                    if (spoken.isNotBlank()) {
                        _liveTranscript.value = spoken
                        onFinalQuery(spoken)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull() ?: return
                    if (partial.isNotBlank()) {
                        _liveTranscript.value = partial
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        runCatching { speechRecognizer?.startListening(intent) }.onFailure { stopListening() }
    }

    fun stopListening() {
        silenceTimeoutJob?.cancel()
        _isActiveCommandListening.value = false
        _voiceAmplitude.value = 0f
        runCatching {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }

    fun stopAll() {
        stopListening()
        stopSpeaking()
    }
}
