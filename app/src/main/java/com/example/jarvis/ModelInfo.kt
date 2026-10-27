package com.example.jarvis

import android.content.SharedPreferences
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Strategien für die Titelgenerierung eines Modells.
 */
enum class TitleStrategy {
    BACKGROUND_CALL, // Titel über separaten Hintergrund-API-Call generieren
    INLINE_TOOL,     // KI setzt Titel direkt über Inline-Tool-Tag <set:title>
    SIMPLE           // Einfaches Kürzen des Texts (fallback)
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
    abstract val supportsThinking: Boolean
    abstract val supportsFileUploads: Boolean
    abstract val supportsVision: Boolean
    abstract val addedDate: Long

    abstract val titleTiming: String // "during" (während der Antwort) oder "after" (nach der Antwort)
    abstract val titleModelPath: String? // "__self__", "__simple__", oder Pfad/ID eines spezifischen Modells

    val titleStrategy: TitleStrategy
        get() = when {
            titleModelPath == "__simple__" -> TitleStrategy.SIMPLE
            titleTiming == "during" -> TitleStrategy.BACKGROUND_CALL
            else -> TitleStrategy.INLINE_TOOL
        }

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
        editor.putBoolean("meta_thinking_$key", supportsThinking)
        editor.putBoolean("meta_files_$key", supportsFileUploads)
        editor.putBoolean("meta_vision_$key", supportsVision)
        editor.putLong("meta_added_date_$key", addedDate)

        editor.putString("meta_title_timing_$key", titleTiming)
        val tPath = titleModelPath
        if (!tPath.isNullOrBlank()) editor.putString("meta_title_model_$key", tPath.trim()) else editor.remove("meta_title_model_$key")

