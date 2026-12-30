package com.example.jarviz.audio

import android.content.Context
import android.content.Intent
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.example.jarviz.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Katalog der für die Live-Erkennung angebotenen Sprachen.
 *
 * Android bietet KEINE öffentliche API, die einfach alle Spracherkennungs-Sprachen
 * des Geräts auflistet — deshalb geben wir eine breite Liste gängiger BCP-47-Tags
 * aus, deren Anzeigename Deutsch lokalisiert wird (wie bei der Sprachausgabe:
 * Suchfeld + scrollbare Liste). Ob eine Sprache OFFLINE verfügbar ist, ermittelt
 * die Einstellungen ab API 33+ live per [android.speech.SpeechRecognizer.checkRecognitionSupport].
 */
object LiveSttLanguageCatalog {
    /** Gängige BCP-47-Tags für Googles Spracherkennung (ohne Ländervariante, falls nicht sinnvoll). */
    private val COMMON_TAGS = listOf(
        "de-DE", "en-US", "en-GB", "en-AU", "en-IN",
        "fr-FR", "fr-CA", "es-ES", "es-MX", "es-US",
        "it-IT", "pt-PT", "pt-BR", "nl-NL", "pl-PL",
        "tr-TR", "ru-RU", "uk-UA", "ar", "zh-CN",
        "ja-JP", "ko-KR", "hi-IN", "id-ID", "vi-VN",
        "th-TH", "sv-SE", "nb-NO", "da-DK", "fi-FI",
        "cs-CZ", "el-GR", "hu-HU", "ro-RO", "bg-BG",
        "hr-HR", "sr-RS", "he-IL", "ta-IN", "bn-BD"
    )

    data class Entry(val tag: String, val label: String)

    /** Der „Systemstandard“-Eintrag (leerer Tag → Erkennungssprache des Systems). */
    fun systemEntry(): Entry = Entry(tag = "", label = "Systemstandard")

    /** "Systemstandard"-Eintrag + alle gängigen Sprachen, sortiert nach Anzeigename. */
    fun entries(): List<Entry> {
        val languageEntries = COMMON_TAGS.map { tag ->
            val locale = java.util.Locale.forLanguageTag(tag)
            val languageName = locale.getDisplayLanguage(java.util.Locale.GERMAN)
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale.GERMAN) else it.toString() }
            val countryName = locale.getDisplayCountry(java.util.Locale.GERMAN)
                .takeIf { it.isNotBlank() }
            Entry(tag = tag, label = if (countryName != null) "$languageName ($countryName)" else languageName)
        }
        return listOf(systemEntry()) + languageEntries.distinctBy { it.tag }.sortedBy { it.label }
    }

    /**
     * Robuste Prüfung, ob für einen Tag ein Spracherkennungspaket GELADEN ist:
     * Groß-/Kleinschreibung und Ländervariante werden ignoriert ("de-DE" ≙ "de").
     */
    fun isDownloaded(tag: String, downloadedTags: Set<String>): Boolean {
        if (tag.isBlank() || downloadedTags.isEmpty()) return false
        val normalized = tag.lowercase()
        val languagePart = normalized.substringBefore("-")
        return downloadedTags.any { systemTag ->
            val s = systemTag.lowercase()
            s == normalized || s == languagePart || s.substringBefore("-") == languagePart
        }
    }
}

/**
 * Live-Spracherkennung mit Googles integrierter SpeechRecognizer-API:
 * - kontinuierliches Zuhören: nach jedem erkannten Satz startet die_session automatisch neu
 * - Partial-Results (Live-Untertitel)
 * - Stummschaltung (z. B. während die KI spricht) ohne die Session zu_beenden
 *
 * Die Erkennungssprache wird bei JEDEM Session-Start aus [AppSettings.getLiveSttLanguageTag]
 * gelesen — ein Sprachwechsel in den Einstellungen wirktalso sofort.
 */
class LiveSttManager(private val context: Context) {

    companion object {
        private const val TAG = "LiveSttManager"
        /** Verzögerung (ms) vor einem Auto-Neustart — schützt vor Restart-Schleifen. */
        private const val RESTART_DELAY_MS = 350L
    }

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    /** Wird für JEDEN abgeschlossenen (final erkannten) Satz aufgerufen. */
    var onFinalResult: ((String) -> Unit)? = null

    /** Wird ausgelöst, sobald das Mikrofon den Beginn von Sprache erkennt (Instant Barge-In). */
    var onSpeechBegan: (() -> Unit)? = null

    private var recognizer: SpeechRecognizer? = null
    private val restartHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var desiredRunning = false
    @Volatile
    private var muted = false
    @Volatile
    private var consecutiveErrors = 0

