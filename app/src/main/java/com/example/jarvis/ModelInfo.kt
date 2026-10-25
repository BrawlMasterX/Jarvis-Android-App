package com.example.jarvis

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Repräsentiert ein KI-Modell mit allen erweiterten Metadaten und Fähigkeiten.
 */
data class ModelInfo(
    val id: String,
    val name: String,
    val customName: String? = null,
    val path: String,
    val sizeBytes: Long = 0L,
    val addedDate: Long = System.currentTimeMillis(),
    val isSimulation: Boolean = false,
    val isRemote: Boolean = false,
    val remoteUrl: String? = null,
    val remoteModelName: String? = null,
    val apiKey: String? = null,
    val description: String? = null,
    val supportsThinking: Boolean = false,
    val supportsFileUploads: Boolean = false,
    val supportsVision: Boolean = false
) {
    val displayName: String
        get() = if (!customName.isNullOrBlank()) customName else name

    val formattedSize: String
        get() {
            if (isSimulation) return "Prototyp"
            if (isRemote) return "Remote Link (${remoteUrl?.take(25) ?: "Ollama"})"
            if (sizeBytes <= 0) return ""
            val gb = sizeBytes / (1024.0 * 1024.0 * 1024.0)
            return if (gb >= 1.0) {
                String.format(Locale.getDefault(), "%.2f GB", gb)
            } else {
                val mb = sizeBytes / (1024.0 * 1024.0)
                String.format(Locale.getDefault(), "%.1f MB", mb)
            }
        }

    val formattedDate: String
        get() {
            if (addedDate <= 0) return ""
            val sdf = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
            return sdf.format(Date(addedDate))
        }

    companion object {
        val SIMULATION = ModelInfo(
            id = "simulation_mode",
            name = "Simulation",
            customName = "Simulations-Modus",
            path = "",
            isSimulation = true,
            description = "Schneller Prototyp-Modus ohne lokales GGUF Modell",
            supportsThinking = true,
            supportsFileUploads = true,
            supportsVision = false
        )

        fun fromFile(file: File): ModelInfo {
            val nameWithoutExtension = file.name.substringBeforeLast('.')
            return ModelInfo(
                id = file.absolutePath,
                name = nameWithoutExtension,
                path = file.absolutePath,
                sizeBytes = if (file.exists()) file.length() else 0L,
                addedDate = if (file.exists()) file.lastModified() else System.currentTimeMillis(),
                isSimulation = false
            )
        }
    }
}
