package com.example.jarvis

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.jarvis.ui.components.ChatDrawerContent
import com.example.jarvis.ui.components.ChatMessageList
import com.example.jarvis.ui.components.ChatTopBar
import com.example.jarvis.ui.components.EditMessageDialog
import com.example.jarvis.ui.components.InitialTitleSuggestionBubble
import com.example.jarvis.ui.components.MessageInputBar
import com.example.jarvis.ui.components.ModelSelectionSheet
import com.example.jarvis.ui.components.SessionMoveFolderDialog
import com.example.jarvis.ui.components.SessionRenameDialog
import com.example.jarvis.ui.theme.JarvisTheme
import com.example.jarvis.model.Attachment
import com.example.jarvis.model.AttachmentSource
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/**
 * EinstiegActivity der App: Chat-UI (Compose) mit Session-Drawer, Nachrichtenliste,
 * Eingabeleiste und Modell-Auswahl. Verdrahtet [ChatViewModel] (Hilt) mit den
 * Wiederverwendungs-Composables aus com.example.jarvis.ui.components.
 *
 * Zuständig außerdem für:
 *  - Laufzeit-Permissions (Benachrichtigungen ab Android 13, Lokales Netzwerk ab Android 16)
 *  - Intent-Weiterleitung einer Session-ID ([EXTRA_SESSION_ID], z. B. aus der Benachrichtigung)
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_SESSION_ID = "extra_session_id"
        private const val MAX_PHOTOS_PER_PICK = 10
    }

    private val chatViewModel: ChatViewModel by viewModels()

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        // Permission result handled
    }

    // --- Anhang-Picker (Foto/Datei/Kamera) ---
    private val pickPhotosLauncher = registerForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        chatViewModel.importPhotos(uris)
    }

    private val openDocumentsLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        chatViewModel.importFiles(uris)
    }

    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        chatViewModel.importCameraPhoto(bitmap)
    }

    private fun launchAttachmentSource(source: AttachmentSource) {
        when (source) {
            AttachmentSource.GALLERY -> pickPhotosLauncher.launch("image/*")
            AttachmentSource.CAMERA -> cameraLauncher.launch(null)
            AttachmentSource.FILE -> openDocumentsLauncher.launch(arrayOf("*/*"))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        checkNotificationPermission()
        checkLocalNetworkPermission()
        handleIntent(intent)
        setContent {
            JarvisTheme {
                MainScreen(onAttachmentSourceRequest = ::launchAttachmentSource)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    /**
     * Android 16/17 "Local Network Protection": Apps mit targetSdk >= 37 dürfen ohne
     * ACCESS_LOCAL_NETWORK-Permission keine TCP-Verbindungen zu lokalen IP-Adressen
     * (z.B. http://192.168.178.100:11434) aufbauen – die Verbindungen laufen in ein
     * Timeout. Die Permission gehört zur Gruppe "Nearby devices" und muss zur
     * Laufzeit angefragt werden.
     */
    private fun checkLocalNetworkPermission() {
        if (Build.VERSION.SDK_INT >= 36) {
            val permission = "android.permission.ACCESS_LOCAL_NETWORK"
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(permission)
            }
        }
    }

    private fun handleIntent(intent: Intent) {
        intent.getStringExtra(EXTRA_SESSION_ID)?.let { sessionId ->
            intent.removeExtra(EXTRA_SESSION_ID)
            chatViewModel.loadSessionById(sessionId)
        }
    }
}

