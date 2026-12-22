package com.example.jarvis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jarvis.domain.usecase.SendMessageUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * UI State für den Chat.
 */
/**
 * UI State für den Chat.
 */
data class ChatUiState(
    val activeSession: ChatSession? = null,
    val chatHistory: List<ChatMessage> = emptyList(),
    val isLoading: Boolean = false,
    val modelName: String? = null,
    val showModelSelectionSheet: Boolean = false,
    val modelUnreachableError: String? = null,
    val pendingAutoResendPrompt: String? = null
)


@HiltViewModel
class ChatViewModel @Inject constructor(
    private val modelManager: ModelManager,
    private val sendMessageUseCase: SendMessageUseCase,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    val currentModel: StateFlow<ModelInfo> = modelManager.currentModel

    val modelName: StateFlow<String?> = modelManager.currentModel
        .map { if (it.isSimulation) null else it.name }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = if (modelManager.currentModel.value.isSimulation) null else modelManager.currentModel.value.name
        )

    val availableModels: StateFlow<List<ModelInfo>> = modelManager.availableModels

    val modelStatus: StateFlow<ModelStatusInfo> = modelManager.modelStatus

    private var activeGenerationJob: Job? = null

    init {
        observeLoading()
        createNewChat()
    }

    fun extendModelTimer() {
        modelManager.resetInactivityTimer(300)
    }

    fun unloadModelNow() {
        modelManager.unloadModelManually()
    }

    fun refreshModelStatus() {
        viewModelScope.launch {
            modelManager.refreshLiveModelStatus()
        }
    }

    fun checkAndAutoLoadOnResume() {
        modelManager.checkAndAutoLoadOnResume()
    }

    fun refreshModels() {
        // Models are automatically observed via StateFlow from ModelManager
    }

    private fun observeLoading() {
        viewModelScope.launch {
            modelManager.isLoading.collect { isLoading ->
                if (activeGenerationJob == null || !activeGenerationJob!!.isActive) {
                    _uiState.update { it.copy(isLoading = isLoading) }
                }
            }
        }
    }

    fun stopGeneration() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        _uiState.update { it.copy(isLoading = false) }
    }

    fun createNewChat(): ChatSession {
        stopGeneration()
        val newSession = ChatSession(title = "Neuer Chat")
        AppState.currentActiveSessionId = newSession.id
        _uiState.update {
            it.copy(
                activeSession = newSession,
                chatHistory = emptyList(),
                isLoading = false
            )
        }
        return newSession
    }

    fun loadSession(session: ChatSession) {
        stopGeneration()
        AppState.currentActiveSessionId = session.id
        val safeMessages = synchronized(session.messages) { session.messages.toList() }
        _uiState.update {
            it.copy(
                activeSession = session,
                chatHistory = safeMessages,
                isLoading = false
            )
        }
    }

    fun loadSessionById(sessionId: String) {
        val session = sessionManager.getSession(sessionId)
        if (session != null) {
            loadSession(session)
        }
    }

    fun deleteSession(sessionId: String, onSessionUpdated: () -> Unit = {}) {
        val currentActiveId = _uiState.value.activeSession?.id
        if (currentActiveId == sessionId) {
            stopGeneration()
        }

        sessionManager.deleteSession(sessionId)

        if (currentActiveId == sessionId) {
            createNewChat()
        } else {
            AppState.currentActiveSessionId = _uiState.value.activeSession?.id
        }
        onSessionUpdated()
    }

    fun sendMessage(text: String, onSessionUpdated: () -> Unit = {}) {
        if (text.isBlank()) return
        stopGeneration()

        _uiState.update {
            it.copy(
                modelUnreachableError = null,
                pendingAutoResendPrompt = null
            )
        }

        val currentSession = _uiState.value.activeSession ?: createNewChat()

        _uiState.update { it.copy(isLoading = true) }

        activeGenerationJob = viewModelScope.launch {
            try {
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
            } finally {
                _uiState.update { it.copy(isLoading = false) }
                activeGenerationJob = null
            }
        }
    }

    fun deleteMessage(messageId: String, onSessionUpdated: () -> Unit = {}) {
        val currentSession = _uiState.value.activeSession ?: return
        synchronized(currentSession.messages) {
            val index = currentSession.messages.indexOfFirst { it.id == messageId }
            if (index == -1) return@synchronized

            val msgToDelete = currentSession.messages[index]
            if (msgToDelete.isUser) {
                // Remove user message
                currentSession.messages.removeAt(index)
                // If the next message was the AI response to this user message, delete it too
                if (index < currentSession.messages.size && !currentSession.messages[index].isUser) {
                    currentSession.messages.removeAt(index)
                }
            } else {
                // Delete AI message
                currentSession.messages.removeAt(index)
            }
        }

        currentSession.lastUpdated = System.currentTimeMillis()
        sessionManager.updateSession(currentSession)
        onSessionUpdated()

        val updatedMessages = synchronized(currentSession.messages) { currentSession.messages.toList() }
        _uiState.update {
            it.copy(
                chatHistory = updatedMessages
            )
        }
    }

    fun editUserMessage(messageId: String, newText: String, onSessionUpdated: () -> Unit = {}) {
        if (newText.isBlank()) return
        stopGeneration()

        val currentSession = _uiState.value.activeSession ?: return

        synchronized(currentSession.messages) {
            val index = currentSession.messages.indexOfFirst { it.id == messageId }
            if (index == -1) return@synchronized

            // Truncate messages after this point
            while (currentSession.messages.size > index + 1) {
                currentSession.messages.removeAt(currentSession.messages.size - 1)
            }

            // Update user message text
            val oldMsg = currentSession.messages[index]
            currentSession.messages[index] = oldMsg.copy(text = newText)
        }

        currentSession.lastUpdated = System.currentTimeMillis()
        sessionManager.updateSession(currentSession)
        onSessionUpdated()

        // Re-generate response
        val updatedUserMsgText = synchronized(currentSession.messages) {
            currentSession.messages.lastOrNull()?.text ?: ""
        }

        if (updatedUserMsgText.isNotBlank()) {
            // Remove the last message from session object so sendMessageUseCase can re-add it cleanly
            synchronized(currentSession.messages) {
                if (currentSession.messages.isNotEmpty()) {
                    currentSession.messages.removeAt(currentSession.messages.size - 1)
                }
            }
            sendMessage(updatedUserMsgText, onSessionUpdated)
        }
    }

    fun regenerateAiResponse(aiMessageId: String, onSessionUpdated: () -> Unit = {}) {
        stopGeneration()

        val currentSession = _uiState.value.activeSession ?: return

        var promptToReRun: String? = null
        synchronized(currentSession.messages) {
            val index = currentSession.messages.indexOfFirst { it.id == aiMessageId }
            if (index == -1) return@synchronized

            // Find preceding user prompt
            var userIndex = index - 1
            while (userIndex >= 0 && !currentSession.messages[userIndex].isUser) {
                userIndex--
            }

            if (userIndex >= 0) {
                promptToReRun = currentSession.messages[userIndex].text
                // Truncate everything from userIndex onwards
                while (currentSession.messages.size > userIndex) {
                    currentSession.messages.removeAt(currentSession.messages.size - 1)
                }
            }
        }

        if (promptToReRun != null && promptToReRun!!.isNotBlank()) {
            currentSession.lastUpdated = System.currentTimeMillis()
            sessionManager.updateSession(currentSession)
            onSessionUpdated()
            sendMessage(promptToReRun!!, onSessionUpdated)
        }
    }

    fun showModelSelectionSheet() {
        _uiState.update { it.copy(showModelSelectionSheet = true) }
    }

    fun dismissModelSelectionSheet() {
        _uiState.update { it.copy(showModelSelectionSheet = false, modelUnreachableError = null) }
    }

    fun switchModel(path: String, onSessionUpdated: () -> Unit = {}) {
        viewModelScope.launch {
            modelManager.switchModel(path)
            dismissModelSelectionSheet()
            checkAndPerformAutoResend(onSessionUpdated)
        }
    }

    fun switchToSimulation(onSessionUpdated: () -> Unit = {}) {
        viewModelScope.launch {
            modelManager.switchToSimulation()
            dismissModelSelectionSheet()
            checkAndPerformAutoResend(onSessionUpdated)
        }
    }

    private fun checkAndPerformAutoResend(onSessionUpdated: () -> Unit = {}) {
        val promptToResend = _uiState.value.pendingAutoResendPrompt
        if (!promptToResend.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    pendingAutoResendPrompt = null,
                    modelUnreachableError = null
                )
            }
            val currentSession = _uiState.value.activeSession
            if (currentSession != null) {
                synchronized(currentSession.messages) {
                    if (currentSession.messages.isNotEmpty() && currentSession.messages.last().isUser) {
                        currentSession.messages.removeAt(currentSession.messages.size - 1)
                    }
                }
            }
            sendMessage(promptToResend, onSessionUpdated)
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopGeneration()
        modelManager.shutdown()
    }
}
