package com.example.jarvis.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import com.example.jarvis.model.Attachment
import com.example.jarvis.model.AttachmentType
import com.example.jarvis.util.FileUtil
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

    /** JPEG-Qualität nach Kompression. */
    private const val JPEG_QUALITY = 75

    /** Maximale Länge des persistierten Text-Extrakts (Zeichen). */
    private const val MAX_EXTRACTED_TEXT_CHARS = 2000

    private val TEXT_EXTENSIONS = setOf(
        "txt", "md", "csv", "tsv", "json", "xml", "log", "kt", "kts", "java",
        "py", "js", "ts", "html", "css", "yml", "yaml", "toml", "properties", "sql"
    )

    private val AUDIO_EXTENSIONS = setOf("mp3", "wav", "m4a", "aac", "ogg", "flac", "wma", "opus")

    private val KNOWN_BINARY_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif",
        "mp3", "wav", "m4a", "aac", "ogg", "flac", "wma", "opus", "mp4", "avi", "mkv", "mov", "webm",
        "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "apk", "jar", "class",
        "exe", "dll", "so", "dylib", "bin", "iso", "dmg", "db", "sqlite", "dat",
        "doc", "xls", "ppt"
    )

    fun attachmentsDir(context: Context, sessionId: String): File =
        File(context.filesDir, "attachments/$sessionId").apply { mkdirs() }

    fun attachmentFile(context: Context, sessionId: String, fileName: String): File =
        File(attachmentsDir(context, sessionId), fileName)

    fun findAttachmentFile(context: Context, fileName: String): File? {
        try {
            val root = File(context.filesDir, "attachments")
            if (!root.exists()) return null
            root.listFiles()?.forEach { sessionDir ->
                if (sessionDir.isDirectory) {
                    val candidate = File(sessionDir, fileName)
                    if (candidate.exists()) return candidate
                }
            }
        } catch (_: Exception) {}
        return null
    }

    /**
     * Liest den Textinhalt einer Datei im Anhang-Ordner.
     * Erkennt Binärdateien (Bilder, Archive, Ausführbare Dateien) und gibt für diese `null` zurück,
     * damit der Aufrufer (z. B. ReadAttachmentTool) keine rohen Binär-Bytes in das LLM einspeist.
     */
    fun readText(context: Context, sessionId: String, fileName: String, maxChars: Int = MAX_EXTRACTED_TEXT_CHARS): String? {
        val file = attachmentFile(context, sessionId, fileName)
        return readTextFromFile(file, maxChars)
    }

    /**
     * Extrahiert Text aus einer Datei (PDF, Office, Plaintext, Audio-Metadaten).
     * Gibt `null` zurück, wenn die Datei ein nicht-lesbares Binärformat ist.
     */
    fun readTextFromFile(file: File, maxChars: Int = MAX_EXTRACTED_TEXT_CHARS): String? = try {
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
                // Audio: Metadaten
                isAudioFile(name, null) -> {
                    val durMs = try {
                        android.media.MediaMetadataRetriever().apply {
                            setDataSource(file.absolutePath)
                        }.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    } catch (_: Exception) { 0L }
                    val sec = durMs / 1000
                    val display = name.substringAfterLast('_', name)
                    "[Audio-Datei: \"$display\", Länge: ${sec / 60}:${String.format(java.util.Locale.getDefault(), "%02d", sec % 60)} Min]"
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
                    val b = buffer[i].toInt() and 0xFF
                    if (b == 0) return true // NUL-Byte => eindeutig Binärdatei!
                    if (b < 9 || (b in 11..12) || (b in 14..31)) {
                        nonPrintableCount++
                    }
                }
                (nonPrintableCount.toDouble() / bytesRead) > 0.10
            }
        } catch (_: Exception) {
            false
        }
    }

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

    // --- Foto ---

    fun importPhoto(context: Context, sessionId: String, uri: Uri): Attachment? {
        return try {
            val bounds = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { opts ->
                    BitmapFactory.decodeStream(input, null, opts)
                }
            } ?: return null

            val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight)

            val source = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return null

            val rotation = readExifRotation(context, uri)
            val rotated = if (rotation != 0) rotateBitmap(source, rotation) else source

            val scaled = scaleToMaxDimension(rotated, THUMBNAIL_MAX_DIMENSION)
            if (scaled !== source && scaled !== rotated) {
                source.recycle()
                rotated.recycle()
            }

            val fileName = "${UUID.randomUUID()}.jpg"
            val target = File(attachmentsDir(context, sessionId), fileName)
            FileOutputStream(target).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            scaled.recycle()

            val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
            Attachment(
                type = AttachmentType.PHOTO,
                fileName = fileName,
                originalName = resolveDisplayName(context, uri) ?: fileName,
                mimeType = mimeType,
                sizeBytes = target.length(),
                width = bounds.outWidth,
                height = bounds.outHeight
            )
        } catch (e: Exception) {
            Log.e(TAG, "Foto-Import fehlgeschlagen", e)
            null
        }
    }

    fun importPhotoBitmap(context: Context, sessionId: String, bitmap: Bitmap): Attachment? {
        return try {
            val scaled = scaleToMaxDimension(bitmap, THUMBNAIL_MAX_DIMENSION)
            val fileName = "${UUID.randomUUID()}.jpg"
            val target = File(attachmentsDir(context, sessionId), fileName)
            FileOutputStream(target).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            if (scaled !== bitmap) scaled.recycle()

            Attachment(
                type = AttachmentType.PHOTO,
                fileName = fileName,
                originalName = "kamera_${System.currentTimeMillis()}.jpg",
                mimeType = "image/jpeg",
                sizeBytes = target.length(),
                width = bitmap.width,
                height = bitmap.height
            )
        } catch (e: Exception) {
            Log.e(TAG, "Kamera-Foto-Import fehlgeschlagen", e)
            null
        }
    }

    // --- Datei ---

    fun importFile(context: Context, sessionId: String, uri: Uri): Attachment? {
        val mimeType = context.contentResolver.getType(uri)
        val display = resolveDisplayName(context, uri) ?: "datei"

        if (isImageFile(mimeType, display)) {
            return importPhoto(context, sessionId, uri)
        }

        // Veraltete Office-Binärformate (.doc, .xls, .ppt) SOFORT beim Import ablehnen (vor dem Kopieren!)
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

        val extractedText = readTextFromFile(copied, MAX_EXTRACTED_TEXT_CHARS)

        return Attachment(
            type = AttachmentType.FILE,
            fileName = copied.name,
            originalName = display,
            mimeType = mimeType,
            sizeBytes = copied.length(),
            extractedText = extractedText
        )
    }

    /**
     * Prüft direkt am URI-Stream anhand der ersten 8 Magic Bytes, ob es ein OLE2 Compound Document ist
     * (.doc, .xls, .ppt alter Binärstandard).
     */
    private fun isOle2Uri(context: Context, uri: Uri): Boolean {
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val header = ByteArray(8)
                val read = input.read(header)
                if (read < 8) return false
                // OLE2 magic bytes: D0 CF 11 E0 A1 B1 1A E1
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

    private fun showToast(context: Context, message: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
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

    fun promptTextFor(context: Context, attachment: Attachment, maxChars: Int): String? {
        attachment.extractedText?.takeIf { it.isNotBlank() }?.let { return it.take(maxChars) }
        val file = findAttachmentFile(context, attachment.fileName)?.takeIf { it.exists() } ?: return null
        return readTextFromFile(file, maxChars)
    }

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
        } catch (_: Exception) {}
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun calculateInSampleSize(width: Int, height: Int): Int {
        var sample = 1
        val maxSide = maxOf(width, height)
        while (maxSide / (sample * 2) >= THUMBNAIL_MAX_DIMENSION && sample * 2 <= 16) {
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }

    private fun scaleToMaxDimension(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = w.toFloat() / h.toFloat()
        val (newW, newH) = if (w > h) {
            maxDim to (maxDim / ratio).toInt()
        } else {
            (maxDim * ratio).toInt() to maxDim
        }
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun readExifRotation(context: Context, uri: Uri): Int {
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val exif = android.media.ExifInterface(input)
                when (exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL)) {
                    android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        } catch (_: Exception) { 0 }
    }

    private fun rotateBitmap(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val matrix = android.graphics.Matrix().apply { postRotate(degrees.toFloat()) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }
}
