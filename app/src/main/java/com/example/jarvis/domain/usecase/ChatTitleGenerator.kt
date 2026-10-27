package com.example.jarvis.domain.usecase

import com.example.jarvis.ChatMessage
import com.example.jarvis.ModelManager
import org.json.JSONObject
import javax.inject.Inject

/**
 * UseCase zur automatischen Generierung prägnanter Titel für Chat-Sitzungen.
 * Unterstützt modellspezifische Auslagerung an ein bestimmtes Ziel-Modell.
 */
class ChatTitleGenerator @Inject constructor(
    private val modelManager: ModelManager
) {
    suspend fun generate(userQuestion: String, overrideModelPath: String? = null): String {
        val modelPath = if (!overrideModelPath.isNullOrBlank()) overrideModelPath else modelManager.getTitleModelPath()

        if (modelPath.isNullOrBlank() || modelPath == "__simple__") {
            return fallbackTitle(userQuestion)
        }

        val systemPrompt = """
            You generate short, accurate titles for chat conversations.

            Rules:
            - Identify the main topic or purpose of the conversation.
            - Use 2–5 words whenever possible.
            - Use the same language as the user's message.
            - Ignore greetings, small talk, and irrelevant details.
            - If the conversation contains only a greeting or no meaningful topic, use "Neuer Chat".
            - Do not invent information or add unnecessary details.
            - Do not use emojis, quotation marks, or punctuation.
            - Return only a valid JSON object in this exact format:
              {"title":"Your Title"}
            - Do not include Markdown, explanations, or text outside the JSON object.
        """.trimIndent()

        val promptMessages = listOf(
            ChatMessage(
                text = systemPrompt,
                isUser = false,
                senderName = "System"
            ),
            ChatMessage(
                text = "Generate a title for this conversation:\n$userQuestion",
                isUser = true,
                senderName = "Nutzer"
            )
        )

        return try {
            val response = modelManager.generateWithModel(modelPath, promptMessages)
            val title = cleanTitle(response)

            if (title.isNotBlank() && !title.startsWith("Fehler:") && !title.startsWith("Error:")) {
                title.take(40).trim()
            } else {
                fallbackTitle(userQuestion)
            }
        } catch (e: Exception) {
            fallbackTitle(userQuestion)
        }
    }

    private fun cleanTitle(raw: String): String {
        var text = raw
            .replace(Regex("<think>.*?</think>", RegexOption.DOT_MATCHES_ALL), "")
            .trim()

        if (text.contains("<think>")) {
            text = text.substringBefore("<think>").trim()
        }

        text = text.replace(Regex("```(?:json)?\\s*|```"), "").trim()

        return try {
            val jsonStart = text.indexOf('{')
            val jsonEnd = text.lastIndexOf('}')

            if (jsonStart >= 0 && jsonEnd > jsonStart) {
                val json = JSONObject(text.substring(jsonStart, jsonEnd + 1))
                json.optString("title", "").trim()
            } else {
                text.trim('"', '\'', ' ', '\n', '\r')
            }
        } catch (e: Exception) {
            text.trim('"', '\'', ' ', '\n', '\r')
        }
    }

    private fun fallbackTitle(userQuestion: String): String {
        val text = userQuestion
            .replace(Regex("\\s+"), " ")
            .trim()

        if (text.isBlank()) return "Neuer Chat"

        if (text.matches(Regex("(?i)(hallo|hi|hey|moin|guten morgen|guten tag|guten abend|servus)[!. ]*"))) {
            return "Neuer Chat"
        }

        val maxLength = 25
        if (text.length <= maxLength) return text

        val truncated = text.take(maxLength)
        val lastSpace = truncated.lastIndexOf(' ')

        return if (lastSpace > 10) {
            truncated.take(lastSpace).trimEnd('.', ',', '!', '?')
        } else {
            truncated.trimEnd('.', ',', '!', '?')
        }
    }
}
