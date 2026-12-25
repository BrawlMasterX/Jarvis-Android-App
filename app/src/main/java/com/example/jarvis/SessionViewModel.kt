package com.example.jarvis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jarvis.domain.usecase.ChatTitleGenerator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SessionViewModel @Inject constructor(
    private val sessionManager: SessionManager,
    private val modelManager: ModelManager
) : ViewModel() {

    private val _sessions = MutableStateFlow<List<ChatSession>>(emptyList())
    val sessions: StateFlow<List<ChatSession>> = _sessions.asStateFlow()

    init {
        refreshSessionList()
    }

    fun refreshSessionList() {
        // WICHTIG: .toList() erzwingt eine NEW List-Instanz. getSessions() liefert
        // sonst immer dieselbe gecachte Liste — StateFlow dedupliziert die gleiche
        // Reference und die Drawer-UI (History links) wurde nie aktualisiert
        // (z. B. nach dem Umbenennen eines Chats).
        _sessions.value = sessionManager.getSessions().toList()
    }

    fun deleteSession(sessionId: String) {
        sessionManager.deleteSession(sessionId)
        refreshSessionList()
    }

    fun renameSession(sessionId: String, newTitle: String) {
        sessionManager.updateSessionTitle(sessionId, newTitle)
        refreshSessionList()
    }

    fun generateTitleForSession(
        session: ChatSession,
        onLoadingChange: (Boolean) -> Unit,
        onResult: (Result<String>) -> Unit
    ) {
        viewModelScope.launch {
            onLoadingChange(true)
            val result = ChatTitleGenerator.generateTitle(modelManager, session.messages)
            onLoadingChange(false)
            onResult(result)
        }
    }

    fun togglePin(sessionId: String) {
        sessionManager.togglePinSession(sessionId)
        refreshSessionList()
    }

    fun moveToFolder(sessionId: String, folderName: String?) {
        sessionManager.moveSessionToFolder(sessionId, folderName)
        refreshSessionList()
    }

    fun getFolders(): List<String> {
        return sessionManager.getSessions().mapNotNull { it.folder }.distinct().sorted()
    }
}
