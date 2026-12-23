package com.example.jarvis.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.sp
import com.example.jarvis.R
import com.example.jarvis.ChatMessage


val CopyIcon = ImageVector.Builder(
    name = "Copy",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).path {
    moveTo(16f, 1f)
    lineTo(4f, 1f)
    curveTo(2.9f, 1f, 2f, 1.9f, 2f, 3f)
    lineTo(2f, 17f)
    horizontalLineTo(4f)
    lineTo(4f, 3f)
    horizontalLineTo(16f)
    lineTo(16f, 1f)
    close()
    moveTo(19f, 5f)
    lineTo(8f, 5f)
    curveTo(6.9f, 5f, 6f, 5.9f, 6f, 7f)
    lineTo(6f, 21f)
    curveTo(6f, 22.1f, 6.9f, 23f, 8f, 23f)
    horizontalLineTo(19f)
    curveTo(20.1f, 23f, 21f, 22.1f, 21f, 21f)
    lineTo(21f, 7f)
    curveTo(20.1f, 5f, 19.1f, 5f, 19f, 5f)
    close()
    moveTo(19f, 21f)
    horizontalLineTo(8f)
    lineTo(8f, 7f)
    horizontalLineTo(19f)
    lineTo(19f, 21f)
    close()
}.build()

// --- MARKDOWN BLOCK STRUCTURE & PARSER ---

sealed class MarkdownBlock {
    data class Paragraph(val text: String) : MarkdownBlock()
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock()
    data class Header(val level: Int, val text: String) : MarkdownBlock()
    data class ListItem(val isNumbered: Boolean, val number: String, val text: String) : MarkdownBlock()
}

fun parseMarkdownBlocks(raw: String): List<MarkdownBlock> {
    val blocks = mutableListOf<MarkdownBlock>()
    val lines = raw.lines()
    var inCodeBlock = false
    var currentCodeLang = ""
    val codeBuffer = StringBuilder()
    val paragraphBuffer = StringBuilder()

    fun flushParagraph() {
        if (paragraphBuffer.isNotEmpty()) {
            val text = paragraphBuffer.toString().trim()
            if (text.isNotEmpty()) {
                blocks.add(MarkdownBlock.Paragraph(text))
            }
            paragraphBuffer.clear()
        }
    }

    for (line in lines) {
        val trimmed = line.trim()
        if (trimmed.startsWith("```")) {
            if (inCodeBlock) {
                blocks.add(MarkdownBlock.CodeBlock(currentCodeLang, codeBuffer.toString().trimEnd()))
                codeBuffer.clear()
                currentCodeLang = ""
                inCodeBlock = false
            } else {
                flushParagraph()
                inCodeBlock = true
                currentCodeLang = trimmed.removePrefix("```").trim()
            }
            continue
        }

        if (inCodeBlock) {
            codeBuffer.append(line).append("\n")
            continue
        }

        if (trimmed.startsWith("#")) {
            val hashCount = trimmed.takeWhile { it == '#' }.length
            if (hashCount in 1..6 && trimmed.getOrNull(hashCount) == ' ') {
                flushParagraph()
                val headerText = trimmed.drop(hashCount + 1).trim()
                blocks.add(MarkdownBlock.Header(hashCount, headerText))
                continue
            }
        }

        if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
            flushParagraph()
            blocks.add(MarkdownBlock.ListItem(isNumbered = false, number = "", text = trimmed.drop(2).trim()))
            continue
        }

        val numberedMatch = Regex("^(\\d+)\\.\\s+(.*)").find(trimmed)
        if (numberedMatch != null) {
            flushParagraph()
            val num = numberedMatch.groupValues[1]
            val itemText = numberedMatch.groupValues[2]
            blocks.add(MarkdownBlock.ListItem(isNumbered = true, number = num, text = itemText))
            continue
        }

        if (trimmed.isEmpty()) {
            flushParagraph()
        } else {
            if (paragraphBuffer.isNotEmpty()) {
                paragraphBuffer.append("\n")
            }
            paragraphBuffer.append(line)
        }
    }

    if (inCodeBlock) {
        blocks.add(MarkdownBlock.CodeBlock(currentCodeLang, codeBuffer.toString().trimEnd()))
    } else {
        flushParagraph()
    }

    return blocks
}

fun buildInlineMarkdownAnnotatedString(text: String, textColor: Color): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        val len = text.length

        while (i < len) {
            // Inline Code `code`
            if (text[i] == '`') {
                val end = text.indexOf('`', i + 1)
                if (end != -1) {
                    val codeContent = text.substring(i + 1, end)
                    pushStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            background = Color(0x22808080),
                            fontSize = 14.sp
                        )
                    )
                    append(codeContent)
                    pop()
                    i = end + 1
                    continue
                }
            }

            // Bold & Italic ***text*** or ___text___
            if (text.startsWith("***", i) || text.startsWith("___", i)) {
                val tag = text.substring(i, i + 3)
                val end = text.indexOf(tag, i + 3)
                if (end != -1) {
                    val content = text.substring(i + 3, end)
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic))
                    append(content)
                    pop()
                    i = end + 3
                    continue
                }
            }

            // Bold **text** or __text__
            if (text.startsWith("**", i) || text.startsWith("__", i)) {
                val tag = text.substring(i, i + 2)
                val end = text.indexOf(tag, i + 2)
                if (end != -1) {
                    val content = text.substring(i + 2, end)
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    append(content)
                    pop()
                    i = end + 2
                    continue
                }
            }

            // Italic *text* or _text_
            if (text[i] == '*' || text[i] == '_') {
                val tag = text[i].toString()
                val end = text.indexOf(tag, i + 1)
                if (end != -1 && end > i + 1 && text[end - 1] != ' ') {
                    val content = text.substring(i + 1, end)
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(content)
                    pop()
                    i = end + 1
                    continue
                }
            }

            append(text[i])
            i++
        }
    }
}

