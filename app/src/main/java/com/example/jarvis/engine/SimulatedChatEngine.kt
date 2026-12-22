package com.example.jarvis.engine

import com.example.jarvis.ChatMessage
import com.example.jarvis.tools.ThinkModeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class SimulatedChatEngine : ChatEngine {

    init {
        // Simulation kann nicht denken — Denk-Modus global ausschalten.
        ThinkModeState.setModelSupportsThinking(false)
    }

    override suspend fun generateResponse(messages: List<ChatMessage>): String {
        val lastUserMessage = messages.lastOrNull { it.isUser }?.text ?: "nothing"
        return "AI Response to: \"$lastUserMessage\" (Simuliert)"
    }

    override fun generateResponseStream(messages: List<ChatMessage>): Flow<ChatStreamEvent> = flow {
        val lastUserMessage = messages.lastOrNull { it.isUser }?.text ?: "nothing"
        val fullResponse = "AI Response to: \"$lastUserMessage\" (Simuliert)"
        emit(ChatStreamEvent(chunk = fullResponse))
    }

    override suspend fun testConnection(): Result<String> {
        return Result.success("Simulation active")
    }
}
