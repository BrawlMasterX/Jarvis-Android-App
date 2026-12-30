package com.example.jarviz

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.jarviz.audio.LiveSttLanguageCatalog
import com.example.jarviz.audio.LiveSttManager
import com.example.jarviz.ui.theme.JarvizTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Einstellungen für den Live-Redemodus ("Live"): Googles eingebaute
 * Spracherkennung — Erkennungssprache, Offline-Präferenz und ein Live-Test.
 * Angelehnt an den Aufbau von [TtsSettingsActivity] (Sprachausgabe).
 */
@AndroidEntryPoint
class LiveSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JarvizTheme {
                LiveSettingsScreen(onBack = { finish() })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveSettingsScreen(onBack: () -> Unit = {}) {
    val context = LocalContext.current
    var selectedTag by remember { mutableStateOf(AppSettings.getLiveSttLanguageTag(context)) }
    var preferOffline by remember { mutableStateOf(AppSettings.getLivePreferOffline(context)) }
    var bargeInEnabled by remember { mutableStateOf(AppSettings.getBargeInEnabled(context)) }
    var searchQuery by remember { mutableStateOf("") }
    // Ab API 33: welche Sprachen das System OFFLINE erkennen kann (heruntergeladene Sprachpakete).
    var offlineTags by remember { mutableStateOf(setOf<String>()) }

    // Verfügbarkeit der On-Device-Sprachen live ermitteln (ab API 33):
    // welche Sprachen das System offlinerecognen kann (heruntergeladene Sprachpakete).
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            queryOnDeviceRecognitionLanguages(context) { tags ->
                offlineTags = tags
            }
        }
    }

    // Nur HERUNTERGELADENE Sprachen zeigen (ab API 33 zuverlässig ermittelbar):
    // Systemstandard immer + alle Sprachen, deren Erkennungspaket geladen ist.
    // Unter API 33 gibt es keine öffentliche API zur Ermittlung → komplette Liste als Fallback.
    val catalogLanguages = remember { LiveSttLanguageCatalog.entries().filter { it.tag.isNotBlank() } }
    val effectiveLanguages = remember(offlineTags) {
        if (offlineTags.isNotEmpty()) {
            catalogLanguages.filter { LiveSttLanguageCatalog.isDownloaded(it.tag, offlineTags) }
        } else {
            catalogLanguages
        }
    }
    val filteredLanguages = remember(effectiveLanguages, searchQuery) {
        if (searchQuery.isBlank()) {
            effectiveLanguages
        } else {
            effectiveLanguages.filter {
                it.label.contains(searchQuery, ignoreCase = true) ||
                    it.tag.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Live (Spracherkennung)",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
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
                    text = "Sprache der Live-Erkennung",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Sprachen durchsuchen (z.B. Englisch, de-DE)...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true
                )
            }

            item {
                ElevatedCard(shape = RoundedCornerShape(24.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Hier erscheinen nur Sprachen, deren Spracherkennungspaket auf diesem Gerät " +
                                "heruntergeladen ist — die Live-Erkennung läuft damit offline. " +
                                "Fehlt eine Sprache, lade sie über den Button darunter herunter.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        if (filteredLanguages.isEmpty()) {
                            Text(
                                "Keine passende heruntergeladene Sprache gefunden",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 16.dp)
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 320.dp)
                            ) {
                                item {
                                    LanguageRow(
                                        label = LiveSttLanguageCatalog.systemEntry().label,
                                        subtitle = "Nutzt die Systemspracheinstellung",
                                        isSelected = selectedTag.isBlank(),
                                        onSelect = {
                                            selectedTag = ""
                                            AppSettings.setLiveSttLanguageTag(context, "")
                                        }
                                    )
                                }
                                items(filteredLanguages) { language ->
                                    LanguageRow(
                                        label = language.label,
                                        subtitle = language.tag,
                                        isSelected = selectedTag == language.tag,
                                        onSelect = {
                                            selectedTag = language.tag
                                            AppSettings.setLiveSttLanguageTag(context, language.tag)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { openVoiceInputSettings(context) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Mehr Sprachen herunterladen")
                }
            }

            item {
                Text(
                    text = "Offline-Erkennung",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                )
            }

            item {
                ElevatedCard(shape = RoundedCornerShape(24.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "On-Device-Erkennung bevorzugen",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                            )
                            Text(
                                "Nutzt die lokale Spracherkennung des Systems, sobald verfügbar — schneller und privater. " +
                                    "Nicht alle Sprachen stehen offline zur Verfügung.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = preferOffline,
                            onCheckedChange = {
                                preferOffline = it
                                AppSettings.setLivePreferOffline(context, it)
                            }
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Unterbrechen (Barge-In)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                )
            }

            item {
                ElevatedCard(shape = RoundedCornerShape(24.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Durch Sprechen unterbrechen",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                            )
                            Text(
                                "Jedes gesprochene Wort stoppt die KI-Antwort sofort — die unterbrochene " +
                                    "Antwort wird im Verlauf markiert. Aus: Das Mikrofon pausiert, " +
                                    "während Jarviz spricht.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = bargeInEnabled,
                            onCheckedChange = {
                                bargeInEnabled = it
                                AppSettings.setBargeInEnabled(context, it)
                            }
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Testen",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                )
            }

            item {
                LiveTestCard()
            }
        }
    }
}

/**
 * Interaktiver Test: lauscht einen Satz in der gewählten Sprache und zeigt,
 * was Googlebuilt-in davon verstanden hat.
 */
@Composable
private fun LiveTestCard() {
    val context = LocalContext.current
    var isTesting by remember { mutableStateOf(false) }
    var heardText by remember { mutableStateOf("") }
    var heardPartial by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val sttManager = remember { LiveSttManager(context.applicationContext) }
    val isListening by sttManager.isListening.collectAsState()
    val partialText by sttManager.partialText.collectAsState()
    val error by sttManager.error.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            sttManager.start()
        } else {
            Toast.makeText(context, "Ohne Mikrofon-Berechtigung keine Spracherkennung.", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(error) {
        errorMessage = error
    }
    LaunchedEffect(partialText) {
        heardPartial = partialText
    }
    // Im Test-Modus: nur EIN Satz — nach dem ersten finalen Ergebnis stoppen.
    LaunchedEffect(isTesting) {
        if (isTesting) {
            sttManager.onFinalResult = { final ->
                heardText = final
                sttManager.stop()
                isTesting = false
            }
        } else {
            sttManager.onFinalResult = null
        }
    }

    DisposableEffectDispose(sttManager)

    ElevatedCard(shape = RoundedCornerShape(24.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Button(
                onClick = {
                    if (isTesting) {
                        sttManager.stop()
                        isTesting = false
                    } else {
                        heardText = ""
                        heardPartial = ""
                        errorMessage = null
                        isTesting = true
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    if (isTesting) Icons.Default.MicOff else Icons.Default.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isTesting) "Test stoppen" else "Spracherkennung testen")
            }

            if (isListening) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (heardPartial.isNotBlank()) "„$heardPartial“" else "Höre zu…",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (heardText.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Verstanden: „$heardText“",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            errorMessage?.let {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

/** Ruft sttManager.destroy() beim Verlassen der Composition auf. */
@Composable
private fun DisposableEffectDispose(sttManager: LiveSttManager) {
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { sttManager.destroy() }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun LiveSettingsScreenPreview() {
    JarvizTheme {
        LiveSettingsScreen()
    }
}

/**
 * Fragt ab Android 13 (API 33) das System an, welche Sprachen für die On-Device-
 * Spracherkennung verfügbar (= offline „heruntergeladen“) sind. Der Recognizer
 * wird nach dem Ergebnis wieder zerstört.
 */
@androidx.annotation.RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun queryOnDeviceRecognitionLanguages(context: Context, onResult: (Set<String>) -> Unit) {
    val recognizer = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull() ?: return
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    }
    val callback = object : RecognitionSupportCallback {
        override fun onSupportResult(support: RecognitionSupport) {
            // Platform-Typ abs wehrguarded: zu jeder Zeit kann null/leer sein.
            val tags = runCatching { support.supportedOnDeviceLanguages.toSet() }.getOrDefault(emptySet())
            onResult(tags)
            runCatching { recognizer.destroy() }
        }

        override fun onError(error: Int) {
            // Verfügbarkeit bleibt unbekannt — keine Badges.
            runCatching { recognizer.destroy() }
        }
    }
    runCatching {
        recognizer.checkRecognitionSupport(intent, context.mainExecutor, callback)
    }
}

/**
 * Öffnet die Google-Spracheingabe-Systemeinstellungen, in denen weitere
 * Spracherkennungs-Sprachen heruntergeladen werden können.
 */
private fun openVoiceInputSettings(context: Context) {
    val intent = Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
    if (intent.resolveActivity(context.packageManager) == null) {
        // Fallback: allgemeine System-Einstellungen
        runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
        return
    }
    runCatching { context.startActivity(intent) }
}

/** Eine Zeile der Sprachliste (Radio + Name + Untertitel), auch für den Systemstandard-Eintrag. */
@Composable
private fun LanguageRow(
    label: String,
    subtitle: String,
    isSelected: Boolean,
    onSelect: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (isSelected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        RadioButton(selected = isSelected, onClick = null)
    }
}