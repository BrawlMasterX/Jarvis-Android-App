package com.example.jarvis

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.jarvis.engine.ChatEngine
import com.example.jarvis.engine.LlamaCppChatEngine
import com.example.jarvis.engine.SimulatedChatEngine
import com.example.jarvis.util.FileUtil
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

class ModelManager(private val context: Context) {
    
    private val TAG = "ModelManager"
    private val PREFS_NAME = "ai_model_prefs"
    private val KEY_LAST_MODEL_PATH = "last_used_model_path"
    private val KEY_ALL_MODELS = "all_model_paths"
    private val KEY_TITLE_MODEL_PATH = "title_model_path"
    private val KEY_TITLE_GENERATION_TIMING = "title_generation_timing"
    
    private var localModelPath: String? = null
    private var chatEngine: ChatEngine = SimulatedChatEngine()
    
    // UI State tracking
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _currentModel = MutableStateFlow<ModelInfo>(ModelInfo.SIMULATION)
    val currentModel: StateFlow<ModelInfo> = _currentModel.asStateFlow()

    private val _availableModels = MutableStateFlow<List<ModelInfo>>(emptyList())
    val availableModels: StateFlow<List<ModelInfo>> = _availableModels.asStateFlow()

    private val managerScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var inactivityJob: Job? = null
    
    init {
        refreshAvailableModels()
        loadPersistedModel()
    }

    private fun getModelInfoForFile(file: File): ModelInfo {
        val base = ModelInfo.fromFile(file)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = file.absolutePath.hashCode().toString()

        val customName = prefs.getString("meta_name_$key", null)
        val description = prefs.getString("meta_desc_$key", null)
        val supportsThinking = prefs.getBoolean("meta_thinking_$key", false)
        val supportsFileUploads = prefs.getBoolean("meta_files_$key", false)
        val supportsVision = prefs.getBoolean("meta_vision_$key", false)

        return base.copy(
            customName = customName,
            description = description,
            supportsThinking = supportsThinking,
            supportsFileUploads = supportsFileUploads,
            supportsVision = supportsVision
        )
    }

