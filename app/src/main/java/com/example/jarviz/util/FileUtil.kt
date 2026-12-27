package com.example.jarviz.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

object FileUtil {
    private const val TAG = "FileUtil"

    /**
     * Copies a file from a [Uri] to the app's internal [Context.filesDir] with optional progress callback.
     * 
     * @param context The application context.
     * @param uri The URI of the source file.
     * @param fileName The desired name of the file in internal storage.
     * @param onProgress Callback receiving progress float from 0.0 to 1.0.
     * @return The [File] object pointing to the copied file, or null if the operation failed.
     */
    fun copyUriToInternalStorage(
        context: Context,
        uri: Uri,
        fileName: String,
        onProgress: ((Float) -> Unit)? = null
    ): File? {
        val destinationFile = File(context.filesDir, fileName)
        return try {
            // Elternordner sicher anlegen — sonst schlägt der allererste
            // Datei-Import fehl, wenn filesDir/attachments/<sessionId>/ noch
            // nicht existiert (FileNotFound-Bug beim Datei-Upload).
            destinationFile.parentFile?.mkdirs()
            var totalBytes = -1L
            try {
                val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                totalBytes = pfd?.statSize ?: -1L
                pfd?.close()
            } catch (e: Exception) {
                Log.w(TAG, "Could not determine file size for $uri", e)
            }

            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                FileOutputStream(destinationFile).use { outputStream ->
                    val buffer = ByteArray(64 * 1024) // 64KB buffer
                    var bytesWritten = 0L
                    var read: Int
                    var lastReportedProgress = -1f

                    while (inputStream.read(buffer).also { read = it } >= 0) {
                        outputStream.write(buffer, 0, read)
                        bytesWritten += read

                        if (totalBytes > 0 && onProgress != null) {
                            val progress = (bytesWritten.toDouble() / totalBytes.toDouble()).coerceIn(0.0, 1.0).toFloat()
                            if (progress - lastReportedProgress >= 0.01f || progress == 1.0f) {
                                lastReportedProgress = progress
                                onProgress(progress)
                            }
                        }
                    }
                }
            }
            onProgress?.invoke(1.0f)
            Log.d(TAG, "Successfully copied $uri to ${destinationFile.absolutePath}")
            destinationFile
        } catch (e: Exception) {
            Log.e(TAG, "Failed to copy file from $uri to internal storage", e)
            // Halbe/inkonsistente Zieldatei nicht zurücklassen — der Aufrufer
            // bekommt sonst eine "erfolgreiche" Datei, die nie vollständig geschrieben wurde.
            runCatching { if (destinationFile.exists()) destinationFile.delete() }
            null
        }
    }

    /**
     * Öffnet eine Datei aus dem internen App-Storage in einer externen App
     * (Viewer) per [Intent.ACTION_VIEW]. Dateien in [Context.filesDir] sind
     * privat — daher wird eine [FileProvider]-URI mit temporärem
     * Lese-Zugriffsrecht für die Ziel-App ausgestellt.
     *
     * @param mimeType echter MIME-Typ des Anhangs (z.B. "application/pdf");
     *                 sonst wird ein Typ-Unabhängiger Picker (*&#47;*) genutzt.
     */
    fun openFileExternally(context: Context, file: File, mimeType: String?) {
        if (!file.exists()) {
            Toast.makeText(context, "Datei nicht gefunden", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        try {
            context.startActivity(buildViewIntent(uri, mimeType ?: "*/*"))
        } catch (_: ActivityNotFoundException) {
            // Fallback: Typ-Unabhängigen Intent versuchen (manche Viewer ignorieren MIME-Typen)
            try {
                context.startActivity(buildViewIntent(uri, "*/*"))
            } catch (e: Exception) {
                Log.w(TAG, "Keine App zum Öffnen von ${file.name}", e)
                Toast.makeText(context, "Keine App zum Öffnen dieser Datei verfügbar", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun buildViewIntent(uri: Uri, mimeType: String): Intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mimeType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
