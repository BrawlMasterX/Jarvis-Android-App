package com.example.jarvis.domain.usecase

import android.util.Log
import com.example.jarvis.ChatMessage
import com.example.jarvis.ModelManager
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Dedizierter Titel-Generator (Stufe 2 der Titel-Strategie).
 *
 * Mach einen kurzen, dedizierten Non-Topic-Call an dasselbe Modell, um einen
 * präzisen Gesprächstitel zu erzeugen. Bei Fehlern/Timeout wird null returned —
 * der aufrufende Code fällt dann auf den deterministischen Fallback-Titel zurück.
 */
object ChatTitleGenerator {

    private const val TAG = "ChatTitleGenerator"
    private const val TIMEOUT_MS = 15_000L
    private const val MAX_TITLE_LENGTH = 60

    suspend fun generateTitle(
        modelManager: ModelManager,
        userText: String,
        aiText: String
    ): String? = withTimeoutOrNull(TIMEOUT_MS) {
        try {
            val userSnippet = userText.trim().take(300)
            val answerSnippet = aiText.trim().take(300)
            val prompt = listOf(
                ChatMessage(
                    text = "Erzeuge einen Titel (2-5 Wörter) für folgendes Gespräch. " +
                        "Antworte ausschließlich mit dem Titel selbst, ohne Anführungszeichen, " +
                        "ohne Punkt am Ende und ohne weiteren Text.\n\n" +
                        "Gespräch:\nNutzer: $userSnippet\nAssistent: $answerSnippet",
                    isUser = true
                )
            )
            val raw = modelManager.chat(prompt)
            sanitizeTitle(raw)
        } catch (e: Exception) {
            Log.w(TAG, "Titel-Generierung fehlgeschlagen: ${e.message}")
            null
        }
    }

    private fun sanitizeTitle(raw: String): String? {
        val firstLine = raw.trim().lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        val cleaned = firstLine
            .trim('"', '\'', '„', '“', '»', '«', '.', ':', '-', '•', '*', '#')
            .trim()
            .take(MAX_TITLE_LENGTH)
        return cleaned.ifBlank { null }
    }
}