package com.example.jarviz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jarviz.domain.usecase.ChatTitleGenerator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SessionViewModel @Inject constructor(
    private val sessionManager: SessionManager,
    private val modelManager: ModelManager
) : ViewModel() {

    val sessions: StateFlow<List<ChatSession>> = sessionManager.sessionsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = sessionManager.getSessions()
        )

    init {
        refreshSessionList()
    }

    fun refreshSessionList() {
        sessionManager.reload()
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

    fun moveToFolder(sessionId: String, folderName: String?) {
        sessionManager.moveSessionToFolder(sessionId, folderName)
        refreshSessionList()
    }

    fun getFolders(): List<String> {
        return sessionManager.getSessions().mapNotNull { it.folder }.distinct().sorted()
    }
}