        editor.apply()
    }

    data class Simulation(
        override val id: String = "simulation_mode",
        override val name: String = "Simulation",
        override val customName: String? = "Simulations-Modus",
        override val description: String? = "Schneller Prototyp-Modus ohne lokales GGUF Modell",
        override val supportsThinking: Boolean = true,
        override val supportsFileUploads: Boolean = true,
        override val supportsVision: Boolean = false,
        override val addedDate: Long = 0L,
        override val titleTiming: String = "during",
        override val titleModelPath: String? = "__simple__"
    ) : ModelInfo() {
        override val formattedSize: String = "Prototyp"
        override val typeKey: String = "simulation"
        override fun saveToPrefs(prefs: SharedPreferences, key: String) {}
    }

    data class Local(
        override val id: String,
        override val name: String,
        override val customName: String? = null,
        val path: String,
        val sizeBytes: Long = 0L,
        override val description: String? = null,
        override val supportsThinking: Boolean = false,
        override val supportsFileUploads: Boolean = false,
        override val supportsVision: Boolean = false,
        override val addedDate: Long = System.currentTimeMillis(),
        override val titleTiming: String = "after",
        override val titleModelPath: String? = "__self__"
    ) : ModelInfo() {
        override val formattedSize: String
            get() {
                if (sizeBytes <= 0) return "Lokal"
                val gb = sizeBytes / (1024.0 * 1024.0 * 1024.0)
                return if (gb >= 1.0) {
                    String.format(Locale.getDefault(), "Lokal • %.2f GB", gb)
                } else {
                    val mb = sizeBytes / (1024.0 * 1024.0)
                    String.format(Locale.getDefault(), "Lokal • %.1f MB", mb)
                }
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
        override val supportsThinking: Boolean = false,
        override val supportsFileUploads: Boolean = false,
        override val supportsVision: Boolean = false,
        override val addedDate: Long = System.currentTimeMillis(),
        override val titleTiming: String = "during",
        override val titleModelPath: String? = "__self__"
    ) : ModelInfo() {
        override val formattedSize: String = "Ollama"
        override val typeKey: String = "ollama"

        override fun saveToPrefs(prefs: SharedPreferences, key: String) {
            super.saveToPrefs(prefs, key)
            val editor = prefs.edit()
            editor.putString("meta_remote_url_$key", url.trim())
            if (!modelName.isNullOrBlank()) editor.putString("meta_remote_model_$key", modelName.trim()) else editor.remove("meta_remote_model_$key")
            editor.apply()
        }

        companion object {
            fun fromPrefs(path: String, prefs: SharedPreferences, key: String): Ollama? {
                val url = prefs.getString("meta_remote_url_$key", "") ?: ""
                if (url.isBlank()) return null
                val modelName = prefs.getString("meta_remote_model_$key", null)
                val customName = prefs.getString("meta_name_$key", null)
                val description = prefs.getString("meta_desc_$key", null)
                val supportsThinking = prefs.getBoolean("meta_thinking_$key", false)
                val supportsFileUploads = prefs.getBoolean("meta_files_$key", false)
                val supportsVision = prefs.getBoolean("meta_vision_$key", false)
                val addedDate = prefs.getLong("meta_added_date_$key", System.currentTimeMillis())

                val titleTiming = prefs.getString("meta_title_timing_$key", "during") ?: "during"
                val titleModelPath = prefs.getString("meta_title_model_$key", "__self__")

                val name = if (!customName.isNullOrBlank()) customName else if (!modelName.isNullOrBlank()) modelName else url

                return Ollama(
                    id = path,
                    name = name,
                    customName = customName,
                    url = url,
                    modelName = modelName,
                    description = description,
                    supportsThinking = supportsThinking,
                    supportsFileUploads = supportsFileUploads,
                    supportsVision = supportsVision,
                    addedDate = addedDate,
                    titleTiming = titleTiming,
                    titleModelPath = titleModelPath
                )
            }
        }
    }

    data class JarvisPc(
        override val id: String,
        override val name: String,
        override val customName: String? = null,
        val url: String,
        override val description: String? = null,
        override val supportsThinking: Boolean = false,
        override val supportsFileUploads: Boolean = false,
        override val supportsVision: Boolean = false,
        override val addedDate: Long = System.currentTimeMillis(),
        override val titleTiming: String = "during",
        override val titleModelPath: String? = "__self__"
    ) : ModelInfo() {
        override val formattedSize: String = "Jarvis PC"
        override val typeKey: String = "jarvisPC"

        override fun saveToPrefs(prefs: SharedPreferences, key: String) {
            super.saveToPrefs(prefs, key)
            val editor = prefs.edit()
            editor.putString("meta_remote_url_$key", url.trim())
            editor.apply()
        }

        companion object {
            fun fromPrefs(path: String, prefs: SharedPreferences, key: String): JarvisPc? {
                val url = prefs.getString("meta_remote_url_$key", "") ?: ""
                if (url.isBlank()) return null
                val customName = prefs.getString("meta_name_$key", null)
                val description = prefs.getString("meta_desc_$key", null)
                val supportsThinking = prefs.getBoolean("meta_thinking_$key", false)
                val supportsFileUploads = prefs.getBoolean("meta_files_$key", false)
                val supportsVision = prefs.getBoolean("meta_vision_$key", false)
                val addedDate = prefs.getLong("meta_added_date_$key", System.currentTimeMillis())

                val titleTiming = prefs.getString("meta_title_timing_$key", "during") ?: "during"
                val titleModelPath = prefs.getString("meta_title_model_$key", "__self__")

                val name = if (!customName.isNullOrBlank()) customName else url

                return JarvisPc(
                    id = path,
                    name = name,
                    customName = customName,
                    url = url,
                    description = description,
                    supportsThinking = supportsThinking,
                    supportsFileUploads = supportsFileUploads,
                    supportsVision = supportsVision,
                    addedDate = addedDate,
                    titleTiming = titleTiming,
                    titleModelPath = titleModelPath
                )
            }
        }
    }

    data class Chain(
        override val id: String,
        override val name: String,
        override val customName: String? = null,
        val modelPaths: List<String>,
        override val description: String? = null,
        override val supportsThinking: Boolean = false,
        override val supportsFileUploads: Boolean = false,
        override val supportsVision: Boolean = false,
        override val addedDate: Long = System.currentTimeMillis(),
        override val titleTiming: String = "after",
        override val titleModelPath: String? = "__self__"
    ) : ModelInfo() {
        override val formattedSize: String
            get() = "Kette (${modelPaths.size} Modelle)"
        override val typeKey: String = "chain"

        override fun saveToPrefs(prefs: SharedPreferences, key: String) {
            super.saveToPrefs(prefs, key)
            val editor = prefs.edit()
            editor.putString("meta_chain_paths_$key", modelPaths.joinToString(","))
            editor.apply()
        }

        companion object {
            fun fromPrefs(path: String, prefs: SharedPreferences, key: String): Chain? {
                val pathsStr = prefs.getString("meta_chain_paths_$key", "") ?: ""
                val modelPaths = if (pathsStr.isBlank()) emptyList() else pathsStr.split(",").filter { it.isNotBlank() }
                if (modelPaths.isEmpty()) return null
                val customName = prefs.getString("meta_name_$key", null)
                val description = prefs.getString("meta_desc_$key", null)
                val supportsThinking = prefs.getBoolean("meta_thinking_$key", false)
                val supportsFileUploads = prefs.getBoolean("meta_files_$key", false)
                val supportsVision = prefs.getBoolean("meta_vision_$key", false)
                val addedDate = prefs.getLong("meta_added_date_$key", System.currentTimeMillis())

                val titleTiming = prefs.getString("meta_title_timing_$key", "after") ?: "after"
                val titleModelPath = prefs.getString("meta_title_model_$key", "__self__")

                val name = if (!customName.isNullOrBlank()) customName else "Modell-Kette (${modelPaths.size})"

                return Chain(
                    id = path,
                    name = name,
                    customName = customName,
                    modelPaths = modelPaths,
                    description = description,
                    supportsThinking = supportsThinking,
                    supportsFileUploads = supportsFileUploads,
                    supportsVision = supportsVision,
                    addedDate = addedDate,
                    titleTiming = titleTiming,
                    titleModelPath = titleModelPath
                )
            }
        }
    }

    companion object {
        val SIMULATION = Simulation()

        fun fromFile(file: File): Local {
            val nameWithoutExtension = file.name.substringBeforeLast('.')
            return Local(
                id = file.absolutePath,
                name = nameWithoutExtension,
                path = file.absolutePath,
                sizeBytes = if (file.exists()) file.length() else 0L,
                addedDate = if (file.exists()) file.lastModified() else System.currentTimeMillis()
            )
        }

        fun fromPrefs(path: String, prefs: SharedPreferences): ModelInfo? {
            val key = path.hashCode().toString()
            val type = prefs.getString("meta_model_type_$key", null)
                ?: if (prefs.getBoolean("meta_is_remote_$key", false)) "ollama" else "local"

            return when (type) {
                "ollama" -> Ollama.fromPrefs(path, prefs, key)
                "jarvisPC" -> JarvisPc.fromPrefs(path, prefs, key)
                "chain" -> Chain.fromPrefs(path, prefs, key)
                else -> {
                    val file = File(path)
                    if (file.exists()) {
                        val base = fromFile(file)
                        val customName = prefs.getString("meta_name_$key", null)
                        val description = prefs.getString("meta_desc_$key", null)
                        val supportsThinking = prefs.getBoolean("meta_thinking_$key", false)
                        val supportsFileUploads = prefs.getBoolean("meta_files_$key", false)
                        val supportsVision = prefs.getBoolean("meta_vision_$key", false)

                        val titleTiming = prefs.getString("meta_title_timing_$key", "after") ?: "after"
                        val titleModelPath = prefs.getString("meta_title_model_$key", "__self__")

                        base.copy(
                            customName = customName,
                            description = description,
                            supportsThinking = supportsThinking,
                            supportsFileUploads = supportsFileUploads,
                            supportsVision = supportsVision,
                            titleTiming = titleTiming,
                            titleModelPath = titleModelPath
                        )
                    } else {
                        null
                    }
                }
            }
        }
    }
}
