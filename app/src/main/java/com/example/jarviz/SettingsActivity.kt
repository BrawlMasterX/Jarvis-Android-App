package com.example.jarviz

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.jarviz.ui.theme.JarvizTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JarvizTheme {
                SettingsScreen(
                    onBack = { finish() },
                    onModelsClick = {
                        startActivity(Intent(this, ModelLibraryActivity::class.java))
                    },
                    onTitleSettingsClick = {
                        startActivity(Intent(this, TitleSettingsActivity::class.java))
                    },
                    onVoskModelsClick = {
                        startActivity(Intent(this, VoskSettingsActivity::class.java))
                    },
                    onTtsSettingsClick = {
                        startActivity(Intent(this, TtsSettingsActivity::class.java))
                    },
                    onLiveSettingsClick = {
                        startActivity(Intent(this, LiveSettingsActivity::class.java))
                    },
                    onToolSettingsClick = {
                        startActivity(Intent(this, ToolSettingsActivity::class.java))
                    },
                    onCleanupClick = {
                        startActivity(Intent(this, ChatCleanupActivity::class.java))
                    }
                )
            }
        }
    }
}

/**
 * Das Einstellungsmenü: besteht ausschließlich aus Navigationseinträgen,
 * die jeweils in die passende Ziel-Activity navigieren.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit = {},
    onModelsClick: () -> Unit = {},
    onTitleSettingsClick: () -> Unit = {},
    onVoskModelsClick: () -> Unit = {},
    onTtsSettingsClick: () -> Unit = {},
    onLiveSettingsClick: () -> Unit = {},
    onToolSettingsClick: () -> Unit = {},
    onCleanupClick: () -> Unit = {}
) {
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        "Einstellungen",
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
                    text = "Allgemein",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                )
            }

            item {
                SettingsNavigationEntry(
                    icon = Icons.Default.Memory,
                    title = "Modelle",
                    subtitle = "Verwalten Sie Ihre geladenen KI-Modelle",
                    onClick = onModelsClick
                )
            }

            item {
                SettingsNavigationEntry(
                    icon = Icons.Default.AutoAwesome,
                    title = "Chat-Titel & Automatisierung",
                    subtitle = "Modus für KI-Titelgenerierung verwalten",
                    onClick = onTitleSettingsClick
                )
            }

            item {
                SettingsNavigationEntry(
                    icon = Icons.Default.GraphicEq,
                    title = "Audio-Transkription (Vosk)",
                    subtitle = "Sprachmodelle für die Offline-Spracherkennung verwalten",
                    onClick = onVoskModelsClick
                )
            }

            item {
                SettingsNavigationEntry(
                    icon = Icons.Default.VolumeUp,
                    title = "Text-to-Speech (Sprachausgabe)",
                    subtitle = "System-TTS, Sprachen und Offline-Backup verwalten",
                    onClick = onTtsSettingsClick
                )
            }

            item {
                SettingsNavigationEntry(
                    icon = Icons.Default.Mic,
                    title = "Live (Redemodus)",
                    subtitle = "Spracherkennung für den Live-Sprachdialog: Sprache, Offline-Modus & Test",
                    onClick = onLiveSettingsClick
                )
            }

            item {
                SettingsNavigationEntry(
                    icon = Icons.Default.Security,
                    title = "Tools",
                    subtitle = "Sicherheit & Tasker-Tools verwalten",
                    onClick = onToolSettingsClick
                )
            }

            item {
                SettingsNavigationEntry(
                    icon = Icons.Default.CleaningServices,
                    title = "Chat-Speicher & Bereinigung",
                    subtitle = "Alte Chats bereinigen, Speicher verwalten",
                    tint = MaterialTheme.colorScheme.error,
                    onClick = onCleanupClick
                )
            }
        }
    }
}

/**
 * Einheitlicher, klickbarer Navigationseintrag im Einstellungsmenü:
 * Icon + Titel/Untertitel + Chevron nach rechts.
 * (internal, damit die Tool-Untermenü-Screens SecuritySettingsActivity und
 * TaskerSettingsActivity denselben Kartenstil verwenden.)
 */
@Composable
internal fun SettingsNavigationEntry(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    ElevatedCard(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun SettingsScreenPreview() {
    JarvizTheme {
        SettingsScreen()
    }
}