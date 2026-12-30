package com.example.jarviz

import android.content.Context

/**
 * Wie die KI-Titelgenerierung automatisch ausgelöst wird.
 */
enum class TitleAutoMode(val label: String, val description: String) {
    /** Nie — Titel nur manuell per Button generieren. */
    NEVER("Nie", "Titel nur manuell per KI-Button generieren"),
    /** Einmal — nach dem allerersten Nachrichtenaustausch automatisch generieren. */
    INITIAL("Einmal initial", "Nach dem ersten Nachrichtenaustausch automatisch generieren"),
    /** Nach jeder Nutzernachricht automatisch generieren. */
    EVERY_MESSAGE("Nach jeder Nachricht", "Nach jeder Nachricht automatisch generieren")
}

/**
 * Einfache App-Einstellungen in SharedPreferences.
 */
object AppSettings {
    private const val PREFS_NAME = "jarviz_settings"
    private const val KEY_TITLE_AUTO_MODE = "title_auto_mode"
    private const val KEY_VOSK_LANGUAGE = "vosk_language"
    private const val KEY_TTS_LANGUAGE = "tts_language"
    private const val KEY_TTS_VOICE_NAME = "tts_voice_name"
    private const val KEY_TTS_SPEED = "tts_speed"
    private const val KEY_TOOL_APPROVAL_PREFIX = "tool_approval_"
    private const val KEY_LIVE_STT_LANGUAGE = "live_stt_language"
    private const val KEY_LIVE_STT_LANGUAGE_TAG = "live_stt_language_tag"
    private const val KEY_LIVE_PREFER_OFFLINE = "live_prefer_offline"
    private const val KEY_LIVE_BARGE_IN = "live_barge_in"

