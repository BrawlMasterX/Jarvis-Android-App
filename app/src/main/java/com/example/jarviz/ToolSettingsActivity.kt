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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.jarviz.tools.ToolApprovalMode
import com.example.jarviz.tools.ToolRegistry
import com.example.jarviz.tools.ToolSecurityLevel
import com.example.jarviz.tools.TaskerStore
import com.example.jarviz.tools.TaskerToolDef
import com.example.jarviz.tools.ToolSecurityManager
import com.example.jarviz.ui.theme.JarvizTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ToolSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JarvizTheme {
                ToolSettingsScreen(
                    onBack = { finish() }
                )
            }
        }
    }
}

/**
 * Einstellungen "Tools": Wer legt fest, was die KI nutzen darf?
 *  - Stufe 0 (Ungefährlich) läuft immer ohne Rückfrage.
 *  - Stufe 1/2: pro Stufe wählbar — "Beim Nachfragen" (Dialog je Aufruf)
 *    oder "Immer erlauben".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolSettingsScreen(
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val registeredTools = remember { ToolRegistry.getRegisteredTools() }

    // Nutzerdefinierte Tasker-Tools (Intent-Trigger) — live aus der Persistenz.
    var taskerTools by remember { mutableStateOf(TaskerStore.load(context)) }
    var showAddTaskerDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Tools",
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
                    text = "Sicherheitsstufen",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                )
            }

            item {
                ElevatedCard(
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Ungefährlich (Stufe 0)",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                        )
                        Text(
                            "Wird immer ohne Rückfrage erlaubt — diese Tools sind harmlos (z. B. Zeit, Mathe, Umrechnungen).\n" +
                                toolsLine(registeredTools, ToolSecurityLevel.HARMLESS),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                ApprovalModeCard(context, ToolSecurityLevel.DANGEROUS, registeredTools)
            }

            item {
                ApprovalModeCard(context, ToolSecurityLevel.CRITICAL, registeredTools)
            }

            item {
                Text(
                    text = "Tasker (Eigene Intent-Tools)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 4.dp)
                )
            }

            item {
                Text(
                    text = "Eigene Trigger, die die KI per <tasker:name></tasker:name> aufrufen kann. " +
                        "Jedes Tool sendet beim Auslösen einen Intent mit der Action " +
                        "com.example.jarviz.action.TASKER_<NAME> (Parameter: keine).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                )
            }

            item {
                OutlinedButton(
                    onClick = { showAddTaskerDialog = true },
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
                    onDelete = {
                        TaskerStore.remove(context, def.name)
                        taskerTools = TaskerStore.load(context)
                    }
                )
            }
        }
    }

    if (showAddTaskerDialog) {
        AddTaskerDialog(
            onDismiss = { showAddTaskerDialog = false },
            onConfirm = { name, description ->
                val ok = TaskerStore.add(context, TaskerToolDef(name, description))
                if (ok) {
                    taskerTools = TaskerStore.load(context)
                    showAddTaskerDialog = false
                }
                ok
            }
        )
    }
}

/** Liste der Tools einer Stufe als "<tag>-Zeile" für die Beschreibung. */
private fun toolsLine(tools: List<com.example.jarviz.tools.Tool>, level: ToolSecurityLevel): String {
    val tags = tools.filter { it.securityLevel == level }.map { "<${it.tag}>" }
    return if (tags.isEmpty()) "Derzeit keine Tools auf dieser Stufe." else "Tools: ${tags.joinToString(", ")}"
}

/** Karte mit den Genehmigungs-Optionen (Fragen / Immer erlauben) für eine Stufe. */
@Composable
private fun ApprovalModeCard(
    context: android.content.Context,
    level: ToolSecurityLevel,
    registeredTools: List<com.example.jarviz.tools.Tool>
) {
    var mode by remember { mutableStateOf(ToolSecurityManager.approvalMode(context, level)) }

    ElevatedCard(
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "${level.label} (Stufe ${level.level})",
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
            )
            Text(
                toolsLine(registeredTools, level),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            ToolApprovalMode.entries.forEach { approval ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    RadioButton(
                        selected = mode == approval,
                        onClick = {
                            mode = approval
                            ToolSecurityManager.setApprovalMode(context, level, approval)
                        }
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 8.dp)
                    ) {
                        Text(
                            approval.label,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            approval.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/** Dialog zum Anlegen eines neuen Tasker-Tools (Name nur Buchstaben + Beschreibung). */
@Composable
private fun AddTaskerDialog(
    onDismiss: () -> Unit,
    /** Liefert false zurück, wenn der Name bereits vergeben ist. */
    onConfirm: (name: String, description: String) -> Boolean
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var nameError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tasker-Tool hinzufügen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        nameError = null
                    },
                    label = { Text("Name (nur Buchstaben)") },
                    singleLine = true,
                    isError = nameError != null,
                    supportingText = nameError?.let { err -> { Text(err) } }
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Beschreibung") },
                    placeholder = { Text("Wann soll die KI dieses Tool aufrufen?") }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val trimmed = name.trim()
                if (!TaskerToolDef.isValidName(trimmed)) {
                    nameError = "Der Name darf nur Buchstaben enthalten (a–z)."
                    return@TextButton
                }
                if (!onConfirm(trimmed, description.trim())) {
                    nameError = "Ein Tasker-Tool mit diesem Namen existiert bereits."
                }
            }) {
                Text("Hinzufügen")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )
}

/** Karte für ein einzelnes nutzerdefiniertes Tasker-Tool. */
@Composable
private fun TaskerToolCard(
    def: TaskerToolDef,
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
                if (def.description.isNotBlank()) {
                    Text(
                        def.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Tasker-Tool löschen")
            }
        }
    }
}