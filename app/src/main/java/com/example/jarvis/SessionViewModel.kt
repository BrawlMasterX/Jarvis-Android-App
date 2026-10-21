package com.example.jarvis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SessionViewModel @Inject constructor(
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _sessions = MutableStateFlow<List<ChatSession>>(emptyList())
    val sessions: StateFlow<List<ChatSession>> = _sessions.asStateFlow()

    init {
        refreshSessionList()
    }

    fun refreshSessionList() {
        _sessions.value = sessionManager.getSessions()
    }

    fun deleteSession(sessionId: String) {
        sessionManager.deleteSession(sessionId)
        refreshSessionList()
    }

    fun renameSession(sessionId: String, newTitle: String) {
        sessionManager.updateSessionTitle(sessionId, newTitle)
        refreshSessionList()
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
