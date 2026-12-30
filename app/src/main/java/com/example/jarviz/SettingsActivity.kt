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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.jarviz.ui.theme.JarvizTheme
import dagger.hilt.android.AndroidEntryPoint

// Icon-Mapping für die Einträge basierend auf dem ursprünglichen SettingsActivity-Design.
private val ENTRY_ICONS = mapOf(
    "Modelle" to Icons.Default.Memory,
    "Chat-Titel & Automatisierung" to Icons.Default.AutoAwesome,
    "Audio-Transkription (Vosk)" to Icons.Default.GraphicEq,
    "Text-to-Speech (Sprachausgabe)" to Icons.Default.VolumeUp,
    "Live (Redemodus)" to Icons.Default.Mic,
    "Tools" to Icons.Default.Security,
    "Chat-Speicher & Bereinigung" to Icons.Default.CleaningServices
)

// Die "großen Einstellungen", die immer angezeigt werden (unabhängig von Suche).
// Entspricht den ursprünglichen 7 Navigationseinträgen vor der Suche-Änderung.
private val GROSS_EINSTELLUNGEN = listOf(
    "Modelle",
    "Chat-Titel & Automatisierung",
    "Audio-Transkription (Vosk)",
    "Text-to-Speech (Sprachausgabe)",
    "Live (Redemodus)",
    "Tools",
    "Chat-Speicher & Bereinigung"
)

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
 * Ohne Suchbegriff werden nur die 7 "großen Einstellungen" angezeigt (Icons mit Titel/Untertitel),
 * gruppiert nach Kategorie. Alle sekundäre Unter-Einträge (wie Sicherheit-Stufen, Tasker-Tools etc.)
 * werden ausgeblendet.
 *
 * Bei Eingabe einer Suchkriterium werden nur die 7 großen Einstellungen durchsucht
 * (Titel, Untertitel, Kategorie). Übereinstimmende Einträge werden als klickbare Cards
 * mit Icon und Pfeil angezeigt. Sub-entries werden bei Suche nicht angezeigt.
 *
 * Beim leeren Suchfeld: Alle 7 großen Einstellungen werden kategorisiert angezeigt.
 * Bei Suche: Nur passende große Einstellungen werden als Cards mit Icon und Pfeil angezeigt.
 *
 * Klick auf einen Eintrag startet die jeweilige Ziel-Activity.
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

    // Bestimme die "großen Einstellungen" basierend auf Titel
    val grossEinstellungen = allEntries.filter { entry ->
        GROSS_EINSTELLUNGEN.any { it == entry.title }
    }

    // Bei Suche: alle Einträge, die Titel, Untertitel oder Suchtext treffen
    val searchHits = allEntries.filter { entry ->
        entry.title.contains(searchQuery, ignoreCase = true) ||
                entry.subtitle.contains(searchQuery, ignoreCase = true) ||
                entry.searchableText.contains(searchQuery, ignoreCase = true) ||
                entry.category.contains(searchQuery, ignoreCase = true)
    }

    // Wenn gesucht wird: durchsuche ALLE Einträge (einschließlich Unter-Einträge wie
    // "Barge-In" unter Live-Redemodus). Zeige alle Treffer.
    // Ohne Suche: zeige nur die 7 großen Einstellungen.
    val displayedEntries = if (searchQuery.isNotEmpty()) {
        // Durchsuche ALLE Einträge
        allEntries.filter { entry ->
            entry.title.contains(searchQuery, ignoreCase = true) ||
                    entry.subtitle.contains(searchQuery, ignoreCase = true) ||
                    entry.searchableText.contains(searchQuery, ignoreCase = true) ||
                    entry.category.contains(searchQuery, ignoreCase = true)
        }
    } else grossEinstellungen

    // Hilfsfunktion, um das Icon zu einem Eintrag zu erhalten
    fun getIconForEntry(title: String): androidx.compose.ui.graphics.vector.ImageVector? {
        return ENTRY_ICONS[title] ?: null
    }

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

            if (searchQuery.isNotEmpty() && displayedEntries.isEmpty()) {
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
                // Zeige Kategorien nur an, wenn nicht gesucht wird
                // (bei Suche zeigen wir alle Treffer flach, damit der Kontext sichtbar bleibt)
                if (searchQuery.isBlank()) {
                    // Gruppiere nur die großen Einstellungen nach Kategorie
                    val groupedGross = displayedEntries.groupBy { it.category }
                    val sortedCategories = groupedGross.keys.sorted()

                    sortedCategories.forEach { category ->
                        val entries = groupedGross[category] ?: emptyList()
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
                                    icon = getIconForEntry(entry.title),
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
                    // Bei Suche: zeige nur die großen Einstellungen als Cards mit Icon
                    // (sub-entries werden bei Suche ausgeblendet)
                    displayedEntries.forEach { entry ->
                        item {
                            SettingsNavigationEntry(
                                icon = getIconForEntry(entry.title),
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
