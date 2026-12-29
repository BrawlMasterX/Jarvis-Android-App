package com.example.jarviz.domain.usecase

import android.util.Log
import com.example.jarviz.ChatMessage
import com.example.jarviz.ModelManager
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

/**
 * Generiert per KI (aktuell in der App ausgewähltes Modell, via
 * [ModelManager.chat] — derselbe Weg wie [ChatTitleGenerator]) eine präzise
 * Beschreibung für ein nutzerdefiniertes Tasker-Tool.
 *
 * Kontext für das Modell: Toolcall/Name, Intent und optional eine bereits
 * vorhandene Beschreibung.
 */
object ToolDescriptionGenerator {

    private const val TAG = "ToolDescriptionGenerator"
    private const val TIMEOUT_MS = 20_000L

    suspend fun generateDescription(
        modelManager: ModelManager,
        toolCall: String,
        intent: String,
        existingDescription: String
    ): Result<String> = withTimeoutOrNull(TIMEOUT_MS.milliseconds) {
        try {
            val contextBlock = buildString {
                appendLine("Toolcall/Name: ${toolCall.ifBlank { "(leer)" }}")
                appendLine("Intent: ${intent.ifBlank { "(leer)" }}")
                if (existingDescription.isNotBlank()) {
                    appendLine("Bisherige Beschreibung: ${existingDescription.trim()}")
                }
            }

            val systemPrompt = "Du bist ein Assistent, der präzise Beschreibungen für Android-Tools formuliert. " +
                "Die Beschreibung wird der KI im System-Prompt bereitgestellt, damit sie entscheidet, " +
                "WANN und OBLING SIE ein Tool aufrufen soll. " +
                "Beschreibe in 1-2 Sätzen auf Deutsch: was das Tool bewirkt (Intent-Action wird broadcastet) " +
                "und in welcher Situation die KI es aufrufen soll. " +
                "Antworte ausschließlich mit der Beschreibung selbst — ohne Anführungszeichen, " +
                "ohne Aufzählungen und ohne jeglichen weiteren Text."

            val rawResponse = modelManager.chat(
                listOf(
                    ChatMessage(text = systemPrompt, isUser = false, senderName = "System"),
                    ChatMessage(text = "Beschreibe dieses Tool:\n$contextBlock\n\nBeschreibung:", isUser = true)
                )
            )

            val cleaned = rawResponse
                .trim()
                .trim('"', '\'', '„', '“', '»', '«', '`')
                .trim()
            if (cleaned.isNotBlank()) {
                Result.success(cleaned)
            } else {
                Result.failure(IllegalStateException("Das Modell hat eine leere Beschreibung geliefert."))
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            // Externe Cancelierung niemals verschlucken — propagieren.
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Beschreibungs-Generierung fehlgeschlagen: ${e.message}", e)
            Result.failure(e)
        }
    } ?: Result.failure(java.util.concurrent.TimeoutException("Zeitüberschreitung bei der Beschreibungs-Generierung."))
}