package com.example.jarviz.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.jarviz.domain.toolcall.ToolCallRecord
import com.example.jarviz.domain.toolcall.ToolCallStatus
import org.json.JSONArray
import org.json.JSONObject

/**
 * Liste einklappbarer Karten für alle Tool-Calls einer AI-Message.
 * Unterstützt ChatGPT-artige Quell-Chips und Internet-Bildanzeige bei Websuche.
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
    var showSourcesDialog by remember(record.id) { mutableStateOf(false) }

    val webMeta = remember(record.result) { parseWebMeta(record.result) }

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

            // ChatGPT-artige Quell-Chips direkt in der Zeile, wenn es eine Websuche ist
            if (webMeta.sources.isNotEmpty() && record.status == ToolCallStatus.SUCCESS) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    webMeta.sources.forEach { source ->
                        SourceChip(
                            title = source.domain.ifBlank { source.title },
                            onClick = { showSourcesDialog = true }
                        )
                    }
                    if (webMeta.sources.size > 1) {
                        TextButton(
                            onClick = { showSourcesDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Alle ${webMeta.sources.size} Quellen", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // Internet-Bilder direkt anzeigen (NUR bei ImageSearch, NIEMALS bei WebSearch)
            if (record.tag != "web:search" && record.tag != "web_search" && webMeta.images.isNotEmpty() && record.status == ToolCallStatus.SUCCESS) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        webMeta.images.forEach { imgUrl ->
                            AsyncImage(
                                model = imgUrl,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(120.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DetailBlock(label = "Argumente", content = record.args)

                    record.result?.let { result ->
                        val cleanResultText = stripWebMeta(result)
                        DetailBlock(
                            label = if (record.status == ToolCallStatus.SUCCESS) "Ergebnis" else "Fehler",
                            content = cleanResultText
                        )
                    }
                }
            }
        }
    }

    // Klickbarer Quellen-Dialog (Popup-Liste aller Websites mit klickbaren Links)
    if (showSourcesDialog) {
        SourcesDialog(
            sources = webMeta.sources,
            onDismiss = { showSourcesDialog = false }
        )
    }
}

data class WebSource(val title: String, val url: String, val domain: String)
data class WebMetaParsed(val sources: List<WebSource>, val images: List<String>)

private fun parseWebMeta(result: String?): WebMetaParsed {
    if (result == null) return WebMetaParsed(emptyList(), emptyList())
    return try {
        val marker = "<!--WEB_META:"
        val startIdx = result.indexOf(marker)
        if (startIdx == -1) return WebMetaParsed(emptyList(), emptyList())
        val jsonStart = startIdx + marker.length
        val jsonEnd = result.indexOf("-->", jsonStart)
        if (jsonEnd == -1) return WebMetaParsed(emptyList(), emptyList())

        val jsonStr = result.substring(jsonStart, jsonEnd)
        val jsonObj = JSONObject(jsonStr)

        val sourcesList = mutableListOf<WebSource>()
        val sourcesArr = jsonObj.optJSONArray("sources") ?: JSONArray()
        for (i in 0 until sourcesArr.length()) {
            val sObj = sourcesArr.optJSONObject(i) ?: continue
            sourcesList.add(
                WebSource(
                    title = sObj.optString("title", "Webseite"),
                    url = sObj.optString("url", ""),
                    domain = sObj.optString("domain", "web")
                )
            )
        }

        val imagesList = mutableListOf<String>()
        val imagesArr = jsonObj.optJSONArray("images") ?: JSONArray()
        for (i in 0 until imagesArr.length()) {
            val imgUrl = imagesArr.optString(i, "")
            if (imgUrl.isNotBlank()) imagesList.add(imgUrl)
        }

        WebMetaParsed(sourcesList, imagesList)
    } catch (_: Exception) {
        WebMetaParsed(emptyList(), emptyList())
    }
}

private fun stripWebMeta(result: String): String {
    val marker = "<!--WEB_META:"
    val startIdx = result.indexOf(marker)
    if (startIdx == -1) return result
    val endIdx = result.indexOf("-->", startIdx)
    if (endIdx == -1) return result
    return result.substring(endIdx + 3).trim()
}

@Composable
private fun SourceChip(title: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                Icons.Default.Language,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SourcesDialog(sources: List<WebSource>, onDismiss: () -> Unit) {
    val uriHandler = LocalUriHandler.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Verwendete Quellen (${sources.size})") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sources.forEach { source ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                runCatching { uriHandler.openUri(source.url) }
                            },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Language,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = source.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = source.domain,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Icon(
                                Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Öffnen",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Schließen")
            }
        }
    )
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

private val URL_REGEX = Regex("""https?://[^\s)\]}",']+""")

private fun linkifyUrls(content: String, linkColor: androidx.compose.ui.graphics.Color): AnnotatedString {
    return buildAnnotatedString {
        var last = 0
        URL_REGEX.findAll(content).forEach { match ->
            append(content.substring(last, match.range.first))
            pushStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
            pushStringAnnotation(tag = "URL", annotation = match.value)
            append(match.value)
            pop()
            pop()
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
            LinkifiedText(content = content)
        } else {
            Text(
                text = content,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 12.sp,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis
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
