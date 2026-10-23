package com.example.jarvis

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.jarvis.ui.components.ChatEmptyState
import com.example.jarvis.ui.components.EditMessageDialog
import com.example.jarvis.ui.components.MessageBubble
import com.example.jarvis.ui.components.ThinkingAnimation
import com.example.jarvis.ui.theme.JarvisTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_SESSION_ID = "extra_session_id"
    }

    private val chatViewModel: ChatViewModel by viewModels()

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        // Permission result handled
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        checkNotificationPermission()
        handleIntent(intent)
        setContent {
            JarvisTheme {
                MainScreen()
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
    sessionViewModel: SessionViewModel = hiltViewModel()
) {
    val uiState by chatViewModel.uiState.collectAsState()
    val sessions by sessionViewModel.sessions.collectAsState()
    val currentModel by chatViewModel.currentModel.collectAsState()
    val availableModels by chatViewModel.availableModels.collectAsState()

    // Ruft die reine UI-Funktion mit echten Daten auf
    MainContent(
        uiState = uiState,
        sessions = sessions,
        currentModel = currentModel,
        availableModels = availableModels,
        onSendMessage = { text ->
            chatViewModel.sendMessage(text) { sessionViewModel.refreshSessionList() }
        },
        onStopGeneration = {
            chatViewModel.stopGeneration()
        },
        onCreateNewChat = { chatViewModel.createNewChat() },
        onLoadSession = { session -> chatViewModel.loadSession(session) },
        onRenameSession = { id, title -> sessionViewModel.renameSession(id, title) },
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
        onSwitchToSimulation = { chatViewModel.switchToSimulation() },
        onSwitchModel = { path -> chatViewModel.switchModel(path) },
        getFolders = { sessionViewModel.getFolders() }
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
    onSendMessage: (String) -> Unit,
    onStopGeneration: () -> Unit = {},
    onCreateNewChat: () -> Unit,
    onLoadSession: (ChatSession) -> Unit,
    onRenameSession: (String, String) -> Unit,
    onTogglePin: (String) -> Unit,
    onMoveFolder: (String, String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onDeleteMessage: (ChatMessage) -> Unit = {},
    onEditMessage: (ChatMessage, String) -> Unit = { _, _ -> },
    onRegenerateMessage: (ChatMessage) -> Unit = {},
    onSwitchToSimulation: () -> Unit,
    onSwitchModel: (String) -> Unit,
    getFolders: () -> List<String>,
    drawerState: DrawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current

    var textInput by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    // Model selection sheet
    var showModelSelectionSheet by remember { mutableStateOf(false) }

    // Dialog & UI states for Session management and Message editing
    var sessionToRename by remember { mutableStateOf<ChatSession?>(null) }
    var sessionToMoveFolder by remember { mutableStateOf<ChatSession?>(null) }
    var messageToEdit by remember { mutableStateOf<ChatMessage?>(null) }
    var newTitleInput by remember { mutableStateOf("") }
    var newFolderInput by remember { mutableStateOf("") }
    var expandedFolders by remember { mutableStateOf(setOf<String>()) }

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
    val lastThought = lastMessage?.thought

    LaunchedEffect(lastText, lastThought, uiState.isLoading) {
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
        AlertDialog(
            onDismissRequest = { sessionToRename = null },
            title = { Text("Chat umbenennen") },
            text = {
                OutlinedTextField(
                    value = newTitleInput,
                    onValueChange = { newTitleInput = it },
                    singleLine = true,
                    label = { Text("Neuer Titel") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    sessionToRename?.let { onRenameSession(it.id, newTitleInput) }
                    sessionToRename = null
                }) {
                    Text("Speichern")
                }
            },
            dismissButton = {
                TextButton(onClick = { sessionToRename = null }) {
                    Text("Abbrechen")
                }
            }
        )
    }

    if (sessionToMoveFolder != null) {
        AlertDialog(
            onDismissRequest = { sessionToMoveFolder = null },
            title = { Text("In Ordner verschieben") },
            text = {
                Column {
                    OutlinedTextField(
                        value = newFolderInput,
                        onValueChange = { newFolderInput = it },
                        singleLine = true,
                        label = { Text("Ordnername (leer für kein Ordner)") }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    val existingFolders = getFolders()
                    if (existingFolders.isNotEmpty()) {
                        Text("Vorhandene Ordner:", style = MaterialTheme.typography.labelMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        existingFolders.forEach { folder ->
                            TextButton(onClick = {
                                newFolderInput = folder
                            }) {
                                Text("📁 $folder")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    sessionToMoveFolder?.let { onMoveFolder(it.id, newFolderInput) }
                    sessionToMoveFolder = null
                }) {
                    Text("Verschieben")
                }
            },
            dismissButton = {
                TextButton(onClick = { sessionToMoveFolder = null }) {
                    Text("Abbrechen")
                }
            }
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
    if (showModelSelectionSheet) {
        ModalBottomSheet(
            onDismissRequest = { showModelSelectionSheet = false },
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Modell auswählen",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Wähle das aktive KI-Modell für deine Anfragen",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (availableModels.isEmpty()) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Keine eigenen Modelle geladen",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Lade ein GGUF-Modell in der Model Library herunter oder hoch.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.heightIn(max = 360.dp)
                    ) {
                        items(availableModels, key = { it.id }) { model ->
                            val isSelected = currentModel.id == model.id
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surfaceVariant,
                                border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable {
                                        onSwitchModel(model.path)
                                        showModelSelectionSheet = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = model.displayName,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (model.formattedSize.isNotBlank()) {
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "• ${model.formattedSize}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        if (!model.description.isNullOrBlank()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = model.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        // Capability Badges
                                        if (model.supportsThinking || model.supportsFileUploads || model.supportsVision) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (model.supportsThinking) {
                                                    CapabilityChip(text = "🧠 Thinking")
                                                }
                                                if (model.supportsFileUploads) {
                                                    CapabilityChip(text = "📁 Uploads")
                                                }
                                                if (model.supportsVision) {
                                                    CapabilityChip(text = "👁️ Vision")
                                                }
                                            }
                                        }
                                    }

                                    if (isSelected) {
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Aktiv",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = {
                        showModelSelectionSheet = false
                        context.startActivity(Intent(context, ModelLibraryActivity::class.java))
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Model Library öffnen", fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Sidebar
    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier
                    .width(300.dp)
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(16.dp)
                ) {
                    Text(
                        text = "JARVIS Chats",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            keyboardController?.hide()
                            onCreateNewChat()
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Neuer Chat", fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val pinnedSessions = sessions.filter { it.isPinned }
                        val otherSessions = sessions.filter { !it.isPinned }
                        val folders = sessions.mapNotNull { it.folder }.distinct().sorted()

                        // 1. Pinned Section
                        if (pinnedSessions.isNotEmpty()) {
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 2.dp)) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        "Angepinnt",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            items(pinnedSessions, key = { it.id }) { session ->
                                DrawerSessionItem(
                                    session = session,
                                    isSelected = session.id == uiState.activeSession?.id,
                                    onClick = {
                                        keyboardController?.hide()
                                        onLoadSession(session)
                                        scope.launch { drawerState.close() }
                                    },
                                    onRename = {
                                        newTitleInput = session.title
                                        sessionToRename = session
                                    },
                                    onTogglePin = { onTogglePin(session.id) },
                                    onMoveFolder = {
                                        newFolderInput = session.folder ?: ""
                                        sessionToMoveFolder = session
                                    },
                                    onDelete = { onDeleteSession(session.id) }
                                )
                            }
                        }

                        // 2. Folders Section (Collapsible with Arrow)
                        folders.forEach { folderName ->
                            val folderSessions = otherSessions.filter { it.folder == folderName }
                            if (folderSessions.isNotEmpty()) {
                                val isExpanded = expandedFolders.contains(folderName)
                                item {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                expandedFolders = if (isExpanded) {
                                                    expandedFolders - folderName
                                                } else {
                                                    expandedFolders + folderName
                                                }
                                            }
                                            .padding(horizontal = 4.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                            contentDescription = if (isExpanded) "Ordner schließen" else "Ordner öffnen",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = folderName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                if (isExpanded) {
                                    items(folderSessions, key = { it.id }) { session ->
                                        DrawerSessionItem(
                                            session = session,
                                            isSelected = session.id == uiState.activeSession?.id,
                                            onClick = {
                                                keyboardController?.hide()
                                                onLoadSession(session)
                                                scope.launch { drawerState.close() }
                                            },
                                            onRename = {
                                                newTitleInput = session.title
                                                sessionToRename = session
                                            },
                                            onTogglePin = { onTogglePin(session.id) },
                                            onMoveFolder = {
                                                newFolderInput = session.folder ?: ""
                                                sessionToMoveFolder = session
                                            },
                                            onDelete = { onDeleteSession(session.id) }
                                        )
                                    }
                                }
                            }
                        }

                        // 3. Unassigned Section
                        val unassignedSessions = otherSessions.filter { it.folder == null }
                        if (unassignedSessions.isNotEmpty()) {
                            item {
                                if (pinnedSessions.isNotEmpty() || folders.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        "Chats",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 2.dp)
                                    )
                                }
                            }
                            items(unassignedSessions, key = { it.id }) { session ->
                                DrawerSessionItem(
                                    session = session,
                                    isSelected = session.id == uiState.activeSession?.id,
                                    onClick = {
                                        keyboardController?.hide()
                                        onLoadSession(session)
                                        scope.launch { drawerState.close() }
                                    },
                                    onRename = {
                                        newTitleInput = session.title
                                        sessionToRename = session
                                    },
                                    onTogglePin = { onTogglePin(session.id) },
                                    onMoveFolder = {
                                        newFolderInput = session.folder ?: ""
                                        sessionToMoveFolder = session
                                    },
                                    onDelete = { onDeleteSession(session.id) }
                                )
                            }
                        }
                    }

                    HorizontalDivider()

                    ListItem(
                        headlineContent = { Text("Einstellungen") },
                        leadingContent = { Icon(Icons.Default.Settings, contentDescription = null) },
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                keyboardController?.hide()
                                val intent = Intent(context, SettingsActivity::class.java)
                                context.startActivity(intent)
                            }
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        val displayName = if (currentModel.isSimulation) "Simulations-Modus" else "KI: ${currentModel.displayName}"

                        Box(
                            modifier = Modifier.wrapContentSize(Alignment.TopStart)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
                                tonalElevation = 2.dp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        keyboardController?.hide()
                                        showModelSelectionSheet = true
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (currentModel.isSimulation)
                                                    MaterialTheme.colorScheme.secondary
                                                else
                                                    MaterialTheme.colorScheme.primary
                                            )
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = displayName,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Modell auswählen",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            keyboardController?.hide()
                            scope.launch { drawerState.open() }
                        }) {
                            Icon(Icons.Default.Menu, contentDescription = "Menü", tint = MaterialTheme.colorScheme.primary)
                        }
                    },
                    actions = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = {
                                keyboardController?.hide()
                                onCreateNewChat()
                            }) {
                                Icon(Icons.Default.Add, contentDescription = "Neuer Chat", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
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
                // Chat message list container
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (uiState.chatHistory.isEmpty() && !uiState.isLoading) {
                        ChatEmptyState()
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            contentPadding = PaddingValues(vertical = 16.dp)
                        ) {
                            items(
                                items = uiState.chatHistory,
                                key = { it.id }
                            ) { message ->
                                MessageBubble(
                                    message = message,
                                    onCopy = {},
                                    onEdit = { msg -> messageToEdit = msg },
                                    onDelete = { msg -> onDeleteMessage(msg) },
                                    onRegenerate = { msg -> onRegenerateMessage(msg) }
                                )
                            }

                            if (uiState.isLoading) {
                                item {
                                    ThinkingAnimation()
                                }
                            }
                        }
                    }

                    // Floating Scroll-To-Bottom Arrow Button
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp)
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !isAtBottom,
                            enter = fadeIn() + scaleIn(),
                            exit = fadeOut() + scaleOut()
                        ) {
                            SmallFloatingActionButton(
                                onClick = {
                                    autoScrollEnabled = true
                                    scope.launch {
                                        if (uiState.chatHistory.isNotEmpty() || uiState.isLoading) {
                                            val targetIndex = if (uiState.isLoading) uiState.chatHistory.size else (uiState.chatHistory.size - 1).coerceAtLeast(0)
                                            isProgrammaticScroll = true
                                            listState.animateScrollToItem(targetIndex, scrollOffset = 100000)
                                            isProgrammaticScroll = false
                                        }
                                    }
                                },
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.primary,
                                shape = CircleShape
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Nach unten scrollen"
                                )
                            }
                        }
                    }
                }

                // Input Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Surface(
                        tonalElevation = 4.dp,
                        shadowElevation = 8.dp,
                        shape = RoundedCornerShape(32.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextField(
                                value = textInput,
                                onValueChange = { textInput = it },
                                placeholder = {
                                    Text(
                                        "Nachricht an JARVIS...",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp, max = 150.dp),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    disabledContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                                ),
                                shape = RoundedCornerShape(24.dp)
                            )

                            IconButton(
                                onClick = {
                                    if (uiState.isLoading) {
                                        onStopGeneration()
                                    } else if (textInput.isNotBlank()) {
                                        onSendMessage(textInput)
                                        textInput = ""
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (uiState.isLoading) MaterialTheme.colorScheme.error
                                        else if (textInput.isNotBlank()) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                    )
                            ) {
                                if (uiState.isLoading) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .background(MaterialTheme.colorScheme.onError, RoundedCornerShape(3.dp))
                                    )
                                } else {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Senden",
                                        tint = if (textInput.isNotBlank()) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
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
                    ChatMessage(id = "2", text = "Hallo! Wie kann ich dir heute helfen?", isUser = false)
                ),
                isLoading = false
            ),
            sessions = listOf(
                ChatSession(id = "1", title = "Wichtiger Chat", isPinned = true),
                ChatSession(id = "2", title = "Projekt Jarvis", folder = "Arbeit")
            ),
            currentModel = ModelInfo.SIMULATION,
            availableModels = listOf(
                ModelInfo(id = "1", name = "Llama-3-8B", path = "/path/1", supportsThinking = true),
                ModelInfo(id = "2", name = "Mistral-7B", path = "/path/2", supportsFileUploads = true)
            ),
            onSendMessage = {},
            onCreateNewChat = {},
            onLoadSession = {},
            onRenameSession = { _, _ -> },
            onTogglePin = {},
            onMoveFolder = { _, _ -> },
            onDeleteSession = {},
            onSwitchToSimulation = {},
            onSwitchModel = {},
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
