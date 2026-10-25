package com.example.jarvis

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.lifecycleScope
import com.example.jarvis.engine.OllamaChatEngine
import com.example.jarvis.ui.theme.JarvisTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class ModelLibraryActivity : ComponentActivity() {

    @Inject
    lateinit var modelManager: ModelManager

    // Pending import configuration
    private var pendingImportName: String? = null
    private var pendingImportDesc: String? = null
    private var pendingImportThinking: Boolean = false
    private var pendingImportFiles: Boolean = false
    private var pendingImportVision: Boolean = false

    private val importProgressState = mutableFloatStateOf(-1f)
    private val isImportingState = mutableStateOf(false)
    private val importFileNameState = mutableStateOf("")

    private val fileSelector = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            val uri = result.data?.data
            uri?.let { selectedUri ->
                if (modelManager.validateModelFile(selectedUri)) {
                    val fileName = modelManager.getFileName(selectedUri)
                    importFileNameState.value = fileName
                    isImportingState.value = true
                    importProgressState.floatValue = 0f

                    lifecycleScope.launch {
                        val success = modelManager.saveModelUri(
                            uri = selectedUri,
                            customName = pendingImportName,
                            description = pendingImportDesc,
                            supportsThinking = pendingImportThinking,
                            supportsFileUploads = pendingImportFiles,
                            supportsVision = pendingImportVision,
                            onProgress = { progress ->
                                importProgressState.floatValue = progress
                            }
                        )

                        isImportingState.value = false
                        importProgressState.floatValue = -1f

                        if (success) {
                            Toast.makeText(this@ModelLibraryActivity, "Modell erfolgreich geladen!", Toast.LENGTH_SHORT).show()
                            navigateToMainActivity()
                        } else {
                            Toast.makeText(this@ModelLibraryActivity, "Modellname bereits vergeben!", Toast.LENGTH_LONG).show()
                        }
                    }
                } else {
                    Toast.makeText(this@ModelLibraryActivity, "Ungültige Datei! Bitte .gguf/.bin wählen.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val availableModels by modelManager.availableModels.collectAsState()
            val currentModel by modelManager.currentModel.collectAsState()

            var titleModelPath by remember { mutableStateOf(modelManager.getTitleModelPath()) }
            var titleTiming by remember { mutableStateOf(modelManager.getTitleGenerationTiming()) }

            JarvisTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    ModelLibraryScreen(
                        availableModels = availableModels,
                        currentModel = currentModel,
                        titleModelPath = titleModelPath,
                        titleTiming = titleTiming,
                        onRequestFileSelection = { name, desc, thinking, files, vision ->
                            pendingImportName = name
                            pendingImportDesc = desc
                            pendingImportThinking = thinking
                            pendingImportFiles = files
                            pendingImportVision = vision

                            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                                type = "*/*"
                                addCategory(Intent.CATEGORY_OPENABLE)
                            }
                            fileSelector.launch(intent)
                        },
                        onSaveRemoteModel = { url, remoteModelName, customName, desc, thinking, files, vision, modelType ->
                            lifecycleScope.launch {
                                val success = modelManager.saveRemoteModel(
                                    url = url,
                                    remoteModelName = remoteModelName,
                                    customName = customName,
                                    apiKey = null,
                                    description = desc,
                                    supportsThinking = thinking,
                                    supportsFileUploads = files,
                                    supportsVision = vision,
                                    modelType = modelType
                                )
                                if (success) {
                                    val typeName = if (modelType == "jarvisPC") "Jarvis PC" else "Ollama"
                                    Toast.makeText(this@ModelLibraryActivity, "$typeName Modell hinzugefügt!", Toast.LENGTH_SHORT).show()
                                    navigateToMainActivity()
                                } else {
                                    Toast.makeText(this@ModelLibraryActivity, "Fehler beim Speichern des Modells!", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        onDeleteModel = { modelInfo ->
                            modelManager.removeModel(modelInfo.id)
                            Toast.makeText(this@ModelLibraryActivity, "Gelöscht", Toast.LENGTH_SHORT).show()
                        },
                        onUpdateModelMetadata = { path, name, desc, thinking, files, vision, remoteUrl, remoteModelName ->
                            modelManager.updateModelMetadata(path, name, desc, thinking, files, vision, remoteUrl, remoteModelName)
                            Toast.makeText(this@ModelLibraryActivity, "Modell aktualisiert", Toast.LENGTH_SHORT).show()
                        },
                        onSelectModel = { modelInfo ->
                            lifecycleScope.launch {
                                if (modelInfo.isSimulation) {
                                    modelManager.switchToSimulation()
                                    Toast.makeText(this@ModelLibraryActivity, "Simulation ausgewählt", Toast.LENGTH_SHORT).show()
                                } else {
                                    modelManager.switchModel(modelInfo.id)
                                    Toast.makeText(this@ModelLibraryActivity, "Modell '${modelInfo.displayName}' ausgewählt", Toast.LENGTH_SHORT).show()
                                }
                                navigateToMainActivity()
                            }
                        },
                        onTitleModelSelected = { path ->
                            titleModelPath = path
                            modelManager.setTitleModelPath(path)
                            Toast.makeText(this@ModelLibraryActivity, "Titel-Modell aktualisiert", Toast.LENGTH_SHORT).show()
                        },
                        onTitleTimingChanged = { timing ->
                            titleTiming = timing
                            modelManager.setTitleGenerationTiming(timing)
                        },
                        onBackClick = { finish() }
                    )

                    // Import Progress Dialog
                    if (isImportingState.value) {
                        ImportProgressDialog(
                            fileName = importFileNameState.value,
                            progress = importProgressState.floatValue
                        )
                    }
                }
            }
        }
    }

    private fun navigateToMainActivity() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(intent)
        finish()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelLibraryScreen(
    availableModels: List<ModelInfo>,
    currentModel: ModelInfo,
    titleModelPath: String?,
    titleTiming: String,
    onRequestFileSelection: (String?, String?, Boolean, Boolean, Boolean) -> Unit,
    onSaveRemoteModel: (url: String, remoteModelName: String?, customName: String?, description: String?, thinking: Boolean, files: Boolean, vision: Boolean, modelType: String) -> Unit,
    onDeleteModel: (ModelInfo) -> Unit,
    onUpdateModelMetadata: (path: String, customName: String?, description: String?, thinking: Boolean, files: Boolean, vision: Boolean, remoteUrl: String?, remoteModelName: String?) -> Unit,
    onSelectModel: (ModelInfo) -> Unit,
    onTitleModelSelected: (String?) -> Unit,
    onTitleTimingChanged: (String) -> Unit,
    onBackClick: () -> Unit
) {
    var modelToDelete by remember { mutableStateOf<ModelInfo?>(null) }
    var modelToEdit by remember { mutableStateOf<ModelInfo?>(null) }
    var showAddModelSheet by remember { mutableStateOf(false) }
    var showTitleGenerationBottomSheet by remember { mutableStateOf(false) }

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
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.primary
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddModelSheet = true },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Modell hinzufügen")
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Simulation Item
                item {
                    val isSelected = currentModel.isSimulation
                    ElevatedCard(
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.clickable { modelToEdit = null }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Simulation",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    "Prototyp-Modus ohne GGUF Modell",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }

                            // Auswählen-Button (Haken)
                            IconButton(
                                onClick = { onSelectModel(ModelInfo.SIMULATION) },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                            ) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = "Simulation auswählen",
                                    tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Model Items
                items(availableModels.filter { !it.isSimulation }, key = { it.id }) { modelInfo ->
                    val isSelected = currentModel.id == modelInfo.id
                    ElevatedCard(
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.clickable { modelToEdit = modelInfo }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = null,
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = modelInfo.displayName,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                    if (modelInfo.formattedSize.isNotBlank()) {
                                        Text(
                                            text = modelInfo.formattedSize,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                // Bearbeiten Button
                                IconButton(onClick = { modelToEdit = modelInfo }) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "Bearbeiten",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }

                                Spacer(modifier = Modifier.width(4.dp))

                                // Auswählen-Button (Haken)
                                IconButton(
                                    onClick = { onSelectModel(modelInfo) },
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                ) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = "Modell auswählen",
                                        tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            val desc = modelInfo.description
                            if (!desc.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Capability Badges
                            if (modelInfo.supportsThinking || modelInfo.supportsFileUploads || modelInfo.supportsVision) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (modelInfo.supportsThinking) {
                                        CapabilityChip(text = "🧠 Thinking")
                                    }
                                    if (modelInfo.supportsFileUploads) {
                                        CapabilityChip(text = "📁 Uploads")
                                    }
                                    if (modelInfo.supportsVision) {
                                        CapabilityChip(text = "👁️ Vision")
                                    }
                                }
                            }
                        }
                    }
                }

                // Chat-Titel Generierung Section at the bottom
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Chat-Titel Generierung",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                    )
                }

                item {
                    val isSimple = titleModelPath.isNullOrBlank() || titleModelPath == "__simple__"
                    val titleModelDisplayName = if (isSimple) {
                        "Simpler Standard"
                    } else {
                        availableModels.find { it.id == titleModelPath }?.displayName ?: "Unbekanntes Modell"
                    }

                    ElevatedCard(
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.clickable { showTitleGenerationBottomSheet = true },
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Titel-Modell: $titleModelDisplayName",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = if (isSimple) "Modus: Simpler Standard (während Nachricht)" else "Zeitpunkt: ${if (titleTiming == "after") "Nach der ersten Nachricht" else "Während der ersten Nachricht"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { showTitleGenerationBottomSheet = true }) {
                                Text("Ändern")
                            }
                        }
                    }
                }
            }

            // Edit Bottom Sheet
            if (modelToEdit != null) {
                EditModelBottomSheet(
                    model = modelToEdit!!,
                    onDismiss = { modelToEdit = null },
                    onDeleteRequest = {
                        val toDelete = modelToEdit
                        modelToEdit = null
                        modelToDelete = toDelete
                    },
                    onSave = { customName, desc, thinking, files, vision, remoteUrl, remoteModelName ->
                        onUpdateModelMetadata(
                            modelToEdit!!.id,
                            customName,
                            desc,
                            thinking,
                            files,
                            vision,
                            remoteUrl,
                            remoteModelName,
                        )
                        modelToEdit = null
                    }
                )
            }

            // Add Model Sheet
            if (showAddModelSheet) {
                AddModelBottomSheet(
                    onDismiss = { showAddModelSheet = false },
                    onImportClick = { name, desc, thinking, files, vision ->
                        showAddModelSheet = false
                        onRequestFileSelection(name, desc, thinking, files, vision)
                    },
                    onSaveRemoteClick = { url, remoteModelName, customName, desc, thinking, files, vision, modelType ->
                        showAddModelSheet = false
                        onSaveRemoteModel(url, remoteModelName, customName, desc, thinking, files, vision, modelType)
                    }
                )
            }

            // Title Generation Bottom Sheet
            if (showTitleGenerationBottomSheet) {
                TitleGenerationBottomSheet(
                    savedModels = availableModels,
                    currentSelectedPath = titleModelPath,
                    currentTiming = titleTiming,
                    onDismiss = { showTitleGenerationBottomSheet = false },
                    onSelectModel = { path ->
                        onTitleModelSelected(path)
                    },
                    onSelectTiming = { timing ->
                        onTitleTimingChanged(timing)
                    }
                )
            }

            // Delete Confirmation Dialog
            if (modelToDelete != null) {
                AlertDialog(
                    onDismissRequest = { modelToDelete = null },
                    title = { Text("Modell löschen") },
                    text = { Text("Möchtest du '${modelToDelete?.displayName}' wirklich unwiderruflich löschen?") },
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TitleGenerationBottomSheet(
    savedModels: List<ModelInfo>,
    currentSelectedPath: String?,
    currentTiming: String,
    onDismiss: () -> Unit,
    onSelectModel: (String?) -> Unit,
    onSelectTiming: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState()
    var selectedPath by remember { mutableStateOf(currentSelectedPath) }
    var timing by remember { mutableStateOf(currentTiming) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        windowInsets = WindowInsets.ime
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .imePadding()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Chat-Titel Generierung",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "Wähle das Modell und den Zeitpunkt für die automatische Titelgenerierung",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Modell für Titel",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )

            // Simple Standard option
            val isSimple = selectedPath.isNullOrBlank() || selectedPath == "__simple__"
            Surface(
                onClick = {
                    selectedPath = "__simple__"
                    onSelectModel("__simple__")
                },
                shape = RoundedCornerShape(16.dp),
                color = if (isSimple) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Simpler Standard",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isSimple) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "Nutzt einfach die Nachricht als Titel (generiert während der Nachricht)",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isSimple) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Saved models (excluding simulation)
            savedModels.filter { !it.isSimulation }.forEach { model ->
                val isSelected = selectedPath == model.id
                Surface(
                    onClick = {
                        selectedPath = model.id
                        onSelectModel(model.id)
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            model.displayName,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            model.formattedSize,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Timing section (only shown if not simple)
            if (!isSimple) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Zeitpunkt der Generierung",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )

                val timingOptions = listOf(
                    "Nach der ersten Nachricht" to "after",
                    "Während der ersten Nachricht" to "during"
                )

                timingOptions.forEach { (label, value) ->
                    val isTimingSelected = timing == value
                    Surface(
                        onClick = {
                            timing = value
                            onSelectTiming(value)
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isTimingSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isTimingSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            if (isTimingSelected) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Fertig", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditModelBottomSheet(
    model: ModelInfo,
    onDismiss: () -> Unit,
    onDeleteRequest: () -> Unit,
    onSave: (customName: String?, description: String?, thinking: Boolean, files: Boolean, vision: Boolean, remoteUrl: String?, remoteModelName: String?) -> Unit
) {
    var customNameInput by remember { mutableStateOf(model.customName ?: "") }
    var descriptionInput by remember { mutableStateOf(model.description ?: "") }
    var supportsThinking by remember { mutableStateOf(model.supportsThinking) }
    var supportsFileUploads by remember { mutableStateOf(model.supportsFileUploads) }
    var supportsVision by remember { mutableStateOf(model.supportsVision) }

    val initialUrl = when (model) {
        is ModelInfo.Ollama -> model.url
        is ModelInfo.JarvisPc -> model.url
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
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        windowInsets = WindowInsets.ime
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
                    is ModelInfo.JarvisPc -> "Jarvis PC Modell bearbeiten"
                    else -> "Modell bearbeiten"
                },
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "Passe Name, Einstellungen und Fähigkeiten an",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (model is ModelInfo.Ollama || model is ModelInfo.JarvisPc) {
                OutlinedTextField(
                    value = remoteUrlInput,
                    onValueChange = { remoteUrlInput = it },
                    label = { Text("Server Link / Gateway URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))
            }

            if (model is ModelInfo.Ollama) {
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
                title = "🧠 Denkprozess (<think>)",
                subtitle = "Unterstützt Denkschritte / Reasoning (z. B. DeepSeek R1)",
                checked = supportsThinking,
                onCheckedChange = { supportsThinking = it }
            )

            Spacer(modifier = Modifier.height(8.dp))

            SwitchRow(
                title = "📁 Datei-Uploads",
                subtitle = "Kann Textinhalte aus Dateien verarbeiten",
                checked = supportsFileUploads,
                onCheckedChange = { supportsFileUploads = it }
            )

            Spacer(modifier = Modifier.height(8.dp))

            SwitchRow(
                title = "👁️ Vision / Bilderkennung",
                subtitle = "Multimodale Bildverarbeitung",
                checked = supportsVision,
                onCheckedChange = { supportsVision = it }
            )

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Löschen Button in der Bearbeitung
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
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(
                                customNameInput.ifBlank { null },
                                descriptionInput.ifBlank { null },
                                supportsThinking,
                                supportsFileUploads,
                                supportsVision,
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

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddModelBottomSheet(
    onDismiss: () -> Unit,
    onImportClick: (name: String?, description: String?, thinking: Boolean, files: Boolean, vision: Boolean) -> Unit,
    onSaveRemoteClick: (url: String, remoteModelName: String?, customName: String?, description: String?, thinking: Boolean, files: Boolean, vision: Boolean, modelType: String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Lokal, 1 = Ollama, 2 = Jarvis PC

    // Common/Local fields
    var nameInput by remember { mutableStateOf("") }
    var descInput by remember { mutableStateOf("") }
    var supportsThinking by remember { mutableStateOf(false) }
    var supportsFileUploads by remember { mutableStateOf(false) }
    var supportsVision by remember { mutableStateOf(false) }

    // Remote specific fields
    var urlInput by remember { mutableStateOf("") }
    var remoteModelInput by remember { mutableStateOf("") }

    val coroutineScope = rememberCoroutineScope()
    var isTestingConnection by remember { mutableStateOf(false) }
    var testResultText by remember { mutableStateOf<String?>(null) }
    var isTestSuccess by remember { mutableStateOf(false) }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 1 && (urlInput.isBlank() || urlInput == "http://localhost:8000")) {
            urlInput = "http://localhost:11434"
        } else if (selectedTab == 2 && (urlInput.isBlank() || urlInput == "http://localhost:11434")) {
            urlInput = "http://localhost:8000"
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        windowInsets = WindowInsets.ime
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .imePadding()
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "Neues Modell hinzufügen",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "Wähle zwischen lokalem GGUF-Modell, Ollama oder Jarvis PC",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Tab Selection (3 tabs)
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("📁 Lokal", fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = {
                        selectedTab = 1
                        if (urlInput.isBlank() || urlInput == "http://localhost:8000") {
                            urlInput = "http://localhost:11434"
                        }
                    },
                    text = { Text("🌐 Ollama", fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = {
                        selectedTab = 2
                        if (urlInput.isBlank() || urlInput == "http://localhost:11434") {
                            urlInput = "http://localhost:8000"
                        }
                    },
                    text = { Text("🖥️ Jarvis PC", fontWeight = FontWeight.Bold) }
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (selectedTab == 0) {
                // Local GGUF File Form
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Anzeigename (optional)") },
                    placeholder = { Text("Standard: Dateiname") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = descInput,
                    onValueChange = { descInput = it },
                    label = { Text("Beschreibung (optional)") },
                    placeholder = { Text("z. B. Llama 3 8B Deutsch") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                )

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Fähigkeiten einstellen",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(8.dp))

                SwitchRow(
                    title = "🧠 Denkprozess (<think>)",
                    subtitle = "Unterstützt Denkschritte / Reasoning",
                    checked = supportsThinking,
                    onCheckedChange = { supportsThinking = it }
                )

                Spacer(modifier = Modifier.height(8.dp))

                SwitchRow(
                    title = "📁 Datei-Uploads",
                    subtitle = "Verarbeitet Dateien im Chat",
                    checked = supportsFileUploads,
                    onCheckedChange = { supportsFileUploads = it }
                )

                Spacer(modifier = Modifier.height(8.dp))

                SwitchRow(
                    title = "👁️ Vision",
                    subtitle = "Verarbeitet Bild-Dateien",
                    checked = supportsVision,
                    onCheckedChange = { supportsVision = it }
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        onImportClick(
                            nameInput.ifBlank { null },
                            descInput.ifBlank { null },
                            supportsThinking,
                            supportsFileUploads,
                            supportsVision
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Datei auswählen & Importieren", fontWeight = FontWeight.Bold)
                }
            } else {
                // Remote Form (Ollama or Jarvis PC)
                val typeLabel = if (selectedTab == 2) "Jarvis PC" else "Ollama"
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = {
                        urlInput = it
                        testResultText = null
                    },
                    label = { Text("Server Link / Gateway URL *") },
                    placeholder = { Text(if (selectedTab == 2) "http://100.x.y.z:8000" else "http://100.x.y.z:11434") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (selectedTab == 1) {
                    OutlinedTextField(
                        value = remoteModelInput,
                        onValueChange = {
                            remoteModelInput = it
                            testResultText = null
                        },
                        label = { Text("Modellname auf Server (optional)") },
                        placeholder = { Text("z. B. llama3, qwen2.5, mistral") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                }

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Anzeigename (optional)") },
                    placeholder = { Text(if (selectedTab == 2) "Jarvis PC Modell" else "Ollama Modell") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = descInput,
                    onValueChange = { descInput = it },
                    label = { Text("Beschreibung (optional)") },
                    placeholder = { Text(if (selectedTab == 2) "Verbindung zu ki-docker auf PC" else "Ollama auf PC") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                )

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Fähigkeiten einstellen",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(8.dp))

                SwitchRow(
                    title = "🧠 Denkprozess (<think>)",
                    subtitle = "Unterstützt Denkschritte / Reasoning",
                    checked = supportsThinking,
                    onCheckedChange = { supportsThinking = it }
                )

                Spacer(modifier = Modifier.height(8.dp))

                SwitchRow(
                    title = "📁 Datei-Uploads",
                    subtitle = "Verarbeitet Dateien im Chat",
                    checked = supportsFileUploads,
                    onCheckedChange = { supportsFileUploads = it }
                )

                Spacer(modifier = Modifier.height(8.dp))

                SwitchRow(
                    title = "👁️ Vision",
                    subtitle = "Verarbeitet Bild-Dateien",
                    checked = supportsVision,
                    onCheckedChange = { supportsVision = it }
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Verbindung testen Button & Result
                OutlinedButton(
                    onClick = {
                        if (urlInput.isNotBlank()) {
                            isTestingConnection = true
                            testResultText = null
                            coroutineScope.launch {
                                val engine = OllamaChatEngine(
                                    rawUrl = urlInput,
                                    modelName = if (selectedTab == 1) remoteModelInput.ifBlank { null } else null,
                                    apiKey = null
                                )
                                val res = engine.testConnection()
                                isTestingConnection = false
                                res.onSuccess {
                                    isTestSuccess = true
                                    testResultText = it
                                }.onFailure { e ->
                                    isTestSuccess = false
                                    testResultText = "Fehler: ${e.message ?: "Server nicht erreichbar"}"
                                }
                            }
                        }
                    },
                    enabled = urlInput.isNotBlank() && !isTestingConnection,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    if (isTestingConnection) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Verbindung wird getestet...")
                    } else {
                        Text("Verbindung testen")
                    }
                }

                if (testResultText != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = testResultText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isTestSuccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = {
                        val mType = if (selectedTab == 2) "jarvisPC" else "ollama"
                        onSaveRemoteClick(
                            urlInput.trim(),
                            if (selectedTab == 1) remoteModelInput.ifBlank { null } else null,
                            nameInput.ifBlank { null },
                            descInput.ifBlank { null },
                            supportsThinking,
                            supportsFileUploads,
                            supportsVision,
                            mType
                        )
                    },
                    enabled = urlInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("$typeLabel Modell speichern", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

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
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(48.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 4.dp
                )

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Modell wird importiert...",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )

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
                ModelInfo.Local(id = "1", name = "llama-3-8b-instruct", customName = "Llama 3 Deutsch", path = "/path/1", sizeBytes = 4500000000L, supportsThinking = true),
                ModelInfo.Local(id = "2", name = "mistral-7b-v0.2", path = "/path/2", sizeBytes = 4100000000L, supportsFileUploads = true)
            ),
            currentModel = ModelInfo.SIMULATION,
            titleModelPath = "__simple__",
            titleTiming = "after",
            onRequestFileSelection = { _, _, _, _, _ -> },
            onSaveRemoteModel = { _, _, _, _, _, _, _, _ -> },
            onDeleteModel = {},
            onUpdateModelMetadata = { _, _, _, _, _, _, _, _ -> },
            onSelectModel = {},
            onTitleModelSelected = {},
            onTitleTimingChanged = {},
            onBackClick = {}
        )
    }
}
