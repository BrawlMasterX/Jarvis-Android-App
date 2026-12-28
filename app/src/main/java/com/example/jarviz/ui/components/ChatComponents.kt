package com.example.jarviz.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.ui.graphics.PathFillType

import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.jarviz.R
import coil.compose.AsyncImage
import com.example.jarviz.ChatMessage
import com.example.jarviz.model.Attachment

import com.example.jarviz.tools.MathEngine
import com.example.jarviz.data.AttachmentStore
import com.example.jarviz.util.FileUtil
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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

private fun friendlyToolName(tag: String): String {
    TOOL_DISPLAY_NAMES[tag]?.let { return it }
    val last = tag.substringAfterLast(':')
    return last.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        .ifBlank { tag }
}

// --- MARKDOWN BLOCK STRUCTURE & PARSER ---

sealed class MarkdownBlock {
    data class Paragraph(val text: String) : MarkdownBlock()
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock()
    data class Header(val level: Int, val text: String) : MarkdownBlock()
    data class ListItem(val isNumbered: Boolean, val number: String, val text: String) : MarkdownBlock()
    data class Image(val alt: String, val url: String) : MarkdownBlock()
}

fun parseMarkdownBlocks(rawText: String): List<MarkdownBlock> {
    val cleaned = MathEngine.cleanLaTeX(rawText)
    val lines = cleaned.lines()
    val blocks = mutableListOf<MarkdownBlock>()
    val currentParagraphLines = mutableListOf<String>()
    var inCodeBlock = false
    var codeBlockLang = ""
    val codeBlockLines = mutableListOf<String>()

    fun flushParagraph() {
        if (currentParagraphLines.isNotEmpty()) {
            blocks.add(MarkdownBlock.Paragraph(currentParagraphLines.joinToString("\n")))
            currentParagraphLines.clear()
        }
    }

    for (line in lines) {
        val trimmed = line.trim()
        if (trimmed.startsWith("```")) {
            if (inCodeBlock) {
                blocks.add(MarkdownBlock.CodeBlock(codeBlockLang, codeBlockLines.joinToString("\n")))
                codeBlockLines.clear()
                inCodeBlock = false
            } else {
                flushParagraph()
                inCodeBlock = true
                codeBlockLang = trimmed.removePrefix("```").trim()
            }
            continue
        }

        if (inCodeBlock) {
            codeBlockLines.add(line)
            continue
        }

        val mdImgMatches = Regex("""!\[(.*?)\]\((https?://[^\s)]+)\)""").findAll(trimmed).toList()
        if (mdImgMatches.isNotEmpty()) {
            flushParagraph()
            mdImgMatches.forEach { match ->
                val alt = match.groupValues[1].ifBlank { "Foto" }
                val url = match.groupValues[2]
                blocks.add(MarkdownBlock.Image(alt = alt, url = url))
            }
            val textWithoutImgs = Regex("""!\[(.*?)\]\((https?://[^\s)]+)\)""").replace(trimmed, "")
                .replace(Regex("""^([*•-]|\d+[.)])\s*"""), "").trim()
            if (textWithoutImgs.isNotBlank()) {
                blocks.add(MarkdownBlock.Paragraph(textWithoutImgs))
            }
            continue
        }

        val directImgMatch = Regex("""^(https?://[^\s)]+?\.(?:jpg|jpeg|png|webp|gif)(?:\?[^\s)]*)?)$""", RegexOption.IGNORE_CASE).matchEntire(trimmed)
        if (directImgMatch != null) {
            flushParagraph()
            blocks.add(MarkdownBlock.Image(alt = "Foto", url = directImgMatch.groupValues[1]))
            continue
        }

        if (trimmed.startsWith("#")) {
            flushParagraph()
            val level = trimmed.takeWhile { it == '#' }.length
            val text = trimmed.drop(level).trim()
            blocks.add(MarkdownBlock.Header(level, text))
            continue
        }

        val bulletMatch = Regex("""^([*•-]|\d+[.)])\s+(.*)$""").matchEntire(trimmed)
        if (bulletMatch != null) {
            flushParagraph()
            val prefix = bulletMatch.groupValues[1]
            val content = bulletMatch.groupValues[2]
            val isNumbered = prefix.any { it.isDigit() }
            val numStr = if (isNumbered) prefix.filter { it.isDigit() } else ""
            blocks.add(MarkdownBlock.ListItem(isNumbered, numStr, content))
            continue
        }

        if (trimmed.isEmpty()) {
            flushParagraph()
        } else {
            currentParagraphLines.add(line)
        }
    }

    if (inCodeBlock) {
        blocks.add(MarkdownBlock.CodeBlock(codeBlockLang, codeBlockLines.joinToString("\n")))
    }
    flushParagraph()
    return blocks
}

