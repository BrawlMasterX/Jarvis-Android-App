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

    /** Genehmigung pro Sicherheitsstufe: Beim Nachfragen oder Immer erlauben (Standard: ASK). */
    fun getToolApprovalMode(context: Context, level: com.example.jarviz.tools.ToolSecurityLevel): com.example.jarviz.tools.ToolApprovalMode {
        val stored = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_TOOL_APPROVAL_PREFIX + level.level, com.example.jarviz.tools.ToolApprovalMode.ASK.ordinal)
        return com.example.jarviz.tools.ToolApprovalMode.entries.getOrElse(stored) { com.example.jarviz.tools.ToolApprovalMode.ASK }
    }

    fun setToolApprovalMode(context: Context, level: com.example.jarviz.tools.ToolSecurityLevel, mode: com.example.jarviz.tools.ToolApprovalMode) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_TOOL_APPROVAL_PREFIX + level.level, mode.ordinal)
            .apply()
    }
}