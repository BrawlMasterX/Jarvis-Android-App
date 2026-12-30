package com.example.jarviz

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.jarviz.domain.toolcall.ToolCallRecord
import com.example.jarviz.domain.toolcall.ToolCallStatus
import com.example.jarviz.ui.theme.JarvizTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Live-Redemodus (ChatGPT/Gemini-Style): Vollbild-Sprachdialog mit der KI.
 *
 * Eingabe: Googles eingebaute Spracherkennung (Sprache einstellbar unter
 * Einstellungen → "Live"), output: die bestehende TTS-Ausgabe ("KI-Assistent"-Audio).
 * Die KI spricht jeden Satz, sobald er vollständig gestreamt wurde — während sie
 * weiter schreibt.
 */
@AndroidEntryPoint
class VoiceModeActivity : ComponentActivity() {

    companion object {
        /** Optionale Session-ID: vorhandene Chat-Session per Stimme fortsetzen. */
        const val EXTRA_CONTINUE_SESSION_ID = "extra_continue_session_id"
    }

    private val viewModel: LiveVoiceViewModel by viewModels()

    private var continueSessionId: String? = null

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startLiveSession(continueSessionId)
            continueSessionId = null
        } else {
            Toast.makeText(this, "Ohne Mikrofon-Berechtigung ist der Redemodus nicht möglich.", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        continueSessionId = intent.getStringExtra(EXTRA_CONTINUE_SESSION_ID)

        // Zurück-Geste/Taste beendet genauso wie der Close-Button: Landung im Chat.
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                closeAndOpenChat()
            }
        })

        setContent {
            JarvizTheme {
                LiveVoiceScreen(
                    viewModel = viewModel,
                    onMicPermissionRequest = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    onClose = { closeAndOpenChat() }
                )
            }
        }
    }

    /** Beendet den Redemodus und öffnet den (Live-)Chat in der MainActivity. */
    private fun closeAndOpenChat() {
        viewModel.liveSessionId?.let { sessionId ->
            startActivity(Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_SESSION_ID, sessionId)
            })
        }
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        viewModel.endLiveSession()
    }
}

