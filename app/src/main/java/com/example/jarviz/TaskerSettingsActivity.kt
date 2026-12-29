package com.example.jarviz

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.jarviz.domain.usecase.ToolDescriptionGenerator
import com.example.jarviz.tools.TaskerStore
import com.example.jarviz.tools.TaskerToolDef
import com.example.jarviz.tools.ToolSecurityLevel
import com.example.jarviz.ui.theme.JarvizTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class TaskerSettingsActivity : ComponentActivity() {

    @Inject
    lateinit var modelManager: ModelManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JarvizTheme {
                TaskerSettingsScreen(
                    modelManager = modelManager,
                    onBack = { finish() }
                )
            }
        }
    }
}

/**
 * Einstellungen "Tasker": nutzerdefinierte Intent-Tools anlegen, BEARBEITEN
 * und löschen. Pro Tool konfigurierbar: Name/Toolcall, eigener Intent,
 * Sicherheitsstufe (0-2) und Beschreibung (per KI generierbar).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskerSettingsScreen(
    modelManager: ModelManager,
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current

    // Nutzerdefinierte Tasker-Tools — live aus der Persistenz.
    var taskerTools by remember { mutableStateOf(TaskerStore.load(context)) }
    // null = neues Tool anlegen; sonst = dieses Tool wird bearbeitet.
    var editingDef by remember { mutableStateOf<TaskerToolDef?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Tasker",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold
                        )
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.primary
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Eigene Trigger, die die KI per <tasker:name></tasker:name> aufrufen kann. " +
                        "Beim Auslösen sendet jedes Tool einen Broadcast-Intent. Ohne eigenen Intent " +
                        "gilt die Standard-Action com.example.jarviz.action.TASKER_<NAME> (Parameter: keine).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                )
            }

            item {
                OutlinedButton(
                    onClick = {
                        editingDef = null
                        showAddDialog = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Tasker-Tool hinzufügen")
                }
            }

            if (taskerTools.isEmpty()) {
                item {
                    Text(
                        text = "Noch keine Tasker-Tools angelegt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }

            items(taskerTools) { def ->
                TaskerToolCard(
                    def = def,
                    onEdit = { editingDef = def },
                    onDelete = {
                        TaskerStore.remove(context, def.name)
                        taskerTools = TaskerStore.load(context)
                    }
                )
            }
        }
    }

    if (showAddDialog || editingDef != null) {
        EditTaskerDialog(
            initial = editingDef,
            modelManager = modelManager,
            onDismiss = {
                showAddDialog = false
                editingDef = null
            },
            onConfirm = { name, intent, level, description ->
                val ok = if (editingDef == null) {
                    TaskerStore.add(context, TaskerToolDef(name, description, intent, level))
                } else {
                    TaskerStore.update(context, editingDef!!.name, TaskerToolDef(name, description, intent, level))
                }
                if (ok) {
                    taskerTools = TaskerStore.load(context)
                    showAddDialog = false
                    editingDef = null
                }
                ok
            }
        )
    }
}

/**
 * Dialog zum Anlegen ODER Bearbeiten eines Tasker-Tools.
 * Felder: Name/Toolcall, Intent (eigenständige Action), Sicherheitsstufe
 * (Dropdown 0-2 mit den Bezeichnungen aus [ToolSecurityLevel]) und
 * Beschreibung (per KI-Button generierbar).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditTaskerDialog(
    /** null = neues Tool; sonst = zu bearbeitendes Tool. */
    initial: TaskerToolDef?,
    modelManager: ModelManager,
    onDismiss: () -> Unit,
    /** Liefert false zurück, wenn das Tool nicht gespeichert werden konnte. */
    onConfirm: (name: String, intent: String, level: ToolSecurityLevel, description: String) -> Boolean
) {
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var intent by remember { mutableStateOf(initial?.intent.orEmpty()) }
    var level by remember { mutableStateOf(initial?.securityLevel ?: ToolSecurityLevel.HARMLESS) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var levelExpanded by remember { mutableStateOf(false) }
    var generating by remember { mutableStateOf(false) }
    var generationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!generating) onDismiss() },
        title = { Text(if (initial == null) "Tasker-Tool hinzufügen" else "Tasker-Tool bearbeiten") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        nameError = null
                    },
                    label = { Text("Name / Toolcall") },
                    placeholder = { Text("z. B. MeinTrigger") },
                    singleLine = true,
                    isError = nameError != null,
                    supportingText = nameError?.let { err -> { Text(err) } }
                )
                OutlinedTextField(
                    value = intent,
                    onValueChange = { intent = it },
                    label = { Text("Intent") },
                    placeholder = { Text("Eigene Action, z. B. com.beispiel.AKTION (leer = Standard-Action)") },
                    singleLine = true
                )

                // Sicherheitsstufe: ausklappbare Liste mit den Bezeichnungen aus ToolSecurityLevel.
                ExposedDropdownMenuBox(
                    expanded = levelExpanded,
                    onExpandedChange = { if (!generating) levelExpanded = it }
                ) {
                    OutlinedTextField(
                        value = level.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Sicherheitslevel") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = levelExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = levelExpanded,
                        onDismissRequest = { levelExpanded = false }
                    ) {
                        ToolSecurityLevel.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                onClick = {
                                    level = option
                                    levelExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = {
                        description = it
                        generationError = null
                    },
                    label = { Text("Beschreibung") },
                    placeholder = { Text("Wann soll die KI dieses Tool aufrufen?") },
                    isError = generationError != null,
                    trailingIcon = {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    generating = true
                                    generationError = null
                                    val result = ToolDescriptionGenerator.generateDescription(
                                        modelManager = modelManager,
                                        toolCall = name.trim(),
                                        intent = intent.trim(),
                                        existingDescription = description
                                    )
                                    result.onSuccess { generated ->
                                        // Generierten Text direkt ins Feld legen — vor dem
                                        // Speichern manuell anpassbar.
                                        description = generated
                                    }.onFailure { e ->
                                        generationError = e.message ?: "Beschreibung konnte nicht generiert werden."
                                    }
                                    generating = false
                                }
                            },
                            enabled = !generating
                        ) {
                            if (generating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Generieren")
                            }
                        }
                    }
                )
                generationError?.let { err ->
                    Text(
                        err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val trimmed = name.trim()
                if (!TaskerToolDef.isValidName(trimmed)) {
                    nameError = "Der Name darf nur Buchstaben enthalten (a–z)."
                    return@TextButton
                }
                if (!onConfirm(trimmed, intent.trim(), level, description.trim())) {
                    nameError = if (initial == null) {
                        "Ein Tasker-Tool mit diesem Namen existiert bereits."
                    } else {
                        "Der neue Name ist bereits vergeben oder das Tool wurde inzwischen geändert."
                    }
                }
            }) {
                Text(if (initial == null) "Hinzufügen" else "Speichern")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !generating) {
                Text("Abbrechen")
            }
        }
    )
}

/** Karte für ein einzelnes nutzerdefiniertes Tasker-Tool (Bearbeiten + Löschen). */
@Composable
private fun TaskerToolCard(
    def: TaskerToolDef,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    ElevatedCard(
        shape = RoundedCornerShape(24.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "<tasker:${def.name.lowercase()}>",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                )
                if (def.intent.isNotBlank()) {
                    Text(
                        "Intent: ${def.intent}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "Sicherheitslevel: ${def.securityLevel.label} (Stufe ${def.securityLevel.level})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (def.description.isNotBlank()) {
                    Text(
                        def.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = "Tasker-Tool bearbeiten")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Tasker-Tool löschen")
            }
        }
    }
}