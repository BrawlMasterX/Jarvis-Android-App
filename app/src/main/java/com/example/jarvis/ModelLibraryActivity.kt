package com.example.jarvis

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.jarvis.ui.theme.JarvisTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/**
 * Verwaltungsbildschirm für alle KI-Modelle der App.
 *
 * Verantwortlichkeiten:
 *  - Hosten des Compose-Screens [ModelLibraryScreen]
 *  - Interaktion mit dem Storage Access Framework (SAF) über [fileSelector] für GGUF/BIN-Modell-Imports
 *  - Reagieren auf Einmal-Events aus dem [ModelLibraryViewModel] (Toasts, Navigation)
 */
@AndroidEntryPoint
class ModelLibraryActivity : ComponentActivity() {

    private val viewModel: ModelLibraryViewModel by viewModels()

    /** Activity-Result-Launcher zur SAF-Dateiauswahl für lokale GGUF/BIN-Modelle. */
    private val fileSelector = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            viewModel.onFileSelected(result.data?.data)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        observeUiEvents()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            JarvisTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    ModelLibraryScreen(
                        availableModels = uiState.availableModels,
                        currentModel = uiState.currentModel,
                        onRequestFileSelection = viewModel::prepareFileImport,
                        onSaveRemoteModel = viewModel::saveRemoteModel,
                        onCheckAiCore = viewModel::checkAiCoreStatus,
                        onSaveAiCoreModel = viewModel::saveAiCoreModel,
                        onDeleteModel = viewModel::deleteModel,
                        onUpdateModelMetadata = viewModel::updateModelMetadata,
                        onSelectModel = viewModel::selectModel,
                        onBackClick = { finish() }
                    )

                    if (uiState.isImporting) {
                        ImportProgressDialog(
                            fileName = uiState.importFileName,
                            progress = uiState.importProgress
                        )
                    }
                }
            }
        }
    }

    /**
     * Beobachtet einmalige UI-Events aus dem ViewModel lifecycle-sicher im STARTED-Zustand.
     */
    private fun observeUiEvents() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiEvent.collect { event ->
                    when (event) {
                        is ModelLibraryUiEvent.NavigateToMain -> navigateToMainActivity()
                        is ModelLibraryUiEvent.ShowToast -> {
                            val length = if (event.isLong) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
                            Toast.makeText(this@ModelLibraryActivity, event.message, length).show()
                        }
                        is ModelLibraryUiEvent.RequestFilePicker -> launchFilePicker()
                    }
                }
            }
        }
    }

    /** Öffnet den System-Dateipicker (SAF) für GGUF/BIN-Dateien. */
    private fun launchFilePicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            type = "*/*"
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        fileSelector.launch(intent)
    }

    /** Navigiert zurück zur Haupt-Activity ([MainActivity]). */
    private fun navigateToMainActivity() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(intent)
        finish()
    }
}