// 1. Echte Funktion für die App (greift auf Hilt-ViewModels zu)
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MainScreen(
    chatViewModel: ChatViewModel = hiltViewModel(),
    sessionViewModel: SessionViewModel = hiltViewModel(),
    onAttachmentSourceRequest: ((AttachmentSource) -> Unit)? = null
) {
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                chatViewModel.checkAndAutoLoadOnResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val uiState by chatViewModel.uiState.collectAsState()
    val sessions by sessionViewModel.sessions.collectAsState()
    val currentModel by chatViewModel.currentModel.collectAsState()
    val availableModels by chatViewModel.availableModels.collectAsState()
    val modelStatus by chatViewModel.modelStatus.collectAsState()

    val pendingAttachments by chatViewModel.pendingAttachments.collectAsState()

    // Ruft die reine UI-Funktion mit echten Daten auf
    MainContent(
        uiState = uiState,
        sessions = sessions,
        currentModel = currentModel,
        availableModels = availableModels,
        modelStatus = modelStatus,
        onSendMessage = { text, attachments ->
            chatViewModel.sendMessage(text, onSessionUpdated = { sessionViewModel.refreshSessionList() }, attachments = attachments)
        },
        pendingAttachments = pendingAttachments,
        onAttachmentSourceRequest = onAttachmentSourceRequest,
        onRemoveAttachment = { attachment -> chatViewModel.removePendingAttachment(attachment) },
        onStopGeneration = {
            chatViewModel.stopGeneration()
        },
        onCreateNewChat = { chatViewModel.createNewChat() },
        onLoadSession = { session -> chatViewModel.loadSession(session) },
        onRenameSession = { id, title ->
            sessionViewModel.renameSession(id, title)
            // UI-Bugfix: Wenn die umbenannte Session die AKTIVE ist, muss auch der
            // ChatViewModel-State aktualisiert werden, damit der Titel in der
            // TopBar sofort sichtbar ist (sonst bleibt der alte Name stehen).
            if (uiState.activeSession?.id == id) {
                chatViewModel.renameActiveSessionTitle(title)
            }
        },
        onRenameActiveSessionTitle = { title -> chatViewModel.renameActiveSessionTitle(title) },
        onTogglePin = { id -> sessionViewModel.togglePin(id) },
        onMoveFolder = { id, folder -> sessionViewModel.moveToFolder(id, folder) },
        onDeleteSession = { id ->
            chatViewModel.deleteSession(id) { sessionViewModel.refreshSessionList() }
        },
        onDeleteMessage = { message ->
            chatViewModel.deleteMessage(message.id) { sessionViewModel.refreshSessionList() }
        },
        onEditMessage = { message, newText ->
            chatViewModel.editUserMessage(message.id, newText) { sessionViewModel.refreshSessionList() }
        },
        onRegenerateMessage = { message ->
            chatViewModel.regenerateAiResponse(message.id) { sessionViewModel.refreshSessionList() }
        },
        onSwitchToSimulation = { chatViewModel.switchToSimulation { sessionViewModel.refreshSessionList() } },
        onSwitchModel = { path -> chatViewModel.switchModel(path) { sessionViewModel.refreshSessionList() } },
        onShowModelSelection = { chatViewModel.showModelSelectionSheet() },
        onDismissModelSelection = { chatViewModel.dismissModelSelectionSheet() },
        onExtendTimer = { chatViewModel.extendModelTimer() },
        onUnloadModel = { chatViewModel.unloadModelNow() },
        onRefreshStatus = { chatViewModel.refreshModelStatus() },
        getFolders = { sessionViewModel.getFolders() },
        onGenerateAiTitleForSession = { session, onLoading, onResult ->
            sessionViewModel.generateTitleForSession(session, onLoading) { result ->
                onResult(result)
                sessionViewModel.refreshSessionList()
            }
        },
        onGenerateTitleForActiveSession = {
            chatViewModel.generateTitleForActiveSession {
                sessionViewModel.refreshSessionList()
            }
        }
    )
}

