package com.example.jarviz.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import com.example.jarviz.audio.AudioFileTranscriber
import com.example.jarviz.model.Attachment
import com.example.jarviz.model.AttachmentType
import com.example.jarviz.util.FileUtil
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Verwaltet Anhänge (Fotos/Dateien) im internen Storage:
 * `filesDir/attachments/<sessionId>/<fileName>`.
 */
object AttachmentStore {

    private const val TAG = "AttachmentStore"

    /** Weiches Limit pro Datei (20 MB). */
    const val MAX_FILE_SIZE_BYTES = 20L * 1024 * 1024

    /** längste Bildkante der gespeicherten Thumbnail-Vorschau. */
    private const val THUMBNAIL_MAX_DIMENSION = 512

    /** Maximale Länge des extrahierten Textes einer Datei, die an den Prompt übergeben wird. */
    private const val MAX_EXTRACTED_TEXT_CHARS = 12000

    private val TEXT_EXTENSIONS = setOf(
        "txt", "md", "csv", "json", "xml", "html", "htm", "kt", "java", "py", "js", "ts",
        "c", "cpp", "h", "hpp", "sh", "bat", "sql", "yaml", "yml", "ini", "properties",
        "log", "gradle", "json5", "toml", "rs", "go", "rb", "php", "swift"
    )

    private val AUDIO_EXTENSIONS = setOf("mp3", "wav", "m4a", "aac", "ogg", "flac", "wma", "opus")

    fun isAudioAttachment(att: Attachment): Boolean {
        val ext = att.originalName.substringAfterLast('.', "").lowercase()
        val mime = att.mimeType?.lowercase() ?: ""
        return ext in AUDIO_EXTENSIONS || mime.startsWith("audio/")
    }

    /**
     * True, wenn der Anhang ein BILD ist — unabhängig davon, ob er beim Import
     * als PHOTO oder FILE metastriert wurde (z.B. Foto über den Datei-Picker
     * gewählt oder aus einer alten Session). Anzeige (Thumbnail) und
     * Modell-Übergabe (runtimeImages) orientieren sich daran, damit Bilder
     * nie fälschlich als "Datei" behandelt werden.
     */
    fun isPhotoAttachment(att: Attachment): Boolean {
        if (att.type == AttachmentType.PHOTO) return true
        val mime = att.mimeType?.lowercase() ?: ""
        if (mime.startsWith("image/")) return true
        val ext = att.originalName.substringAfterLast('.', "").lowercase()
        return ext in IMAGE_EXTENSIONS
    }

    fun attachmentsDir(context: Context, sessionId: String): File =
        File(context.filesDir, "attachments/$sessionId").apply { mkdirs() }

    fun attachmentFile(context: Context, sessionId: String, fileName: String): File =
        File(attachmentsDir(context, sessionId), fileName)

    fun findAttachmentFile(context: Context, fileName: String): File? {
        if (fileName.isBlank()) return null
        val root = File(context.filesDir, "attachments")
        if (!root.exists()) return null
        val targetName = fileName.substringAfterLast('/')
        root.walkTopDown().forEach { file ->
            if (file.isFile) {
                if (file.name == targetName || file.name == fileName || file.name.endsWith(targetName) || targetName.endsWith(file.name)) {
                    return file
                }
            }
        }
        return null
    }

    /**
     * Liest den Text aus einer Datei für das LLM,
     * damit der Aufrufer (z. B. ReadAttachmentTool) keine rohen Binär-Bytes in das LLM einspeist.
     */
    fun promptTextFor(context: Context, attachment: Attachment, maxChars: Int): String? {
        attachment.extractedText?.takeIf { it.isNotBlank() }?.let { return it.take(maxChars) }
        val file = findAttachmentFile(context, attachment.fileName)?.takeIf { it.exists() } ?: return null
        return readTextFromFile(context, file, maxChars)
    }

    fun readTextFromFile(file: File, maxChars: Int = MAX_EXTRACTED_TEXT_CHARS): String? =
        readTextFromFile(null, file, maxChars)

