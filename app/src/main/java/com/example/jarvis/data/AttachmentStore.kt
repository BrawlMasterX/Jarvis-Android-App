package com.example.jarvis.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import com.example.jarvis.model.Attachment
import com.example.jarvis.model.AttachmentType
import com.example.jarvis.util.FileUtil
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Verwaltet Anhänge (Fotos/Dateien) im internen Storage:
 * `filesDir/attachments/<sessionId>/<fileName>`.
 *
 * Fotos werden SOFORT beim Auswählen komprimiert (longest edge 1280 px,
 * JPEG-Qualität 80) — wie bei ChatGPT/Gemini fühlt sich der Upload dadurch
 * sofort "fertig" an und der Kontext bleibt klein.
 */
object AttachmentStore {

    private const val TAG = "AttachmentStore"

    /** Weiches Limit pro Datei (20 MB, wie ChatGPT). */
    const val MAX_FILE_SIZE_BYTES = 20L * 1024 * 1024

    /** längste Bildkante nach Kompression. */
    private const val MAX_IMAGE_DIMENSION = 1280

    /** JPEG-Qualität nach Kompression. */
    private const val JPEG_QUALITY = 80

    /** Maximale Länge des persistierten Text-Extrakts (Zeichen). */
    private const val MAX_EXTRACTED_TEXT_CHARS = 2000

    /** Datei-Endungen, deren Inhalt als Textextrakt gelesen wird. */
    private val TEXT_EXTENSIONS = setOf(
        "txt", "md", "csv", "tsv", "json", "xml", "log", "kt", "kts", "java",
        "py", "js", "ts", "html", "css", "yml", "yaml", "toml", "properties", "sql"
    )

    // --- Verzeichnis / Dateizugriff ---

    fun attachmentsDir(context: Context, sessionId: String): File =
        File(context.filesDir, "attachments/$sessionId").apply { mkdirs() }

    fun attachmentFile(context: Context, sessionId: String, fileName: String): File =
        File(attachmentsDir(context, sessionId), fileName)

    /** Sucht eine Anhang-Datei über alle Session-Ordner hinweg (Robustheit bei Chat-History). */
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

    /** Liefert den Anhang als Base64-String (ohne Zeilenumbrüche) für Engine-Payloads. */
    fun readBase64(context: Context, sessionId: String, fileName: String): String? = try {
        val file = attachmentFile(context, sessionId, fileName)
        if (file.exists() && file.length() > 0) {
            android.util.Base64.encodeToString(file.readBytes(), android.util.Base64.NO_WRAP)
        } else null
    } catch (e: Exception) {
        Log.w(TAG, "Base64-Lesen von $fileName fehlgeschlagen", e)
        null
    }

    fun readText(context: Context, sessionId: String, fileName: String, maxChars: Int = MAX_EXTRACTED_TEXT_CHARS): String? = try {
        val file = attachmentFile(context, sessionId, fileName)
        if (file.exists() && file.length() <= MAX_FILE_SIZE_BYTES) {
            file.readText().take(maxChars)
        } else null
    } catch (e: Exception) {
        Log.w(TAG, "Textlesen von $fileName fehlgeschlagen", e)
        null
    }

    /** Löscht alle Anhänge einer Session (beim Löschen der Session aufrufen). */
    fun deleteSessionAttachments(context: Context, sessionId: String) {
        try {
            attachmentsDir(context, sessionId).deleteRecursively()
        } catch (e: Exception) {
            Log.w(TAG, "Pruning von attachments/$sessionId fehlgeschlagen", e)
        }
    }

    /** Löscht einen einzelnen Anhang, wenn die zugehörige Nachricht gelöscht wurde. */
    fun deleteAttachment(context: Context, sessionId: String, attachment: Attachment) {
        try {
            attachmentFile(context, sessionId, attachment.fileName).delete()
        } catch (e: Exception) {
            Log.w(TAG, "Löschen von Anhang ${attachment.fileName} fehlgeschlagen", e)
        }
    }