// 2. Reine UI-Funktion (Reagiert nur auf Parameter, kennt KEINE ViewModels)
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MainContent(
    uiState: ChatUiState,
    sessions: List<ChatSession>,
    currentModel: ModelInfo,
    availableModels: List<ModelInfo>,
    modelStatus: ModelStatusInfo = ModelStatusInfo(),
    onSendMessage: (String, List<Attachment>) -> Unit,
    pendingAttachments: List<Attachment> = emptyList(),
    onAttachmentSourceRequest: ((AttachmentSource) -> Unit)? = null,
    onRemoveAttachment: ((Attachment) -> Unit)? = null,
    onStopGeneration: () -> Unit = {},
    onCreateNewChat: () -> Unit,
    onLoadSession: (ChatSession) -> Unit,
    onRenameSession: (String, String) -> Unit,
    onRenameActiveSessionTitle: (String) -> Unit = {},
    onTogglePin: (String) -> Unit,
    onMoveFolder: (String, String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onDeleteMessage: (ChatMessage) -> Unit = {},
    onEditMessage: (ChatMessage, String) -> Unit = { _, _ -> },
    onRegenerateMessage: (ChatMessage) -> Unit = {},
    onSwitchToSimulation: () -> Unit,
    onSwitchModel: (String) -> Unit,
    onShowModelSelection: () -> Unit,
    onDismissModelSelection: () -> Unit = {},
    onExtendTimer: () -> Unit = {},
    onUnloadModel: () -> Unit = {},
    onRefreshStatus: () -> Unit = {},
    getFolders: () -> List<String>,
    onGenerateAiTitleForSession: ((ChatSession, (Boolean) -> Unit, (Result<String>) -> Unit) -> Unit)? = null,
    onGenerateTitleForActiveSession: (() -> Unit)? = null,
    drawerState: DrawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current

    var textInput by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    // Dialog & UI states for Session management and Message editing
    var sessionToRename by remember { mutableStateOf<ChatSession?>(null) }
    var sessionToMoveFolder by remember { mutableStateOf<ChatSession?>(null) }
    var messageToEdit by remember { mutableStateOf<ChatMessage?>(null) }
    var newTitleInput by remember { mutableStateOf("") }
    var newFolderInput by remember { mutableStateOf("") }
    var expandedFolders by remember { mutableStateOf(setOf<String>()) }
    var isGeneratingRenameTitle by remember { mutableStateOf(false) }
    var renameTitleError by remember { mutableStateOf<String?>(null) }

    // Auto-expand folder if active session is in it
    LaunchedEffect(uiState.activeSession?.id) {
        val activeFolder = uiState.activeSession?.folder
        if (activeFolder != null) {
            expandedFolders = expandedFolders + activeFolder
        }
    }

    // --- AUTO-SCROLL LOGIC FOR STREAMING ---
    var autoScrollEnabled by remember { mutableStateOf(true) }
    var isProgrammaticScroll by remember { mutableStateOf(false) }

    val isAtBottom by remember {
        derivedStateOf {
            !listState.canScrollForward
        }
    }

    // Disable auto-scroll when user manually scrolls up
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress && !isProgrammaticScroll && listState.canScrollForward) {
            autoScrollEnabled = false
        }
    }

    // Auto-scroll during token streaming (word-by-word yield) when autoScrollEnabled is true
    val lastMessage = uiState.chatHistory.lastOrNull()
    val lastText = lastMessage?.text

    LaunchedEffect(lastText, uiState.isLoading) {
        if (autoScrollEnabled && (uiState.chatHistory.isNotEmpty() || uiState.isLoading)) {
            val targetIndex = if (uiState.isLoading) uiState.chatHistory.size else (uiState.chatHistory.size - 1).coerceAtLeast(0)
            isProgrammaticScroll = true
            listState.scrollToItem(targetIndex, scrollOffset = 100000)
            isProgrammaticScroll = false
        }
    }

    // Smooth scroll when active session changes, new message is sent, or keyboard pops up
    LaunchedEffect(uiState.activeSession?.id, uiState.chatHistory.size, isImeVisible) {
        if (uiState.chatHistory.isNotEmpty() || uiState.isLoading) {
            autoScrollEnabled = true
            val targetIndex = if (uiState.isLoading) uiState.chatHistory.size else (uiState.chatHistory.size - 1).coerceAtLeast(0)
            isProgrammaticScroll = true
            listState.animateScrollToItem(targetIndex, scrollOffset = 100000)
            isProgrammaticScroll = false
        }
    }

    // --- DIALOGS ---
    if (sessionToRename != null) {
        SessionRenameDialog(
            newTitle = newTitleInput,
            onNewTitleChange = { newTitleInput = it },
            onSave = { title ->
                sessionToRename?.let { onRenameSession(it.id, title) }
                sessionToRename = null
            },
            onDismiss = {
                sessionToRename = null
                isGeneratingRenameTitle = false
                renameTitleError = null
            },
            onGenerateAiTitle = onGenerateAiTitleForSession?.let { generate ->
                {
                    sessionToRename?.let { session ->
                        isGeneratingRenameTitle = true
                        renameTitleError = null
                        generate(
                            session,
                            { loading -> isGeneratingRenameTitle = loading },
                            { result ->
                                result.onSuccess { generated ->
                                    newTitleInput = generated
                                    // Live-Update: Eintrag sofort persistieren, damit Drawer und
                                    // TopBar sich aktualisieren ohne "Speichern" zu klicken.
                                    // Die Reihenfolge der Sessionliste bleibt unverändert
                                    // (updateSessionTitle setzt lastUpdated nicht).
                                    sessionToRename?.let { session ->
                                        onRenameSession(session.id, generated)
                                        if (uiState.activeSession?.id == session.id) {
                                            onRenameActiveSessionTitle(generated)
                                        }
                                    }
                                }.onFailure { error ->
                                    renameTitleError = error.message ?: "Titel konnte nicht generiert werden"
                                }
                            }
                        )
                    }
                }
            },
            isGeneratingTitle = isGeneratingRenameTitle,
            generationError = renameTitleError
        )
    }

    if (sessionToMoveFolder != null) {
        SessionMoveFolderDialog(
            newFolder = newFolderInput,
            onNewFolderChange = { newFolderInput = it },
            getFolders = getFolders,
            onMove = { folder ->
                sessionToMoveFolder?.let { onMoveFolder(it.id, folder) }
                sessionToMoveFolder = null
            },
            onDismiss = { sessionToMoveFolder = null }
        )
    }

    if (messageToEdit != null) {
        EditMessageDialog(
            initialText = messageToEdit!!.text,
            onDismiss = { messageToEdit = null },
            onConfirm = { newText ->
                messageToEdit?.let { msg ->
                    onEditMessage(msg, newText)
                }
                messageToEdit = null
            }
        )
    }

    // Professional Model Selection Sheet
    if (uiState.showModelSelectionSheet) {
        ModelSelectionSheet(
            availableModels = availableModels,
            currentModel = currentModel,
            modelUnreachableError = uiState.modelUnreachableError,
            onSwitchModel = onSwitchModel,
            onDismissModelSelection = onDismissModelSelection,
            context = context
        )
    }

    // Sidebar
    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ChatDrawerContent(
                sessions = sessions,
                activeSessionId = uiState.activeSession?.id,
                drawerState = drawerState,
                scope = scope,
                keyboardController = keyboardController,
                context = context,
                onNewChat = onCreateNewChat,
                onLoadSession = onLoadSession,
                onRenameRequest = { session ->
                    newTitleInput = session.title
                    sessionToRename = session
                },
                onTogglePin = onTogglePin,
                onMoveFolderRequest = { session ->
                    newFolderInput = session.folder ?: ""
                    sessionToMoveFolder = session
                },
                onDeleteSession = onDeleteSession,
                expandedFolders = expandedFolders,
                onExpandedFoldersChange = { expandedFolders = it }
            )
        }
    ) {
        Scaffold(
            topBar = {
                ChatTopBar(
                    currentModel = currentModel,
                    modelStatus = modelStatus,
                    sessionTitle = uiState.activeSession?.title?.takeIf { it.isNotBlank() } ?: "Neuer Chat",
                    keyboardController = keyboardController,
                    scope = scope,
                    drawerState = drawerState,
                    onShowModelSelection = onShowModelSelection,
                    onNewChat = onCreateNewChat,
                    onExtendTimer = onExtendTimer,
                    onUnloadModel = onUnloadModel,
                    onRefreshStatus = onRefreshStatus,
                    onGenerateTitle = onGenerateTitleForActiveSession,
                    isGeneratingTitle = uiState.isGeneratingTitle
                )
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .background(MaterialTheme.colorScheme.background)
                    .imePadding()
            ) {
                // Vorschlagsbubble zur KI-Titelgenerierung — sichtbar nur, solange der Titel
                // noch der Roh-Titel aus der ersten Simulations-Modus-Nachricht ist.
                val activeSession = uiState.activeSession
                if (activeSession != null && activeSession.isInitialSimulationTitle && onGenerateTitleForActiveSession != null) {
                    InitialTitleSuggestionBubble(
                        isGenerating = uiState.isGeneratingTitle,
                        onGenerateClick = onGenerateTitleForActiveSession
                    )
                }
                if (uiState.titleGenerationError != null) {
                    Text(
                        text = uiState.titleGenerationError,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                // Chat message list container
                ChatMessageList(
                    modifier = Modifier.weight(1f),
                    chatHistory = uiState.chatHistory,
                    isLoading = uiState.isLoading,
                    listState = listState,
                    isAtBottom = isAtBottom,
                    onAutoScrollEnabledChange = { autoScrollEnabled = it },
                    onScrollToBottom = {
                        scope.launch {
                            if (uiState.chatHistory.isNotEmpty() || uiState.isLoading) {
                                val targetIndex = if (uiState.isLoading) uiState.chatHistory.size else (uiState.chatHistory.size - 1).coerceAtLeast(0)
                                isProgrammaticScroll = true
                                listState.animateScrollToItem(targetIndex, scrollOffset = 100000)
                                isProgrammaticScroll = false
                            }
                        }
                    },
                    onEditMessage = { msg -> messageToEdit = msg },
                    onDeleteMessage = onDeleteMessage,
                    onRegenerateMessage = onRegenerateMessage
                )

                // Input Bar
                MessageInputBar(
                    textInput = textInput,
                    onTextInputChange = { textInput = it },
                    isLoading = uiState.isLoading,
                    onStopGeneration = onStopGeneration,
                    onSendMessage = onSendMessage,
                    attachments = pendingAttachments,
                    supportsVision = currentModel.supportsVision,
                    supportsFileUploads = currentModel.supportsFileUploads,
                    onAttachmentSourceRequest = onAttachmentSourceRequest,
                    onRemoveAttachment = onRemoveAttachment
                )
            }
        }
    }
}

@Composable
fun CapabilityChip(text: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun MainScreenPreview() {
    JarvisTheme {
        val drawerState = rememberDrawerState(initialValue = DrawerValue.Open)
        MainContent(
            uiState = ChatUiState(
                chatHistory = listOf(
                    ChatMessage(id = "1", text = "Hallo JARVIS!", isUser = true),
                    ChatMessage(id = "2", text = "Hallo!  ", isUser = false)
                ),
                isLoading = false
            ),
            sessions = listOf(
                ChatSession(id = "1", initialTitle = "Wichtiger Chat", isPinned = true),
                ChatSession(id = "2", initialTitle = "Projekt Jarvis", folder = "Arbeit")
            ),
            currentModel = ModelInfo.Simulation,
            availableModels = listOf(
                ModelInfo.Local(id = "1", name = "Llama-3-8B", path = "/path/1", sizeBytes = 4_000_000_000L),
                ModelInfo.Local(id = "2", name = "Mistral-7B", path = "/path/2", sizeBytes = 4_000_000_000L, supportsFileUploads = true)
            ),
            onSendMessage = { _: String, _: List<Attachment> -> },
            onCreateNewChat = {},
            onLoadSession = {},
            onRenameSession = { _, _ -> },
            onTogglePin = {},
            onMoveFolder = { _, _ -> },
            onDeleteSession = {},
            onSwitchToSimulation = {},
            onSwitchModel = {},
            onShowModelSelection = {},
            getFolders = { listOf("Arbeit") },
            drawerState = drawerState,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrawerSessionItem(
    session: ChatSession,
    isSelected: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveFolder: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isSelected)
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                else
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = { menuExpanded = true }
            )
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (session.isPinned) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = "Angepinnt",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = session.title,
                    maxLines = 1,
                    color = if (isSelected)
                        MaterialTheme.colorScheme.primary
                    else
                        MaterialTheme.colorScheme.onSurface
                )
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Umbenennen") },
                    onClick = {
                        menuExpanded = false
                        onRename()
                    },
                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                DropdownMenuItem(
                    text = { Text(if (session.isPinned) "Loslösen" else "Anpinnen") },
                    onClick = {
                        menuExpanded = false
                        onTogglePin()
                    },
                    leadingIcon = { Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                DropdownMenuItem(
                    text = { Text("In Ordner verschieben") },
                    onClick = {
                        menuExpanded = false
                        onMoveFolder()
                    },
                    leadingIcon = { Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                DropdownMenuItem(
                    text = { Text("Löschen", color = MaterialTheme.colorScheme.error) },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    },
                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp)) }
                )
            }
        }
    }
}