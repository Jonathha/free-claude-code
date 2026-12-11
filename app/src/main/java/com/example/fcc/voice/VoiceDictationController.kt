package com.example.fcc.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class VoiceDictationState(
    val isListening: Boolean = false,
    val liveText: String? = null,
    val voiceLevel: Float = 0f,
    val errorMessage: String? = null,
)

/**
 * Production-grade streaming voice dictation controller using Android's SpeechRecognizer
 * with partial results, two-tier text stabilization (committed + live partial hypothesis),
 * RMS audio-level smoothing, and seamless pause recovery until stopped.
 */
class VoiceDictationController(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(VoiceDictationState())
    val state: StateFlow<VoiceDictationState> = _state.asStateFlow()

    private var recognizer: SpeechRecognizer? = null
    private var wantContinuous = false
    private var committedText = ""
    private var livePartialText = ""
    private var lastEmitMs = 0L
    private var smoothedRms = 0f
    private var busyRetryCount = 0

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(appContext)

    fun startListening(initialDraft: String) {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                _state.value = VoiceDictationState(
                    isListening = false,
                    errorMessage = "Reconhecimento de voz não disponível neste dispositivo.",
                )
                return@post
            }
            mainHandler.removeCallbacks(restartRunnable)
            runCatching { recognizer?.cancel() }
            committedText = initialDraft.trimEnd()
            livePartialText = ""
            wantContinuous = true
            busyRetryCount = 0
            smoothedRms = 0f
            _state.value = VoiceDictationState(
                isListening = true,
                liveText = if (committedText.isEmpty()) null else committedText,
                voiceLevel = 0.08f,
                errorMessage = null,
            )
            beginRecognitionSession()
        }
    }

    fun stopListening() {
        mainHandler.post {
            wantContinuous = false
            mainHandler.removeCallbacks(restartRunnable)
            val finalMerged = joinSegments(committedText, livePartialText)
            committedText = finalMerged
            livePartialText = ""
            runCatching { recognizer?.stopListening() }
            runCatching { recognizer?.cancel() }
            _state.value = VoiceDictationState(
                isListening = false,
                liveText = if (finalMerged.isEmpty()) null else finalMerged,
                voiceLevel = 0f,
                errorMessage = null,
            )
        }
    }

    fun pauseForManualEdit(currentText: String) {
        mainHandler.post {
            if (!wantContinuous && !_state.value.isListening) return@post
            wantContinuous = false
            mainHandler.removeCallbacks(restartRunnable)
            committedText = currentText.trimEnd()
            livePartialText = ""
            runCatching { recognizer?.cancel() }
            _state.value = VoiceDictationState(
                isListening = false,
                liveText = null,
                voiceLevel = 0f,
                errorMessage = null,
            )
        }
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    fun destroy() {
        mainHandler.post {
            wantContinuous = false
            mainHandler.removeCallbacksAndMessages(null)
            runCatching { recognizer?.destroy() }
            recognizer = null
            _state.value = VoiceDictationState()
        }
    }

    private fun ensureRecognizer(): SpeechRecognizer {
        val current = recognizer
        if (current != null) return current
        return SpeechRecognizer.createSpeechRecognizer(appContext).also { created ->
            created.setRecognitionListener(listener)
            recognizer = created
        }
    }

    private fun beginRecognitionSession() {
        if (!wantContinuous) return
        val rec = runCatching { ensureRecognizer() }.getOrElse { err ->
            wantContinuous = false
            _state.value = VoiceDictationState(
                isListening = false,
                liveText = committedText.ifEmpty { null },
                voiceLevel = 0f,
                errorMessage = err.message ?: "Não foi possível iniciar o microfone.",
            )
            return
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                putExtra(
                    RecognizerIntent.EXTRA_ENABLE_FORMATTING,
                    RecognizerIntent.FORMATTING_OPTIMIZE_LATENCY,
                )
            }
        }

        runCatching { rec.startListening(intent) }.onFailure { err ->
            wantContinuous = false
            _state.value = VoiceDictationState(
                isListening = false,
                liveText = committedText.ifEmpty { null },
                voiceLevel = 0f,
                errorMessage = err.message ?: "Falha ao capturar áudio.",
            )
        }
    }

    private fun scheduleRestart(delayMs: Long = 120L) {
        if (!wantContinuous) return
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.postDelayed(restartRunnable, delayMs)
    }

    private val restartRunnable = Runnable {
        if (wantContinuous) {
            beginRecognitionSession()
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            busyRetryCount = 0
            if (wantContinuous) {
                _state.value = _state.value.copy(isListening = true, errorMessage = null)
            }
        }

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) {
            if (!wantContinuous) return
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            smoothedRms = smoothedRms * 0.62f + normalized * 0.38f
            _state.value = _state.value.copy(voiceLevel = smoothedRms)
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            if (wantContinuous) {
                smoothedRms = 0f
                _state.value = _state.value.copy(voiceLevel = 0.05f)
            }
        }

        override fun onError(error: Int) {
            if (!wantContinuous) return
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    // Seamless pause recovery without losing committed words
                    if (livePartialText.isNotBlank()) {
                        committedText = joinSegments(committedText, livePartialText)
                        livePartialText = ""
                    }
                    _state.value = _state.value.copy(liveText = committedText.ifEmpty { null })
                    scheduleRestart(300L)
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    if (busyRetryCount < 1) {
                        busyRetryCount++
                        runCatching { recognizer?.cancel() }
                        scheduleRestart(240L)
                    } else {
                        wantContinuous = false
                        _state.value = VoiceDictationState(
                            isListening = false,
                            liveText = committedText.ifEmpty { null },
                            voiceLevel = 0f,
                            errorMessage = "Microfone ocupado no momento.",
                        )
                    }
                }
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    wantContinuous = false
                    _state.value = VoiceDictationState(
                        isListening = false,
                        liveText = committedText.ifEmpty { null },
                        voiceLevel = 0f,
                        errorMessage = "Permissão de microfone necessária para falar.",
                    )
                }
                else -> {
                    wantContinuous = false
                    val finalized = joinSegments(committedText, livePartialText)
                    committedText = finalized
                    livePartialText = ""
                    _state.value = VoiceDictationState(
                        isListening = false,
                        liveText = finalized.ifEmpty { null },
                        voiceLevel = 0f,
                        errorMessage = "Ditado interrompido (código $error).",
                    )
                }
            }
        }

        override fun onResults(results: Bundle?) {
            if (!wantContinuous) return
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val best = matches?.firstOrNull()?.trim().orEmpty()
            if (best.isNotEmpty()) {
                committedText = joinSegments(committedText, best)
            } else if (livePartialText.isNotBlank()) {
                committedText = joinSegments(committedText, livePartialText)
            }
            livePartialText = ""
            _state.value = _state.value.copy(
                isListening = wantContinuous,
                liveText = committedText,
                voiceLevel = if (wantContinuous) 0.08f else 0f,
            )
            if (wantContinuous) {
                scheduleRestart(100L)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (!wantContinuous) return
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val partial = matches?.firstOrNull()?.trim().orEmpty()
            if (partial.isEmpty() || partial == livePartialText) return

            livePartialText = partial
            val now = System.currentTimeMillis()
            val merged = joinSegments(committedText, livePartialText)
            if (now - lastEmitMs >= 50L || partial.endsWith(" ") || livePartialText.length <= 8) {
                lastEmitMs = now
                _state.value = _state.value.copy(
                    isListening = true,
                    liveText = merged,
                )
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    internal companion object {
        fun joinSegments(committed: String, incoming: String): String {
            val cleanCommitted = committed.trimEnd()
            val cleanIncoming = incoming.trimStart()
            if (cleanCommitted.isEmpty()) return cleanIncoming
            if (cleanIncoming.isEmpty()) return cleanCommitted
            return "$cleanCommitted $cleanIncoming"
        }
    }
}