    /** Löscht verwaiste Anhang-Dateien, deren Session nicht mehr existiert. */
    fun pruneOrphanedAttachments(context: Context, existingSessionIds: Set<String>) {
        try {
            val root = File(context.filesDir, "attachments")
            root?.listFiles()?.forEach { dir ->
                if (dir.isDirectory && dir.name !in existingSessionIds) {
                    dir.deleteRecursively()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Prune verwaister Anhänge fehlgeschlagen", e)
        }
    }

    // --- Foto: Import + Kompression ---

    /**
     * Lädt ein Foto von [uri], korrigiert die EXIF-Rotation, skaliert auf
     * [MAX_IMAGE_DIMENSION] px longest edge ab und speichert es als JPEG
     * (Qualität [JPEG_QUALITY]) im Anhangs-Verzeichnis der Session.
     */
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

            val scaled = scaleToMaxDimension(rotated, MAX_IMAGE_DIMENSION)
            if (scaled !== source && scaled !== rotated) {
                rotated.recycle()
            }
            source.recycle()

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
                width = scaled.width,
                height = scaled.height
            )
        } catch (e: Exception) {
            Log.e(TAG, "Foto-Import von $uri fehlgeschlagen", e)
            null
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int): Int {
        var sample = 1
        val maxSide = maxOf(width, height)
        while (maxSide / (sample * 2) >= MAX_IMAGE_DIMENSION && sample * 2 <= 16) {
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }

    private fun scaleToMaxDimension(bitmap: Bitmap, maxDim: Int): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= maxDim) return bitmap
        val ratio = maxDim.toDouble() / longest
        val newW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    /**
     * Importiert ein bereits dekodiertes [bitmap] (z.B. vom Kamera-Contract
     * TakePicturePreview): identische Kompressions-Pipeline wie [importPhoto].
     */
    fun importPhotoBitmap(context: Context, sessionId: String, bitmap: Bitmap): Attachment? {
        return try {
            val scaled = scaleToMaxDimension(bitmap, MAX_IMAGE_DIMENSION)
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
                width = scaled.width,
                height = scaled.height
            )
        } catch (e: Exception) {
            Log.e(TAG, "Kamera-Foto-Import fehlgeschlagen", e)
            null
        }
    }

    private fun readExifRotation(context: Context, uri: Uri): Int = try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            when (ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } ?: 0
    } catch (_: Exception) {
        0
    }

    private fun rotateBitmap(bitmap: Bitmap, degrees: Int): Bitmap {
        val matrix = android.graphics.Matrix().apply { postRotate(degrees.toFloat()) }
        val rotated = android.graphics.Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        bitmap.recycle()
        return rotated
    }

    // --- Datei: Import ---

    /**
     * Kopiert eine Datei in den internen Storage. [FileUtil] übernimmt den
     * eigentlichen Copy; Größenlimit und Text-Extrakt werden hier geprüft.
     */
    fun importFile(context: Context, sessionId: String, uri: Uri): Attachment? {
        val mimeType = context.contentResolver.getType(uri)
        val display = resolveDisplayName(context, uri) ?: "datei"

        val size = try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: -1L
        } catch (_: Exception) {
            -1L
        }
        if (size > MAX_FILE_SIZE_BYTES) {
            Log.w(TAG, "Datei $display ist zu groß (${size} Bytes) — Limit ${MAX_FILE_SIZE_BYTES}")
            return null
        }

        val fileName = "${UUID.randomUUID()}_${sanitizeFileName(display)}"
        val copied = FileUtil.copyUriToInternalStorage(
            context = context,
            uri = uri,
            fileName = "attachments/$sessionId/$fileName",
            onProgress = null
        ) ?: return null

        val extractedText = if (isTextLike(display, mimeType)) {
            readText(context, sessionId, fileName)
        } else null

        return Attachment(
            type = AttachmentType.FILE,
            fileName = copied.name,
            originalName = display,
            mimeType = mimeType,
            sizeBytes = copied.length(),
            extractedText = extractedText
        )
    }

    private fun isTextLike(fileName: String, mimeType: String?): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext in TEXT_EXTENSIONS) return true
        val mime = mimeType?.lowercase() ?: return false
        return mime.startsWith("text/") || mime.contains("json") || mime.contains("xml") || mime.contains("csv")
    }

    private fun sanitizeFileName(name: String): String =
        name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(64).ifBlank { "file" }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        // 1) provider-Auflösung (Display-Name des Dokuments)
        try {
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) return c.getString(0)
            }
        } catch (_: Exception) {
        }
        // 2) Fallback: letzter Pfadabschnitt
        return uri.lastPathSegment?.substringAfterLast('/')
    }
}