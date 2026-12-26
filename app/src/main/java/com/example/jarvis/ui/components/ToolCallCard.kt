package com.example.jarvis.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.jarvis.domain.toolcall.ToolCallRecord
import com.example.jarvis.domain.toolcall.ToolCallStatus

/**
 * Liste einklappbarer Karten für alle Tool-Calls einer AI-Message.
 * Wird über der AI-Bubble gerendert, damit Tool-Nutzung in der History sichtbar ist.
 */
@Composable
fun ToolCallCard(
    toolCalls: List<ToolCallRecord>,
    modifier: Modifier = Modifier
) {
    if (toolCalls.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        toolCalls.forEach { record ->
            ToolCallRow(record = record)
        }
    }
}

@Composable
private fun ToolCallRow(record: ToolCallRecord) {
    var expanded by remember(record.id) { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusIndicator(status = record.status)

                Icon(
                    Icons.Default.Build,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = record.tag,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false)
                )

                record.durationMillis?.let { duration ->
                    Text(
                        text = formatDuration(duration),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Einklappen" else "Ausklappen",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DetailBlock(label = "Argumente", content = record.args)
                    record.result?.let { result ->
                        DetailBlock(
                            label = if (record.status == ToolCallStatus.SUCCESS) "Ergebnis" else "Fehler",
                            content = result
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusIndicator(status: ToolCallStatus) {
    when (status) {
        ToolCallStatus.RUNNING -> CircularProgressIndicator(
            modifier = Modifier.size(14.dp),
            strokeWidth = 2.dp
        )
        ToolCallStatus.SUCCESS -> Icon(
            imageVector = Icons.Default.Check,
            contentDescription = "Erfolgreich",
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.tertiary
        )
        ToolCallStatus.ERROR -> Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "Fehler",
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.error
        )
        ToolCallStatus.SKIPPED -> Icon(
            imageVector = Icons.Default.Remove,
            contentDescription = "Übersprungen",
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Erkennt HTTP(S)-URLs im Text und macht sie klickbar (öffnet den Browser).
 */
private val URL_REGEX = Regex("""https?://[^\s)\]}",']+""")

private fun linkifyUrls(content: String, linkColor: androidx.compose.ui.graphics.Color): AnnotatedString {
    return buildAnnotatedString {
        var last = 0
        URL_REGEX.findAll(content).forEach { match ->
            append(content.substring(last, match.range.first))
            pushStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
            pushStringAnnotation(tag = "URL", annotation = match.value)
            append(match.value)
            pop() // Annotation
            pop() // Style
            last = match.range.last + 1
        }
        append(content.substring(last))
    }
}

@Composable
private fun DetailBlock(label: String, content: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (content.contains("http://") || content.contains("https://")) {
            // Klickbare Quellen-Links (z. B. Web-Suchergebnisse) direkt im Chat
            LinkifiedText(content = content)
        } else {
            Text(
                text = content,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 12.sp,
                maxLines = 6,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LinkifiedText(content: String) {
    val uriHandler = LocalUriHandler.current
    val linkColor = MaterialTheme.colorScheme.primary
    val annotated = remember(content, linkColor) { linkifyUrls(content, linkColor) }
    val layoutResult = remember { mutableStateOf<TextLayoutResult?>(null) }

    BasicText(
        text = annotated,
        style = MaterialTheme.typography.bodySmall.copy(
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp
        ),
        onTextLayout = { layoutResult.value = it },
        modifier = Modifier.pointerInput(content) {
            detectTapGestures { position ->
                val charOffset = layoutResult.value?.getOffsetForPosition(position) ?: return@detectTapGestures
                annotated.getStringAnnotations("URL", charOffset, charOffset)
                    .firstOrNull()
                    ?.let { annotation ->
                        runCatching { uriHandler.openUri(annotation.item) }
                    }
            }
        }
    )
}

private fun formatDuration(millis: Long): String {
    return if (millis < 1000) {
        "$millis ms"
    } else {
        "%.1f s".format(millis / 1000.0)
    }
}