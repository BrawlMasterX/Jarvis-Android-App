package com.example.jarviz

import android.content.Intent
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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
                    onBack = { finish() }
                )
            }
        }
    }
}

/**
 * Das Einstellungsmenü mit globaler Suche über alle Einstellungs-Screens hinweg.
 *
 * Die Suche durchsucht Titel, Untertitel, Kategorie und zusätzliche Stichwörter
 * (z. B. "Barge-In", "Stufe 1", "Sprachdaten") aller Einträge. Beim Klick auf
 * ein Suchergebnis wird direkt die zuständige Ziel-Activity gestartet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }

    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val errorColor = MaterialTheme.colorScheme.error

    val allEntries = SettingsSearchIndex.allEntries(context, onSurfaceVariant, errorColor)
    val filteredEntries = allEntries.filter { entry ->
        searchQuery.isBlank() ||
            entry.title.contains(searchQuery, ignoreCase = true) ||
            entry.subtitle.contains(searchQuery, ignoreCase = true) ||
            entry.searchableText.contains(searchQuery, ignoreCase = true) ||
            entry.category.contains(searchQuery, ignoreCase = true)
    }

    // Einträge nach Kategorie gruppiert
    val groupedEntries = filteredEntries.groupBy { it.category }
    val sortedCategories = groupedEntries.keys.sorted()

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
            // --- Globale Einstellungs-Suche ---
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Einstellungen suchen") },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (searchQuery.isNotEmpty() && filteredEntries.isEmpty()) {
                item {
                    Text(
                        text = "Keine Einstellungen gefunden",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp)
                    )
                }
            } else {
                // Kategorien-Trenner nur anzeigen, wenn nicht gesucht wird
                // (bei Suche zeigen wir alle Treffer flach, damit der Kontext sichtbar bleibt)
                if (searchQuery.isBlank()) {
                    sortedCategories.forEach { category ->
                        val entries = groupedEntries[category] ?: emptyList()
                        item {
                            Text(
                                text = category,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp, top = 8.dp)
                            )
                        }
                        entries.forEach { entry ->
                            item {
                                SettingsNavigationEntry(
                                    icon = null,
                                    title = entry.title,
                                    subtitle = entry.subtitle,
                                    onClick = {
                                        val intent = Intent(context, entry.targetClass)
                                        context.startActivity(intent)
                                    },
                                    tint = entry.tint
                                )
                            }
                        }
                    }
                } else {
                    // Bei Suche: alle Treffer flach mit Kategorie als Untertitel-Zusatz
                    filteredEntries.forEach { entry ->
                        item {
                            ElevatedCard(
                                onClick = {
                                    val intent = Intent(context, entry.targetClass)
                                    context.startActivity(intent)
                                },
                                shape = RoundedCornerShape(24.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            entry.title,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                                        )
                                        Text(
                                            text = "${entry.subtitle}  ·  ${entry.category}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    }
                }
            }
        }
    }
}

/**
 * Einheitlicher, klickbarer Navigationseintrag im Einstellungsmenü:
 * Icon (optional) + Titel/Untertitel + Chevron nach rechts.
 * (internal, damit die Tool-Untermenü-Screens SecuritySettingsActivity und
 * TaskerSettingsActivity denselben Kartenstil verwenden.)
 */
@Composable
internal fun SettingsNavigationEntry(
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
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
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
            }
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
