package com.example.jarviz

import android.content.Context

/**
 * Persistenter Queue für Sessions, deren KI-Titel-Generierung vom System blockiert wurde.
 *
 * Hintergrund: AICore/Gemini Nano (ML Kit GenAI Prompt API) nimmt NUR Anfragen von Apps an,
 * die sich zu diesem Zeitpunkt im Vordergrund befinden. Closet der Nutzer die App, während
 * noch generiert wird, läuft die Titel-Generierung ins Leere:
 * "[ErrorCode 30] Background usage is blocked".
 *
 * Da diese Sperre systemseitig ist (kein Permission-/Manifest-Workaround möglich), werden
 * betroffene Session-IDs hier abgelegt und sobald die App wieder im Vordergrund ist
 * (MainActivity.onResume → ChatViewModel.resumePendingTitles) automatisch nachgeneriert.
 *
 * Persistiert via SharedPreferences, damit die Queue auch einen Process-Kill im Hintergrund
 * übersteht.
 */
object PendingTitleStore {

    private const val PREFS_NAME = "pending_title_store"
    private const val KEY_PENDING_IDS = "pending_session_ids"

    /** Merkt sich, dass für [sessionId] ein Titel noch offen ist. */
    fun enqueue(context: Context, sessionId: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val ids = prefs.getStringSet(KEY_PENDING_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (ids.add(sessionId)) {
            prefs.edit().putStringSet(KEY_PENDING_IDS, ids).apply()
        }
    }

    /** Liefert alle ausstehenden Session-IDs und leert die Queue atomar. */
    fun takeAll(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val ids = prefs.getStringSet(KEY_PENDING_IDS, emptySet())?.toList() ?: emptyList()
        if (ids.isNotEmpty()) {
            prefs.edit().remove(KEY_PENDING_IDS).apply()
        }
        return ids
    }
}