    fun getTitleAutoMode(context: Context): TitleAutoMode {
        val stored = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TITLE_AUTO_MODE, null)
        return stored?.let { name -> runCatching { TitleAutoMode.valueOf(name) }.getOrNull() }
            ?: TitleAutoMode.NEVER
    }

    fun setTitleAutoMode(context: Context, mode: TitleAutoMode) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TITLE_AUTO_MODE, mode.name)
            .apply()
    }

    /** Sprache für die Vosk-Audio-Transkription (Deutsch/Englisch). */
    fun getVoskLanguage(context: Context): com.example.jarviz.audio.VoskLanguage {
        val stored = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_VOSK_LANGUAGE, null)
        return stored?.let { name -> runCatching { com.example.jarviz.audio.VoskLanguage.valueOf(name) }.getOrNull() }
            ?: com.example.jarviz.audio.VoskLanguage.GERMAN
    }

    fun setVoskLanguage(context: Context, language: com.example.jarviz.audio.VoskLanguage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_VOSK_LANGUAGE, language.name)
            .apply()
    }

    /** Sprache für die Text-to-Speech Sprachausgabe. */
    fun getTtsLanguage(context: Context): com.example.jarviz.audio.TtsLanguage {
        val stored = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TTS_LANGUAGE, null)
        return stored?.let { name -> runCatching { com.example.jarviz.audio.TtsLanguage.valueOf(name) }.getOrNull() }
            ?: com.example.jarviz.audio.TtsLanguage.GERMAN
    }

    fun setTtsLanguage(context: Context, language: com.example.jarviz.audio.TtsLanguage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TTS_LANGUAGE, language.name)
            .apply()
    }

    fun getTtsVoiceName(context: Context): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TTS_VOICE_NAME, null)
    }

    fun setTtsVoiceName(context: Context, voiceName: String?) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TTS_VOICE_NAME, voiceName)
            .apply()
    }

    fun getTtsSpeed(context: Context): Float {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getFloat(KEY_TTS_SPEED, 1.0f)
    }

    fun setTtsSpeed(context: Context, speed: Float) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_TTS_SPEED, speed)
            .apply()
    }

    /**
     * Sprache für die Live-Spracherkennung (Google SpeechRecognizer, Redemodus).
     * Gespeichert wird der direkte BCP-47-Tag (z.B. "de-DE"); leer = Systemstandard.
     * Eine ältere Enum-basierte Einstellung wird beim ersten Lesen migriert.
     */
    fun getLiveSttLanguageTag(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.getString(KEY_LIVE_STT_LANGUAGE_TAG, null)?.let { return it }
        // Migration: alten Enum-Namen (z.B. "GERMAN") in den Tag übersetzen.
        val legacyTag = when (prefs.getString(KEY_LIVE_STT_LANGUAGE, null)) {
            "GERMAN" -> "de-DE"
            "ENGLISH_US" -> "en-US"
            "ENGLISH_GB" -> "en-GB"
            "FRENCH" -> "fr-FR"
            "SPANISH" -> "es-ES"
            "ITALIAN" -> "it-IT"
            "TURKISH" -> "tr-TR"
            else -> ""
        }
        return legacyTag
    }

    fun setLiveSttLanguageTag(context: Context, tag: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LIVE_STT_LANGUAGE_TAG, tag)
            .apply()
    }

    /** Bevorzugt die On-Device-/Offline-Erkennung von Google bei der Live-Spracherkennung. */
    fun getLivePreferOffline(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_LIVE_PREFER_OFFLINE, true)
    }

    fun setLivePreferOffline(context: Context, preferOffline: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LIVE_PREFER_OFFLINE, preferOffline)
            .apply()
    }

    /**
     * Barge-In im Live-Redemodus: Jedes vom Nutzer erkannte Wort unterbricht die
     * laufende KI-Antwort (Standard: aus — dann bleibt das Mikrofon während der
     * Antwort stumm wie gewohnt).
     */
    fun getBargeInEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_LIVE_BARGE_IN, false)
    }

    fun setBargeInEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LIVE_BARGE_IN, enabled)
            .apply()
    }

    /** Genehmigung pro Sicherheitsstufe: Beim Nachfragen oder Immer erlauben (Standard: ASK). */
    fun getToolApprovalMode(context: Context, level: com.example.jarviz.tools.ToolSecurityLevel): com.example.jarviz.tools.ToolApprovalMode {
        // all[] statt getString/getInt: legacy-Werte können als Int persistiert sein.
        val stored = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .all[KEY_TOOL_APPROVAL_PREFIX + level.level]
        return when (stored) {
            // Neues Format: Enum-Name (stabil gegenüber Umbestellung des Enums).
            is String -> parseToolApprovalMode(stored)
            // Altformat: ordinal() — nach Umbestellung des Enums evtl. falsche Stufe,
            // aber der beste verfügbare Fallback für bestehende Installationen.
            is Int -> com.example.jarviz.tools.ToolApprovalMode.entries.getOrElse(stored) { com.example.jarviz.tools.ToolApprovalMode.ASK }
            else -> com.example.jarviz.tools.ToolApprovalMode.ASK
        }
    }

    /** Gespeicherte ToolApprovalMode-Rohdaten parsen (Fallback ASK). */
    private fun parseToolApprovalMode(raw: String): com.example.jarviz.tools.ToolApprovalMode {
        // Gespeicherter Wert ist nur eine Ziffer → Altformat (ordinal) verwenden.
        val byOrdinal = raw.toIntOrNull()?.let { ordinal ->
            com.example.jarviz.tools.ToolApprovalMode.entries.getOrNull(ordinal)
        }
        return byOrdinal
            ?: runCatching { com.example.jarviz.tools.ToolApprovalMode.valueOf(raw) }.getOrNull()
            ?: com.example.jarviz.tools.ToolApprovalMode.ASK
    }

    fun setToolApprovalMode(context: Context, level: com.example.jarviz.tools.ToolSecurityLevel, mode: com.example.jarviz.tools.ToolApprovalMode) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TOOL_APPROVAL_PREFIX + level.level, mode.name)
            .apply()
    }
}