    /** Liegt überhaupt eine Spracherkennung auf dem Gerät? */
    val isRecognitionAvailable: Boolean
        get() = runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)

    /** Beginnt (oder entmutzt) das Zuhören. Sicher mehrfach aufrufbar. */
    fun start() {
        desiredRunning = true
        muted = false
        consecutiveErrors = 0
        _error.value = null
        beginSession()
    }

    /**
     * Stummschaltung ohne Session-Ende: solange muted, wird NICHT zugehört und nach
     * einem Ergebnis auch NICHT neu gestartet. Entmuten startet sofort wieder.
     */
    fun setMuted(value: Boolean) {
        if (muted == value) return
        muted = value
        if (value) {
            cancelSession()
        } else if (desiredRunning) {
            beginSession()
        }
    }

    /** Beendet das Zuhören dauerhaft (bis zum nächsten [start]). */
    fun stop() {
        desiredRunning = false
        cancelSession()
    }

    fun destroy() {
        stop()
        onFinalResult = null
        onSpeechBegan = null
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
    }

    private fun cancelSession() {
        _isListening.value = false
        _partialText.value = ""
        try {
            recognizer?.cancel()
        } catch (_: Exception) {
        }
    }

    private fun beginSession() {
        if (!desiredRunning || muted) return
        ensureRecognizer()
        val r = recognizer ?: return

        _partialText.value = ""
        val languageTag = AppSettings.getLiveSttLanguageTag(context)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            if (languageTag.isNotBlank()) {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            }
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, AppSettings.getLivePreferOffline(context))
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            // Hardware Echo Cancellation (AEC) & Noise Suppression aktivieren für nahtloses Barge-In
            putExtra("android.speech.extra.AUDIO_SOURCE", MediaRecorder.AudioSource.VOICE_COMMUNICATION)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 800L)
        }
        try {
            r.startListening(intent)
            _isListening.value = true
        } catch (e: Exception) {
            Log.w(TAG, "startListening mit VOICE_COMMUNICATION fehlgeschlagen, versuche Standard", e)
            try {
                intent.removeExtra("android.speech.extra.AUDIO_SOURCE")
                r.startListening(intent)
                _isListening.value = true
            } catch (e2: Exception) {
                Log.w(TAG, "startListening fehlgeschlagen", e2)
                _error.value = "Spracherkennung konnte nicht gestartet werden: ${e2.message}"
                scheduleRestart()
            }
        }
    }

    private fun ensureRecognizer() {
        if (recognizer != null) return
        try {
            // Ab Android 12: On-Device-Recognizer bevorzugen (privater + offline).
            recognizer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            ) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                SpeechRecognizer.createSpeechRecognizer(context)
            }
            recognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    consecutiveErrors = 0
                    _isListening.value = true
                    _error.value = null
                }

                override fun onBeginningOfSpeech() {
                    onSpeechBegan?.invoke()
                }
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (!text.isNullOrBlank()) {
                        _partialText.value = text
                    }
                }

                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    _isListening.value = false
                    _partialText.value = ""
                    if (!text.isNullOrBlank()) {
                        onFinalResult?.invoke(text)
                    }
                    // Kontinuierliches Gespräch: direkt die nächste Session öffnen.
                    if (desiredRunning && !muted) {
                        scheduleRestart()
                    }
                }

                override fun onEndOfSpeech() {
                    _isListening.value = false
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    // Diese Fehler sind "normal" im Dauerbetrieb und starten automatisch neu:
                    val restartable = error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                        error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
                    if (restartable && desiredRunning && !muted) {
                        consecutiveErrors++
                        if (consecutiveErrors < 8) {
                            scheduleRestart()
                            return
                        }
                        _error.value = "Spracherkennung reagiert nicht — bitte erneut versuchen."
                        return
                    }
                    _error.value = getErrorText(error)
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        } catch (e: Exception) {
            Log.e(TAG, "Recognizer-Initialisierung fehlgeschlagen", e)
            _error.value = "Spracherkennung nicht verfügbar: ${e.message}"
            recognizer = null
        }
    }

    private fun scheduleRestart() {
        restartHandler.removeCallbacksAndMessages(null)
        restartHandler.postDelayed({ beginSession() }, RESTART_DELAY_MS)
    }

    private fun getErrorText(errorCode: Int): String = when (errorCode) {
        SpeechRecognizer.ERROR_AUDIO -> "Audio-Aufnahme-Fehler"
        SpeechRecognizer.ERROR_CLIENT -> "Client-Seiten-Fehler"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Keine Mikrofon-Berechtigung"
        SpeechRecognizer.ERROR_NETWORK -> "Netzwerkfehler bei der Spracherkennung"
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Netzwerk-Timeout"
        SpeechRecognizer.ERROR_SERVER -> "Server-Fehler"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Keine Spracheingabe festgestellt"
        else -> "Spracherkennungsfehler ($errorCode)"
    }
}