/**
 * Haupt-Composable der Modell-Bibliothek.
 *
 * Stellt die Liste der verfügbaren Modelle, den Simulationsmodus, sowie Dialoge und BottomSheets
 * zum Hinzufügen, Bearbeiten und Löschen von Modellen dar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelLibraryScreen(
    availableModels: List<ModelInfo>,
    currentModel: ModelInfo,
    onRequestFileSelection: (String?, String?, Boolean, Boolean, Boolean) -> Unit,
    onSaveRemoteModel: (url: String, remoteModelName: String?, customName: String?, description: String?, files: Boolean, vision: Boolean, thinking: Boolean) -> Unit,
    onCheckAiCore: ((Boolean, String) -> Unit) -> Unit,
    onSaveAiCoreModel: () -> Unit,
    onDeleteModel: (ModelInfo) -> Unit,
    onUpdateModelMetadata: (path: String, customName: String?, description: String?, files: Boolean, vision: Boolean, thinking: Boolean, remoteUrl: String?, remoteModelName: String?) -> Unit,
    onSelectModel: (ModelInfo) -> Unit,
    onBackClick: () -> Unit
) {
    var modelToDelete by remember { mutableStateOf<ModelInfo?>(null) }
    var modelToEdit by remember { mutableStateOf<ModelInfo?>(null) }
    var showAddModelSheet by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        "Model Library",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold
                        )
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
                actions = {
                    IconButton(onClick = { showAddModelSheet = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Modell hinzufügen")
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 16.dp)
            ) {
                // Karte für den Simulations-Modus
                item {
                    SimulationModeCard(
                        isSelected = currentModel.isSimulation,
                        onClick = { onSelectModel(ModelInfo.Simulation) }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Gespeicherte Modelle (${availableModels.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }

                if (availableModels.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Keine Modelle vorhanden.\nTippe auf '+' um Modelle hinzuzufügen.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                items(availableModels, key = { it.id }) { model ->
                    ModelCardItem(
                        model = model,
                        isActive = currentModel.id == model.id,
                        onSelectModel = { onSelectModel(model) },
                        onEditClick = { modelToEdit = model }
                    )
                }
            }

            // BottomSheet für Modell-Bearbeitung
            if (modelToEdit != null) {
                EditModelBottomSheet(
                    model = modelToEdit!!,
                    onDismiss = { modelToEdit = null },
                    onDeleteRequest = {
                        val toDelete = modelToEdit
                        modelToEdit = null
                        modelToDelete = toDelete
                    },
                    onSave = { customName, desc, files, vision, thinking, remoteUrl, remoteModelName ->
                        onUpdateModelMetadata(
                            modelToEdit!!.id,
                            customName,
                            desc,
                            files,
                            vision,
                            thinking,
                            remoteUrl,
                            remoteModelName
                        )
                        modelToEdit = null
                    }
                )
            }

            // BottomSheet zum Hinzufügen neuer Modelle
            if (showAddModelSheet) {
                AddModelBottomSheet(
                    onDismiss = { showAddModelSheet = false },
                    onImportClick = { name, desc, files, vision, thinking ->
                        showAddModelSheet = false
                        onRequestFileSelection(name, desc, files, vision, thinking)
                    },
                    onSaveRemoteClick = { url, remoteModelName, customName, desc, files, vision, thinking ->
                        showAddModelSheet = false
                        onSaveRemoteModel(url, remoteModelName, customName, desc, files, vision, thinking)
                    },
                    onCheckAiCore = onCheckAiCore,
                    onSaveAiCoreModel = {
                        showAddModelSheet = false
                        onSaveAiCoreModel()
                    }
                )
            }

            // Lösch-Bestätigungsdialog
            if (modelToDelete != null) {
                AlertDialog(
                    onDismissRequest = { modelToDelete = null },
                    title = { Text("Modell löschen") },
                    text = { Text("Möchtest du '${modelToDelete?.displayName}' unwiderruflich löschen?") },
                    confirmButton = {
                        TextButton(onClick = {
                            modelToDelete?.let { onDeleteModel(it) }
                            modelToDelete = null
                        }) {
                            Text("Löschen", color = MaterialTheme.colorScheme.error)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { modelToDelete = null }) {
                            Text("Abbrechen")
                        }
                    }
                )
            }
        }
    }
}

/**
 * Karte zur Auswahl des Simulations-Modus (Prototyp).
 */
@Composable
fun SimulationModeCard(
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
        ),
        border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Star,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Simulations-Modus (Prototyp)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "Schneller Chat ohne lokales GGUF-Modell",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isSelected) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/**
 * Kartendarstellung eines einzelnen KI-Modells (Lokal oder Remote).
 */