/**
 * Inline-Markdown-Parser: rendert **fett**, *kursiv*, `code`, ~~durchgestrichen~~
 * und [Links](https://…) als AnnotatedString.
 */
@Composable
fun buildInlineMarkdownAnnotatedString(text: String): AnnotatedString {
    val codeBackground = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    val linkColor = MaterialTheme.colorScheme.primary
    // Reihenfolge im Alternations-Muster ist wichtig: erst ** fett **, dann * kursiv*,
    // sonst würde das einzelne * von ** fälschlich als Kursiv-Marker interpretiert.
    return buildAnnotatedString {
        val pattern = InlineMarkdownPattern
        var last = 0
        for (match in pattern.findAll(text)) {
            if (match.range.first > last) {
                append(text.substring(last, match.range.first))
            }
            val groups = match.groupValues
            when {
                groups[1].isNotEmpty() -> { // **fett**
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(groups[1]) }
                }
                groups[2].isNotEmpty() -> { // ~~durchgestrichen~~
                    withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append(groups[2]) }
                }
                groups[3].isNotEmpty() -> { // `code`
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = codeBackground
                        )
                    ) { append(groups[3]) }
                }
                groups[4].isNotEmpty() -> { // *kursiv*
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(groups[4]) }
                }
                else -> { // [Text](link)
                    val label = groups[5]
                    val url = groups[6]
                    pushStringAnnotation(tag = "URL", annotation = url)
                    withStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)) {
                        append(label)
                    }
                    pop()
                }
            }
            last = match.range.last + 1
        }
        if (last < text.length) {
            append(text.substring(last))
        }
    }
}

private val InlineMarkdownPattern = Regex(
    """\*\*(?=\S)(.+?)(?<=\S)\*\*|~~(?=\S)(.+?)(?<=\S)~~|`([^`\n]+)`|\*([^*\n]+)\*|\[([^\]]+)\]\((https?://[^\s)]+)\)"""
)

