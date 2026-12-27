package com.example.jarviz

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.jarviz.data.AttachmentStore
import com.example.jarviz.ui.theme.JarvizTheme
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import java.util.Locale

@AndroidEntryPoint
class ChatCleanupActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JarvizTheme {
                ChatCleanupScreen(
                    onBack = { finish() }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatCleanupScreen(
    onBack: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val sessionManager = remember { SessionManager(context) }

    var sessions by remember { mutableStateOf(sessionManager.getSessions()) }

    var attachmentSizeMb by remember {
        mutableStateOf(
            try {
                val attachmentsDir = File(context.filesDir, "attachments")
                if (attachmentsDir.exists()) {
                    val bytes = attachmentsDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                    bytes.toDouble() / (1024 * 1024)
                } else 0.0
            } catch (_: Exception) { 0.0 }
        )
    }

    var showConfirmDialog by remember { mutableStateOf<String?>(null) }
    var confirmAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        "Chat-Speicher & Bereinigung",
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                ElevatedCard(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Speicherstatus",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Gespeicherte Chats: ${sessions.size}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            "Anhang-Speicher: ${String.format(Locale.ROOT, "%.2f", attachmentSizeMb)} MB",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Hinweis: Chats in Favoriten (angeheftet) und Ordnern werden bei Bereinigungen grundsätzlich geschützt.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Bereinigungs-Aktionen",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }

            item {
                ElevatedCard(
                    onClick = {
                        showConfirmDialog = "Alte Chats (> 30 Tage) löschen?"
                        confirmAction = {
                            val cutoff = System.currentTimeMillis() - (30L * 24 * 60 * 60 * 1000)
                            val all = sessionManager.getSessions()
                            var deletedCount = 0
                            for (session in all) {
                                if (session.folder == null && session.lastUpdated < cutoff) {
                                    AttachmentStore.deleteSessionAttachments(context, session.id)
                                    sessionManager.deleteSession(session.id)
                                    deletedCount++
                                }
                            }
                            sessions = sessionManager.getSessions()
                            attachmentSizeMb = try {
                                val attachmentsDir = File(context.filesDir, "attachments")
                                if (attachmentsDir.exists()) {
                                    val bytes = attachmentsDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                                    bytes.toDouble() / (1024 * 1024)
                                } else 0.0
                            } catch (_: Exception) { 0.0 }
                            Toast.makeText(context, "$deletedCount alte Chats gelöscht.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Alte Chats löschen (> 30 Tage)",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                            )
                            Text(
                                "Entfernt Chats, die älter als 30 Tage sind (schützt Favoriten & Ordner)",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            item {
                ElevatedCard(
                    onClick = {
                        showConfirmDialog = "Sehr alte Chats (> 90 Tage) löschen?"
                        confirmAction = {
                            val cutoff = System.currentTimeMillis() - (90L * 24 * 60 * 60 * 1000)
                            val all = sessionManager.getSessions()
                            var deletedCount = 0
                            for (session in all) {
                                if (session.folder == null && session.lastUpdated < cutoff) {
                                    AttachmentStore.deleteSessionAttachments(context, session.id)
                                    sessionManager.deleteSession(session.id)
                                    deletedCount++
                                }
                            }
                            sessions = sessionManager.getSessions()
                            attachmentSizeMb = try {
                                val attachmentsDir = File(context.filesDir, "attachments")
                                if (attachmentsDir.exists()) {
                                    val bytes = attachmentsDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                                    bytes.toDouble() / (1024 * 1024)
                                } else 0.0
                            } catch (_: Exception) { 0.0 }
                            Toast.makeText(context, "$deletedCount Chats (> 90 Tage) gelöscht.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Alte Chats löschen (> 90 Tage)",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                            )
                            Text(
                                "Entfernt Chats, die älter als 90 Tage sind (schützt Favoriten & Ordner)",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            item {
                ElevatedCard(
                    onClick = {
                        showConfirmDialog = "Alle ungesicherten Chats löschen?"
                        confirmAction = {
                            val all = sessionManager.getSessions()
                            var deletedCount = 0
                            for (session in all) {
                                if (session.folder == null) {
                                    AttachmentStore.deleteSessionAttachments(context, session.id)
                                    sessionManager.deleteSession(session.id)
                                    deletedCount++
                                }
                            }
                            sessions = sessionManager.getSessions()
                            attachmentSizeMb = try {
                                val attachmentsDir = File(context.filesDir, "attachments")
                                if (attachmentsDir.exists()) {
                                    val bytes = attachmentsDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                                    bytes.toDouble() / (1024 * 1024)
                                } else 0.0
                            } catch (_: Exception) { 0.0 }
                            Toast.makeText(context, "$deletedCount Chats gelöscht (Favoriten & Ordner behalten).", Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Alle Chats ohne Favoriten/Ordner löschen",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                            )
                            Text(
                                "Löscht alle normalen Chats und deren Anhänge (Favoriten und Ordner bleiben sicher erhalten)",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        if (showConfirmDialog != null) {
            AlertDialog(
                onDismissRequest = { showConfirmDialog = null },
                title = { Text("Bereinigung bestätigen") },
                text = { Text(showConfirmDialog ?: "") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirmAction?.invoke()
                            showConfirmDialog = null
                        }
                    ) {
                        Text("Löschen", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showConfirmDialog = null }) {
                        Text("Abbrechen")
                    }
                }
            )
        }
    }
}
