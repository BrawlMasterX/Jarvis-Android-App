package com.example.jarviz.domain.usecase

import android.util.Log
import com.example.jarviz.ChatMessage
import com.example.jarviz.ModelManager
import com.example.jarviz.model.AttachmentType
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

/**
 * Dedizierter KI-Titel-Generator.
 * Führt einen separaten Aufruf an das KI-Modell durch, um aus dem Gesprächsverlauf
 * einen prägnanten Titel (2-5 Wörter) zu generieren.
 */
object ChatTitleGenerator {

    private const val TAG = "ChatTitleGenerator"
    private const val TIMEOUT_MS = 20_000L
    private const val MAX_TITLE_LENGTH = 50

    /** Sicherheits-Budget für den Gesprächs-Snippet (Zeichen). */
    private const val MAX_SNIPPET_CHARS = 24_000

    /** Max. Zeichen pro einzelner Nachricht im Snippet. */
    private const val MAX_CHARS_PER_MESSAGE = 600

    suspend fun generateTitle(
        modelManager: ModelManager,
        messages: List<ChatMessage>
    ): Result<String> = withTimeoutOrNull(TIMEOUT_MS.milliseconds) {
        try {
            val history = synchronized(messages) {
                messages.filter { (it.text.isNotBlank() || it.attachments.isNotEmpty()) && it.senderName != "System" }
            }
            if (history.isEmpty()) {
                return@withTimeoutOrNull Result.failure(IllegalArgumentException("Der Chat enthält noch keine Nachrichten."))
            }

            val conversationSnippet = buildConversationSnippet(history)

            val systemPrompt = "Du bist ein Assistent, der kurze, präzise Titel für Chat-Gespräche erstellt. " +
                    "Fasse den Gesprächsverlauf in einem prägnanten Titel (2 bis 5 Wörter) zusammen. " +
                    "Antworte ausschließlich mit dem generierten Titel selbst, ohne Anführungszeichen, ohne Interpunktion am Ende und ohne jeglichen weiteren Text."

            val promptList = listOf(
                ChatMessage(text = systemPrompt, isUser = false, senderName = "System"),
                ChatMessage(text = "Gesprächsverlauf:\n$conversationSnippet\n\nTitel:", isUser = true)
            )

            val rawResponse = modelManager.chat(promptList)
            val cleanTitle = sanitizeTitle(rawResponse)

            if (cleanTitle != null) {
                Result.success(cleanTitle)
            } else {
                Result.failure(IllegalStateException("Konnte keinen gültigen Titel erzeugen."))
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            // Externe Cancelierung niemals verschlucken — propagieren.
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Titel-Generierung fehlgeschlagen: ${e.message}", e)
            Result.failure(e)
        }
    } ?: Result.failure(java.util.concurrent.TimeoutException("Zeitüberschreitung bei der KI-Titelgenerierung."))

    /**
     * Baut den Gesprächs-Snippet aus dem KOMPLETTEN Chatverlauf.
     * Enthält den reinen Text und die Dateinamen/Typen von Anhängen
     * (aber NIEMALS die massiven Dateiinhalte/Extrakte).
     */
    private fun buildConversationSnippet(history: List<ChatMessage>): String {
        val parts = mutableListOf<String>()
        var used = 0
        for (msg in history.asReversed()) {
            val role = if (msg.isUser) "Nutzer" else "Assistent"
            val pureText = msg.text.trim()
                .replace(Regex("\\[[^]]*]"), "")
                .trim()

            val attachmentDescriptions = msg.attachments.map { att ->
                val typeName = if (att.type == AttachmentType.PHOTO) "Foto" else "Datei"
                "[Anhang: ${att.originalName} ($typeName)]"
            }

            val messageParts = listOfNotNull(
                pureText.take(MAX_CHARS_PER_MESSAGE).takeIf { it.isNotBlank() },
                attachmentDescriptions.joinToString(" ").takeIf { it.isNotBlank() }
            )

            if (messageParts.isEmpty()) continue

            val line = "$role: ${messageParts.joinToString(" ")}"
            if (used + line.length > MAX_SNIPPET_CHARS && parts.isNotEmpty()) break
            parts.add(line)
            used += line.length
        }
        return parts.asReversed().joinToString("\n")
    }

    private fun sanitizeTitle(raw: String): String? {
        val firstLine = raw.trim().lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        val cleaned = firstLine
            .trim('"', '\'', '„', '“', '»', '«', '.', ':', '-', '•', '*', '#', '<', '>', '`')
            .trim()
            .take(MAX_TITLE_LENGTH)
        return cleaned.ifBlank { null }
    }
}