package com.example.jarvis.engine

import com.example.jarvis.ChatMessage
import kotlinx.coroutines.flow.Flow

interface ChatEngine {
    suspend fun generateResponse(messages: List<ChatMessage>): String
    fun generateResponseStream(messages: List<ChatMessage>): Flow<String>
    suspend fun testConnection(): Result<String>
}
