package com.example.jarvis

import android.content.SharedPreferences
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Status der KI-Modell-Engine für die UI-Statusanzeige und RAM-Verwaltung.
 */
enum class ModelEngineState {
    UNLOADED,   // Grauer Punkt: Nicht im RAM (wird bei nächster Nachricht geladen)
    LOADING,    // Gelber Punkt: Wird in den RAM/VRAM geladen
    LOADED,     // Grüner Punkt: Modell ist aktiv im RAM/VRAM geladen
    REMOTE,     // Blauer Punkt: Remote Server (Ollama / Jarvis PC)
    SIMULATION  // Violetter/Grauer Punkt: Simulations-Modus
}

data class ModelStatusInfo(
    val state: ModelEngineState = ModelEngineState.SIMULATION,
    val modelName: String = "Simulations-Modus",
    val remainingSeconds: Int = -1,
    val isRemote: Boolean = false,
    val systemMemoryInfo: String = ""
) {
    val formattedRemainingTime: String
        get() {
            if (remainingSeconds < 0) return ""
            val min = remainingSeconds / 60
            val sec = remainingSeconds % 60
            return String.format(Locale.getDefault(), "%02d:%02d", min, sec)
        }
}

/**
 * Basisklasse für alle KI-Modell-Typen im ModelManager (Vererbung via sealed class).
 * Jedes Modell kapselt eigene Eigenschaften, Persistenz (Speichern/Laden) und Erstellung.
 */
sealed class ModelInfo {
    abstract val id: String
    abstract val name: String
    abstract val customName: String?
    abstract val description: String?
    /** Ob dieses Modell Thinking/Reasoning unterstützt (wird in den Modell-Einstellungen gewählt). */
    abstract val supportsThinking: Boolean
    abstract val supportsFileUploads: Boolean
    abstract val supportsVision: Boolean
    abstract val addedDate: Long

    val displayName: String
        get() = if (!customName.isNullOrBlank()) customName!! else name

    abstract val formattedSize: String
    abstract val typeKey: String

    val isSimulation: Boolean
        get() = this is Simulation

    val isRemote: Boolean
        get() = this is Ollama || this is JarvisPc

    val formattedDate: String
        get() {
            if (addedDate <= 0) return ""
            val sdf = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
            return sdf.format(Date(addedDate))
        }

    open fun saveToPrefs(prefs: SharedPreferences, key: String) {
        val editor = prefs.edit()
        editor.putString("meta_model_type_$key", typeKey)
        val cName = customName
        if (!cName.isNullOrBlank()) editor.putString("meta_name_$key", cName.trim()) else editor.remove("meta_name_$key")
        val desc = description
        if (!desc.isNullOrBlank()) editor.putString("meta_desc_$key", desc.trim()) else editor.remove("meta_desc_$key")
        editor.putBoolean("meta_files_$key", supportsFileUploads)
        editor.putBoolean("meta_vision_$key", supportsVision)
        editor.putBoolean("meta_thinking_$key", supportsThinking)
        if (addedDate > 0) editor.putLong("meta_added_date_$key", addedDate)
        editor.apply()
    }

    companion object {
        fun fromFile(file: File): Local {
            val name = file.nameWithoutExtension
            val size = file.length()
            val addedDate = file.lastModified()

            return Local(
                id = file.absolutePath,
                name = name,
                path = file.absolutePath,
                sizeBytes = size,
                addedDate = addedDate
            )
        }

        fun fromPrefs(path: String, prefs: SharedPreferences): ModelInfo? {
            val key = path.hashCode().toString()
            val typeStr = prefs.getString("meta_model_type_$key", null) ?: run {
                val file = File(path)
                if (file.exists()) "local" else null
            } ?: return null

            val customName = prefs.getString("meta_name_$key", null)
            val description = prefs.getString("meta_desc_$key", null)
            val supportsFileUploads = prefs.getBoolean("meta_files_$key", false)
            val supportsVision = prefs.getBoolean("meta_vision_$key", false)
            val supportsThinking = prefs.getBoolean("meta_thinking_$key", false)
            val addedDate = prefs.getLong("meta_added_date_$key", 0L)

            return when (typeStr) {
                "local" -> {
                    val file = File(path)
                    val size = if (file.exists()) file.length() else 0L
                    val finalAddedDate = if (addedDate > 0) addedDate else if (file.exists()) file.lastModified() else 0L
                    Local(
                        id = path,
                        name = file.nameWithoutExtension.ifBlank { path },
                        customName = customName,
                        path = path,
                        sizeBytes = size,
                        description = description,
                        supportsFileUploads = supportsFileUploads,
                        supportsVision = supportsVision,
                        supportsThinking = supportsThinking,
                        addedDate = finalAddedDate
                    )
                }
                "ollama" -> {
                    val remoteUrl = prefs.getString("meta_remote_url_$key", "") ?: ""
                    val remoteModelName = prefs.getString("meta_remote_model_$key", null)
                    Ollama(
                        id = path,
                        name = customName ?: remoteModelName ?: remoteUrl,
                        customName = customName,
                        url = remoteUrl,
                        modelName = remoteModelName,
                        description = description,
                        supportsFileUploads = supportsFileUploads,
                        supportsVision = supportsVision,
                        supportsThinking = supportsThinking,
                        addedDate = addedDate
                    )
                }
                "jarvisPC" -> {
                    val remoteUrl = prefs.getString("meta_remote_url_$key", "") ?: ""
                    JarvisPc(
                        id = path,
                        name = customName ?: "Jarvis PC",
                        customName = customName,
                        url = remoteUrl,
                        description = description,
                        supportsFileUploads = supportsFileUploads,
                        supportsVision = supportsVision,
                        supportsThinking = supportsThinking,
                        addedDate = addedDate
                    )
                }
                "chain" -> {
                    val chainPathsStr = prefs.getString("meta_chain_paths_$key", "") ?: ""
                    val modelPaths = chainPathsStr.split(",").filter { it.isNotBlank() }
                    Chain(
                        id = path,
                        name = customName ?: "Modell-Kette (${modelPaths.size})",
                        customName = customName,
                        modelPaths = modelPaths,
                        description = description,
                        supportsFileUploads = supportsFileUploads,
                        supportsVision = supportsVision,
                        supportsThinking = supportsThinking,
                        addedDate = addedDate
                    )
                }
                else -> null
            }
        }
    }