    /**
     * Extrahiert Text aus einer Datei (PDF, Office, Plaintext, Audio-Metadaten & Transkription).
     * Gibt `null` zurück, wenn die Datei ein nicht-lesbares Binärformat ist.
     */
    fun readTextFromFile(context: Context?, file: File, maxChars: Int = MAX_EXTRACTED_TEXT_CHARS): String? = try {
        if (!file.exists() || file.length() > MAX_FILE_SIZE_BYTES) {
            null
        } else {
            val name = file.name
            val ext = name.substringAfterLast('.', "").lowercase()

            when {
                // PDF: Textextraktion via PdfProcessor
                ext == "pdf" -> {
                    val pdfText = PdfProcessor.extractEmbeddedText(file).trim()
                    if (pdfText.isNotBlank()) pdfText.take(maxChars) else null
                }
                // Office OOXML: docx, pptx, xlsx via OfficeTextExtractor
                OfficeTextExtractor.isSupported(name) -> {
                    OfficeTextExtractor.extract(file)?.take(maxChars)
                }
                // Audio: Metadaten & Transkription via AudioFileTranscriber
                isAudioFile(name, null) -> {
                    if (context != null) {
                        AudioFileTranscriber.getAudioInfoSync(context, file).summary
                    } else {
                        val display = file.name.substringAfterLast('_', file.name)
                        "[Audio-Datei: \"$display\"]"
                    }
                }
                // Binärdatei (Bilder, Archive, NUL-Bytes): Kein Text!
                isBinaryFile(file) -> null
                // Reiner Text: Einlesen
                else -> file.readText().take(maxChars)
            }
        }
    } catch (e: Exception) {
        Log.w(TAG, "Text-Lesen von ${file.name} fehlgeschlagen", e)
        null
    }

    /**
     * Prüft, ob eine Datei eine Binärdatei ist (anhand bekannter Endungen oder Byte-Inspektion).
     */
    fun isBinaryFile(file: File): Boolean {
        val ext = file.name.substringAfterLast('.', "").lowercase()
        if (ext in KNOWN_BINARY_EXTENSIONS) return true

        return try {
            file.inputStream().use { input ->
                val buffer = ByteArray(1024)
                val bytesRead = input.read(buffer)
                if (bytesRead <= 0) return false
                var nonPrintableCount = 0
                for (i in 0 until bytesRead) {
                    val b = buffer[i].toInt()
                    if (b == 0) return true // Null-Byte -> Binärdatei
                    if (b < 32 && b != 9 && b != 10 && b != 13) {
                        nonPrintableCount++
                    }
                }
                // Wenn mehr als 10% nicht-druckbare Zeichen im ersten KB sind -> Binär
                (nonPrintableCount.toFloat() / bytesRead) > 0.10f
            }
        } catch (_: Exception) {
            true // Im Zweifel als Binärdatei behandeln
        }
    }

    private val KNOWN_BINARY_EXTENSIONS = setOf(
        "zip", "rar", "7z", "tar", "gz", "exe", "apk", "iso", "class", "dex",
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic",
        "mp3", "wav", "m4a", "aac", "ogg", "flac", "mp4", "mkv", "avi", "mov",
        "ttf", "otf", "woff", "woff2", "db", "sqlite"
    )

    fun deleteSessionAttachments(context: Context, sessionId: String) {
        try {
            attachmentsDir(context, sessionId).deleteRecursively()
        } catch (e: Exception) {
            Log.w(TAG, "Pruning von attachments/$sessionId fehlgeschlagen", e)
        }
    }

    fun deleteAttachment(context: Context, sessionId: String, attachment: Attachment) {
        try {
            attachmentFile(context, sessionId, attachment.fileName).delete()
        } catch (e: Exception) {
            Log.w(TAG, "Löschen von Anhang ${attachment.fileName} fehlgeschlagen", e)
        }
    }

    fun importPhoto(context: Context, sessionId: String, uri: Uri): Attachment? {
        val mimeType = context.contentResolver.getType(uri)
        val display = resolveDisplayName(context, uri) ?: "foto.jpg"
        val size = try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: -1L
        } catch (_: Exception) {
            -1L
        }
        if (size > MAX_FILE_SIZE_BYTES) {
            Log.w(TAG, "Foto $display ist zu groß ($size Bytes)")
            showToast(context, "Foto ist zu groß (max. 20 MB)")
            return null
        }

        val fileName = "${UUID.randomUUID()}_${sanitizeFileName(display)}"
        attachmentsDir(context, sessionId)
        val copied = FileUtil.copyUriToInternalStorage(
            context = context,
            uri = uri,
            fileName = "attachments/$sessionId/$fileName",
            onProgress = null
        ) ?: return null

        val bmp = decodeBitmapSafely(copied)
        val width = bmp?.width
        val height = bmp?.height

