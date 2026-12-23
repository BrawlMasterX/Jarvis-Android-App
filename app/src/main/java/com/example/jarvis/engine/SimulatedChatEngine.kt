package com.example.jarvis.engine

import com.example.jarvis.ChatMessage
import com.example.jarvis.tools.ThinkModeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Fallback-Engine ohne echtes Modell: beantwortet jede Nachricht deterministisch
 * mit einem Echo. Dient als sicherer Zustand, wenn kein Modell geladen ist oder
 * das zuletzt aktive Modell entfernt/geladen wurde. Kann nicht denken — deshalb wird
 * hier die globale Thinking-Capability ausdrücklich auf false gesetzt.
 */
class SimulatedChatEngine : ChatEngine {

    init {
        // Simulation kann nicht denken — Denk-Modus global ausschalten.
        ThinkModeState.setModelSupportsThinking(false)
    }

    override suspend fun generateResponse(messages: List<ChatMessage>): String {
        val lastUserMessage = messages.lastOrNull { it.isUser }?.text ?: "nothing"
        return "AI Response to: \"$lastUserMessage\" (Simuliert)${attachmentSuffix(messages)}"
    }

    override fun generateResponseStream(messages: List<ChatMessage>): Flow<ChatStreamEvent> = flow {
        val lastUserMessage = messages.lastOrNull { it.isUser }?.text ?: "nothing"
        val fullResponse = "AI Response to: \"$lastUserMessage\" (Simuliert)${attachmentSuffix(messages)}"
        emit(ChatStreamEvent(chunk = fullResponse))
    }

    override suspend fun testConnection(): Result<String> {
        return Result.success("Simulation active")
    }

    private fun attachmentSuffix(messages: List<ChatMessage>): String {
        val lastUser = messages.lastOrNull { it.isUser } ?: return ""
        if (lastUser.attachments.isEmpty()) return ""
        return " (Simuliert: ${lastUser.attachments.size} Anhang/Anhänge empfangen)"
    }
}