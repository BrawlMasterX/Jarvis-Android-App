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
import androidx.compose.foundation.horizontalScroll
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

            JarvisTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    ModelLibraryScreen(
                        availableModels = availableModels,
                        currentModel = currentModel,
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
                        onUpdateModelMetadata = { path, name, desc, thinking, files, vision, remoteUrl, remoteModelName, titleTiming, titleModelPath, chainPaths ->
                            modelManager.updateModelMetadata(path, name, desc, thinking, files, vision, remoteUrl, remoteModelName, titleTiming, titleModelPath, chainPaths)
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
                        onSaveChainModel = { modelPaths, customName, desc ->
                            lifecycleScope.launch {
                                val success = modelManager.saveChainModel(
                                    modelPaths = modelPaths,
                                    customName = customName,
                                    description = desc
                                )
                                if (success) {
                                    Toast.makeText(this@ModelLibraryActivity, "Modell-Kette hinzugefügt!", Toast.LENGTH_SHORT).show()
                                    navigateToMainActivity()
                                } else {
                                    Toast.makeText(this@ModelLibraryActivity, "Fehler beim Speichern der Kette!", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        onBackClick = { finish() }
                    )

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
    onRequestFileSelection: (String?, String?, Boolean, Boolean, Boolean) -> Unit,
    onSaveRemoteModel: (url: String, remoteModelName: String?, customName: String?, description: String?, thinking: Boolean, files: Boolean, vision: Boolean, modelType: String) -> Unit,
    onSaveChainModel: (List<String>, String?, String?) -> Unit,
    onDeleteModel: (ModelInfo) -> Unit,
    onUpdateModelMetadata: (path: String, customName: String?, description: String?, thinking: Boolean, files: Boolean, vision: Boolean, remoteUrl: String?, remoteModelName: String?, titleTiming: String?, titleModelPath: String?, chainPaths: List<String>?) -> Unit,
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
                // Simulation Mode Card
                item {
                    val isSimActive = currentModel.isSimulation
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectModel(ModelInfo.SIMULATION) },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSimActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                        ),
                        border = if (isSimActive) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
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
                            if (isSimActive) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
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
                    val isActive = currentModel.id == model.id
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectModel(model) },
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

                                IconButton(onClick = { modelToEdit = model }) {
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

                            // Uniform horizontal scrollable row for chips to prevent vertical card height discrepancies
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
                                    LibraryCapabilityChip(text = "🧠 Denkprozess")
                                }
                                if (model.supportsFileUploads) {
                                    LibraryCapabilityChip(text = "📁 Uploads")
                                }
                                if (model.supportsVision) {
                                    LibraryCapabilityChip(text = "👁️ Vision")
                                }
                                if (model is ModelInfo.Chain) {
                                    model.modelPaths.forEach { p ->
                                        val mInfo = availableModels.find { it.id == p }
                                        if (mInfo != null) {
                                            LibraryCapabilityChip(text = "🔗 ${mInfo.displayName}")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Edit Bottom Sheet
            if (modelToEdit != null) {
                EditModelBottomSheet(
                    model = modelToEdit!!,
                    availableModels = availableModels,
                    onDismiss = { modelToEdit = null },
                    onDeleteRequest = {
                        val toDelete = modelToEdit
                        modelToEdit = null
                        modelToDelete = toDelete
                    },
                    onSave = { customName, desc, thinking, files, vision, remoteUrl, remoteModelName, titleTiming, titleModelPath, chainPaths ->
                        onUpdateModelMetadata(
                            modelToEdit!!.id,
                            customName,
                            desc,
                            thinking,
                            files,
                            vision,
                            remoteUrl,
                            remoteModelName,
                            titleTiming,
                            titleModelPath,
                            chainPaths
                        )
                        modelToEdit = null
                    }
                )
            }

            // Add Model Sheet
            if (showAddModelSheet) {
                AddModelBottomSheet(
                    savedModels = availableModels,
                    onDismiss = { showAddModelSheet = false },
                    onImportClick = { name, desc, thinking, files, vision ->
                        showAddModelSheet = false
                        onRequestFileSelection(name, desc, thinking, files, vision)
                    },
                    onSaveRemoteClick = { url, remoteModelName, customName, desc, thinking, files, vision, modelType ->
                        showAddModelSheet = false
                        onSaveRemoteModel(url, remoteModelName, customName, desc, thinking, files, vision, modelType)
                    },
                    onSaveChainClick = { modelPaths, customName, desc ->
                        showAddModelSheet = false
                        onSaveChainModel(modelPaths, customName, desc)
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

@Composable
fun LibraryCapabilityChip(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditModelBottomSheet(
    model: ModelInfo,
    availableModels: List<ModelInfo>,
    onDismiss: () -> Unit,
    onDeleteRequest: () -> Unit,
    onSave: (
        customName: String?,
        description: String?,
        thinking: Boolean,
        files: Boolean,
        vision: Boolean,
        remoteUrl: String?,
        remoteModelName: String?,
        titleTiming: String,
        titleModelPath: String,
        chainPaths: List<String>?
    ) -> Unit
) {
    var customNameInput by remember { mutableStateOf(model.customName ?: "") }
    var descriptionInput by remember { mutableStateOf(model.description ?: "") }
    var supportsThinking by remember { mutableStateOf(model.supportsThinking) }
    var supportsFileUploads by remember { mutableStateOf(model.supportsFileUploads) }
    var supportsVision by remember { mutableStateOf(model.supportsVision) }

    var titleModelPathInput by remember { mutableStateOf(model.titleModelPath ?: "__self__") }
    var titleTimingInput by remember { mutableStateOf(model.titleTiming) }

    var chainPathsInput by remember { mutableStateOf(if (model is ModelInfo.Chain) model.modelPaths else emptyList()) }

    val isChainModel = model is ModelInfo.Chain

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
                    is ModelInfo.Chain -> "Modell-Kette bearbeiten"
                    else -> "Modell bearbeiten"
                },
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "Passe Name, Einstellungen und Kette an",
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

            if (isChainModel) {
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "Modelle in der Kette (Reihenfolge):",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))

                availableModels.filter { !it.isSimulation && it.id != model.id }.forEach { m ->
                    val isSelected = chainPathsInput.contains(m.id)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable {
                                chainPathsInput = if (isSelected) {
                                    chainPathsInput - m.id
                                } else {
                                    chainPathsInput + m.id
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = m.displayName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelected) {
                                val index = chainPathsInput.indexOf(m.id) + 1
                                Badge { Text("$index") }
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            } else {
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

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "🏷️ Titelgenerierung",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(text = "Ausführendes Titel-Modell:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(4.dp))

                var dropdownExpanded by remember { mutableStateOf(false) }
                val selectedModelDisplayName = when (titleModelPathInput) {
                    "__self__" -> "Dieses Modell (${model.displayName})"
                    "__simple__" -> "Simpler Standard (kein KI-Aufruf)"
                    else -> availableModels.find { it.id == titleModelPathInput }?.displayName ?: "Dieses Modell (${model.displayName})"
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { dropdownExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(selectedModelDisplayName, maxLines = 1)
                            Text("▼")
                        }
                    }

                    DropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Dieses Modell (${model.displayName})") },
                            onClick = {
                                titleModelPathInput = "__self__"
                                dropdownExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Simpler Standard (kein KI-Aufruf)") },
                            onClick = {
                                titleModelPathInput = "__simple__"
                                dropdownExpanded = false
                            }
                        )
                        HorizontalDivider()
                        availableModels.forEach { availModel ->
                            if (availModel.id != model.id) {
                                DropdownMenuItem(
                                    text = { Text(availModel.displayName) },
                                    onClick = {
                                        titleModelPathInput = availModel.id
                                        dropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                if (titleModelPathInput != "__simple__") {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(text = "Zeitpunkt der Generierung:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = titleTimingInput == "during",
                            onClick = { titleTimingInput = "during" },
                            label = { Text("Während der Nachricht") },
                            shape = RoundedCornerShape(12.dp)
                        )
                        FilterChip(
                            selected = titleTimingInput == "after",
                            onClick = { titleTimingInput = "after" },
                            label = { Text("Nach der Nachricht") },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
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
                                if (model is ModelInfo.Ollama) remoteModelNameInput.ifBlank { null } else null,
                                titleTimingInput,
                                titleModelPathInput,
                                if (isChainModel) chainPathsInput else null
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
    savedModels: List<ModelInfo>,
    onDismiss: () -> Unit,
    onImportClick: (name: String?, description: String?, thinking: Boolean, files: Boolean, vision: Boolean) -> Unit,
    onSaveRemoteClick: (url: String, remoteModelName: String?, customName: String?, description: String?, thinking: Boolean, files: Boolean, vision: Boolean, modelType: String) -> Unit,
    onSaveChainClick: (modelPaths: List<String>, customName: String?, description: String?) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Lokal, 1 = Ollama, 2 = Jarvis PC, 3 = Kette

    var nameInput by remember { mutableStateOf("") }
    var descInput by remember { mutableStateOf("") }
    var supportsThinking by remember { mutableStateOf(false) }
    var supportsFileUploads by remember { mutableStateOf(false) }
    var supportsVision by remember { mutableStateOf(false) }

    var urlInput by remember { mutableStateOf("") }
    var remoteModelInput by remember { mutableStateOf("") }

    var chainPaths by remember { mutableStateOf(listOf<String>()) }
    var chainNameInput by remember { mutableStateOf("") }
    var chainDescInput by remember { mutableStateOf("") }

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
                text = "Modell hinzufügen",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )

            Spacer(modifier = Modifier.height(16.dp))

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Lokal") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Ollama") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Jarvis PC") })
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Kette") })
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
                    SwitchRow(title = "🧠 Denkprozess (<think>)", subtitle = "Reasoning", checked = supportsThinking, onCheckedChange = { supportsThinking = it })
                    Spacer(modifier = Modifier.height(8.dp))
                    SwitchRow(title = "📁 Datei-Uploads", subtitle = "Verarbeitet Dateien", checked = supportsFileUploads, onCheckedChange = { supportsFileUploads = it })
                    Spacer(modifier = Modifier.height(8.dp))
                    SwitchRow(title = "👁️ Vision", subtitle = "Bilderkennung", checked = supportsVision, onCheckedChange = { supportsVision = it })
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = { onImportClick(nameInput.ifBlank { null }, descInput.ifBlank { null }, supportsThinking, supportsFileUploads, supportsVision) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("GGUF Datei auswählen & importieren", fontWeight = FontWeight.Bold)
                    }
                }
                1, 2 -> {
                    val isJarvisPc = selectedTab == 2
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text(if (isJarvisPc) "Jarvis PC URL" else "Ollama URL (z.B. http://10.0.2.2:11434)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    if (!isJarvisPc) {
                        OutlinedTextField(
                            value = remoteModelInput,
                            onValueChange = { remoteModelInput = it },
                            label = { Text("Modellname (z.B. llama3)") },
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
                    SwitchRow(title = "🧠 Denkprozess (<think>)", subtitle = "Reasoning", checked = supportsThinking, onCheckedChange = { supportsThinking = it })
                    Spacer(modifier = Modifier.height(8.dp))
                    SwitchRow(title = "📁 Datei-Uploads", subtitle = "Verarbeitet Dateien", checked = supportsFileUploads, onCheckedChange = { supportsFileUploads = it })
                    Spacer(modifier = Modifier.height(8.dp))
                    SwitchRow(title = "👁️ Vision", subtitle = "Bilderkennung", checked = supportsVision, onCheckedChange = { supportsVision = it })
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = {
                            onSaveRemoteClick(
                                urlInput,
                                if (isJarvisPc) null else remoteModelInput.ifBlank { null },
                                nameInput.ifBlank { null },
                                descInput.ifBlank { null },
                                supportsThinking,
                                supportsFileUploads,
                                supportsVision,
                                if (isJarvisPc) "jarvisPC" else "ollama"
                            )
                        },
                        enabled = urlInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isJarvisPc) "Jarvis PC Modell speichern" else "Ollama Modell speichern", fontWeight = FontWeight.Bold)
                    }
                }
                3 -> {
                    OutlinedTextField(
                        value = chainNameInput,
                        onValueChange = { chainNameInput = it },
                        label = { Text("Ketten-Name (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = chainDescInput,
                        onValueChange = { chainDescInput = it },
                        label = { Text("Beschreibung (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(text = "Modell-Reihenfolge in der Kette (Fallback-Reihenfolge):", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(8.dp))

                    savedModels.forEach { m ->
                        val isSelected = chainPaths.contains(m.id)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable {
                                    chainPaths = if (isSelected) {
                                        chainPaths - m.id
                                    } else {
                                        chainPaths + m.id
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = m.displayName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    val index = chainPaths.indexOf(m.id) + 1
                                    Badge { Text("$index") }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    val firstModelForTags = if (chainPaths.isNotEmpty()) savedModels.find { it.id == chainPaths.first() } else null
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            val tThinking = firstModelForTags?.supportsThinking ?: false
                            val tFiles = firstModelForTags?.supportsFileUploads ?: false
                            val tVision = firstModelForTags?.supportsVision ?: false

                            Text(
                                text = if (firstModelForTags != null) "Anfangsmodell: ${firstModelForTags.displayName}" else "Kein Anfangsmodell gewählt",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = "🧠 Denkprozess (<think>): ${if (tThinking) "Ja (Aktiv)" else "Nein"}", style = MaterialTheme.typography.bodySmall)
                            Text(text = "📁 Datei-Uploads: ${if (tFiles) "Ja (Aktiv)" else "Nein"}", style = MaterialTheme.typography.bodySmall)
                            Text(text = "👁️ Vision: ${if (tVision) "Ja (Aktiv)" else "Nein"}", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Button(
                        onClick = {
                            onSaveChainClick(
                                chainPaths,
                                chainNameInput.ifBlank { null },
                                chainDescInput.ifBlank { null }
                            )
                        },
                        enabled = chainPaths.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Modell-Kette speichern (${chainPaths.size} Modelle)", fontWeight = FontWeight.Bold)
                    }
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
                ModelInfo.Local(id = "1", name = "llama-3-8b-instruct", customName = "Llama 3 Deutsch", path = "/path/1", sizeBytes = 4500000000L, supportsThinking = true),
                ModelInfo.Local(id = "2", name = "mistral-7b-v0.2", path = "/path/2", sizeBytes = 4100000000L, supportsFileUploads = true)
            ),
            currentModel = ModelInfo.SIMULATION,
            onRequestFileSelection = { _, _, _, _, _ -> },
            onSaveRemoteModel = { _, _, _, _, _, _, _, _ -> },
            onSaveChainModel = { _, _, _ -> },
            onDeleteModel = {},
            onUpdateModelMetadata = { _, _, _, _, _, _, _, _, _, _, _ -> },
            onSelectModel = {},
            onBackClick = {}
        )
    }
}
