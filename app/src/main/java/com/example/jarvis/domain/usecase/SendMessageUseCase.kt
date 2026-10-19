package com.example.jarvis.domain.usecase

import com.example.jarvis.ChatMessage
import com.example.jarvis.ChatSession
import com.example.jarvis.ModelManager
import com.example.jarvis.SessionManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import javax.inject.Inject

/**
 * UseCase for sending a message to the AI.
 * Encapsulates the orchestration between ChatSession, ModelManager and SessionManager.
 */
class SendMessageUseCase @Inject constructor(
    private val modelManager: ModelManager,
    private val sessionManager: SessionManager
) {
    // We need a scope for the streaming process. 
    // In a real app, this might be passed in or managed by the ViewModel.
    // For now, we'll use a scope that is tied to the lifecycle of the operation.
    
    suspend fun execute(
        scope: CoroutineScope,
        currentSession: ChatSession,
        text: String,
        onSessionUpdated: () -> Unit,
        onUiStateUpdate: (com.example.jarvis.ChatUiState) -> Unit,
        initialUiState: com.example.jarvis.ChatUiState
    ) {
        if (text.isBlank()) return

        // 1. Add User Message
        val userMsg = ChatMessage(text = text, isUser = true, senderName = "Du")
        currentSession.messages.add(userMsg)
        
        // Auto-Title logic
        if (currentSession.title == "Neuer Chat" || currentSession.title == "Chat") {
            currentSession.title = text.take(25) + (if (text.length > 25) "..." else "")
        }
        currentSession.lastUpdated = System.currentTimeMillis()
        sessionManager.updateSession(currentSession)
        onSessionUpdated()

        // Update UI with user message
        onUiStateUpdate(initialUiState.copy(
            activeSession = currentSession,
            chatHistory = currentSession.messages.toList()
        ))

        // 2. Prepare AI Message (Streaming)
        val activeModelName = modelManager.getLocalModelName() ?: "Simulations-KI"
        var aiMsg = ChatMessage(text = "", isUser = false, senderName = "KI ($activeModelName)")
        currentSession.messages.add(aiMsg)
        
        // Update UI with empty AI message
        onUiStateUpdate(initialUiState.copy(
            chatHistory = currentSession.messages.toList()
        ))

        // 3. Start Streaming
        try {
            modelManager.chatStream(currentSession.messages).collect { token ->
                val index = currentSession.messages.indexOfFirst { it.id == aiMsg.id }
                aiMsg = aiMsg.copy(text = aiMsg.text + token)
                
                if (index != -1) {
                    currentSession.messages[index] = aiMsg
                } else {
                    currentSession.messages.add(aiMsg)
                }
                
                onUiStateUpdate(initialUiState.copy(
                    chatHistory = currentSession.messages.toList()
                ))
            }
            
            // Finalize AI message
            currentSession.lastUpdated = System.currentTimeMillis()
            sessionManager.updateSession(currentSession)
            onSessionUpdated()
            
        } catch (e: Exception) {
            val index = currentSession.messages.indexOfFirst { it.id == aiMsg.id }
            aiMsg = aiMsg.copy(text = "Fehler: ${e.message}")
            if (index != -1) {
                currentSession.messages[index] = aiMsg
            } else {
                currentSession.messages.add(aiMsg)
            }
            onUiStateUpdate(initialUiState.copy(
                chatHistory = currentSession.messages.toList()
            ))
        }
    }
}