@Composable
fun CodeBlockView(language: String, code: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            if (language.isNotBlank()) {
                Text(
                    text = language,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            Text(
                text = code,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun FormattedMarkdownText(
    markdownText: String,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    val blocks = remember(markdownText) { parseMarkdownBlocks(markdownText) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.CodeBlock -> {
                    CodeBlockView(language = block.language, code = block.code)
                }
                is MarkdownBlock.Header -> {
                    val fontSize = when (block.level) {
                        1 -> 20.sp
                        2 -> 18.sp
                        else -> 16.sp
                    }
                    Text(
                        text = buildInlineMarkdownAnnotatedString(block.text),
                        fontSize = fontSize,
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                        lineHeight = (fontSize.value + 6).sp,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
                is MarkdownBlock.ListItem -> {
                    Row(
                        modifier = Modifier.padding(start = 4.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = if (block.isNumbered) "${block.number}." else "•",
                            fontWeight = FontWeight.Bold,
                            color = textColor,
                            fontSize = 15.sp,
                            modifier = Modifier.width(20.dp)
                        )
                        Text(
                            text = buildInlineMarkdownAnnotatedString(block.text),
                            fontSize = 15.sp,
                            color = textColor,
                            lineHeight = 22.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is MarkdownBlock.Image -> {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .padding(vertical = 4.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        AsyncImage(
                            model = block.url,
                            contentDescription = block.alt,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                }
                is MarkdownBlock.Paragraph -> {
                    if (block.text.isNotBlank()) {
                        Text(
                            text = buildInlineMarkdownAnnotatedString(block.text),
                            fontSize = 15.sp,
                            color = textColor,
                            lineHeight = 22.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ThinkingBlock(message: ChatMessage) {
    if (message.thinkingText.isNullOrBlank()) return
    var expanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = { expanded = !expanded })
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    Icons.Default.Psychology,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Denkprozess (${if (expanded) "ausblenden" else "anzeigen"})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
            }
            if (expanded) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = MathEngine.cleanLaTeX(message.thinkingText),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontStyle = FontStyle.Italic,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessageBubble(
    message: ChatMessage,
    onCopy: (String) -> Unit = {},
    onEdit: (ChatMessage) -> Unit = {},
    onDelete: (ChatMessage) -> Unit = {},
    onRegenerate: (ChatMessage) -> Unit = {},
    onContinue: (ChatMessage) -> Unit = {},
    /** Während "Fortsetzen" läuft: Aktionsleiste dieser Nachricht ausblenden. */
    hideActionBar: Boolean = false
) {
    val context = LocalContext.current
    val isUser = message.isUser
    val alignment = if (isUser) Alignment.End else Alignment.Start

    var menuExpanded by remember { mutableStateOf(false) }

    val bubbleColor = if (isUser) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    val textColor = if (isUser) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    val shape = if (isUser) {
        RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp)
    } else {
        RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp)
    }

    val displayText = MathEngine.cleanLaTeX(message.text)
    val postText = message.postToolText?.let { MathEngine.cleanLaTeX(it) }
    val toolCallsCopyText = if (message.toolCalls.isNotEmpty()) {
        message.toolCalls.joinToString("\n") { record ->
            "[Werkzeug: ${friendlyToolName(record.tag)}]"
        }
    } else null

    val fullCopyText = listOfNotNull(
        message.thinkingText?.takeIf { it.isNotBlank() }?.let { "Denkprozess:\n$it" },
        displayText.takeIf { it.isNotBlank() },
        toolCallsCopyText,
        postText?.takeIf { it.isNotBlank() }
    ).joinToString("\n\n")

    val hasToolCalls = !isUser && message.toolCalls.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalAlignment = alignment
    ) {
        if (!isUser) {
            Text(
                text = message.senderName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)
            )
        }

        if (!isUser && message.stateChanges.isNotEmpty()) {
            ThinkStateChips(
                stateChanges = message.stateChanges,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }

        if (!isUser && !hasToolCalls) {
            ThinkingBlock(message)
        }

        val showMainBubble = isUser || displayText.isNotBlank()

        if (showMainBubble) {
            Box {
                Surface(
                    shape = shape,
                    color = bubbleColor,
                    shadowElevation = if (isUser) 2.dp else 0.dp,
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .then(
                            if (isUser) {
                                Modifier.combinedClickable(
                                    onClick = {},
                                    onLongClick = { menuExpanded = true }
                                )
                            } else {
                                Modifier
                            }
                        )
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        if (isUser) {
                            Column {
                                if (message.attachments.isNotEmpty()) {
                                    MessageAttachmentRow(
                                        attachments = message.attachments,
                                        onPrimaryContent = false
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                                Text(
                                    text = displayText,
                                    color = textColor,
                                    fontSize = 16.sp,
                                    lineHeight = 24.sp
                                )
                            }
                        } else {
                            FormattedMarkdownText(
                                markdownText = displayText,
                                textColor = textColor
                            )
                        }
                    }
                }

                // Long-Press-Menü nur noch für NUTZER-Messages (AI-Nachrichten
                // haben die dauerhafte Aktionsleiste unterhalb der Bubble).
                if (isUser) {
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Kopieren") },
                            onClick = {
                                menuExpanded = false
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Message", fullCopyText))
                                onCopy(fullCopyText)
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )

                        DropdownMenuItem(
                            text = { Text("Bearbeiten") },
                            onClick = {
                                menuExpanded = false
                                onEdit(message)
                            },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        )

                        DropdownMenuItem(
                            text = { Text("Löschen", color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                onDelete(message)
                            },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp)) }
                        )
                    }
                }
            }
        }


        if (hasToolCalls) {
            ToolCallCard(
                toolCalls = message.toolCalls,
                modifier = Modifier.padding(top = 6.dp, bottom = 6.dp)
            )
            ThinkingBlock(message)
        }

        if (!isUser && !postText.isNullOrBlank()) {
            Box {
                Surface(
                    shape = shape,
                    color = bubbleColor,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        FormattedMarkdownText(
                            markdownText = postText,
                            textColor = textColor
                        )
                    }
                }
            }
        }

        // Dauerhafte, dezente Aktionsleiste unter jeder KI-Nachricht
        if (!isUser && !hideActionBar) {
            MessageActionBar(
                tokensPerSecond = message.tokensPerSecond,
                timestamp = message.timestamp,
                copyText = fullCopyText,
                message = message,
                onRegenerate = { onRegenerate(message) },
                onContinue = { onContinue(message) },
                modifier = Modifier.padding(start = 8.dp, top = 2.dp)
            )
        }
    }
}

/**
 * Dauerhafte, dezente Icon-Leiste unter jeder KI-Nachricht:
 * Kopieren · Neu generieren · Vorlesen (Toast-Platzhalter) · Fortsetzen,
 * rechts davon tok/s und Zeitstempel (z.B. "23. Dez., 14:53").
 */
@Composable
private fun MessageActionBar(
    tokensPerSecond: Float?,
    timestamp: Long,
    copyText: String,
    message: ChatMessage? = null,
    onRegenerate: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentSpeakingId by com.example.jarviz.audio.TtsPlayer.currentMessageId.collectAsState()
    val isThisMessageSpeaking = message != null && currentSpeakingId == message.id

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ActionIconButton(
            icon = Icons.Rounded.ContentCopy,
            description = "Kopieren"
        ) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Message", copyText))
        }
        ActionIconButton(icon = Icons.Default.Sync, description = "Neu generieren", onClick = onRegenerate)
        ActionIconButton(
            icon = if (isThisMessageSpeaking) Icons.Default.Stop else Icons.Default.VolumeUp,
            description = if (isThisMessageSpeaking) "Stoppen" else "Vorlesen"
        ) {
            if (isThisMessageSpeaking) {
                com.example.jarviz.audio.TtsPlayer.stop()
            } else {
                com.example.jarviz.audio.TtsPlayer.speak(context, copyText, message)
            }
        }
        ActionIconButton(icon = Icons.Default.PlayArrow, description = "Fortsetzen", onClick = onContinue)

        Spacer(modifier = Modifier.weight(1f))

        if (tokensPerSecond != null && tokensPerSecond > 0f) {
            Text(
                text = String.format(java.util.Locale.US, "%.1f tok/s", tokensPerSecond),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        if (timestamp > 0L) {
            Text(
                text = formatMessageTimestamp(timestamp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}

/**
 * Kleiner Icon-Button mit Long-Press-Tooltip.
 *
 * Der Tooltip wird über ein Popup gerendert und beeinflusst damit das
 * Layout NICHT — die Buttons darunter verschieben sich nicht.
 */
@Composable
private fun ActionIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit
) {
    var showTooltip by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    Box(
        modifier = Modifier.size(36.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = {
                        showTooltip = true
                        coroutineScope.launch {
                            delay(1500L)
                            showTooltip = false
                        }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }

        if (showTooltip) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, -44)
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = MaterialTheme.colorScheme.inverseSurface,
                    tonalElevation = 8.dp
                ) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

/** Zeitstempel im Format "23. Dez., 14:53". */
private fun formatMessageTimestamp(millis: Long): String =
    java.text.SimpleDateFormat("d. MMM, HH:mm", java.util.Locale.GERMAN)
        .format(java.util.Date(millis))

@Composable
fun MessageAttachmentRow(
    attachments: List<Attachment>,
    onPrimaryContent: Boolean = true
) {
    val context = LocalContext.current

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // normalizePhoto: Anhänge gelten als Foto, wenn TYP, Mime ODER Endung darauf
        // deuten — so bleibt die Miniatur-Anzeige auch nach Reroll/Datei-Import erhalten.
        val photos = attachments.filter { AttachmentStore.isPhotoAttachment(it) }
        val files = attachments.filter { !AttachmentStore.isPhotoAttachment(it) }

        if (photos.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                photos.forEach { photo ->
                    val file = remember(photo.fileName) {
                        AttachmentStore.findAttachmentFile(context, photo.fileName)
                    }
                    val bitmap = remember(file) {
                        file?.absolutePath?.let { path ->
                            runCatching { android.graphics.BitmapFactory.decodeFile(path) }.getOrNull()
                        }
                    }
                    if (bitmap != null) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(10.dp))
                        ) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = photo.originalName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        PhotoChip(photo, onPrimaryContent)
                    }
                }
            }
        }

        files.forEach { attachment ->
            val chipBg = if (onPrimaryContent) {
                Color.White.copy(alpha = 0.18f)
            } else {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = chipBg,
                modifier = Modifier.clickable {
                    val file = AttachmentStore.findAttachmentFile(context, attachment.fileName)
                    if (file != null) {
                        FileUtil.openFileExternally(context, file, attachment.mimeType)
                    }
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.InsertDriveFile,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = if (onPrimaryContent) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        attachment.originalName,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 180.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        formatAttachmentSizeBytes(attachment.sizeBytes),
                        fontSize = 11.sp,
                        color = if (onPrimaryContent) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun formatAttachmentSizeBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(java.util.Locale.getDefault(), "%.1f KB", bytes / 1024.0)
    else -> String.format(java.util.Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))
}

@Composable
fun PhotoChip(photo: Attachment, onPrimaryContent: Boolean) {
    val chipBg = if (onPrimaryContent) Color.White.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = chipBg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.PhotoCamera,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = if (onPrimaryContent) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(photo.originalName, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun EditMessageDialog(
    initialText: String,
    /**
     * Die Anhang-Liste ist die Single Source of Truth und wird vom Aufrufer
     * verwaltet (nicht im Dialog gespiegelt!). So kann weder das Entfernen per
     * rotem X noch ein neuer Import über "+" den anderen verloren gehen.
     */
    attachments: List<Attachment>,
    onDismiss: () -> Unit,
    onConfirm: (String, List<Attachment>) -> Unit,
    onRemoveAttachment: (Attachment) -> Unit = {},
    onAddPhoto: () -> Unit = {},
    onAddFile: () -> Unit = {}
) {
    var editedText by remember(initialText) { mutableStateOf(initialText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nachricht bearbeiten") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 150.dp, max = 350.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = editedText,
                    onValueChange = { editedText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 100.dp, max = 200.dp),
                    label = { Text("Deine Nachricht") },
                    shape = RoundedCornerShape(16.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text("Anhänge:", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(4.dp))
                if (attachments.isEmpty()) {
                    Text("Keine Anhänge", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                } else {
                    attachments.forEach { att ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(att.originalName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, modifier = Modifier.weight(1f))
                            IconButton(onClick = {
                                onRemoveAttachment(att)
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "Entfernen", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onAddPhoto,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Foto")
                    }
                    OutlinedButton(
                        onClick = onAddFile,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Datei")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (editedText.isNotBlank() || attachments.isNotEmpty()) {
                        onConfirm(editedText, attachments)
                    }
                }
            ) {
                Text("Speichern & Generieren", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )
}

@Composable
fun ChatEmptyState() {
    val infiniteTransition = rememberInfiniteTransition(label = "JarvizHudAnimation")

    val rotationOuter by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 15000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "OuterRotation"
    )

    val rotationMiddle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "MiddleRotation"
    )

    val scalePulse by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "HudPulse"
    )

    val bgPulse by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "BgPulse"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(160.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_jarviz_bg),
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier
                    .size(130.dp)
                    .scale(bgPulse)
            )

            Icon(
                painter = painterResource(id = R.drawable.ic_jarviz_middle),
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier
                    .size(130.dp)
                    .scale(scalePulse)
                    .rotate(rotationMiddle)
            )

            Icon(
                painter = painterResource(id = R.drawable.ic_jarviz_outer),
                contentDescription = "J.A.R.V.I.S. Interface",
                tint = Color.Unspecified,
                modifier = Modifier
                    .size(130.dp)
                    .scale(scalePulse)
                    .rotate(rotationOuter)
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = "JARVIZ",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Wie kann ich dir heute helfen?",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun ThinkingAnimation(
    label: String = "JARVIZ wird geladen..."
) {
    val infiniteTransition = rememberInfiniteTransition(label = "thinking")

    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    val scale by infiniteTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = alpha))
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
            fontWeight = FontWeight.Medium
        )
    }
}