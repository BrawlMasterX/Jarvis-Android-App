package com.example.jarvis.util

import android.content.Context
import android.net.Uri
import android.util.Log
import java.io.File
import java.io.FileOutputStream

object FileUtil {
    private const val TAG = "FileUtil"

    /**
     * Copies a file from a [Uri] to the app's internal [Context.filesDir].
     * 
     * @param context The application context.
     * @param uri The URI of the source file.
     * @param fileName The desired name of the file in internal storage.
     * @return The [File] object pointing to the copied file, or null if the operation failed.
     */
    fun copyUriToInternalStorage(context: Context, uri: Uri, fileName: String): File? {
        return try {
            val destinationFile = File(context.filesDir, fileName)
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                FileOutputStream(destinationFile).use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            }
            Log.d(TAG, "Successfully copied $uri to ${destinationFile.absolutePath}")
            destinationFile
        } catch (e: Exception) {
            Log.e(TAG, "Failed to copy file from $uri to internal storage", e)
            null
        }
    }
}
