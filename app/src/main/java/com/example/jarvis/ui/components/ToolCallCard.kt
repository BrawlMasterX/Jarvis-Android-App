package com.example.jarvis.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import com.example.jarvis.domain.toolcall.ToolCallRecord
import org.json.JSONObject

/**
 * Mapping Tool-Tag -> lesbaren deutschen Namen für den dezenten Hinweis
 * in der AI-Nachricht (z.B. "web:search" -> "Websuche").
 */
private val TOOL_DISPLAY_NAMES = mapOf(
    "web:search" to "Websuche",
    "get:time" to "Uhrzeit-Abfrage",
    "math:solve" to "Rechnung",
    "open:url" to "Webseite laden",
    "fetch:attachment" to "Anhang lesen",
    "unit:convert" to "Einheiten-Umrechnung",
    "calendar:add" to "Kalendereintrag-Erstellung",
    "set:title" to "Titelsetzung"
)

/** Macht aus einem rohen Tool-Tag (z.B. "web:search") einen lesbaren Namen. */
private fun friendlyToolName(tag: String): String {
    TOOL_DISPLAY_NAMES[tag]?.let { return it }
    // Fallback: "domain:action" -> "Action" Leslich, Kolon entfernt
    val last = tag.substringAfterLast(':')
    return last.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        .ifBlank { tag }
}

/**
 * Dezenter, lesbare Hinweisansicht für die Tool-Calls einer AI-Message:
 * eine kursige Zeile pro Call, z.B.
 *   Werkzeug Websuche, query: Gebrannte Mandeln
 * ohne rohe Tags, JSON-Strukturen oder detaillierte Parameter.
 */
@Composable
fun ToolCallsHint(
    toolCalls: List<ToolCallRecord>,
    modifier: Modifier = Modifier
) {
    if (toolCalls.isEmpty()) return

    Column(
        modifier = modifier.padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        toolCalls.forEach { record ->
            Text(
                text = buildToolHintAnnotatedString(record),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Baut "Werkzeug <Name>, <key>: <wert>" — kursiv, mit hervorgehobenen
 * Namen/Werten. Zeigt maximal 2Args an, Werte sind gekürzt.
 */
@Composable
private fun buildToolHintAnnotatedString(record: ToolCallRecord): AnnotatedString {
    val highlight = MaterialTheme.colorScheme.primary
    val highlightBg = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)

    //Args-Keys/Values dekodieren (best effort, nie werfen)
    val argEntries: List<Pair<String, String>> = remember(record.args) {
        runCatching {
            val json = JSONObject(record.args)
            json.keys().asSequence().take(2).map { key ->
                key to json.opt(key)?.toString()?.take(60).orEmpty()
            }.toList()
        }.getOrDefault(emptyList())
    }

    return buildAnnotatedString {
        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
            append("Werkzeug ")
        }
        withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = highlight)) {
            append(friendlyToolName(record.tag))
        }
        argEntries.forEach { (key, value) ->
            withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                append(", $key: ")
            }
            withStyle(SpanStyle(color = highlight, background = highlightBg)) {
                append(value)
            }
        }
    }
}