@Composable
fun CodeBlockView(language: String, code: String) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF1E1E2E),
        border = BorderStroke(1.dp, Color(0xFF313244)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF181825))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = language.ifBlank { "code" },
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFCDD6F4),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Code", code))
                            copied = true
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Default.Check else CopyIcon,
                        contentDescription = "Code kopieren",
                        tint = if (copied) Color(0xFFA6E3A1) else Color(0xFFBAC2DE),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (copied) "Kopiert" else "Kopieren",
                        fontSize = 12.sp,
                        color = if (copied) Color(0xFFA6E3A1) else Color(0xFFBAC2DE),
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Text(
                text = code,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                color = Color(0xFFCDD6F4),
                lineHeight = 18.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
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
                        text = buildInlineMarkdownAnnotatedString(block.text, textColor),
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
                            text = buildInlineMarkdownAnnotatedString(block.text, textColor),
                            fontSize = 15.sp,
                            color = textColor,
                            lineHeight = 22.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is MarkdownBlock.Paragraph -> {
                    if (block.text.isNotBlank()) {
                        Text(
                            text = buildInlineMarkdownAnnotatedString(block.text, textColor),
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
private fun ThinkingBlock(message: ChatMessage) {
    if (message.thinkingText.isNullOrBlank()) return
    val isThinkingActive = message.text.isBlank() && message.postToolText.isNullOrBlank()
    var thinkingExpanded by remember(message.id) { mutableStateOf(isThinkingActive) }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .widthIn(max = 320.dp)
            .padding(bottom = 6.dp, top = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { thinkingExpanded = !thinkingExpanded }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isThinkingActive) "🧠 Denken (wird generiert...)" else "🧠 Denken",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (thinkingExpanded) {
                        Icons.Default.KeyboardArrowUp
                    } else {
                        Icons.Default.KeyboardArrowDown
                    },
                    contentDescription = if (thinkingExpanded) {
                        "Denkblock einklappen"
                    } else {
                        "Denkblock ausklappen"
                    },
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (thinkingExpanded) {
                Text(
                    text = message.thinkingText,
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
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
    onRegenerate: (ChatMessage) -> Unit = {}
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

    val displayText = message.text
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

        // 0. State-Wechsel-Chips: kleines Feld, das NUR diese eine Nachricht betrifft
        //    (pro Nachricht wird der State bei neuer Nutzernachricht zurückgesetzt).
        if (!isUser && message.stateChanges.isNotEmpty()) {
            ThinkStateChips(
                stateChanges = message.stateChanges,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }

        // 1. Wenn KEINE Tool-Calls vorhanden sind, Denkblock oben vor dem Antwort-Text anzeigen
        if (!isUser && !hasToolCalls) {
            ThinkingBlock(message)
        }

        if (isUser || displayText.isNotBlank()) {
            Box {
                Surface(
                    shape = shape,
                    color = bubbleColor,
                    shadowElevation = if (isUser) 2.dp else 0.dp,
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .combinedClickable(
                            onClick = {},
                            onLongClick = { menuExpanded = true }
                        )
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        if (isUser) {
                            Column {
                                // Anhang-Chips (Foto/Datei) über dem Nutzertext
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

                // Dropdown menu on long press
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Kopieren") },
                        onClick = {
                            menuExpanded = false
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Message", displayText))
                            onCopy(displayText)
                        },
                        leadingIcon = { Icon(CopyIcon, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )

                    if (isUser) {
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
                    } else {
                        DropdownMenuItem(
                            text = { Text("Wiederholen") },
                            onClick = {
                                menuExpanded = false
                                onRegenerate(message)
                            },
                            leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        )
                    }
                }
            }
        }

        // 2. Tool Call Card(s)
        if (hasToolCalls) {
            ToolCallCard(
                toolCalls = message.toolCalls,
                modifier = Modifier.padding(top = 6.dp, bottom = 6.dp)
            )
            // Wenn Tool-Calls vorhanden sind, gehört der Denkblock DIREKT HINTER die Tool-Card (vor die finale Antwort)!
            ThinkingBlock(message)
        }

        // 3. Second text bubble: postToolText (Final answer after tool call)
        if (!isUser && !message.postToolText.isNullOrBlank()) {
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
                            markdownText = message.postToolText,
                            textColor = textColor
                        )
                    }
                }
            }
        }
    }
}

/**
 * Kompakte Anhang-Chip-Reihe (Foto/Datei) innerhalb einer Nachrichtenfalle.
 * [onPrimaryContent] = true färbt die Chips für dunkle Bubble-Hintergründe (Nutzer).
 */
/**
 * Kompakte Anhang-Anzeige (Foto-Thumbnails mit Klick-Zoom / Lightbox + Datei-Chips) in Chat-Bubbles.
 */
@Composable
fun MessageAttachmentRow(
    attachments: List<com.example.jarvis.model.Attachment>,
    onPrimaryContent: Boolean = true
) {
    val context = LocalContext.current
    var zoomedAttachment by remember { mutableStateOf<com.example.jarvis.model.Attachment?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val photos = attachments.filter { it.type == com.example.jarvis.model.AttachmentType.PHOTO }
        val files = attachments.filter { it.type == com.example.jarvis.model.AttachmentType.FILE }

        if (photos.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                photos.forEach { photo ->
                    val file = remember(photo.fileName) {
                        com.example.jarvis.data.AttachmentStore.findAttachmentFile(context, photo.fileName)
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
                                .clickable { zoomedAttachment = photo }
                        ) {
                            androidx.compose.foundation.Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = photo.originalName,
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        PhotoChip(photo, onPrimaryContent) { zoomedAttachment = photo }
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
                color = chipBg
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("📄", fontSize = 14.sp)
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
                        formatAttachmentSize(attachment.sizeBytes),
                        fontSize = 11.sp,
                        color = if (onPrimaryContent) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    // Full-screen Lightbox Dialog when photo is tapped
    zoomedAttachment?.let { photo ->
        val file = com.example.jarvis.data.AttachmentStore.findAttachmentFile(context, photo.fileName)
        val bitmap = file?.absolutePath?.let { runCatching { android.graphics.BitmapFactory.decodeFile(it) }.getOrNull() }
        androidx.compose.ui.window.Dialog(onDismissRequest = { zoomedAttachment = null }) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.9f))
                    .clickable { zoomedAttachment = null },
                contentAlignment = Alignment.Center
            ) {
                if (bitmap != null) {
                    androidx.compose.foundation.Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = photo.originalName,
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    )
                } else {
                    Text("Bild konnte nicht geladen werden", color = Color.White)
                }
            }
        }
    }
}

@Composable
fun PhotoChip(photo: com.example.jarvis.model.Attachment, onPrimaryContent: Boolean, onClick: () -> Unit) {
    val chipBg = if (onPrimaryContent) Color.White.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = chipBg,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("📷", fontSize = 14.sp)
            Spacer(modifier = Modifier.width(6.dp))
            Text(photo.originalName, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun EditMessageDialog(
    initialText: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var editedText by remember { mutableStateOf(initialText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nachricht bearbeiten") },
        text = {
            OutlinedTextField(
                value = editedText,
                onValueChange = { editedText = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 100.dp, max = 250.dp),
                label = { Text("Deine Nachricht") },
                shape = RoundedCornerShape(16.dp)
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (editedText.isNotBlank()) {
                        onConfirm(editedText)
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
    val infiniteTransition = rememberInfiniteTransition(label = "JarvisHudAnimation")

    // 1. Äußerer Ring: Langsam im Uhrzeigersinn (15 Sekunden)
    val rotationOuter by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 15000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "OuterRotation"
    )

    // 2. Mittlerer Ring: Schneller gegen den Uhrzeigersinn (9 Sekunden)
    val rotationMiddle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "MiddleRotation"
    )

    // 3. Haupt-Puls für die Ringe (jetzt mit noch mehr Dynamik)
    val scalePulse by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "HudPulse"
    )

    // 4. Versetzter Puls für den Hintergrund/Kern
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
        // Box ohne Hintergrund-Kreis, dient nur noch als Layout-Container für die Ebenen
        Box(
            modifier = Modifier.size(160.dp), // Größerer Container für ein großes Icon
            contentAlignment = Alignment.Center
        ) {
            // Ebene 1: Hintergrund & fester Kern (jetzt in groß: 160.dp)
            Icon(
                painter = painterResource(id = R.drawable.ic_jarvis_bg),
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier
                    .size(130.dp)
                    .scale(bgPulse)
            )

            // Ebene 2: Mittlerer Ring (dreht sich linksherum)
            Icon(
                painter = painterResource(id = R.drawable.ic_jarvis_middle),
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier
                    .size(130.dp)
                    .scale(scalePulse)
                    .rotate(rotationMiddle)
            )

            // Ebene 3: Äußerer Ring (dreht sich rechtsherum)
            Icon(
                painter = painterResource(id = R.drawable.ic_jarvis_outer),
                contentDescription = "J.A.R.V.I.S. Interface",
                tint = Color.Unspecified,
                modifier = Modifier
                    .size(130.dp)
                    .scale(scalePulse)
                    .rotate(rotationOuter)
            )
        }

        Spacer(modifier = Modifier.height(32.dp)) // Etwas mehr Abstand zum Text, da das Icon jetzt größer ist

        Text(
            text = "JARVIS",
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
    label: String = "JARVIS wird geladen..."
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

