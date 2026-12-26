package com.example.jarvis.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.jarvis.tools.ThinkModeState

/**
 * Kleine Feld-Chips im Verlauf, die zeigen, DASS das Modell bei dieser einen
 * Nachricht seinen State gewechselt hat (z.B. <think:active>) — angeordnet wie
 * die Tool-Cards, direkt vor dem Denkblock/der Antwort.
 *
 * Der eigentliche State gilt nur pro Nachricht: [ThinkModeState] wird bei jeder
 * neuen Nutzernachricht auf "normal:mode" zurückgesetzt. Diese Chips sind damit
 * das einzige Sichtbare eines Wechsels — kein dauerhaftes Banner mehr.
 */
@Composable
fun ThinkStateChips(
    stateChanges: List<String>,
    modifier: Modifier = Modifier
) {
    if (stateChanges.isEmpty()) return

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        stateChanges.forEach { tag ->
            StateChangeChip(tag = tag)
        }
    }
}

@Composable
private fun StateChangeChip(tag: String) {
    val activatesThinking = ThinkModeState.specFor(tag)?.activatesThinking == true

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (activatesThinking) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (activatesThinking) Icons.Default.Psychology else Icons.AutoMirrored.Filled.Comment,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = if (activatesThinking) {
                    MaterialTheme.colorScheme.onTertiaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Text(
                text = if (activatesThinking) "Denkmodus aktiviert" else "Normalmodus",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "<$tag>",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}