@Composable
private fun LiveVoiceScreen(
    viewModel: LiveVoiceViewModel,
    onMicPermissionRequest: () -> Unit,
    onClose: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    // Berechtigung abwarten und Session öffnen.
    LaunchedEffect(uiState.phase) {
        if (uiState.phase == LiveVoicePhase.IDLE) {
            onMicPermissionRequest()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Kopfzeile: Schließen + Live-Chat-Titel + Barge-In-Schalter
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(44.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Redemodus beenden")
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                ) {
                    Text(
                        text = uiState.sessionTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    uiState.modelName?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Toggle-Button für Barge-In (Unterbrechen) direkt im Live-UI
                Surface(
                    onClick = { viewModel.toggleBargeIn() },
                    shape = RoundedCornerShape(20.dp),
                    color = if (uiState.bargeInEnabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (uiState.bargeInEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (uiState.bargeInEnabled) Icons.Default.Mic else Icons.Default.MicOff,
                            contentDescription = "Barge-In Schalter",
                            modifier = Modifier.size(16.dp),
                            tint = if (uiState.bargeInEnabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (uiState.bargeInEnabled) "Unterbrechen AN" else "AUS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (uiState.bargeInEnabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Der Orb: pulsiert anders je nach Phase
            LiveOrb(phase = uiState.phase, onCoreTap = { viewModel.onOrbTapped() })

            Spacer(modifier = Modifier.height(24.dp))

            StatusCaption(uiState)

            // Tool-Calls: werden NUR angezeigt, nie vorgelesen.
            if (uiState.toolCalls.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                ToolCallsRow(uiState.toolCalls)
            }

            Spacer(modifier = Modifier.weight(1f))

            // Untercaption: Gesagtes + KI-Antwort (scrollbar, falls lang)
            ConversationCaptions(uiState)

            Spacer(modifier = Modifier.height(16.dp))

            LiveHint(uiState.phase, uiState.bargeInEnabled)
        }
    }
}

@Composable
private fun LiveOrb(phase: LiveVoicePhase, onCoreTap: () -> Unit) {
    val infiniteTransition = rememberInfiniteTransition(label = "orb")

    // Puls-Geschwindigkeit hängt von der Phase ab: schnell beim Zuhören,
    // ruhig beim Denken, wellenartig beim Sprechen.
    val pulseDuration = when (phase) {
        LiveVoicePhase.LISTENING -> 1100
        LiveVoicePhase.THINKING -> 2200
        LiveVoicePhase.SPEAKING -> 700
        else -> 2600
    }
    val pulseColor = when (phase) {
        LiveVoicePhase.SPEAKING -> MaterialTheme.colorScheme.tertiary
        LiveVoicePhase.ERROR -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }

    val coreScale by infiniteTransition.animateFloat(
        initialValue = 0.9f, targetValue = 1.1f,
        animationSpec = infiniteRepeatable(tween(pulseDuration), RepeatMode.Reverse),
        label = "core"
    )
    val ringScale by infiniteTransition.animateFloat(
        initialValue = 1f, targetValue = 1.5f,
        animationSpec = infiniteRepeatable(tween(pulseDuration * 2), RepeatMode.Reverse),
        label = "ring"
    )
    val outerRotation by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Restart),
        label = "rotation"
    )

    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(220.dp)) {
        Box(
            modifier = Modifier
                .size(220.dp)
                .scale(outerRotation)
                .border(
                    width = 2.dp,
                    brush = Brush.sweepGradient(
                        listOf(pulseColor.copy(alpha = 0.6f), Color.Transparent, pulseColor.copy(alpha = 0.6f))
                    ),
                    shape = CircleShape
                )
        )
        Box(
            modifier = Modifier
                .size((150.dp * ringScale).let { androidx.compose.ui.unit.Dp(it.value) })
                .background(pulseColor.copy(alpha = 0.12f), CircleShape)
        )
        Box(
            modifier = Modifier
                .size((110.dp * coreScale).let { androidx.compose.ui.unit.Dp(it.value) })
                .clickable(onClick = onCoreTap)
                .background(pulseColor.copy(alpha = 0.35f), CircleShape)
                .border(1.dp, pulseColor.copy(alpha = 0.7f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (phase == LiveVoicePhase.ERROR) Icons.Default.MicOff else Icons.Default.Mic,
                contentDescription = "Jarviz unterbrechen / Barge-In umschalten",
                tint = pulseColor,
                modifier = Modifier.size(44.dp)
            )
        }
    }
}

@Composable
private fun StatusCaption(uiState: LiveVoiceUiState) {
    val text = when (uiState.phase) {
        LiveVoicePhase.IDLE -> "Bereit…"
        LiveVoicePhase.LISTENING -> "Ich höre zu…"
        LiveVoicePhase.THINKING -> "Jarviz denkt…"
        LiveVoicePhase.SPEAKING -> "Jarviz spricht…"
        LiveVoicePhase.ERROR -> uiState.errorMessage ?: "Eingabe fehlgeschlagen"
    }
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center
    )
    if (uiState.userPartial.isNotBlank() && uiState.phase == LiveVoicePhase.LISTENING) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "„${uiState.userPartial}“",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ConversationCaptions(uiState: LiveVoiceUiState) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        uiState.lastUserText?.let {
            Text(
                text = "Du: $it",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        if (uiState.aiStreamText.isNotBlank()) {
            Text(
                text = "Jarviz: ${uiState.aiStreamText}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
    }
}

/** Horizontal scrollbare Reihe aktiver Tool-Calls (nur Anzeige, nie vorgelesen). */
@Composable
private fun ToolCallsRow(toolCalls: List<ToolCallRecord>) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(toolCalls.takeLast(8)) { record ->
            ToolCallChip(record)
        }
    }
}

/** Einzelner Tool-Call-Chip: Symbol + Tag + Status, eingefärbt nach Status. */
@Composable
private fun ToolCallChip(record: ToolCallRecord) {
    val statusColor = when (record.status) {
        ToolCallStatus.RUNNING -> MaterialTheme.colorScheme.primary
        ToolCallStatus.SUCCESS -> MaterialTheme.colorScheme.secondary
        ToolCallStatus.ERROR -> MaterialTheme.colorScheme.error
        ToolCallStatus.SKIPPED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusText = when (record.status) {
        ToolCallStatus.RUNNING -> "läuft…"
        ToolCallStatus.SUCCESS -> "✓"
        ToolCallStatus.ERROR -> "Fehler"
        ToolCallStatus.SKIPPED -> "übersprungen"
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Build,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = statusColor
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                record.tag,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                statusText,
                style = MaterialTheme.typography.bodySmall,
                color = statusColor
            )
        }
    }
}

@Composable
private fun LiveHint(phase: LiveVoicePhase, bargeIn: Boolean) {
    val hint = when (phase) {
        LiveVoicePhase.LISTENING ->
            if (bargeIn) "Sprich los — jedes gesprochene Wort unterbricht Jarviz." else "Sprich los — Jarviz antwortet satzweise mit der Stimme."
        LiveVoicePhase.THINKING, LiveVoicePhase.SPEAKING ->
            if (bargeIn) "Du kannst jederzeit unterbrechen — dein Wort stoppt Jarviz sofort."
            else "Mikrofon pausiert, damit Jarviz dich verstehen kann."
        else -> ""
    }
    if (hint.isNotEmpty()) {
        Text(
            text = hint,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}