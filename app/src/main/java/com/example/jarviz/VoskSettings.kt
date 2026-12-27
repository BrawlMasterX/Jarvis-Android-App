package com.example.jarviz

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.jarviz.audio.VoskLanguage
import com.example.jarviz.audio.VoskModelProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Inhalt der [VoskSettingsActivity] ("Audio-Transkription"): Verwaltet die
 * Vosk-Sprachmodelle (Download/Deinstallation) und wählt die Transkriptionssprache.
 *
 * Bewusst KEIN Auto-Download: Der Nutzer entscheidet, welche Modelle installiert sind.
 */
@Composable
fun VoskSettingsContent(context: Context) {
    val installedStates by VoskModelProvider.installed.collectAsState()
    val progressStates by VoskModelProvider.downloadProgress.collectAsState()
    val scope = rememberCoroutineScope()

    var activeLanguage by remember { mutableStateOf(AppSettings.getVoskLanguage(context)) }

    LaunchedEffect(Unit) {
        VoskModelProvider.refreshInstalled(context)
    }

    // Dateigrößen brauchen Datei-IO (walkTopDown) — das darf NICHT während der
    // Composition auf dem Main-Thread laufen. Werte daher in einer Coroutine laden
    // und im Composition-State cachen (neu bei jedem Wechsel der Installations-Zustände).
    var installedSizes by remember { mutableStateOf(emptyMap<VoskLanguage, Long>()) }

    LaunchedEffect(installedStates) {
        installedSizes = withContext(Dispatchers.IO) {
            VoskLanguage.entries.associateWith { VoskModelProvider.installedSizeBytes(context, it) }
        }
    }

    Column {
        ElevatedCard(shape = RoundedCornerShape(24.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Sprachmodelle für die Transkription hochgeladener Audio-Dateien. " +
                        "Laden Sie die gewünschte Sprache herunter und wählen Sie sie als aktiv.",
                    style = MaterialTheme.typography.bodySmall
                )

                VoskLanguage.entries.forEach { language ->
                    val installed = installedStates[language] == true
                    val progress = progressStates[language]
                    val isActive = activeLanguage == language && installed

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                language.label,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                            )
                            when {
                                progress != null && progress in 0..100 -> {
                                    Text(
                                        "Wird heruntergeladen: $progress %",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    LinearProgressIndicator(
                                        progress = { progress / 100f },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp)
                                    )
                                }
                                installed -> {
                                    val mb = (installedSizes[language] ?: 0L) / (1024.0 * 1024.0)
                                    Text(
                                        String.format(Locale.GERMANY, "Installiert (%.0f MB)", mb),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                else -> {
                                    Text(
                                        "Nicht heruntergeladen",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        when {
                            progress != null && progress in 0..100 -> {
                                // Nur Fortschritt, keine Aktion während des Downloads
                            }
                            installed -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(
                                        selected = isActive,
                                        onClick = {
                                            activeLanguage = language
                                            AppSettings.setVoskLanguage(context, language)
                                        }
                                    )
                                    Text(
                                        if (isActive) "aktiv" else "aktivieren",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    IconButton(onClick = {
                                        scope.launch {
                                            VoskModelProvider.deleteModel(context, language)
                                            if (activeLanguage == language) {
                                                // Auf eine noch installierte Sprache umschalten, falls vorhanden
                                                val fallback = VoskLanguage.entries.firstOrNull {
                                                    it != language && VoskModelProvider.isModelInstalled(context, it)
                                                }
                                                fallback?.let {
                                                    activeLanguage = it
                                                    AppSettings.setVoskLanguage(context, it)
                                                }
                                            }
                                        }
                                    }) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "${language.label} deinstallieren",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                            else -> {
                                Button(onClick = {
                                    scope.launch {
                                        try {
                                            VoskModelProvider.downloadModel(context, language)
                                        } catch (e: Exception) {
                                            Toast.makeText(
                                                context,
                                                e.message ?: "Download fehlgeschlagen",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    }
                                }) {
                                    Icon(
                                        Icons.Default.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Laden")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}