    data class Local(
        override val id: String,
        override val name: String,
        override val customName: String? = null,
        val path: String,
        val sizeBytes: Long,
        override val description: String? = null,
        override val supportsFileUploads: Boolean = false,
        override val supportsVision: Boolean = false,
        override val supportsThinking: Boolean = false,
        override val addedDate: Long = 0L
    ) : ModelInfo() {
        override val formattedSize: String
            get() {
                val gb = sizeBytes / (1024.0 * 1024.0 * 1024.0)
                return String.format(Locale.getDefault(), "%.2f GB", gb)
            }

        override val typeKey: String = "local"
    }

    data class Ollama(
        override val id: String,
        override val name: String,
        override val customName: String? = null,
        val url: String,
        val modelName: String? = null,
        override val description: String? = null,
        override val supportsFileUploads: Boolean = false,
        override val supportsVision: Boolean = false,
        override val supportsThinking: Boolean = false,
        override val addedDate: Long = 0L
    ) : ModelInfo() {
        override val formattedSize: String = "Remote (Ollama)"
        override val typeKey: String = "ollama"

        override fun saveToPrefs(prefs: SharedPreferences, key: String) {
            super.saveToPrefs(prefs, key)
            prefs.edit()
                .putString("meta_remote_url_$key", url)
                .putString("meta_remote_model_$key", modelName)
                .apply()
        }
    }

    data class JarvisPc(
        override val id: String,
        override val name: String,
        override val customName: String? = null,
        val url: String,
        override val description: String? = null,
        override val supportsFileUploads: Boolean = false,
        override val supportsVision: Boolean = false,
        override val supportsThinking: Boolean = false,
        override val addedDate: Long = 0L
    ) : ModelInfo() {
        override val formattedSize: String = "Remote (Jarvis PC)"
        override val typeKey: String = "jarvisPC"

        override fun saveToPrefs(prefs: SharedPreferences, key: String) {
            super.saveToPrefs(prefs, key)
            prefs.edit()
                .putString("meta_remote_url_$key", url)
                .apply()
        }
    }

    data class Chain(
        override val id: String,
        override val name: String,
        override val customName: String? = null,
        val modelPaths: List<String>,
        override val description: String? = null,
        override val supportsFileUploads: Boolean = false,
        override val supportsVision: Boolean = false,
        override val supportsThinking: Boolean = false,
        override val addedDate: Long = 0L
    ) : ModelInfo() {
        override val formattedSize: String = "Modell-Kette (${modelPaths.size})"
        override val typeKey: String = "chain"

        override fun saveToPrefs(prefs: SharedPreferences, key: String) {
            super.saveToPrefs(prefs, key)
            prefs.edit()
                .putString("meta_chain_paths_$key", modelPaths.joinToString(","))
                .apply()
        }
    }

    object Simulation : ModelInfo() {
        override val id: String = "simulation"
        override val name: String = "Simulations-Modus"
        override val customName: String? = null
        override val description: String? = "Simulierte KI für Testzwecke ohne lokales Modell oder Server"
        override val supportsFileUploads: Boolean = true
        override val supportsVision: Boolean = true
        override val supportsThinking: Boolean = false
        override val addedDate: Long = 0L
        override val formattedSize: String = "Intern"
        override val typeKey: String = "simulation"
    }
}
