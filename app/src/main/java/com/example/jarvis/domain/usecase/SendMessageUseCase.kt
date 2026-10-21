package com.example.jarvis.domain.usecase

import com.example.jarvis.ChatMessage
import com.example.jarvis.ChatSession
import com.example.jarvis.ChatUiState
import com.example.jarvis.ModelManager
import com.example.jarvis.SessionManager
import com.example.jarvis.ui.components.parseThinkTag
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * UseCase for sending a message to the AI.
 * Encapsulates the orchestration between ChatSession, ModelManager and SessionManager.
 */
class SendMessageUseCase @Inject constructor(
    private val modelManager: ModelManager,
    private val sessionManager: SessionManager,
    private val titleGenerator: ChatTitleGenerator
) {

    suspend fun execute(
        scope: CoroutineScope,
        currentSession: ChatSession,
        text: String,
        onSessionUpdated: () -> Unit,
        onUiStateUpdate: (ChatUiState) -> Unit,
        initialUiState: ChatUiState
    ) {
        if (text.isBlank()) return

        fun safeGetMessages(): List<ChatMessage> {
            return synchronized(currentSession.messages) {
                currentSession.messages.toList()
            }
        }

        // 1. Add User Message
        val userMsg = ChatMessage(text = text, isUser = true, senderName = "Du")
        synchronized(currentSession.messages) {
            currentSession.messages.add(userMsg)
        }

        currentSession.lastUpdated = System.currentTimeMillis()
        sessionManager.updateSession(currentSession)
        onSessionUpdated()

        // Update UI with user message and set isLoading = true while waiting for AI response
        onUiStateUpdate(initialUiState.copy(
            activeSession = currentSession,
            chatHistory = safeGetMessages(),
            isLoading = true
        ))

        // 2. Prepare AI Message (Streaming)
        val activeModelName = modelManager.getLocalModelName() ?: "Simulations-KI"
        var aiMsg = ChatMessage(text = "", isUser = false, senderName = "KI ($activeModelName)")
        var rawAccumulated = ""

        val contextMessages = safeGetMessages() // send context including user msg

        // 3. Start Streaming
        try {
            modelManager.chatStream(contextMessages).collect { token ->
                rawAccumulated += token
                val (extractedThought, extractedText) = parseThinkTag(rawAccumulated)

                aiMsg = aiMsg.copy(
                    text = extractedText,
                    thought = extractedThought
                )

                synchronized(currentSession.messages) {
                    val index = currentSession.messages.indexOfFirst { it.id == aiMsg.id }
                    if (index != -1) {
                        currentSession.messages[index] = aiMsg
                    } else {
                        currentSession.messages.add(aiMsg)
                    }
                }

                onUiStateUpdate(initialUiState.copy(
                    activeSession = currentSession,
                    chatHistory = safeGetMessages(),
                    isLoading = false
                ))
            }

            // Complete stream & persist final session state
            currentSession.lastUpdated = System.currentTimeMillis()
            sessionManager.updateSession(currentSession)
            onSessionUpdated()

            onUiStateUpdate(initialUiState.copy(
                activeSession = currentSession,
                chatHistory = safeGetMessages(),
                isLoading = false
            ))

            // 4. Trigger Title Generation if needed
            if (currentSession.title == "Neuer Chat" || currentSession.title == "Chat") {
                scope.launch {
                    val newTitle = titleGenerator.generate(safeGetMessages())
                    currentSession.title = newTitle
                    currentSession.lastUpdated = System.currentTimeMillis()
                    sessionManager.updateSession(currentSession)
                    onSessionUpdated()
                    onUiStateUpdate(initialUiState.copy(
                        activeSession = currentSession,
                        chatHistory = safeGetMessages(),
                        isLoading = false
                    ))
                }
            }

        } catch (e: Exception) {
            val errorText = if (aiMsg.text.isNotBlank()) aiMsg.text + "\n[Fehler: ${e.message}]" else "Fehler: ${e.message}"
            aiMsg = aiMsg.copy(text = errorText)
            synchronized(currentSession.messages) {
                val index = currentSession.messages.indexOfFirst { it.id == aiMsg.id }
                if (index != -1) {
                    currentSession.messages[index] = aiMsg
                } else {
                    currentSession.messages.add(aiMsg)
                }
            }

            // Persist the error message too
            currentSession.lastUpdated = System.currentTimeMillis()
            sessionManager.updateSession(currentSession)
            onSessionUpdated()

            onUiStateUpdate(initialUiState.copy(
                activeSession = currentSession,
                chatHistory = safeGetMessages(),
                isLoading = false
            ))
        }
    }
}
