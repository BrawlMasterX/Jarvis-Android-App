package com.example.jarvis

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.jarvis.ui.components.ChatEmptyState
import com.example.jarvis.ui.components.MessageBubble
import com.example.jarvis.ui.components.ThinkingAnimation
import com.example.jarvis.ui.theme.JarvisTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JarvisTheme {
                MainScreen()
            }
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
    val modelName by chatViewModel.modelName.collectAsState()

    // Ruft die reine UI-Funktion mit echten Daten auf
    MainContent(
        uiState = uiState,
        sessions = sessions,
        modelName = modelName,
        onSendMessage = { text ->
            chatViewModel.sendMessage(text) { sessionViewModel.refreshSessionList() }
        },
        onCreateNewChat = { chatViewModel.createNewChat() },
        onLoadSession = { session -> chatViewModel.loadSession(session) },
        onRenameSession = { id, title -> sessionViewModel.renameSession(id, title) },
        onTogglePin = { id -> sessionViewModel.togglePin(id) },
        onMoveFolder = { id, folder -> sessionViewModel.moveToFolder(id, folder) },
        onDeleteSession = { id -> sessionViewModel.deleteSession(id) },
        onSwitchToSimulation = { chatViewModel.switchToSimulation() },
        onSwitchModel = { path -> chatViewModel.switchModel(path) },
        getFolders = { sessionViewModel.getFolders() },

    )
}

// 2. Reine UI-Funktion (Reagiert nur auf Parameter, kennt KEINE ViewModels)
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MainContent(
    uiState: ChatUiState, // Ersetze dies durch deinen echten State-Typen
    sessions: List<ChatSession>,
    modelName: String?,
    onSendMessage: (String) -> Unit,
    onCreateNewChat: () -> Unit,
    onLoadSession: (ChatSession) -> Unit,
    onRenameSession: (String, String) -> Unit,
    onTogglePin: (String) -> Unit,
    onMoveFolder: (String, String) -> Unit,
    onDeleteSession: (String) -> Unit,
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

    // Dialog & UI states for Session management
    var sessionToRename by remember { mutableStateOf<ChatSession?>(null) }
    var sessionToMoveFolder by remember { mutableStateOf<ChatSession?>(null) }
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

    val modelSelectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val modelPath = result.data?.getStringExtra("SELECTED_MODEL_PATH")
            val selectSimulation = result.data?.getBooleanExtra("SELECT_SIMULATION", false) ?: false
            if (selectSimulation) {
                onSwitchToSimulation()
            } else if (modelPath != null) {
                onSwitchModel(modelPath)
            }
        }
    }

    // --- AUTO-SCROLL LOGIC ---
    var autoScrollEnabled by remember { mutableStateOf(true) }

    val isAtBottom by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            if (totalItems == 0) return@derivedStateOf true
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull() ?: return@derivedStateOf true
            lastVisible.index == totalItems - 1 && (lastVisible.offset + lastVisible.size) <= (layoutInfo.viewportEndOffset + 100)
        }
    }

    // Disable auto-scroll when user manually scrolls up, re-enable when scrolling back to bottom
    LaunchedEffect(listState.isScrollInProgress, isAtBottom) {
        if (listState.isScrollInProgress) {
            if (!isAtBottom) {
                autoScrollEnabled = false
            }
        } else {
            if (isAtBottom) {
                autoScrollEnabled = true
            }
        }
    }

    // Auto-scroll during token streaming when autoScrollEnabled is true and user is not actively dragging
    val lastMessage = uiState.chatHistory.lastOrNull()
    val lastText = lastMessage?.text
    val lastThought = lastMessage?.thought

    LaunchedEffect(lastText, lastThought, uiState.isLoading) {
        if (autoScrollEnabled && !listState.isScrollInProgress && (uiState.chatHistory.isNotEmpty() || uiState.isLoading)) {
            val targetIndex = if (uiState.isLoading) uiState.chatHistory.size else (uiState.chatHistory.size - 1).coerceAtLeast(0)
            listState.scrollToItem(targetIndex)
        }
    }

    // Smooth scroll when active session changes, new message is sent, or keyboard pops up
    LaunchedEffect(uiState.activeSession?.id, uiState.chatHistory.size, isImeVisible) {
        if (uiState.chatHistory.isNotEmpty() || uiState.isLoading) {
            autoScrollEnabled = true
            val targetIndex = if (uiState.isLoading) uiState.chatHistory.size else (uiState.chatHistory.size - 1).coerceAtLeast(0)
            listState.animateScrollToItem(targetIndex)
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
    //Sidebar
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
                        shape = RoundedCornerShape(12.dp)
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
                                    onTogglePin = {onTogglePin(session.id) },
                                    onMoveFolder = {
                                        newFolderInput = session.folder ?: ""
                                        sessionToMoveFolder = session
                                    },
                                    onDelete = {onDeleteSession(session.id) }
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
                                            .clip(RoundedCornerShape(8.dp))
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
                    // 2. DER UNTERE TEIL (Einstellungen, Profil, etc.)
                    HorizontalDivider() // Eine feine Linie zur Trennung

                    ListItem(
                        headlineContent = { Text("Einstellungen") },
                        leadingContent = { Icon(Icons.Default.Settings, contentDescription = null) },
                        modifier = Modifier.clickable {                                 keyboardController?.hide()
                            val intent = Intent(context, SettingsActivity::class.java)
                            context.startActivity(intent)
                        }
                    )


                    // Ein bisschen Abstand zum unteren Bildschirmrand
                    Spacer(modifier = Modifier.height(16.dp))

                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        val displayName = if (modelName != null) "KI: $modelName" else "Simulations-Modus"
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                .clickable {
                                    keyboardController?.hide()
                                    val intent = Intent(context, ModelLibraryActivity::class.java)
                                    modelSelectionLauncher.launch(intent)
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = displayName,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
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
                                MessageBubble(message = message)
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
                                            listState.animateScrollToItem(targetIndex)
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
                                    if (textInput.isNotBlank()) {
                                        onSendMessage(textInput)
                                        textInput = ""
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (textInput.isNotBlank()) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                    )
                            ) {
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

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun MainScreenPreview() {
    JarvisTheme {
        val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed) //mit closed open die sidebar in der preview öffnen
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
            modelName = "Simulation",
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
            .clip(RoundedCornerShape(10.dp))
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
