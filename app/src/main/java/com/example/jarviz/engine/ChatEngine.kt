package com.example.jarviz.engine

import com.example.jarviz.ChatMessage
import kotlinx.coroutines.flow.Flow

data class ChatStreamEvent(
    val chunk: String = "",
    /**
     * optionaler Denkprozess-Chunk (Reasoning), falls die Engine/der Server
     * Denken getrennt liefert (z. B. Ollama-Feld "thinking").
     */
    val thinkingChunk: String = ""
)

interface ChatEngine {
    suspend fun generateResponse(messages: List<ChatMessage>): String
    fun generateResponseStream(messages: List<ChatMessage>): Flow<ChatStreamEvent>
    suspend fun testConnection(): Result<String>
}