    fun getSavedModels(): List<ModelInfo> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val paths = prefs.getStringSet(KEY_ALL_MODELS, emptySet()) ?: emptySet()
        return paths.mapNotNull { path ->
            val file = File(path)
            if (file.exists()) {
                getModelInfoForFile(file)
            } else {
                null
            }
        }.sortedBy { it.displayName }
    }

    fun refreshAvailableModels() {
        _availableModels.value = getSavedModels()
    }

    fun updateModelMetadata(
        path: String,
        customName: String?,
        description: String?,
        supportsThinking: Boolean,
        supportsFileUploads: Boolean,
        supportsVision: Boolean
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        val key = path.hashCode().toString()

        if (!customName.isNullOrBlank()) editor.putString("meta_name_$key", customName.trim()) else editor.remove("meta_name_$key")
        if (!description.isNullOrBlank()) editor.putString("meta_desc_$key", description.trim()) else editor.remove("meta_desc_$key")
        editor.putBoolean("meta_thinking_$key", supportsThinking)
        editor.putBoolean("meta_files_$key", supportsFileUploads)
        editor.putBoolean("meta_vision_$key", supportsVision)
        editor.apply()

        refreshAvailableModels()

        if (_currentModel.value.path == path) {
            val file = File(path)
            if (file.exists()) {
                _currentModel.value = getModelInfoForFile(file)
            }
        }
    }

    /**
     * Speichert ein neues Modell.
     */
    suspend fun saveModelUri(
        uri: Uri,
        customName: String? = null,
        description: String? = null,
        supportsThinking: Boolean = false,
        supportsFileUploads: Boolean = false,
        supportsVision: Boolean = false,
        onProgress: ((Float) -> Unit)? = null
    ): Boolean = withContext(Dispatchers.IO) {
        _isLoading.value = true
        try {
            val fileName = getFileName(uri)
            
            // Duplikat-Check anhand des Namens
            val existingModels = getSavedModelPaths()
            if (existingModels.any { File(it).name.equals(fileName, ignoreCase = true) }) {
                Log.w(TAG, "Duplicate model attempted: $fileName")
                _isLoading.value = false
                return@withContext false
            }

            val localFile = FileUtil.copyUriToInternalStorage(context, uri, fileName, onProgress)
            
            if (localFile != null) {
                val newPath = localFile.absolutePath
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                
                // 1. Update Metadaten falls angegeben
                updateModelMetadata(
                    path = newPath,
                    customName = customName,
                    description = description,
                    supportsThinking = supportsThinking,
                    supportsFileUploads = supportsFileUploads,
                    supportsVision = supportsVision
                )

                // 2. Update die Liste aller Modelle
                val allModels = prefs.getStringSet(KEY_ALL_MODELS, emptySet())?.toMutableSet() ?: mutableSetOf()
                allModels.add(newPath)
                
                // 3. Setze dieses Modell als das zuletzt genutzte
                prefs.edit()
                    .putString(KEY_LAST_MODEL_PATH, newPath)
                    .putStringSet(KEY_ALL_MODELS, allModels)
                    .apply()
                
                // 4. Engine wechseln (schon im IO Context)
                localModelPath = newPath
                chatEngine = LlamaCppChatEngine(newPath)
                
                val modelInfo = getModelInfoForFile(localFile)
                _currentModel.value = modelInfo
                refreshAvailableModels()

                resetInactivityTimer()
                Log.d(TAG, "Model saved and switched to: $newPath")
                true
            } else {
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save model", e)
            false
        } finally {
            _isLoading.value = false
        }
    }

    fun getSavedModelPaths(): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_ALL_MODELS, emptySet()) ?: emptySet()
    }

    fun removeModel(path: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val allModels = prefs.getStringSet(KEY_ALL_MODELS, emptySet())?.toMutableSet() ?: mutableSetOf()
        
        if (allModels.remove(path)) {
            // Metadaten löschen
            val key = path.hashCode().toString()
            prefs.edit()
                .remove("meta_name_$key")
                .remove("meta_desc_$key")
                .remove("meta_thinking_$key")
                .remove("meta_files_$key")
                .remove("meta_vision_$key")
                .apply()

            // Datei vom Speicher löschen
            val file = File(path)
            if (file.exists()) {
                val deleted = file.delete()
                Log.d(TAG, "File deleted: $path (Success: $deleted)")
            }

            if (localModelPath == path) {
                localModelPath = null
                chatEngine = SimulatedChatEngine()
                _currentModel.value = ModelInfo.SIMULATION
                resetInactivityTimer()
            }
            
            val lastUsed = prefs.getString(KEY_LAST_MODEL_PATH, null)
            if (lastUsed == path) {
                prefs.edit().remove(KEY_LAST_MODEL_PATH).apply()
            }
            
            prefs.edit().putStringSet(KEY_ALL_MODELS, allModels).apply()
            refreshAvailableModels()
            Log.d(TAG, "Model removed from list: $path")
        }
    }

    suspend fun switchModel(path: String) = withContext(Dispatchers.Default) {
        if (localModelPath == path && !_currentModel.value.isSimulation) return@withContext

        _isLoading.value = true
        try {
            val file = File(path)
            if (file.exists()) {
                localModelPath = path
                chatEngine = LlamaCppChatEngine(path)
                
                val modelInfo = getModelInfoForFile(file)
                _currentModel.value = modelInfo

                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.edit().putString(KEY_LAST_MODEL_PATH, path).apply()

                resetInactivityTimer()
                Log.d(TAG, "Switched to model: $path")
            } else {
                Log.e(TAG, "Model file not found: $path")
                switchToSimulation()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to switch to model: $path", e)
            chatEngine = SimulatedChatEngine()
            localModelPath = null
            _currentModel.value = ModelInfo.SIMULATION
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun switchToSimulation() = withContext(Dispatchers.Default) {
        _isLoading.value = true
        try {
            localModelPath = null
            chatEngine = SimulatedChatEngine()
            _currentModel.value = ModelInfo.SIMULATION

            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().remove(KEY_LAST_MODEL_PATH).apply()

            resetInactivityTimer()
            Log.d(TAG, "Switched to Simulation mode")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to switch to simulation mode", e)
        } finally {
            _isLoading.value = false
        }
    }

    private fun resetInactivityTimer() {
        inactivityJob?.cancel()
        inactivityJob = managerScope.launch {
            delay(5 * 60 * 1000) // 5 minutes
            unloadModel()
        }
    }

    private fun unloadModel() {
        if (localModelPath != null) {
            Log.d(TAG, "Inactivity detected. Unloading model to save RAM.")
            chatEngine = SimulatedChatEngine()
            localModelPath = null
            _currentModel.value = ModelInfo.SIMULATION
        }
    }

    fun getLocalModelName(): String? {
        val current = _currentModel.value
        return if (current.isSimulation) null else current.displayName
    }

    fun getModelDisplayName(): String {
        return _currentModel.value.displayName
    }

    private fun loadPersistedModel() {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val path = prefs.getString(KEY_LAST_MODEL_PATH, null)
        
        if (path != null && File(path).exists()) {
            localModelPath = path
            val file = File(path)
            _currentModel.value = getModelInfoForFile(file)
            managerScope.launch {
                _isLoading.value = true
                try {
                    chatEngine = LlamaCppChatEngine(path)
                    Log.d(TAG, "Model path loaded from prefs: $path")
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to load persisted model: $path", e)
                    chatEngine = SimulatedChatEngine()
                    localModelPath = null
                    _currentModel.value = ModelInfo.SIMULATION
                } finally {
                    _isLoading.value = false
                }
            }
        } else {
            chatEngine = SimulatedChatEngine()
            _currentModel.value = ModelInfo.SIMULATION
            Log.d(TAG, "No valid model path loaded, using SimulatedChatEngine")
        }
    }
    
    suspend fun chat(messages: List<ChatMessage>): String {
        resetInactivityTimer()
        return try {
            chatEngine.generateResponse(messages)
        } catch (e: Exception) {
            Log.e(TAG, "Error during chat", e)
            "Error: ${e.message}"
        }
    }

    fun chatStream(messages: List<ChatMessage>): Flow<String> {
        resetInactivityTimer()
        return chatEngine.generateResponseStream(messages)
    }

    fun getTitleModelPath(): String? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_TITLE_MODEL_PATH, "__simple__")
    }

    fun setTitleModelPath(path: String?) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_TITLE_MODEL_PATH, path ?: "__simple__").apply()
    }

    fun getTitleGenerationTiming(): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_TITLE_GENERATION_TIMING, "after") ?: "after"
    }

    fun setTitleGenerationTiming(timing: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_TITLE_GENERATION_TIMING, timing).apply()
    }

    suspend fun generateWithModel(modelPath: String?, messages: List<ChatMessage>): String = withContext(Dispatchers.IO) {
        resetInactivityTimer()
        val targetPath = if (modelPath.isNullOrBlank()) "__current__" else modelPath
        when (targetPath) {
            "__simulation__" -> {
                SimulatedChatEngine().generateResponse(messages)
            }
            "__current__" -> {
                try {
                    chatEngine.generateResponse(messages)
                } catch (e: Exception) {
                    Log.e(TAG, "Error during title generation with current engine", e)
                    "Error: ${e.message}"
                }
            }
            else -> {
                try {
                    val file = File(targetPath)
                    if (file.exists()) {
                        val engine = LlamaCppChatEngine(targetPath)
                        engine.generateResponse(messages)
                    } else {
                        Log.w(TAG, "Title model file not found: $targetPath, falling back to current engine")
                        chatEngine.generateResponse(messages)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to generate title with model $targetPath", e)
                    "Error: ${e.message}"
                }
            }
        }
    }

    fun validateModelFile(uri: Uri): Boolean {
        return try {
            val fileName = getFileName(uri)
            fileName.endsWith(".gguf", ignoreCase = true) || 
            fileName.endsWith(".bin", ignoreCase = true) || 
            fileName.endsWith(".model", ignoreCase = true)
        } catch (e: Exception) {
            Log.e(TAG, "Error validating model file", e)
            false
        }
    }
    
    fun getFileName(uri: Uri): String {
        val cursor = context.contentResolver.query(uri, null, null, null, null)
        return try {
            if (cursor != null && cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1) {
                    cursor.getString(nameIndex)
                } else {
                    uri.lastPathSegment ?: "Unknown file"
                }
            } else {
                uri.lastPathSegment ?: "Unknown file"
            }
        } finally {
            cursor?.close()
        }
    }
    
    fun shutdown() {
        managerScope.cancel()
    }
}