        return Attachment(
            type = AttachmentType.PHOTO,
            fileName = copied.name,
            originalName = display,
            mimeType = mimeType ?: "image/jpeg",
            sizeBytes = copied.length(),
            width = width,
            height = height
        )
    }

    fun importPhotoBitmap(context: Context, sessionId: String, bitmap: Bitmap): Attachment? {
        val display = "camera_capture_${System.currentTimeMillis()}.jpg"
        val fileName = "${UUID.randomUUID()}_$display"
        val target = File(attachmentsDir(context, sessionId), fileName)

        try {
            FileOutputStream(target).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Speichern des Kamera-Bitmaps fehlgeschlagen", e)
            return null
        }

        return Attachment(
            type = AttachmentType.PHOTO,
            fileName = target.name,
            originalName = display,
            mimeType = "image/jpeg",
            sizeBytes = target.length(),
            width = bitmap.width,
            height = bitmap.height
        )
    }

    fun importFile(context: Context, sessionId: String, uri: Uri): Attachment? {
        val mimeType = context.contentResolver.getType(uri)
        val display = resolveDisplayName(context, uri) ?: "datei"

        if (isImageFile(mimeType, display)) {
            return importPhoto(context, sessionId, uri)
        }

        if (OfficeTextExtractor.isLegacyBinary(display, mimeType) || isOle2Uri(context, uri)) {
            showToast(context, "Veraltete Office-Formate (.doc/.xls/.ppt) werden nicht unterstützt. Bitte nutze .docx, .xlsx, .pptx oder PDF.")
            return null
        }

        val size = try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: -1L
        } catch (_: Exception) {
            -1L
        }
        if (size > MAX_FILE_SIZE_BYTES) {
            Log.w(TAG, "Datei $display ist zu groß ($size Bytes)")
            showToast(context, "Datei ist zu groß (max. 20 MB)")
            return null
        }

        val fileName = "${UUID.randomUUID()}_${sanitizeFileName(display)}"
        attachmentsDir(context, sessionId)
        val copied = FileUtil.copyUriToInternalStorage(
            context = context,
            uri = uri,
            fileName = "attachments/$sessionId/$fileName",
            onProgress = null
        ) ?: return null

        val extractedText = readTextFromFile(context, copied, MAX_EXTRACTED_TEXT_CHARS)

        return Attachment(
            type = AttachmentType.FILE,
            fileName = copied.name,
            originalName = display,
            mimeType = mimeType,
            sizeBytes = copied.length(),
            extractedText = extractedText
        )
    }

    private fun decodeBitmapSafely(file: File): Bitmap? {
        return try {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, options)
            val w = options.outWidth
            val h = options.outHeight
            if (w <= 0 || h <= 0) return null

            var sampleSize = 1
            var currentW = w
            var currentH = h
            while (currentW > THUMBNAIL_MAX_DIMENSION || currentH > THUMBNAIL_MAX_DIMENSION) {
                currentW /= 2
                currentH /= 2
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
        } catch (e: Exception) {
            Log.w(TAG, "Bitmap-Dekodierung fehlgeschlagen", e)
            null
        }
    }

    private fun isTextLike(fileName: String, mimeType: String? = null): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext in TEXT_EXTENSIONS) return true
        val mime = mimeType?.lowercase() ?: return false
        return mime.startsWith("text/") || mime.contains("json") || mime.contains("xml") || mime.contains("csv")
    }

    private fun isAudioFile(fileName: String, mimeType: String? = null): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext in AUDIO_EXTENSIONS) return true
        val mime = mimeType?.lowercase() ?: return false
        return mime.startsWith("audio/")
    }

    fun isTextLikeFile(attachment: Attachment): Boolean =
        isTextLike(attachment.originalName, attachment.mimeType)

    private val IMAGE_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif"
    )

    private fun isImageFile(mimeType: String?, fileName: String): Boolean {
        if (mimeType != null && mimeType.lowercase().startsWith("image/")) return true
        return fileName.substringAfterLast('.', "").lowercase() in IMAGE_EXTENSIONS
    }

    private fun sanitizeFileName(name: String): String =
        name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(64).ifBlank { "file" }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        try {
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) return c.getString(0)
            }
        } catch (_: Exception) {
        }
        return try {
            uri.lastPathSegment?.substringAfterLast('/')
        } catch (_: Exception) {
            null
        }
    }

    private fun isOle2Uri(context: Context, uri: Uri): Boolean {
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val header = ByteArray(8)
                val read = input.read(header)
                if (read < 8) return false
                header[0] == 0xD0.toByte() &&
                    header[1] == 0xCF.toByte() &&
                    header[2] == 0x11.toByte() &&
                    header[3] == 0xE0.toByte() &&
                    header[4] == 0xA1.toByte() &&
                    header[5] == 0xB1.toByte() &&
                    header[6] == 0x1A.toByte() &&
                    header[7] == 0xE1.toByte()
            } ?: false
        } catch (_: Exception) {
            false
        }
    }

    private fun showToast(context: Context, msg: String) {
        try {
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        } catch (_: Throwable) {
            try {
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            } catch (_: Throwable) {}
        }
    }
}
