package com.example.jarviz.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.jarviz.ChatMessage
import com.example.jarviz.ChatSession
import com.example.jarviz.DrawerSessionItem
import com.example.jarviz.ModelEngineState
import com.example.jarviz.ModelInfo
import com.example.jarviz.ModelLibraryActivity
import com.example.jarviz.ModelStatusInfo
import com.example.jarviz.SettingsActivity
import com.example.jarviz.R
import com.example.jarviz.model.Attachment
import com.example.jarviz.model.AttachmentSource

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.graphics.Brush

/**
 * Der komplette drawerContent-Block des ModalNavigationDrawers:
 * Spalten-Layout mit "JARVIZ Chats"-Titel, Neuer-Chat-Button, LazyColumn mit
 * pinned/folders/unassigned Sections und Einstellungen-ListItem.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatDrawerContent(
    sessions: List<ChatSession>,
    activeSessionId: String?,
    drawerState: DrawerState,
    scope: CoroutineScope,
    keyboardController: SoftwareKeyboardController?,
    context: Context,
    onNewChat: () -> Unit,
    onLoadSession: (ChatSession) -> Unit,
    onRenameRequest: (ChatSession) -> Unit,
    onMoveFolderRequest: (ChatSession) -> Unit,
    onDeleteSession: (String) -> Unit,
    expandedFolders: Set<String>,
    onExpandedFoldersChange: (Set<String>) -> Unit,
    onFolderLongClick: (String) -> Unit
) {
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
                text = "JARVIZ Chats",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = {
                    keyboardController?.hide()
                    onNewChat()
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

            // --- Chat-Suche im Drawer ---
            var searchQuery by remember { mutableStateOf("") }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Chats suchen") },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            )

            val filteredSessions = sessions.filter { session ->
                if (searchQuery.isBlank()) {
                    true
                } else {
                    session.title.contains(searchQuery, ignoreCase = true)
                        || session.messages.any { it.text.contains(searchQuery, ignoreCase = true) }
                }
            }

            if (searchQuery.isNotEmpty() && filteredSessions.isEmpty()) {
                Text(
                    text = "Keine Chats gefunden",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp)
                        .align(Alignment.CenterHorizontally)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val rawFolders = filteredSessions.mapNotNull { it.folder }.distinct()
                val folders = mutableListOf<String>()
                folders.add("Favoriten")
                rawFolders.filter { it != "Favoriten" }.sorted().forEach { folders.add(it) }

                // Folders Section (Collapsible with Arrow, Long-click for settings)
                folders.forEach { folderName ->
                    val folderSessions = filteredSessions.filter { it.folder == folderName }
                    val isFavoriten = folderName == "Favoriten"
                    if (isFavoriten || folderSessions.isNotEmpty()) {
                        val isExpanded = expandedFolders.contains(folderName)
                        item {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .combinedClickable(
                                        onClick = {
                                            onExpandedFoldersChange(if (isExpanded) {
                                                expandedFolders - folderName
                                            } else {
                                                expandedFolders + folderName
                                            })
                                        },
                                        onLongClick = {
                                            onFolderLongClick(folderName)
                                        }
                                    )
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = if (isExpanded) "Ordner schließen" else "Ordner öffnen",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                if (isFavoriten) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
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
                                    isSelected = session.id == activeSessionId,
                                    onClick = {
                                        keyboardController?.hide()
                                        onLoadSession(session)
                                        scope.launch { drawerState.close() }
                                    },
                                    onRename = {
                                        onRenameRequest(session)
                                    },
                                    onMoveFolder = {
                                        onMoveFolderRequest(session)
                                    },
                                    onDelete = { onDeleteSession(session.id) }
                                )
                            }
                        }
                    }
                }

                // Unassigned Section
                val unassignedSessions = filteredSessions.filter { it.folder == null }
                if (unassignedSessions.isNotEmpty()) {
                    item {
                        if (folders.isNotEmpty()) {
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
                            isSelected = session.id == activeSessionId,
                            onClick = {
                                keyboardController?.hide()
                                onLoadSession(session)
                                scope.launch { drawerState.close() }
                            },
                            onRename = {
                                onRenameRequest(session)
                            },
                            onMoveFolder = {
                                onMoveFolderRequest(session)
                            },
                            onDelete = { onDeleteSession(session.id) }
                        )
                    }
                }
                } // LazyColumn Lambda schließen
            } // else-Block der Suche schließen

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

/**
 * Der topBar-Block des Scaffolds: Session-Titel, Modell-Chip mit Status-Punkt,
 * Live-Countdown und Detail-Dialog bei Klick.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatTopBar(
    currentModel: ModelInfo,
    modelStatus: ModelStatusInfo,
    sessionTitle: String,
    keyboardController: SoftwareKeyboardController?,
    scope: CoroutineScope,
    drawerState: DrawerState,
    onShowModelSelection: () -> Unit,
    onNewChat: () -> Unit,
    onExtendTimer: () -> Unit = {},
    onUnloadModel: () -> Unit = {},
    onRefreshStatus: () -> Unit = {},
    onPreloadModel: () -> Unit = {},
    onGenerateTitle: (() -> Unit)? = null,
    isGeneratingTitle: Boolean = false
) {
    var showStatusDialog by remember { mutableStateOf(false) }

    val hideStatusDot = currentModel is ModelInfo.AiCore ||
                        currentModel.isSimulation ||
                        modelStatus.state == ModelEngineState.AICORE ||
                        modelStatus.state == ModelEngineState.SIMULATION

    val statusDotColor = when (modelStatus.state) {
        ModelEngineState.LOADED -> Color(0xFF4CAF50)
        ModelEngineState.LOADING -> Color(0xFFFFC107)
        ModelEngineState.REMOTE -> Color(0xFF2196F3)
        ModelEngineState.UNLOADED -> Color(0xFF9E9E9E)
        ModelEngineState.SIMULATION -> Color.Unspecified
        ModelEngineState.AICORE -> Color.Unspecified
    }

    val displayName = if (currentModel.isSimulation) "Simulations-Modus" else "KI: ${currentModel.displayName}"
    val remainingFormatted = modelStatus.formattedRemainingTime

    TopAppBar(
        title = {
            Column(
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = sessionTitle,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .clip(CircleShape)
                        .combinedClickable(
                            onClick = {
                                keyboardController?.hide()
                                onShowModelSelection()
                            },
                            onLongClick = {
                                keyboardController?.hide()
                                onRefreshStatus()
                                showStatusDialog = true
                            }
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!hideStatusDot) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(statusDotColor)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = displayName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (!hideStatusDot) {
                            when {
                                modelStatus.state == ModelEngineState.LOADING -> {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "(Wird geladen...)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Normal,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                modelStatus.state == ModelEngineState.UNLOADED -> {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "(Nicht geladen)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Normal,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                modelStatus.state == ModelEngineState.LOADED && remainingFormatted.isNotBlank() -> {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "($remainingFormatted)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Normal,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Modell & Status",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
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
                if (onGenerateTitle != null) {
                    IconButton(
                        onClick = {
                            keyboardController?.hide()
                            onGenerateTitle()
                        },
                        enabled = !isGeneratingTitle
                    ) {
                        if (isGeneratingTitle) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Titel mit KI generieren",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                IconButton(onClick = {
                    keyboardController?.hide()
                    onNewChat()
                }) {
                    Icon(Icons.Default.Add, contentDescription = "Neuer Chat", tint = MaterialTheme.colorScheme.primary)
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    )

    if (showStatusDialog) {
        AlertDialog(
            onDismissRequest = { showStatusDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!hideStatusDot) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(statusDotColor)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = "Modell- & Speicherstatus",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Aktuelles Modell: ${currentModel.displayName}",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )

                    val statusText = when {
                        currentModel is ModelInfo.AiCore || modelStatus.state == ModelEngineState.AICORE -> "AICore (On-Device System-Modell bereit)"
                        currentModel.isSimulation || modelStatus.state == ModelEngineState.SIMULATION -> "Simulations-Modus aktiv"
                        modelStatus.state == ModelEngineState.LOADED -> "Aktiv im RAM/VRAM geladen (Bereit)"
                        modelStatus.state == ModelEngineState.LOADING -> "Wird in den Speicher geladen..."
                        modelStatus.state == ModelEngineState.UNLOADED && currentModel.isRemote -> "Ollama Modell im Standby (nicht geladen)"
                        modelStatus.state == ModelEngineState.UNLOADED -> "Nicht im RAM (wird bei Bedarf geladen)"
                        else -> "Standby"
                    }
                    Text(text = statusText, fontSize = 13.sp)

                    if (modelStatus.systemMemoryInfo.isNotBlank()) {
                        Text(
                            text = modelStatus.systemMemoryInfo,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!hideStatusDot && modelStatus.state == ModelEngineState.LOADED && remainingFormatted.isNotBlank()) {
                        Text(
                            text = "Inaktivitäts-Timer: Auto-Unload in $remainingFormatted Min",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showStatusDialog = false
                    onShowModelSelection()
                }) {
                    Text("Modell wechseln")
                }
            },
            dismissButton = {
                Row {
                    if (!hideStatusDot) {
                        if (modelStatus.state == ModelEngineState.UNLOADED) {
                            TextButton(onClick = {
                                onPreloadModel()
                                showStatusDialog = false
                            }) {
                                Text("Modell vorladen")
                            }
                        } else if (modelStatus.state == ModelEngineState.LOADED) {
                            if (currentModel.isRemote) {
                                TextButton(onClick = {
                                    onPreloadModel()
                                }) {
                                    Text("Vorladen (5 Min)")
                                }
                            } else {
                                TextButton(onClick = {
                                    onExtendTimer()
                                }) {
                                    Text("+5 Min")
                                }
                                TextButton(onClick = {
                                    onUnloadModel()
                                    showStatusDialog = false
                                }) {
                                    Text("RAM leeren")
                                }
                            }
                        }
                    }
                    TextButton(onClick = { showStatusDialog = false }) {
                        Text("Schließen")
                    }
                }
            }
        )
    }
}

/**
 * Der Box-Block mit ChatEmptyState/LazyColumn/MessageBubble plus dem
 * Floating Scroll-to-Bottom FAB.
 */