@Composable
fun ModelCardItem(
    model: ModelInfo,
    isActive: Boolean,
    onSelectModel: () -> Unit,
    onEditClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelectModel),
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
        ),
        border = if (isActive) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = model.displayName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    if (!model.description.isNullOrBlank()) {
                        Text(
                            text = model.description!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(onClick = onEditClick) {
                    Icon(Icons.Default.Edit, contentDescription = "Bearbeiten", tint = MaterialTheme.colorScheme.primary)
                }

                if (isActive) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Scrollbare Horizontale Reihe für Fähigkeiten-Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = model.formattedSize,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }

                if (model.supportsThinking) {
                    LibraryCapabilityChip(icon = Icons.Default.Psychology, text = "Denkprozess")
                }
                if (model.supportsFileUploads) {
                    LibraryCapabilityChip(icon = Icons.Default.Folder, text = "Uploads")
                }
                if (model.supportsVision) {
                    LibraryCapabilityChip(icon = Icons.Default.Visibility, text = "Vision")
                }
            }
        }
    }
}

/**
 * Chip zur Anzeige einer Modell-Fähigkeit (z.B. Vision, Uploads, Thinking).
 */
@Composable
fun LibraryCapabilityChip(icon: ImageVector, text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * BottomSheet zum Bearbeiten von Metadaten und Fähigkeiten eines bestehenden Modells.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditModelBottomSheet(
    model: ModelInfo,
    onDismiss: () -> Unit,
    onDeleteRequest: () -> Unit,
    onSave: (
        customName: String?,
        description: String?,
        files: Boolean,
        vision: Boolean,
        thinking: Boolean,
        remoteUrl: String?,
        remoteModelName: String?
    ) -> Unit
) {
    var customNameInput by remember { mutableStateOf(model.customName ?: "") }
    var descriptionInput by remember { mutableStateOf(model.description ?: "") }
    var supportsFileUploads by remember { mutableStateOf(model.supportsFileUploads) }
    var supportsVision by remember { mutableStateOf(model.supportsVision) }
    var supportsThinking by remember { mutableStateOf(model.supportsThinking) }

    val initialUrl = when (model) {
        is ModelInfo.Ollama -> model.url
        else -> ""
    }
    val initialModelName = when (model) {
        is ModelInfo.Ollama -> model.modelName ?: ""
        else -> ""
    }
    var remoteUrlInput by remember { mutableStateOf(initialUrl) }
    var remoteModelNameInput by remember { mutableStateOf(initialModelName) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .imePadding()
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = when (model) {
                    is ModelInfo.Ollama -> "Ollama Modell bearbeiten"
                    is ModelInfo.AiCore -> "AICore bearbeiten"
                    else -> "Modell bearbeiten"
                },
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "Passe Name und Einstellungen an",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (model is ModelInfo.Ollama) {
                OutlinedTextField(
                    value = remoteUrlInput,
                    onValueChange = { remoteUrlInput = it },
                    label = { Text("Server Link / Gateway URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = remoteModelNameInput,
                    onValueChange = { remoteModelNameInput = it },
                    label = { Text("Modellname auf Server") },
                    placeholder = { Text("z. B. llama3") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))
            }

            if (model is ModelInfo.AiCore) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Modell: AICore",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Name ('AICore') und Fähigkeiten (Vision & Datei-Uploads aktiv, Thinking inaktiv) sind für AICore fest vorgegeben und können nicht bearbeitet werden.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                OutlinedTextField(
                    value = customNameInput,
                    onValueChange = { customNameInput = it },
                    label = { Text("Anzeigename") },
                    placeholder = { Text(model.name) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = descriptionInput,
                    onValueChange = { descriptionInput = it },
                    label = { Text("Beschreibung (optional)") },
                    placeholder = { Text("z. B. Gutes Modell für deutsche Sprache") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                )

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Fähigkeiten & Modus",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(8.dp))

                SwitchRow(
                    title = "Datei-Uploads",
                    subtitle = "Kann Textinhalte aus Dateien verarbeiten",
                    checked = supportsFileUploads,
                    onCheckedChange = { supportsFileUploads = it }
                )

                Spacer(modifier = Modifier.height(8.dp))

                SwitchRow(
                    title = "Vision / Bilderkennung",
                    subtitle = "Multimodale Bildverarbeitung",
                    checked = supportsVision,
                    onCheckedChange = { supportsVision = it }
                )

                Spacer(modifier = Modifier.height(8.dp))

                SwitchRow(
                    title = "Thinking / Denk-Modus",
                    subtitle = "Modell unterstützt Denken und kann per <think:active> in den Denk-Modus wechseln",
                    checked = supportsThinking,
                    onCheckedChange = { supportsThinking = it }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onDeleteRequest,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Löschen", fontWeight = FontWeight.Bold)
                }

                Row {
                    TextButton(onClick = onDismiss) {
                        Text("Abbrechen")
                    }
                    if (model !is ModelInfo.AiCore) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onSave(
                                    customNameInput.ifBlank { null },
                                    descriptionInput.ifBlank { null },
                                    supportsFileUploads,
                                    supportsVision,
                                    supportsThinking,
                                    if (model.isRemote) remoteUrlInput.ifBlank { null } else null,
                                    if (model is ModelInfo.Ollama) remoteModelNameInput.ifBlank { null } else null
                                )
                            },
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text("Speichern", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * BottomSheet zum Hinzufügen lokaler (GGUF/BIN), entfernter (Ollama) oder AICore Modelle.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddModelBottomSheet(
    onDismiss: () -> Unit,
    onImportClick: (name: String?, description: String?, files: Boolean, vision: Boolean, thinking: Boolean) -> Unit,
    onSaveRemoteClick: (url: String, remoteModelName: String?, customName: String?, description: String?, files: Boolean, vision: Boolean, thinking: Boolean) -> Unit,
    onCheckAiCore: ((Boolean, String) -> Unit) -> Unit,
    onSaveAiCoreModel: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Lokal, 1 = Ollama, 2 = AICore

    var nameInput by remember { mutableStateOf("") }
    var descInput by remember { mutableStateOf("") }
    var supportsFileUploads by remember { mutableStateOf(false) }
    var supportsVision by remember { mutableStateOf(false) }
    var supportsThinking by remember { mutableStateOf(false) }

    var urlInput by remember { mutableStateOf("") }
    var remoteModelInput by remember { mutableStateOf("") }

    var aiCoreChecked by remember { mutableStateOf(false) }
    var aiCoreAvailable by remember { mutableStateOf(false) }
    var aiCoreStatusMessage by remember { mutableStateOf("Noch nicht überprüft") }
    var isCheckingAiCore by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .imePadding()
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "Modell hinzufügen",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )

            Spacer(modifier = Modifier.height(16.dp))

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Lokal") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Ollama") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("AICore") })
            }

            Spacer(modifier = Modifier.height(16.dp))

            when (selectedTab) {
                0 -> {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Anzeigename (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = descInput,
                        onValueChange = { descInput = it },
                        label = { Text("Beschreibung (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(text = "Fähigkeiten", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(8.dp))
                    SwitchRow(title = "Datei-Uploads", subtitle = "Verarbeitet Dateien", checked = supportsFileUploads, onCheckedChange = { supportsFileUploads = it })
                    Spacer(modifier = Modifier.height(8.dp))
                    SwitchRow(title = "Vision", subtitle = "Bilderkennung", checked = supportsVision, onCheckedChange = { supportsVision = it })
                    Spacer(modifier = Modifier.height(8.dp))
                    SwitchRow(title = "Thinking", subtitle = "Modell kann denken (State-Tag <think:active>)", checked = supportsThinking, onCheckedChange = { supportsThinking = it })
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = { onImportClick(nameInput.ifBlank { null }, descInput.ifBlank { null }, supportsFileUploads, supportsVision, supportsThinking) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("GGUF Datei auswählen & importieren", fontWeight = FontWeight.Bold)
                    }
                }
                1 -> {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("Ollama URL (z.B. http://10.0.2.2:11434)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = remoteModelInput,
                        onValueChange = { remoteModelInput = it },
                        label = { Text("Modellname (z.B. llama3)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Anzeigename (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = descInput,
                        onValueChange = { descInput = it },
                        label = { Text("Beschreibung (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(text = "Fähigkeiten", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(8.dp))
                    SwitchRow(title = "Datei-Uploads", subtitle = "Verarbeitet Dateien", checked = supportsFileUploads, onCheckedChange = { supportsFileUploads = it })
                    Spacer(modifier = Modifier.height(8.dp))
                    SwitchRow(title = "Vision", subtitle = "Bilderkennung", checked = supportsVision, onCheckedChange = { supportsVision = it })
                    Spacer(modifier = Modifier.height(8.dp))
                    SwitchRow(title = "Thinking", subtitle = "Modell kann denken (State-Tag <think:active>)", checked = supportsThinking, onCheckedChange = { supportsThinking = it })
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = {
                            onSaveRemoteClick(
                                urlInput,
                                remoteModelInput.ifBlank { null },
                                nameInput.ifBlank { null },
                                descInput.ifBlank { null },
                                supportsFileUploads,
                                supportsVision,
                                supportsThinking
                            )
                        },
                        enabled = urlInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Ollama Modell speichern", fontWeight = FontWeight.Bold)
                    }
                }
                2 -> {
                    Text(
                        text = "Google's lokale KI Nano 4 Fast",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Prüfe, ob dein Gerät Gemini Nano über AICore bereitstellt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedButton(
                        onClick = {
                            isCheckingAiCore = true
                            aiCoreStatusMessage = "Überprüfe AICore Verfügbarkeit..."
                            onCheckAiCore { available, msg ->
                                isCheckingAiCore = false
                                aiCoreChecked = true
                                aiCoreAvailable = available
                                aiCoreStatusMessage = msg
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(if (isCheckingAiCore) "Prüfe..." else "Geräte-Status prüfen")
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (aiCoreChecked) {
                            if (aiCoreAvailable) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = aiCoreStatusMessage,
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Name: AICore",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "Beschreibung: Google's lokale KI Nano 4 Fast",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Fähigkeiten: Datei-Uploads & Vision aktiv, Thinking inaktiv",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Button(
                        onClick = {
                            onSaveAiCoreModel()
                        },
                        enabled = aiCoreAvailable,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("AICore hinzufügen", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * Zeile mit Schalter (Switch) zur Aktivierung/Deaktivierung spezifischer Features.
 */
@Composable
fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (enabled) 0.5f else 0.2f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.5f)
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled
            )
        }
    }
}

/**
 * Fortschrittsdialog während des Kopiervorgangs lokaler Modell-Dateien.
 */
@Composable
fun ImportProgressDialog(
    fileName: String,
    progress: Float
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Lade Modell...",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (fileName.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = fileName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                if (progress >= 0f) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun ModelLibraryScreenPreview() {
    JarvisTheme {
        ModelLibraryScreen(
            availableModels = listOf(
                ModelInfo.Local(id = "1", name = "llama-3-8b-instruct", customName = "Llama 3 Deutsch", path = "/path/1", sizeBytes = 4500000000L),
                ModelInfo.Local(id = "2", name = "mistral-7b-v0.2", path = "/path/2", sizeBytes = 4100000000L, supportsFileUploads = true)
            ),
            currentModel = ModelInfo.Simulation,
            onRequestFileSelection = { _, _, _, _, _ -> },
            onSaveRemoteModel = { _, _, _, _, _, _, _ -> },
            onCheckAiCore = { _ -> },
            onSaveAiCoreModel = {},
            onDeleteModel = {},
            onUpdateModelMetadata = { _, _, _, _, _, _, _, _ -> },
            onSelectModel = {},
            onBackClick = {}
        )
    }
}