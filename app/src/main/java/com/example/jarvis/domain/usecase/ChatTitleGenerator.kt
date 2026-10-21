package com.example.jarvis.domain.usecase

import com.example.jarvis.ChatMessage
import com.example.jarvis.ModelManager
import javax.inject.Inject

class ChatTitleGenerator @Inject constructor(
    private val modelManager: ModelManager
) {
    suspend fun generate(messages: List<ChatMessage>): String {
        val userQuestion = messages.firstOrNull { it.isUser }?.text ?: return "Neuer Chat"

        val promptText = "Generiere einen extrem kurzen, prägnanten Titel (maximal 3-5 Wörter) basierend auf dieser Nutzerfrage. Antworte DIREKT und NUR mit dem Titel, ohne Anführungszeichen, ohne Denkprozess, ohne Erklärungen:\n\nNutzerfrage: $userQuestion"

        val promptMessage = ChatMessage(
            text = promptText,
            isUser = true,
            senderName = "System"
        )

        return try {
            val generatedTitle = modelManager.chat(listOf(promptMessage))
            val cleaned = cleanTitle(generatedTitle)
            if (cleaned.isNotBlank() && !cleaned.startsWith("Fehler:") && !cleaned.startsWith("Error:")) {
                cleaned.take(40)
            } else {
                fallbackTitle(messages)
            }
        } catch (e: Exception) {
            fallbackTitle(messages)
        }
    }

    private fun cleanTitle(raw: String): String {
        var text = raw.replace(Regex("<think>.*?</think>", RegexOption.DOT_MATCHES_ALL), "")
        if (text.contains("<think>")) {
            text = text.substringBefore("<think>")
        }
        text = text.replace(Regex("<[^>]*>"), "")
        return text
            .replace("\n", " ")
            .replace("\r", "")
            .replace("\"", "")
            .replace("'", "")
            .trim()
    }

    private fun fallbackTitle(messages: List<ChatMessage>): String {
        return messages.firstOrNull { it.isUser }?.text?.take(25)?.trim() ?: "Neuer Chat"
    }
}
