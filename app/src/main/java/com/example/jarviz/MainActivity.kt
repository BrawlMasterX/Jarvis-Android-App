package com.example.jarviz

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import android.net.Uri
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.jarviz.data.AttachmentStore
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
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
import com.example.jarviz.ui.components.ChatDrawerContent
import com.example.jarviz.ui.components.ChatMessageList
import com.example.jarviz.ui.components.ChatTopBar
import com.example.jarviz.ui.components.EditMessageDialog
import com.example.jarviz.ui.components.InitialTitleSuggestionBubble
import com.example.jarviz.ui.components.MessageInputBar
import com.example.jarviz.ui.components.ModelSelectionSheet
import com.example.jarviz.ui.components.SessionMoveFolderDialog
import com.example.jarviz.ui.components.SessionRenameDialog
import com.example.jarviz.ui.theme.JarvizTheme
import com.example.jarviz.model.Attachment
import com.example.jarviz.model.AttachmentSource
import com.example.jarviz.tools.ToolApprovalDialogHost
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_SESSION_ID = "extra_session_id"
        private const val MAX_PHOTOS_PER_PICK = 10
    }

    private val chatViewModel: ChatViewModel by viewModels()
    private val sessionViewModel: SessionViewModel by viewModels()

    override fun onResume() {
        super.onResume()
        sessionViewModel.refreshSessionList()
        // AICore blockiert Gemini-Nano-Anfragen aus dem Hintergrund ("[ErrorCode 30]
        // Background usage is blocked"). Sobald die App wieder im Vordergrund ist,
        // holen wir aufgeschobene Titel automatisch nach.
        chatViewModel.resumePendingTitles {
            sessionViewModel.refreshSessionList()
        }
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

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
            JarvizTheme {
                MainScreen(onAttachmentSourceRequest = ::launchAttachmentSource)
                // Freigabe-Dialog, wenn die KI ein Stufe-1/2-Tool nutzen will (Einstellungen "Tools").
                ToolApprovalDialogHost()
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MainScreen(
    chatViewModel: ChatViewModel = hiltViewModel(),
    sessionViewModel: SessionViewModel = hiltViewModel(),
    onAttachmentSourceRequest: ((AttachmentSource) -> Unit)? = null
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

    val showVoskDialog by chatViewModel.showVoskMissingDialog.collectAsState(initial = false)
    if (showVoskDialog) {
        AlertDialog(
            onDismissRequest = { chatViewModel.dismissVoskMissingDialog() },
            title = { Text("Kein Vosk-Sprachmodell installiert") },
            text = { Text("Audio-Nachrichten oder -Dateien können ohne offline Vosk-Modell nicht transkribiert werden. Möchtest du jetzt in die Einstellungen wechseln, um das Modell herunterzuladen?") },
            confirmButton = {
                TextButton(onClick = {
                    chatViewModel.dismissVoskMissingDialog()
                    context.startActivity(Intent(context, VoskSettingsActivity::class.java))
                }) {
                    Text("Herunterladen")
                }
            },
            dismissButton = {
                TextButton(onClick = { chatViewModel.dismissVoskMissingDialog() }) {
                    Text("Abbrechen")
                }
            }
        )
    }
    var availableUpdate by remember { mutableStateOf<GitHubReleaseUpdate?>(null) }

    LaunchedEffect(Unit) {
        val currentVersion = GitHubUpdateChecker.getCurrentAppVersionName(context)
        val foundUpdate = withContext(Dispatchers.IO) {
            GitHubUpdateChecker.checkLatestRelease(
                currentVersion = currentVersion,
                repoOwner = "BrawlMasterX",
                repoName = "Jarviz-Android-App"
            )
        }
        if (foundUpdate != null) {
            availableUpdate = foundUpdate
        }
    }

    availableUpdate?.let { update ->
        AlertDialog(
            onDismissRequest = { availableUpdate = null },
            title = { Text("Update verfügbar!") },
            text = {
                Text("Eine neue Version (${update.version}) ist auf GitHub verfügbar. Möchtest du sie herunterladen?")
            },
            confirmButton = {
                TextButton(onClick = {
                    availableUpdate = null
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(update.htmlUrl)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)

                }) {
                    Text("Download")
                }
            },
            dismissButton = {
                TextButton(onClick = { availableUpdate = null }) {
                    Text("Später")
                }
            }
        )
    }

    var messageToEdit by remember { mutableStateOf<ChatMessage?>(null) }

    val pickPhotosEditLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty() && messageToEdit != null) {
            val session = chatViewModel.uiState.value.activeSession
            if (session != null) {
                scope.launch(Dispatchers.IO) {
                    val imported = uris.mapNotNull { uri ->
                        AttachmentStore.importPhoto(context, session.id, uri)
                    }
                    if (imported.isNotEmpty()) {
                        withContext(Dispatchers.Main) {
                            messageToEdit = messageToEdit?.copy(attachments = messageToEdit!!.attachments + imported)
                        }
                    }
                }
            }
        }
    }

    val openDocumentsEditLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty() && messageToEdit != null) {
            val session = chatViewModel.uiState.value.activeSession
            if (session != null) {
                scope.launch(Dispatchers.IO) {
                    val imported = uris.mapNotNull { uri ->
                        AttachmentStore.importFile(context, session.id, uri)
                    }
                    if (imported.isNotEmpty()) {
                        withContext(Dispatchers.Main) {
                            messageToEdit = messageToEdit?.copy(attachments = messageToEdit!!.attachments + imported)
                        }
                    }
                }
            }
        }
    }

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
        onLiveVoiceRequest = {
            // Live-Redemodus: Vollbild-Sprachdialog mit der KI (Google-Spracherkennung + TTS).
            // Die aktuell offene Session wird per Stimme FORTGESETZT (falls vorhanden).
            val activeSessionId = chatViewModel.uiState.value.activeSession?.id
            context.startActivity(Intent(context, VoiceModeActivity::class.java).apply {
                if (activeSessionId != null) {
                    putExtra(VoiceModeActivity.EXTRA_CONTINUE_SESSION_ID, activeSessionId)
                }
            })
        },
        onAttachmentSourceRequest = onAttachmentSourceRequest,
        onRemoveAttachment = { attachment -> chatViewModel.removePendingAttachment(attachment) },
        onStopGeneration = {
            chatViewModel.stopGeneration()
        },
        onCreateNewChat = { chatViewModel.createNewChat() },
        onLoadSession = { session -> chatViewModel.loadSession(session) },
        onRenameSession = { id, title ->
            sessionViewModel.renameSession(id, title)
            if (uiState.activeSession?.id == id) {
                chatViewModel.renameActiveSessionTitle(title)
            }
        },
        onRenameActiveSessionTitle = { title -> chatViewModel.renameActiveSessionTitle(title) },
        onMoveFolder = { id, folder -> sessionViewModel.moveToFolder(id, folder) },
        onDeleteSession = { id ->
            chatViewModel.deleteSession(id) { sessionViewModel.refreshSessionList() }
        },
        onDeleteMessage = { message ->
            chatViewModel.deleteMessage(message.id) { sessionViewModel.refreshSessionList() }
        },
        onEditRequest = { messageToEdit = it },
        onRegenerateMessage = { message ->
            chatViewModel.regenerateAiResponse(message.id) { sessionViewModel.refreshSessionList() }
        },
        onContinueMessage = { message ->
            chatViewModel.continueAiResponse(message.id) { sessionViewModel.refreshSessionList() }
        },
        onSwitchToSimulation = { chatViewModel.switchToSimulation { sessionViewModel.refreshSessionList() } },
        onSwitchModel = { path -> chatViewModel.switchModel(path) { sessionViewModel.refreshSessionList() } },
        onShowModelSelection = { chatViewModel.showModelSelectionSheet() },
        onDismissModelSelection = { chatViewModel.dismissModelSelectionSheet() },
        onExtendTimer = { chatViewModel.extendModelTimer() },
        onUnloadModel = { chatViewModel.unloadModelNow() },
        onRefreshStatus = { chatViewModel.refreshModelStatus() },
        onPreloadModel = { chatViewModel.preloadModel() },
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

    if (messageToEdit != null) {
        EditMessageDialog(
            initialText = messageToEdit!!.text,
            attachments = messageToEdit!!.attachments,
            onDismiss = { messageToEdit = null },
            onConfirm = { newText, newAttachments ->
                messageToEdit?.let { msg ->
                    chatViewModel.editUserMessage(msg.id, newText, newAttachments) { sessionViewModel.refreshSessionList() }
                }
                messageToEdit = null
            },
            onRemoveAttachment = { attachment ->
                // Anhang-Liste ist die Single Source of Truth hier in der Activity —
                // Entfernen und Import ("+") mutationieren dieselbe messageToEdit-Liste.
                messageToEdit = messageToEdit?.copy(
                    attachments = messageToEdit!!.attachments.filterNot { it.id == attachment.id }
                )
            },
            onAddPhoto = {
                pickPhotosEditLauncher.launch("image/*")
            },
            onAddFile = {
                openDocumentsEditLauncher.launch(arrayOf("*/*"))
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MainContent(
    chatViewModel: ChatViewModel = hiltViewModel(),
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
    onMoveFolder: (String, String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onDeleteMessage: (ChatMessage) -> Unit = {},
    onEditRequest: (ChatMessage) -> Unit = {},
    onRegenerateMessage: (ChatMessage) -> Unit = {},
    onContinueMessage: (ChatMessage) -> Unit = {},
    onSwitchToSimulation: () -> Unit,
    onSwitchModel: (String) -> Unit,
    onShowModelSelection: () -> Unit,
    onDismissModelSelection: () -> Unit = {},
    onExtendTimer: () -> Unit = {},
    onUnloadModel: () -> Unit = {},
    onRefreshStatus: () -> Unit = {},
    onPreloadModel: () -> Unit = {},
    getFolders: () -> List<String>,
    onGenerateAiTitleForSession: ((ChatSession, (Boolean) -> Unit, (Result<String>) -> Unit) -> Unit)? = null,
    onGenerateTitleForActiveSession: (() -> Unit)? = null,
    /** Startet den Live-Redemodus (VoiceModeActivity); Button erscheint nur bei leerem Eingabefeld. */
    onLiveVoiceRequest: (() -> Unit)? = null,
    drawerState: DrawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current

    val showVoskDialog by chatViewModel.showVoskMissingDialog.collectAsState(initial = false)
    if (showVoskDialog) {
        AlertDialog(
            onDismissRequest = { chatViewModel.dismissVoskMissingDialog() },
            title = { Text("Kein Vosk-Sprachmodell installiert") },
            text = { Text("Audio-Nachrichten oder -Dateien können ohne offline Vosk-Modell nicht transkribiert werden. Möchtest du jetzt in die Einstellungen wechseln, um das Modell herunterzuladen?") },
            confirmButton = {
                TextButton(onClick = {
                    chatViewModel.dismissVoskMissingDialog()
                    context.startActivity(Intent(context, VoskSettingsActivity::class.java))
                }) {
                    Text("Herunterladen")
                }
            },
            dismissButton = {
                TextButton(onClick = { chatViewModel.dismissVoskMissingDialog() }) {
                    Text("Abbrechen")
                }
            }
        )
    }


    var textInput by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    var sessionToRename by remember { mutableStateOf<ChatSession?>(null) }
    var sessionToMoveFolder by remember { mutableStateOf<ChatSession?>(null) }
    var newTitleInput by remember { mutableStateOf("") }
    var newFolderInput by remember { mutableStateOf("") }

    var expandedFolders by remember {
        mutableStateOf(
            setOf("Favoriten") + sessions.mapNotNull { it.folder }.distinct().filter { FolderSettings.isAlwaysExpanded(context, it) }
        )
    }
    var folderForSettings by remember { mutableStateOf<String?>(null) }
    var isGeneratingRenameTitle by remember { mutableStateOf(false) }
    var renameTitleError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        expandedFolders = expandedFolders + "Favoriten"
    }

    LaunchedEffect(uiState.activeSession?.id) {
        val activeFolder = uiState.activeSession?.folder
        if (activeFolder != null) {
            expandedFolders = expandedFolders + activeFolder
        }
    }

    var autoScrollEnabled by remember { mutableStateOf(true) }
    var isProgrammaticScroll by remember { mutableStateOf(false) }

    val isAtBottom by remember {
        derivedStateOf {
            !listState.canScrollForward
        }
    }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress && !isProgrammaticScroll && listState.canScrollForward) {
            autoScrollEnabled = false
        }
    }

    val lastText = uiState.chatHistory.lastOrNull()?.text

    LaunchedEffect(lastText, uiState.isLoading) {
        if (autoScrollEnabled && (uiState.chatHistory.isNotEmpty() || uiState.isLoading)) {
            val targetIndex = if (uiState.isLoading) uiState.chatHistory.size else (uiState.chatHistory.size - 1).coerceAtLeast(0)
            isProgrammaticScroll = true
            listState.scrollToItem(targetIndex, scrollOffset = 100000)
            isProgrammaticScroll = false
        }
    }

    LaunchedEffect(uiState.activeSession?.id, uiState.chatHistory.size, isImeVisible) {
        if (uiState.chatHistory.isNotEmpty() || uiState.isLoading) {
            autoScrollEnabled = true
            val targetIndex = if (uiState.isLoading) uiState.chatHistory.size else (uiState.chatHistory.size - 1).coerceAtLeast(0)
            isProgrammaticScroll = true
            listState.animateScrollToItem(targetIndex, scrollOffset = 100000)
            isProgrammaticScroll = false
        }
    }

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
            currentFolder = sessionToMoveFolder?.folder,
            getFolders = getFolders,
            onMove = { folder ->
                sessionToMoveFolder?.let { onMoveFolder(it.id, folder) }
                sessionToMoveFolder = null
            },
            onDismiss = { sessionToMoveFolder = null }
        )
    }


    if (folderForSettings != null) {
        val targetFolder = folderForSettings!!
        var isAlwaysOpen by remember(targetFolder) {
            mutableStateOf(FolderSettings.isAlwaysExpanded(context, targetFolder))
        }
        AlertDialog(
            onDismissRequest = { folderForSettings = null },
            title = { Text("Ordner-Einstellung: $targetFolder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Soll dieser Ordner beim Öffnen der App standardmäßig immer geöffnet sein?")
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isAlwaysOpen = !isAlwaysOpen }
                    ) {
                        Checkbox(
                            checked = isAlwaysOpen,
                            onCheckedChange = { isAlwaysOpen = it }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Beim App-Start immer geöffnet")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    FolderSettings.setAlwaysExpanded(context, targetFolder, isAlwaysOpen)
                    if (isAlwaysOpen) {
                        expandedFolders = expandedFolders + targetFolder
                    } else {
                        expandedFolders = expandedFolders - targetFolder
                    }
                    folderForSettings = null
                }) {
                    Text("Speichern")
                }
            },
            dismissButton = {
                TextButton(onClick = { folderForSettings = null }) {
                    Text("Abbrechen")
                }
            }
        )
    }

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
                onMoveFolderRequest = { session ->
                    newFolderInput = session.folder ?: ""
                    sessionToMoveFolder = session
                },
                onDeleteSession = onDeleteSession,
                expandedFolders = expandedFolders,
                onExpandedFoldersChange = { expandedFolders = it },
                onFolderLongClick = { folderName -> folderForSettings = folderName }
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
                    onPreloadModel = onPreloadModel,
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
                    onEditMessage = { msg -> onEditRequest(msg) },
                    onDeleteMessage = onDeleteMessage,
                    onRegenerateMessage = onRegenerateMessage,
                    onContinueMessage = onContinueMessage,
                    continuingMessageId = uiState.continuingMessageId
                )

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
                    onRemoveAttachment = onRemoveAttachment,
                    onLiveVoiceRequest = onLiveVoiceRequest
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
    JarvizTheme {
        val drawerState = rememberDrawerState(initialValue = DrawerValue.Open)
        MainContent(
            uiState = ChatUiState(
                chatHistory = listOf(
                    ChatMessage(id = "1", text = "Hallo JARVIZ!", isUser = true),
                    ChatMessage(id = "2", text = "Hallo!  ", isUser = false)
                ),
                isLoading = false
            ),
            sessions = listOf(
                ChatSession(id = "1", initialTitle = "Wichtiger Chat", folder = "Favoriten"),
                ChatSession(id = "2", initialTitle = "Projekt Jarviz", folder = "Arbeit")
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
                if (session.folder == "Favoriten") {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = "Favorit",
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
