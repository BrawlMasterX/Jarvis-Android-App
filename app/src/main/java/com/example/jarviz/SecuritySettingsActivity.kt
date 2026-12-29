package com.example.jarviz

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.jarviz.tools.Tool
import com.example.jarviz.tools.ToolApprovalMode
import com.example.jarviz.tools.ToolRegistry
import com.example.jarviz.tools.ToolSecurityLevel
import com.example.jarviz.tools.ToolSecurityManager
import com.example.jarviz.ui.theme.JarvizTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SecuritySettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JarvizTheme {
                SecuritySettingsScreen(
                    onBack = { finish() }
                )
            }
        }
    }
}

/**
 * Einstellungen "Sicherheit" (1:1 aus dem bisherigen Tools-Screen übernommen):
 * Wer legt fest, was die KI nutzen darf?
 *  - Stufe 0 (Ungefährlich) läuft immer ohne Rückfrage.
 *  - Stufe 1/2: pro Stufe wählbar — "Beim Nachfragen" (Dialog je Aufruf)
 *    oder "Immer erlauben".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecuritySettingsScreen(
    onBack: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val registeredTools = remember { ToolRegistry.getRegisteredTools() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Sicherheit",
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
        }
    }
}

/** Liste der Tools einer Stufe als "<tag>-Zeile" für die Beschreibung. */
private fun toolsLine(tools: List<Tool>, level: ToolSecurityLevel): String {
    val tags = tools.filter { it.securityLevel == level }.map { "<${it.tag}>" }
    return if (tags.isEmpty()) "Derzeit keine Tools auf dieser Stufe." else "Tools: ${tags.joinToString(", ")}"
}

/** Karte mit den Genehmigungs-Optionen (Fragen / Immer erlauben) für eine Stufe. */
@Composable
private fun ApprovalModeCard(
    context: android.content.Context,
    level: ToolSecurityLevel,
    registeredTools: List<Tool>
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