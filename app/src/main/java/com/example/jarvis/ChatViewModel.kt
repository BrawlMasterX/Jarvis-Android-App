package com.example.jarvis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * UI State für den Chat.
 */
data class ChatUiState(
    val activeSession: ChatSession? = null,
    val chatHistory: List<ChatMessage> = emptyList(),
    val isLoading: Boolean = false,
    val modelName: String? = null
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val modelManager: ModelManager,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private val _modelName = MutableStateFlow<String?>(null)
    val modelName: StateFlow<String?> = _modelName.asStateFlow()

    init {
        observeModelStatus()
        observeLoading()
        createNewChat()
    }

    private fun observeModelStatus() {
        viewModelScope.launch {
            _modelName.value = modelManager.getLocalModelName()
        }
    }

    private fun observeLoading() {
        viewModelScope.launch {
            modelManager.isLoading.collect { isLoading ->
                _uiState.update { it.copy(isLoading = isLoading) }
            }
        }
    }

    fun createNewChat(): ChatSession {
        val newSession = ChatSession(title = "Neuer Chat")
        _uiState.update {
            it.copy(
                activeSession = newSession,
                chatHistory = emptyList()
            )
        }
        return newSession
    }

    fun loadSession(session: ChatSession) {
        _uiState.update {
            it.copy(
                activeSession = session,
                chatHistory = session.messages.toList()
            )
        }
    }

    fun sendMessage(text: String, onSessionUpdated: () -> Unit = {}) {
        val currentSession = _uiState.value.activeSession ?: createNewChat()
        if (text.isBlank()) return

        // 1. User Nachricht hinzufügen
        val userMsg = ChatMessage(text = text, isUser = true, senderName = "Du")
        currentSession.messages.add(userMsg)
        
        // Auto-Titel Logik
        if (currentSession.title == "Neuer Chat" || currentSession.title == "Chat") {
            currentSession.title = text.take(25) + (if (text.length > 25) "..." else "")
        }
        currentSession.lastUpdated = System.currentTimeMillis()
        sessionManager.updateSession(currentSession)
        onSessionUpdated()

        _uiState.update { it.copy(activeSession = currentSession, chatHistory = currentSession.messages.toList()) }

        // 2. KI Nachricht vorbereiten (Streaming)
        val activeModelName = modelManager.getLocalModelName() ?: "Simulations-KI"
        var aiMsg = ChatMessage(text = "", isUser = false, senderName = "KI ($activeModelName)")
        currentSession.messages.add(aiMsg)
        
        _uiState.update { it.copy(chatHistory = currentSession.messages.toList()) }

        // 3. Streaming starten
        viewModelScope.launch {
            try {
                modelManager.chatStream(currentSession.messages.toList()).collect { token ->
                    val index = currentSession.messages.indexOfFirst { it.id == aiMsg.id }
                    aiMsg = aiMsg.copy(text = aiMsg.text + token)
                    if (index != -1) {
                        currentSession.messages[index] = aiMsg
                    } else {
                        currentSession.messages.add(aiMsg)
                    }
                    _uiState.update { it.copy(chatHistory = currentSession.messages.toList()) }
                }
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
                _uiState.update { it.copy(chatHistory = currentSession.messages.toList()) }
            }
        }
    }

    fun switchModel(path: String) {
        viewModelScope.launch {
            modelManager.switchModel(path)
            _modelName.value = modelManager.getLocalModelName()
        }
    }

    fun switchToSimulation() {
        viewModelScope.launch {
            modelManager.switchToSimulation()
            _modelName.value = modelManager.getLocalModelName()
        }
    }

    override fun onCleared() {
        super.onCleared()
        modelManager.shutdown()
    }
}
