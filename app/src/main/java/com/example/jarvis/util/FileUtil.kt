package com.example.jarvis.util

import android.content.Context
import android.net.Uri
import android.util.Log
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
        return try {
            val destinationFile = File(context.filesDir, fileName)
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
            null
        }
    }
}
