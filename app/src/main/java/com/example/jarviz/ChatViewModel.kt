package com.example.jarviz

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jarviz.data.AttachmentStore
import com.example.jarviz.domain.usecase.SendMessageUseCase
import com.example.jarviz.model.Attachment
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

import com.example.jarviz.domain.usecase.ChatTitleGenerator

/**
 * UI State für den Chat.
 */
data class ChatUiState(
    val activeSession: ChatSession? = null,
    val chatHistory: List<ChatMessage> = emptyList(),
    val isLoading: Boolean = false,
    val isGeneratingTitle: Boolean = false,
    val titleGenerationError: String? = null,
    val modelName: String? = null,
    val showModelSelectionSheet: Boolean = false,
    val modelUnreachableError: String? = null,
    val pendingAutoResendPrompt: String? = null,
    /**
     * ID der AI-Nachricht, deren Antwort gerade per "Fortsetzen" verlängert wird.
     * Solange gesetzt, bleibt die Aktionsleiste dieser Nachricht verborgen.
     */
    val continuingMessageId: String? = null
)


@HiltViewModel
class ChatViewModel @Inject constructor(
    private val modelManager: ModelManager,
    private val sendMessageUseCase: SendMessageUseCase,
    private val sessionManager: SessionManager,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    /**
     * Anhänge, die der Nutzer ausgewählt, aber noch nicht gesendet hat.
     * Siehe [AttachmentStore]: die Bytes liegen schon im internen Storage.
     */
    private val _pendingAttachments = MutableStateFlow<List<Attachment>>(emptyList())
    val pendingAttachments: StateFlow<List<Attachment>> = _pendingAttachments.asStateFlow()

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

    private val _showVoskMissingDialog = MutableStateFlow(false)
    val showVoskMissingDialog: StateFlow<Boolean> = _showVoskMissingDialog.asStateFlow()

    fun showVoskMissingDialog() {
        _showVoskMissingDialog.value = true
    }

    fun dismissVoskMissingDialog() {
        _showVoskMissingDialog.value = false
    }

    private var activeGenerationJob: Job? = null

    init {
        observeLoading()
        createNewChat()
        com.example.jarviz.audio.AudioFileTranscriber.onVoskMissingModel = {
            showVoskMissingDialog()
        }
    }

    fun extendModelTimer() {
        modelManager.resetInactivityTimer(300)
    }

    fun unloadModelNow() {
        modelManager.unloadModelManually()
    }

    fun preloadModel() {
        modelManager.preloadModel()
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
                // During active generation the ViewModel drives isLoading itself.
                val job = activeGenerationJob
                if (job == null || !job.isActive) {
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
        val newSession = ChatSession(initialTitle = "Neuer Chat")
        AppState.currentActiveSessionId = newSession.id
        _uiState.update {
            it.copy(
                activeSession = newSession,
                chatHistory = emptyList(),
                isLoading = false,
                isGeneratingTitle = false,
                titleGenerationError = null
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
                isLoading = false,
                isGeneratingTitle = false,
                titleGenerationError = null
            )
        }
    }

    fun generateTitleForActiveSession(onSessionUpdated: () -> Unit = {}) {
        val active = _uiState.value.activeSession ?: return
        if (active.messages.isEmpty()) return

        // AICore/Gemini Nano blockiert Anfragen aus dem Hintergrund systemseitig
        // ("[ErrorCode 30] Background usage is blocked"). Titel daher in die
        // persistierte Queue legen und generieren, sobald die App wieder im
        // Vordergrund ist (MainActivity.onResume -> resumePendingTitles).
        if (!AppState.isAppInForeground) {
            PendingTitleStore.enqueue(appContext, active.id)
            return
        }

        _uiState.update { it.copy(isGeneratingTitle = true, titleGenerationError = null) }

        viewModelScope.launch {
            val result = ChatTitleGenerator.generateTitle(modelManager, active.messages)
            result.onSuccess { newTitle ->
                active.title = newTitle
                active.isInitialSimulationTitle = false
                sessionManager.updateSession(active)
                onSessionUpdated()
                _uiState.update {
                    it.copy(
                        activeSession = active,
                        isGeneratingTitle = false,
                        titleGenerationError = null
                    )
                }
            }.onFailure { error ->
                // Zweite Absicherung: falls die App zwischen Guard und Aufruf in den
                // Hintergrund gewechselt ist, Titel nicht verlieren, sondern einreihen.
                if (!AppState.isAppInForeground) {
                    PendingTitleStore.enqueue(appContext, active.id)
                    _uiState.update { it.copy(isGeneratingTitle = false, titleGenerationError = null) }
                } else {
                    _uiState.update {
                        it.copy(
                            isGeneratingTitle = false,
                            titleGenerationError = error.message ?: "Titel konnte nicht generiert werden"
                        )
                    }
                }
            }
        }
    }

    /**
     * Generiert die Titel aller Sessions nach, die in die [PendingTitleStore]-Queue eingereiht
     * wurden, weil die App beim Fälligwerden im Hintergrund war (AICore blockt Hintergrund-
     * Anfragen mit "[ErrorCode 30] Background usage is blocked"). Wird aus
     * MainActivity.onResume() aufgerufen.
     */
    fun resumePendingTitles(onSessionUpdated: () -> Unit = {}) {
        val pendingIds = PendingTitleStore.takeAll(appContext)
        if (pendingIds.isEmpty()) return

        viewModelScope.launch {
            for (sessionId in pendingIds) {
                val session = sessionManager.getSession(sessionId) ?: continue
                val result = ChatTitleGenerator.generateTitle(modelManager, session.messages)
                result.onSuccess { newTitle ->
                    session.title = newTitle
                    session.isInitialSimulationTitle = false
                    sessionManager.updateSessionTitle(
                        sessionId,
                        newTitle,
                        isInitialSimulationTitle = false
                    )
                    if (_uiState.value.activeSession?.id == sessionId) {
                        _uiState.update { state ->
                            state.copy(
                                activeSession = session,
                                titleGenerationError = null
                            )
                        }
                    }
                    onSessionUpdated()
                }.onFailure {
                    Log.w("ChatViewModel", "Aufgeschobene Titel-Generierung für $sessionId fehlgeschlagen: ${it.message}")
                }
            }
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
            _pendingAttachments.value = emptyList()
        }

        // Anhänge der Session vom Disk entfernen (Pruning).
        AttachmentStore.deleteSessionAttachments(appContext, sessionId)

        sessionManager.deleteSession(sessionId)

        if (currentActiveId == sessionId) {
            createNewChat()
        }
        onSessionUpdated()
    }

    /** Fügt dem aktuellen Input Anhänge hinzu (Kompression passiert schon beim Auswählen). */
    fun addPendingAttachments(attachments: List<Attachment>) {
        if (attachments.isEmpty()) return
        _pendingAttachments.update { current -> current + attachments }
    }

    /** Entfernt einen Anhang aus dem Pending-State UND von der Platte. */
    fun removePendingAttachment(attachment: Attachment) {
        AttachmentStore.deleteAttachment(appContext, _uiState.value.activeSession?.id ?: "", attachment)
        _pendingAttachments.update { current -> current.filterNot { it.id == attachment.id } }
    }

    /** Leert den Pending-State inkl. Dateilöschung (z.B. bei Session-Wechsel). */
    fun clearPendingAttachments() {
        val sessionId = _uiState.value.activeSession?.id ?: return
        _pendingAttachments.value.forEach { attachment ->
            AttachmentStore.deleteAttachment(appContext, sessionId, attachment)
        }
        _pendingAttachments.value = emptyList()
    }

    /**
     * Importiert Fotos vom Photo-Picker in den internen Storage (Kompression passiert hier sofort, nicht erst beim Senden) und
     * hängt sie an den Pending-State.
     */
    fun importPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val imported = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    AttachmentStore.importPhoto(appContext, activeAttachmentSessionId(), uri)
                }
            }
            if (imported.isNotEmpty()) addPendingAttachments(imported)
        }
    }

    /** Importiert eine Datei vom Document-Picker. */
    fun importFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val imported = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    AttachmentStore.importFile(appContext, activeAttachmentSessionId(), uri)
                }
            }
            if (imported.isNotEmpty()) addPendingAttachments(imported)
        }
    }

    /** Importiert ein direkt geliefertes Kamera-Bitmap (TakePicturePreview). */
    fun importCameraPhoto(bitmap: Bitmap?) {
        if (bitmap == null) return
        viewModelScope.launch {
            val attachment = withContext(Dispatchers.IO) {
                AttachmentStore.importPhotoBitmap(appContext, activeAttachmentSessionId(), bitmap)
            }
            if (attachment != null) addPendingAttachments(listOf(attachment))
        }
    }

    /** Session-ID für Anhangs-Storage: aktive Session, Fallback "default". */
    private fun activeAttachmentSessionId(): String =
        _uiState.value.activeSession?.id ?: AppState.currentActiveSessionId ?: "default"

    fun sendMessage(text: String, onSessionUpdated: () -> Unit = {}, attachments: List<Attachment> = emptyList()) {
        if (text.isBlank() && attachments.isEmpty()) return
        stopGeneration()

        // Sofort leeren, damit während der Generierung der Anhang unten verschwindet
        _pendingAttachments.value = emptyList()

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
                    attachments = attachments,
                    onSessionUpdated = onSessionUpdated,
                    onUiStateUpdate = { newState ->
                        _uiState.value = newState
                    },
                    initialUiState = _uiState.value
                )
            } finally {
                _uiState.update { it.copy(isLoading = false) }
                activeGenerationJob = null
                maybeAutoGenerateTitle(onSessionUpdated)
            }
        }
    }

    /**
     * Titel-Auto-Generierung gemäß App-Einstellung [TitleAutoMode]:
     *  - [TitleAutoMode.NEVER]: nie (nur manuell per Button)
     *  - [TitleAutoMode.INITIAL]: einmal, direkt nach dem allerersten Nachrichtenaustausch
     *  - [TitleAutoMode.EVERY_MESSAGE]: nach jeder Nutzernachricht
     */
    private fun maybeAutoGenerateTitle(onSessionUpdated: () -> Unit) {
        val mode = AppSettings.getTitleAutoMode(appContext)
        if (mode == TitleAutoMode.NEVER) return

        val session = _uiState.value.activeSession ?: return
        val userMsgCount = synchronized(session.messages) { session.messages.count { it.isUser } }
        if (userMsgCount == 0) return
        // INITIAL-Modus: nur beim allerersten Nachrichtenaustausch automatisch generieren.
        if (mode == TitleAutoMode.INITIAL && userMsgCount > 1) return

        generateTitleForActiveSession(onSessionUpdated)
    }

    /**
     * Benennt die AKTIVE Session um (Live-Update von TopBar + Drawer) OHNE die
     * Reihenfolge der Sessionliste zu ändern — [SessionManager.updateSessionTitle]
     * berührt lastUpdated nicht mehr.
     */
    fun renameActiveSessionTitle(newTitle: String) {
        val session = _uiState.value.activeSession ?: return
        session.title = newTitle.trim().ifEmpty { "Neuer Chat" }
        sessionManager.updateSessionTitle(session.id, session.title)
        // Snapshot-State (ChatSession.title) aktualisiert Drawer + TopBar sofort —
        // kein copy() mehr nötig.
        _uiState.update { it.copy(activeSession = session) }
    }

    /** Löscht die gegebenen Anhänge vom Disk (analog zur deleteMessage-Logik). */
    private fun deleteAttachmentsOf(sessionId: String, attachments: List<Attachment>) {
        attachments.forEach { attachment ->
            AttachmentStore.deleteAttachment(appContext, sessionId, attachment)
        }
    }

    fun deleteMessage(messageId: String, onSessionUpdated: () -> Unit = {}) {
        val currentSession = _uiState.value.activeSession ?: return
        synchronized(currentSession.messages) {
            val index = currentSession.messages.indexOfFirst { it.id == messageId }
            if (index == -1) return@synchronized

            val msgToDelete = currentSession.messages[index]
            // Anhänge der gelöschten Nachricht vom Disk entfernen.
            msgToDelete.attachments.forEach { attachment ->
                AttachmentStore.deleteAttachment(appContext, currentSession.id, attachment)
            }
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

    fun editUserMessage(messageId: String, newText: String, newAttachments: List<Attachment>, onSessionUpdated: () -> Unit = {}) {
        if (newText.isBlank() && newAttachments.isEmpty()) return
        stopGeneration()

        val currentSession = _uiState.value.activeSession ?: return

        synchronized(currentSession.messages) {
            val index = currentSession.messages.indexOfFirst { it.id == messageId }
            if (index == -1) return@synchronized

            // Truncate messages from index onwards
            val keptFileNames = newAttachments.map { it.fileName }.toSet()
            val oldMsg = currentSession.messages[index]
            deleteAttachmentsOf(currentSession.id, oldMsg.attachments.filter { it.fileName !in keptFileNames })

            deleteAttachmentsOf(
                currentSession.id,
                currentSession.messages.subList(index + 1, currentSession.messages.size).flatMap { it.attachments }
            )
            while (currentSession.messages.size > index) {
                currentSession.messages.removeAt(currentSession.messages.size - 1)
            }
        }

        currentSession.lastUpdated = System.currentTimeMillis()
        sessionManager.updateSession(currentSession)
        
        val updatedHistory = synchronized(currentSession.messages) { currentSession.messages.toList() }
        _uiState.update { it.copy(chatHistory = updatedHistory) }
        onSessionUpdated()

        sendMessage(newText, onSessionUpdated, newAttachments)
    }

    fun regenerateAiResponse(aiMessageId: String, onSessionUpdated: () -> Unit = {}) {
        stopGeneration()

        val currentSession = _uiState.value.activeSession ?: return

        var promptToReRun: String? = null
        var userAttachments: List<Attachment> = emptyList()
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
                userAttachments = currentSession.messages[userIndex].attachments
                // Anhänge der NACHFOLGENDEN (entfernten) Nachrichten vom Disk löschen
                // (Leak-Schutz, analog deleteMessage). Die Anhänge der Nutzernachricht
                // selbst (userIndex) MÜSSEN auf dem Disk bleiben: sendMessage hängt
                // dieselben Attachment-Metadaten erneut an; buildWorkingContext
                // liest die Bild-Bytes für die Übergabe ans Modell (runtimeImages) von der Platte.
                deleteAttachmentsOf(
                    currentSession.id,
                    currentSession.messages.subList(userIndex + 1, currentSession.messages.size).flatMap { it.attachments }
                )
                // Truncate everything from userIndex onwards
                while (currentSession.messages.size > userIndex) {
                    currentSession.messages.removeAt(currentSession.messages.size - 1)
                }
            }
        }

        if (promptToReRun != null && (promptToReRun!!.isNotBlank() || userAttachments.isNotEmpty())) {
            currentSession.lastUpdated = System.currentTimeMillis()
            sessionManager.updateSession(currentSession)
            onSessionUpdated()
            sendMessage(promptToReRun!!, onSessionUpdated, userAttachments)
        }
    }

    /**
     * Setzt die (abgebrochene) Antwort der KI NAHTLOS fort: Die neu generierten
     * Tokens werden direkt an die bestehende Bubble angehängt (keine neue
     * Nachricht). Nach Abschluss wird die Aktionsleiste wieder eingeblendet
     * (continuingMessageId -> null).
     */
    fun continueAiResponse(aiMessageId: String, onSessionUpdated: () -> Unit = {}) {
        stopGeneration()

        val currentSession = _uiState.value.activeSession ?: return
        val exists = synchronized(currentSession.messages) {
            currentSession.messages.any { it.id == aiMessageId && !it.isUser }
        }
        if (!exists) return

        _uiState.update { it.copy(isLoading = true, continuingMessageId = aiMessageId) }

        activeGenerationJob = viewModelScope.launch {
            try {
                sendMessageUseCase.continueResponse(
                    scope = viewModelScope,
                    currentSession = currentSession,
                    aiMessageId = aiMessageId,
                    onSessionUpdated = onSessionUpdated,
                    onUiStateUpdate = { newState -> _uiState.value = newState },
                    initialUiState = _uiState.value
                )
            } finally {
                _uiState.update { it.copy(isLoading = false, continuingMessageId = null) }
                activeGenerationJob = null
            }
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
            // Anhänge der letzten Nutzernachricht mitnehmen — die Datei-Bytes bleiben
            // absichtlich auf dem Disk (kein deleteAttachmentsOf!), damit der Auto-Reroll
            // Bilder korrekt als Bild (runtimeImages) statt als verlorene Datei senden kann.
            var attachmentsToResend: List<Attachment> = emptyList()
            if (currentSession != null) {
                synchronized(currentSession.messages) {
                    if (currentSession.messages.isNotEmpty() && currentSession.messages.last().isUser) {
                        val removedMsg = currentSession.messages.removeAt(currentSession.messages.size - 1)
                        attachmentsToResend = removedMsg.attachments
                    }
                }
            }
            sendMessage(promptToResend, onSessionUpdated, attachmentsToResend)
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopGeneration()
        // Hinweis: modelManager.shutdown() wird bewusst NICHT aufgerufen — der
        // ModelManager ist @Singleton (prozessweit) und sein Scope versorgt
        // Ollama-Polling, Preload und Inaktivitäts-Timer. Ein Shutdown hier
        // würde diese dauerhaft töten, sobald das ViewModel zerstört wird.
    }
}
