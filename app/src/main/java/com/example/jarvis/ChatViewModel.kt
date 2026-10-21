package com.example.jarvis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jarvis.domain.usecase.SendMessageUseCase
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
    private val sendMessageUseCase: SendMessageUseCase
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

        viewModelScope.launch {
            sendMessageUseCase.execute(
                scope = viewModelScope,
                currentSession = currentSession,
                text = text,
                onSessionUpdated = onSessionUpdated,
                onUiStateUpdate = { newState ->
                    _uiState.value = newState
                },
                initialUiState = _uiState.value
            )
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
