package com.example.jarviz.audio

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.jarviz.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class TtsLanguage(val label: String, val locale: Locale) {
    GERMAN("Deutsch", Locale.GERMAN),
    ENGLISH("Englisch", Locale.ENGLISH),
    FRENCH("Französisch", Locale.FRENCH),
    SPANISH("Spanisch", Locale.Builder().setLanguage("es").build()),
    ITALIAN("Italienisch", Locale.ITALIAN);
}

class TtsManager(private val context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var isInitialized = false
    // Merkt, wenn eine (Ne-)Initialisierung dauerhaft fehlschlägt — dann erzwingt
    // speak() beim nächsten Aufruf einen Re-Init-Versuch statt pendingText nur
    // unbegrenzt anzufüllen (stiller Ausfall).
    private var initFailed = false
    private var pendingText: String? = null
    private var pendingMessageId: String? = null

    init {
        try {
            tts = TextToSpeech(context.applicationContext, this).apply {
                setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        TtsPlayer.updateSpeakingState(true, utteranceId)
                    }

                    override fun onDone(utteranceId: String?) {
                        TtsPlayer.updateSpeakingState(false, null)
                    }

                    @Suppress("DEPRECATION")
                    override fun onError(utteranceId: String?) {
                        TtsPlayer.updateSpeakingState(false, null)
                    }
                })
            }
        } catch (e: Exception) {
            Log.e("TtsManager", "Failed to initialize TextToSpeech", e)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isInitialized = true
            val speed = AppSettings.getTtsSpeed(context)
            tts?.setSpeechRate(speed)

            // Route TTS output as AI assistant audio (USAGE_ASSISTANT for API 29+, USAGE_ASSISTANCE_ACCESSIBILITY for older APIs).
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                val usage = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    AudioAttributes.USAGE_ASSISTANT
                } else {
                    AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY
                }
                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(usage)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                tts?.setAudioAttributes(audioAttributes)
            }

            val savedVoiceName = AppSettings.getTtsVoiceName(context)
            var voiceSet = false
            if (!savedVoiceName.isNullOrBlank()) {
                try {
                    val foundVoice = tts?.voices?.find { it.name == savedVoiceName }
                    if (foundVoice != null) {
                        tts?.voice = foundVoice
                        voiceSet = true
                    }
                } catch (e: Exception) {
                    Log.w("TtsManager", "Could not set saved voice $savedVoiceName", e)
                }
            }
            if (!voiceSet) {
                tts?.setLanguage(Locale.GERMAN)
            }
            pendingText?.let { text ->
                speak(text, pendingMessageId)
                pendingText = null
                pendingMessageId = null
            }
        } else {
            Log.e("TtsManager", "TTS initialization failed with status: $status")
            // Fehlerzustand merken: speak() stößt beim nächsten Aufruf einen
            // Re-Init-Versuch an, damit TTS nicht still ausfällt.
            initFailed = true
        }
    }

    fun speak(text: String, messageId: String? = null) {
        if (text.isBlank()) return
        val ttsInstance = tts
        if (!isInitialized || ttsInstance == null) {
            pendingText = text
            pendingMessageId = messageId
            if (ttsInstance == null || initFailed) {
                // (Re-)Init anstoßen: entweder existiert keine Instanz oder die
                // vorherige Initialisierung ist dauerhaft fehlgeschlagen.
                if (initFailed) {
                    runCatching { ttsInstance?.shutdown() }
                    initFailed = false
                }
                try {
                    tts = TextToSpeech(context.applicationContext, this).apply {
                        setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                TtsPlayer.updateSpeakingState(true, utteranceId)
                            }
                            override fun onDone(utteranceId: String?) {
                                TtsPlayer.updateSpeakingState(false, null)
                            }
                            @Suppress("DEPRECATION")
                            override fun onError(utteranceId: String?) {
                                TtsPlayer.updateSpeakingState(false, null)
                            }
                        })
                    }
                } catch (_: Exception) {
                    initFailed = true
                }
            }
            return
        }

        val speed = AppSettings.getTtsSpeed(context)
        ttsInstance.setSpeechRate(speed)

        val savedVoiceName = AppSettings.getTtsVoiceName(context)
        if (!savedVoiceName.isNullOrBlank()) {
            try {
                val foundVoice = ttsInstance.voices?.find { it.name == savedVoiceName }
                if (foundVoice != null && ttsInstance.voice?.name != savedVoiceName) {
                    ttsInstance.voice = foundVoice
                }
            } catch (_: Exception) {}
        }

        TtsPlayer.updateSpeakingState(true, messageId)
        val utteranceId = messageId ?: "JarvizTtsUtterance"
        ttsInstance.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun stop() {
        try {
            tts?.stop()
            TtsPlayer.updateSpeakingState(false, null)
        } catch (_: Exception) {}
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
            tts = null
            isInitialized = false
            TtsPlayer.updateSpeakingState(false, null)
        } catch (_: Exception) {}
    }
}

object TtsPlayer {
    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _currentMessageId = MutableStateFlow<String?>(null)
    val currentMessageId: StateFlow<String?> = _currentMessageId.asStateFlow()

    private var ttsManager: TtsManager? = null

    internal fun updateSpeakingState(speaking: Boolean, messageId: String?) {
        _isSpeaking.value = speaking
        _currentMessageId.value = messageId
    }

    fun speak(context: Context, text: String, message: com.example.jarviz.ChatMessage? = null) {
        val spokenText = if (message != null) {
            getTtsSpokenText(message)
        } else {
            text
        }
        if (spokenText.isBlank()) return
        if (ttsManager == null) {
            ttsManager = TtsManager(context.applicationContext)
        }
        ttsManager?.speak(spokenText, message?.id)
    }

    fun speakText(context: Context, text: String) {
        speak(context, text, null)
    }

    fun stop() {
        ttsManager?.stop()
        _isSpeaking.value = false
        _currentMessageId.value = null
    }

    fun shutdown() {
        ttsManager?.shutdown()
        ttsManager = null
        _isSpeaking.value = false
        _currentMessageId.value = null
    }

    private fun getTtsSpokenText(message: com.example.jarviz.ChatMessage): String {
        val displayText = com.example.jarviz.tools.MathEngine.cleanLaTeX(message.text)
        val postText = message.postToolText?.let { com.example.jarviz.tools.MathEngine.cleanLaTeX(it) }
        val rawText = postText?.takeIf { it.isNotBlank() } ?: displayText

        // Exclude tool calls, JSON code blocks, and tool tags from being read aloud
        val lines = rawText.lines().filter { line ->
            val trimmed = line.trim()
            !trimmed.startsWith("{") &&
            !trimmed.startsWith("}") &&
            !trimmed.startsWith("[Werkzeug:") &&
            !trimmed.contains("tool_call") &&
            !trimmed.contains("```json")
        }
        return lines.joinToString("\n").trim()
    }
}
