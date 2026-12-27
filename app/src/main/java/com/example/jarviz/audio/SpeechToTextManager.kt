package com.example.jarviz.audio

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.ModelDownloadListener
import android.speech.RecognitionListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.annotation.RequiresApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface SttState {
    object Idle : SttState
    object ModelMissing : SttState
    data class Downloading(val progressPercent: Int) : SttState
    data class Listening(val partialText: String) : SttState
    data class Success(val finalText: String) : SttState
    data class Error(val message: String) : SttState
}

class SpeechToTextManager(private val context: Context) {
    private val _state = MutableStateFlow<SttState>(SttState.Idle)
    val state: StateFlow<SttState> = _state.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null

    init {
        initRecognizer()
    }

    private fun initRecognizer() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val isDeviceOnDeviceAvailable = SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            if (!isDeviceOnDeviceAvailable) {
                _state.value = SttState.Error("On-Device Spracherkennung ist auf diesem Gerät nicht verfügbar.")
                return
            }
        }

        try {
            speechRecognizer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                SpeechRecognizer.createSpeechRecognizer(context)
            }

            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _state.value = SttState.Listening("")
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    val errorMsg = getErrorText(error)
                    _state.value = SttState.Error(errorMsg)
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull() ?: ""
                    _state.value = SttState.Success(text)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull() ?: ""
                    if (text.isNotEmpty()) {
                        _state.value = SttState.Listening(text)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        } catch (e: Exception) {
            _state.value = SttState.Error("Fehler beim Initialisieren: ${e.localizedMessage}")
        }
    }

    fun checkAndPrepareModel(onReady: () -> Unit) {
        // Wenn initRecognizer() fehlgeschlagen ist, wäre speechRecognizer null und
        // checkRecognitionSupport ein stiller No-Op → State würde dauerhaft hängen.
        // Daher explizit in den Error-State wechseln und früh returnen.
        if (speechRecognizer == null) {
            _state.value = SttState.Error("Spracherkennung wurde nicht erfolgreich initialisiert.")
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE")
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }

            speechRecognizer?.checkRecognitionSupport(
                intent,
                context.mainExecutor,
                object : RecognitionSupportCallback {
                    override fun onSupportResult(support: RecognitionSupport) {
                        val supportedLanguages = support.supportedOnDeviceLanguages
                        if (supportedLanguages != null && supportedLanguages.contains("de-DE")) {
                            onReady()
                        } else {
                            triggerModelDownloadIfNeeded(intent, onReady)
                        }
                    }

                    override fun onError(error: Int) {
                        onReady()
                    }
                }
            )
        } else {
            onReady()
        }
    }

    private fun triggerModelDownloadIfNeeded(intent: Intent, onReady: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            _state.value = SttState.ModelMissing
            triggerDownloadApi34(intent, onReady)
        } else {
            onReady()
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun triggerDownloadApi34(intent: Intent, onReady: () -> Unit) {
        speechRecognizer?.triggerModelDownload(
            intent,
            context.mainExecutor,
            object : ModelDownloadListener {
                override fun onProgress(completedPercent: Int) {
                    _state.value = SttState.Downloading(completedPercent)
                }

                override fun onSuccess() {
                    onReady()
                }

                override fun onScheduled() {
                    _state.value = SttState.Downloading(0)
                }

                override fun onError(errorInt: Int) {
                    _state.value = SttState.Error("Fehler beim Herunterladen des Sprachpakets: $errorInt")
                }
            }
        )
    }

    fun startListening() {
        // Stilles Scheitern vermeiden: ohne Recognizer (init fehlgeschlagen) den
        // Fehlerzustand melden statt eines No-Ops.
        if (speechRecognizer == null) {
            _state.value = SttState.Error("Spracherkennung wurde nicht erfolgreich initialisiert.")
            return
        }
        checkAndPrepareModel {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
            try {
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                _state.value = SttState.Error("Fehler beim Starten: ${e.localizedMessage}")
            }
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {}
    }

    fun destroy() {
        try {
            speechRecognizer?.destroy()
            speechRecognizer = null
        } catch (_: Exception) {}
    }

    private fun getErrorText(errorCode: Int): String {
        return when (errorCode) {
            SpeechRecognizer.ERROR_AUDIO -> "Audio-Aufnahme-Fehler"
            SpeechRecognizer.ERROR_CLIENT -> "Client-Seiten-Fehler"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Keine Mikrofon-Berechtigung"
            SpeechRecognizer.ERROR_NETWORK -> "Netzwerkfehler (Nicht erlaubt für On-Device)"
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Netzwerk-Timeout"
            SpeechRecognizer.ERROR_NO_MATCH -> "Keine Sprache erkannt"
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Spracherkennung ist beschäftigt"
            SpeechRecognizer.ERROR_SERVER -> "Server-Fehler"
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Keine Spracheingabe festgestellt"
            else -> "Unbekannter Fehler ($errorCode)"
        }
    }
}
