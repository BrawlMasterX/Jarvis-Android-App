package com.example.jarvis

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
    private const val PREFS_NAME = "jarvis_settings"
    private const val KEY_TITLE_AUTO_MODE = "title_auto_mode"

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
}