@Composable
fun ChatMessageList(
    modifier: Modifier,
    chatHistory: List<ChatMessage>,
    isLoading: Boolean,
    listState: LazyListState,
    isAtBottom: Boolean,
    onAutoScrollEnabledChange: (Boolean) -> Unit,
    onScrollToBottom: () -> Unit,
    onEditMessage: (ChatMessage) -> Unit,
    onDeleteMessage: (ChatMessage) -> Unit,
    onRegenerateMessage: (ChatMessage) -> Unit,
    onContinueMessage: (ChatMessage) -> Unit = {},
    /** ID der AI-Nachricht, deren Antwort gerade fortgesetzt wird (Aktionsleiste verbergen). */
    continuingMessageId: String? = null
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
    ) {
        if (chatHistory.isEmpty() && !isLoading) {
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
                    items = chatHistory,
                    key = { it.id }
                ) { message ->
                    val isGenerating = isLoading && message.id == chatHistory.lastOrNull()?.id
                    MessageBubble(
                        message = message,
                        onCopy = {},
                        onEdit = { msg -> onEditMessage(msg) },
                        onDelete = { msg -> onDeleteMessage(msg) },
                        onRegenerate = { msg -> onRegenerateMessage(msg) },
                        onContinue = { msg -> onContinueMessage(msg) },
                        hideActionBar = message.id == continuingMessageId || isGenerating
                    )
                }

                if (isLoading) {
                    item {
                        val lastAiMsg = chatHistory.lastOrNull { !it.isUser }
                        val isLastMsgUser = chatHistory.lastOrNull()?.isUser == true

                        val loadingLabel = when {
                            isLastMsgUser || lastAiMsg == null -> "JARVIZ wird geladen..."
                            lastAiMsg.toolCalls.any { it.status == com.example.jarviz.domain.toolcall.ToolCallStatus.RUNNING } -> "Werkzeug wird ausgeführt..."
                            else -> "JARVIZ schreibt..."
                        }

                        ThinkingAnimation(label = loadingLabel)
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
            AnimatedVisibility(
                visible = !isAtBottom,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut()
            ) {
                SmallFloatingActionButton(
                    onClick = {
                        onAutoScrollEnabledChange(true)
                        onScrollToBottom()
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
}

/**
 * Der Input-Bottom-Block: TextInput-Zeile mit Sende-/Stop-Button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageInputBar(
    textInput: String,
    onTextInputChange: (String) -> Unit,
    isLoading: Boolean,
    onStopGeneration: () -> Unit,
    onSendMessage: (String, List<Attachment>) -> Unit,
    attachments: List<Attachment> = emptyList(),
    supportsVision: Boolean = false,
    supportsFileUploads: Boolean = false,
    onAttachmentSourceRequest: ((AttachmentSource) -> Unit)? = null,
    onRemoveAttachment: ((Attachment) -> Unit)? = null,
    /**
     * Startet den Live-Redemodus (VoiceModeActivity). Der Button erscheint in der
     * [MessageInputBar] NUR, wenn das Eingabefeld leer ist (ChatGPT/Gemini-Stil).
     */
    onLiveVoiceRequest: (() -> Unit)? = null
) {
    var showAttachSheet by remember { mutableStateOf(false) }
    // Der "+"-Button ist immer verfügbar: Textdateien werden für JEDES Modell
    // als Textextrakt in den Prompt injected; Foto/Kamera-Angebote bleiben im
    // Sheet an die Vision-Capability des Modells gebunden.
    val attachmentsEnabled = onAttachmentSourceRequest != null
    val canSend = textInput.isNotBlank() || attachments.isNotEmpty()

    Column(modifier = Modifier.fillMaxWidth()) {
        // Preview-Chips über dem Eingabefeld (Gemini-Stil)
        if (attachments.isNotEmpty()) {
            AttachmentChipsRow(
                attachments = attachments,
                onRemove = { attachment -> onRemoveAttachment?.invoke(attachment) }
            )
        }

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
                    // "+"-Button links (ChatGPT/Claude-Stil)
                    if (attachmentsEnabled) {
                        IconButton(
                            onClick = { showAttachSheet = true },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = "Anhang hinzufügen",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    TextField(
                        value = textInput,
                        onValueChange = { onTextInputChange(it) },
                        placeholder = {
                            Text(
                                "Nachricht an JARVIZ...",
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

                    if (!isLoading && !canSend && onLiveVoiceRequest != null) {
                        // Live-Redemodus-Button: sichtbar nur bei leerem Eingabefeld.
                        IconButton(
                            onClick = { onLiveVoiceRequest() },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(
                                Icons.Default.Mic,
                                contentDescription = "Live-Redemodus starten",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                if (isLoading) {
                                    onStopGeneration()
                                } else if (canSend) {
                                    onSendMessage(textInput, attachments)
                                    onTextInputChange("")
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isLoading) MaterialTheme.colorScheme.error
                                    else if (canSend) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                )
                        ) {
                            if (isLoading) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .background(MaterialTheme.colorScheme.onError, RoundedCornerShape(3.dp))
                                )
                            } else {
                                Icon(
                                    Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Senden",
                                    tint = if (canSend) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Auswahl-BottomSheet: Galerie / Kamera / Datei — nur was das Modell kann.
    if (showAttachSheet && onAttachmentSourceRequest != null) {
        ModalBottomSheet(
            onDismissRequest = { showAttachSheet = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    "Hinzufügen",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (supportsVision) {
                    AttachmentSourceTile(
                        icon = Icons.Default.PhotoLibrary,
                        title = "Foto auswählen",
                        subtitle = "Aus der Galerie öffnen",
                        onClick = {
                            showAttachSheet = false
                            onAttachmentSourceRequest(AttachmentSource.GALLERY)
                        }
                    )
                    AttachmentSourceTile(
                        icon = Icons.Default.PhotoCamera,
                        title = "Kamera",
                        subtitle = "Foto aufnehmen",
                        onClick = {
                            showAttachSheet = false
                            onAttachmentSourceRequest(AttachmentSource.CAMERA)
                        }
                    )
                }
                // Datei-Upload ist für JEDES Modell verfügbar: Textdateien werden
                // als Textextrakt in den Prompt injected (auch ohne Vision-Capability).
                AttachmentSourceTile(
                    icon = Icons.AutoMirrored.Filled.InsertDriveFile,
                    title = "Datei",
                    subtitle = "Dokument aus dem Storage öffnen",
                    onClick = {
                        showAttachSheet = false
                        onAttachmentSourceRequest(AttachmentSource.FILE)
                    }
                )
            }
        }
    }
}

/**
 * Eine große klickbare Kachel im Anhang-BottomSheet.
 */
@Composable
private fun AttachmentSourceTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Horizontal scrollbare Reihe mit Anhang-Preview-Chips über dem Input-Feld.
 */
@Composable
private fun AttachmentChipsRow(
    attachments: List<Attachment>,
    onRemove: (Attachment) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(attachments, key = { it.id }) { attachment ->
            AttachmentChip(attachment = attachment, onRemove = { onRemove(attachment) })
        }
    }
}

/**
 * Einzelner Anhang-Chip: Thumbnail (Foto) bzw. Datei-Icon + Name + Größe, mit Close-Button.
 */
@Composable
private fun AttachmentChip(
    attachment: Attachment,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    var showLightbox by remember { mutableStateOf(false) }

    val file = remember(attachment.fileName) {
        com.example.jarviz.data.AttachmentStore.findAttachmentFile(context, attachment.fileName)
    }
    // normalizePhoto: Typ, Mime oder Endung entscheiden — Bilder aus dem
    // Datei-Import werden hier ebenfalls als Miniatur (statt Dateiname) gezeigt.
    val isPhoto = com.example.jarviz.data.AttachmentStore.isPhotoAttachment(attachment)
    val thumbnail = if (isPhoto && file != null) {
        rememberPhotoThumbnail(file)
    } else null

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.height(56.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isPhoto) {
                if (thumbnail != null) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showLightbox = true }
                    ) {
                        Image(
                            bitmap = thumbnail,
                            contentDescription = attachment.originalName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            } else {
                Icon(Icons.AutoMirrored.Filled.InsertDriveFile, contentDescription = null, modifier = Modifier.size(20.dp))
                Column(modifier = Modifier.widthIn(max = 140.dp)) {
                    Text(
                        attachment.originalName,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        formatAttachmentSize(attachment.sizeBytes),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Anhang entfernen",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showLightbox) {
        val largeBitmap = remember(file) {
            file?.absolutePath?.let { path ->
                runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
            }
        }
        androidx.compose.ui.window.Dialog(onDismissRequest = { showLightbox = false }) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.9f))
                    .clickable { showLightbox = false },
                contentAlignment = Alignment.Center
            ) {
                if (largeBitmap != null) {
                    Image(
                        bitmap = largeBitmap,
                        contentDescription = attachment.originalName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    )
                } else {
                    Text("Bild konnte nicht geladen werden", color = Color.White)
                }
            }
        }
    }
}

/**
 * Lädt lazy einen stark runterskalierten Thumbnail für einen Anhang-Foto.
 */
@Composable
private fun rememberPhotoThumbnail(file: File): ImageBitmap? {
    var bitmap by remember(file) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(file) {
        bitmap = withContext(Dispatchers.IO) {
            if (file.exists()) {
                BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
            } else null
        }
    }
    return bitmap
}

/** Menschlich lesbare Dateigröße für Chips. */
internal fun formatAttachmentSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(java.util.Locale.getDefault(), "%.1f KB", bytes / 1024.0)
    else -> String.format(java.util.Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))
}

/**
 * Der ModalBottomSheet-Block zur Modellauswahl.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelSelectionSheet(
    availableModels: List<ModelInfo>,
    currentModel: ModelInfo,
    modelUnreachableError: String?,
    onSwitchModel: (String) -> Unit,
    onDismissModelSelection: () -> Unit,
    context: Context
) {
    ModalBottomSheet(
        onDismissRequest = {
            onDismissModelSelection()
        },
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
                text = "Wähle das aktive KI-Modell für deine Unterhaltung aus.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            modelUnreachableError?.let { errorMsg ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = errorMsg,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            val selectableModels = availableModels.filter { !it.isSimulation }
            if (selectableModels.isEmpty()) {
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
                            text = "Keine Modelle verfügbar",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.heightIn(max = 360.dp)
                ) {
                    items(selectableModels, key = { it.id }) { model ->
                        val isSelected = currentModel.id == model.id
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable {
                                    onSwitchModel(model.id)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = model.displayName,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = {
                    context.startActivity(Intent(context, ModelLibraryActivity::class.java))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Model Library öffnen")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * AlertDialog zum Umbenennen eines Chats.
 */
@Composable
fun SessionRenameDialog(
    newTitle: String,
    onNewTitleChange: (String) -> Unit,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    onGenerateAiTitle: (() -> Unit)? = null,
    isGeneratingTitle: Boolean = false,
    generationError: String? = null
) {
    val jarvizPrimary = Color(colorResource(id = R.color.jarviz_primary).value)
    val jarvizPrimaryDark = Color(colorResource(id = R.color.jarviz_primary_dark).value)
    val jarvizSurface = Color(colorResource(id = R.color.jarviz_surface).value)
    val jarvizSurfaceVariant = Color(colorResource(id = R.color.jarviz_surface_variant).value)
    val jarvizTextMain = Color(colorResource(id = R.color.jarviz_text_main).value)
    val jarvizTextSecondary = Color(colorResource(id = R.color.jarviz_text_secondary).value)
    val jarvizError = Color(colorResource(id = R.color.jarviz_error).value)

    // Eigene Akzentfarbe (Tertiary) für den KI-Titel-Button — bewusst anders
    // als die Primary-Farbe des übrigen UI, damit er als "KI-Aktion" hervorsticht.
    val jarvizTertiary = MaterialTheme.colorScheme.tertiary
    val jarvizOnTertiary = MaterialTheme.colorScheme.onTertiary

    val aiGradient = Brush.horizontalGradient(
        colors = listOf(
            jarvizTertiary,
            jarvizPrimaryDark
        )
    )

    val disabledAiGradient = Brush.horizontalGradient(
        colors = listOf(
            jarvizTertiary.copy(alpha = 0.35f),
            jarvizPrimaryDark.copy(alpha = 0.35f)
        )
    )

    AlertDialog(
        onDismissRequest = { onDismiss() },
        containerColor = jarvizSurface,
        titleContentColor = jarvizTextMain,
        textContentColor = jarvizTextMain,
        title = { Text("Chat umbenennen") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { onNewTitleChange(it) },
                    singleLine = true,
                    label = { Text("Neuer Titel") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = jarvizTextMain,
                        unfocusedTextColor = jarvizTextMain,
                        focusedContainerColor = jarvizSurfaceVariant,
                        unfocusedContainerColor = jarvizSurfaceVariant,
                        focusedBorderColor = jarvizPrimary,
                        unfocusedBorderColor = jarvizTextSecondary,
                        focusedLabelColor = jarvizPrimary,
                        unfocusedLabelColor = jarvizTextSecondary,
                        cursorColor = jarvizPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (onGenerateAiTitle != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { onGenerateAiTitle() },
                        enabled = !isGeneratingTitle,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = jarvizOnTertiary,
                            disabledContainerColor = Color.Transparent,
                            disabledContentColor = jarvizTextMain.copy(alpha = 0.7f)
                        ),
                        contentPadding = PaddingValues(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                brush = if (!isGeneratingTitle) aiGradient else disabledAiGradient
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp)
                        ) {
                            if (isGeneratingTitle) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = jarvizOnTertiary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Generiere...")
                            } else {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Mit KI generieren")
                            }
                        }
                    }
                }

                if (!generationError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = generationError,
                        color = jarvizError,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(newTitle) },
                enabled = !isGeneratingTitle,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = jarvizPrimary,
                    disabledContentColor = jarvizTextSecondary
                )
            ) {
                Text("Speichern")
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onDismiss() },
                colors = ButtonDefaults.textButtonColors(
                    contentColor = jarvizTextSecondary
                )
            ) {
                Text("Abbrechen")
            }
        }
    )
}



/**
 * Vorschlagsbubble im Chat-Fenster zur KI-Titelgenerierung.
 */
@Composable
fun InitialTitleSuggestionBubble(
    isGenerating: Boolean,
    onGenerateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Titel mit KI generieren",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "Erstelle einen präzisen Titel aus dem Gespräch",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
            if (isGenerating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                TextButton(
                    onClick = onGenerateClick,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text("Generieren", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * AlertDialog zum Verschieben eines Chats in einen Ordner.
 */
@Composable
fun SessionMoveFolderDialog(
    newFolder: String,
    onNewFolderChange: (String) -> Unit,
    currentFolder: String?,
    getFolders: () -> List<String>,
    onMove: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { onDismiss() },
        title = { Text("In Ordner verschieben") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedTextField(
                    value = newFolder,
                    onValueChange = { onNewFolderChange(it) },
                    singleLine = true,
                    label = { Text("Ordnername (leer für kein Ordner)") },
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(8.dp))

                Text("Vorhandene Ordner:", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(2.dp))

                if (currentFolder != "Favoriten") {
                    TextButton(
                        onClick = { onNewFolderChange("Favoriten") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Favoriten", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (currentFolder != null) {
                    TextButton(
                        onClick = {
                            onNewFolderChange("")
                            onMove("")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Kein Ordner (aus Ordner entfernen)", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                val rawFolders = getFolders()
                val otherFolders = rawFolders.filter { it != "Favoriten" && it != currentFolder }.sorted()
                otherFolders.forEach { folder ->
                    TextButton(
                        onClick = { onNewFolderChange(folder) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                Icons.Default.Folder,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(folder)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onMove(newFolder)
            }) {
                Text("Verschieben")
            }
        },
        dismissButton = {
            TextButton(onClick = { onDismiss() }) {
                Text("Abbrechen")
            }
        }
    )
}