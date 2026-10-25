package com.example.jarvis.domain.usecase

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.annotation.RequiresApi
import com.example.jarvis.AppState
import com.example.jarvis.ChatMessage
import com.example.jarvis.ChatSession
import com.example.jarvis.ChatUiState
import com.example.jarvis.ModelManager
import com.example.jarvis.NotificationHelper
import com.example.jarvis.SessionManager
import dagger.hilt.android.qualifiers.ApplicationContext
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
    private val titleGenerator: ChatTitleGenerator,
    @ApplicationContext private val context: Context
) {

    @RequiresApi(Build.VERSION_CODES.N)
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

        var isStreamingFinished = false

        val titleModel = modelManager.getTitleModelPath()
        val isSimple = titleModel.isNullOrBlank() || titleModel == "__simple__"
        val timing = if (isSimple) "during" else modelManager.getTitleGenerationTiming()
        val userMessageCount = safeGetMessages().count { it.isUser }
        val isFirstMessage = (currentSession.title == "Neuer Chat" || currentSession.title == "Chat") && userMessageCount == 1

        fun launchTitleGeneration() {
            if ((currentSession.title == "Neuer Chat" || currentSession.title == "Chat") && sessionManager.getSession(currentSession.id) != null) {
                scope.launch {
                    val newTitle = titleGenerator.generate(text)
                    if (sessionManager.getSession(currentSession.id) != null) {
                        currentSession.title = newTitle
                        currentSession.lastUpdated = System.currentTimeMillis()
                        sessionManager.updateSession(currentSession)
                        onSessionUpdated()
                        onUiStateUpdate(initialUiState.copy(
                            activeSession = currentSession,
                            chatHistory = safeGetMessages(),
                            isLoading = if (isStreamingFinished) false else initialUiState.isLoading
                        ))
                    }
                }
            }
        }

        if (timing == "during" && isFirstMessage) {
            launchTitleGeneration()
        }

        // 2. Prepare AI Message (Streaming)
        val activeModelName = modelManager.getLocalModelName() ?: "Simulations-KI"
        var aiMsg = ChatMessage(text = "", isUser = false, senderName = "KI ($activeModelName)")
        var accumulatedText = ""
        var accumulatedThought = ""

        // --- CONNECTION TEST FOR OLLAMA / ENGINE ---
        val errorMsg = "Das ausgewählte Modell ($activeModelName) ist nicht erreichbar. Bitte wähle ein anderes Modell aus."
        try {
            val connectionResult = modelManager.testCurrentEngine()
            if (connectionResult.isFailure) {
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(context, errorMsg, Toast.LENGTH_LONG).show()
                }
                onUiStateUpdate(initialUiState.copy(
                    activeSession = currentSession,
                    chatHistory = safeGetMessages(),
                    isLoading = false,
                    showModelSelectionSheet = true,
                    modelUnreachableError = errorMsg,
                    pendingAutoResendPrompt = text
                ))
                return 
            }
        } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(context, errorMsg, Toast.LENGTH_LONG).show()
            }
            onUiStateUpdate(initialUiState.copy(
                activeSession = currentSession,
                chatHistory = safeGetMessages(),
                isLoading = false,
                showModelSelectionSheet = true,
                modelUnreachableError = errorMsg,
                pendingAutoResendPrompt = text
            ))
            return
        }
        // ----------------------------------

        val contextMessages = safeGetMessages() // send context including user msg

        // 3. Start Streaming
        try {
            modelManager.chatStream(contextMessages).collect { event ->
                if (event.chunk.isNotEmpty()) {
                    accumulatedText += event.chunk
                }
                if (event.thinking.isNotEmpty()) {
                    accumulatedThought += event.thinking
                }

                aiMsg = aiMsg.copy(
                    text = accumulatedText,
                    thought = accumulatedThought.ifBlank { null }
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
                    isLoading = true
                ))
            }

            isStreamingFinished = true

            if (timing == "after" && isFirstMessage) {
                launchTitleGeneration()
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

            val shouldNotify = !AppState.isAppInForeground || AppState.currentActiveSessionId != currentSession.id
            if (shouldNotify) {
                NotificationHelper.showChatFinishedNotification(context, currentSession)
            }

        } catch (e: kotlinx.coroutines.CancellationException) {
            isStreamingFinished = true

            if (timing == "after" && isFirstMessage) {
                launchTitleGeneration()
            }
            // User manually stopped generation or session was switched/deleted
            if (aiMsg.text.isNotBlank() || !aiMsg.thought.isNullOrBlank()) {
                synchronized(currentSession.messages) {
                    val index = currentSession.messages.indexOfFirst { it.id == aiMsg.id }
                    if (index != -1) {
                        currentSession.messages[index] = aiMsg
                    } else {
                        currentSession.messages.add(aiMsg)
                    }
                }
                currentSession.lastUpdated = System.currentTimeMillis()
                if (sessionManager.getSession(currentSession.id) != null) {
                    sessionManager.updateSession(currentSession)
                    onSessionUpdated()
                }
            } else {
                // If AI message was empty, remove it from session
                synchronized(currentSession.messages) {
                    currentSession.messages.removeIf { it.id == aiMsg.id }
                }
            }
            throw e
        } catch (e: Exception) {
            isStreamingFinished = true

            if (timing == "after" && isFirstMessage) {
                launchTitleGeneration()
            }

            if (aiMsg.text.isBlank() && aiMsg.thought.isNullOrBlank()) {
                val modelUnreachableError = "Das ausgewählte Modell ($activeModelName) ist nicht erreichbar. Bitte wähle ein anderes Modell aus."
                synchronized(currentSession.messages) {
                    currentSession.messages.removeIf { it.id == aiMsg.id }
                }
                currentSession.lastUpdated = System.currentTimeMillis()
                if (sessionManager.getSession(currentSession.id) != null) {
                    sessionManager.updateSession(currentSession)
                    onSessionUpdated()
                }
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(context, modelUnreachableError, Toast.LENGTH_LONG).show()
                }
                onUiStateUpdate(initialUiState.copy(
                    activeSession = currentSession,
                    chatHistory = safeGetMessages(),
                    isLoading = false,
                    showModelSelectionSheet = true,
                    modelUnreachableError = modelUnreachableError,
                    pendingAutoResendPrompt = text
                ))
                return
            }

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
            if (sessionManager.getSession(currentSession.id) != null) {
                sessionManager.updateSession(currentSession)
                onSessionUpdated()
            }

            onUiStateUpdate(initialUiState.copy(
                activeSession = currentSession,
                chatHistory = safeGetMessages(),
                isLoading = false
            ))
        }
    }
}
