package com.example.jarvis.engine

import com.example.jarvis.ChatMessage
import kotlinx.coroutines.flow.Flow

data class ChatStreamEvent(
    val chunk: String = "",
    val thinking: String = ""
)

interface ChatEngine {
    suspend fun generateResponse(messages: List<ChatMessage>): String
    fun generateResponseStream(messages: List<ChatMessage>): Flow<ChatStreamEvent>
    suspend fun testConnection(): Result<String>
}
