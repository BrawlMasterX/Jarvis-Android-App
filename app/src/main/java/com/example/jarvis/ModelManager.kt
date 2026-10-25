package com.example.jarvis

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import com.example.jarvis.engine.ChatEngine
import com.example.jarvis.engine.LlamaCppChatEngine
import com.example.jarvis.engine.OllamaChatEngine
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

    fun getModelInfoForPath(path: String): ModelInfo? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = path.hashCode().toString()
        val isRemote = prefs.getBoolean("meta_is_remote_$key", false)

        if (isRemote) {
            val remoteUrl = prefs.getString("meta_remote_url_$key", "") ?: ""
            if (remoteUrl.isBlank()) return null
            val remoteModelName = prefs.getString("meta_remote_model_$key", null)
            val apiKey = prefs.getString("meta_remote_api_key_$key", null)
            val customName = prefs.getString("meta_name_$key", null)
            val description = prefs.getString("meta_desc_$key", null)
            val supportsThinking = prefs.getBoolean("meta_thinking_$key", false)
            val supportsFileUploads = prefs.getBoolean("meta_files_$key", false)
            val supportsVision = prefs.getBoolean("meta_vision_$key", false)
            val addedDate = prefs.getLong("meta_added_date_$key", System.currentTimeMillis())

            val name = if (!customName.isNullOrBlank()) customName else if (!remoteModelName.isNullOrBlank()) remoteModelName else remoteUrl

            return ModelInfo(
                id = path,
                name = name,
                customName = customName,
                path = path,
                sizeBytes = 0L,
                addedDate = addedDate,
                isSimulation = false,
                isRemote = true,
                remoteUrl = remoteUrl,
                remoteModelName = remoteModelName,
                apiKey = apiKey,
                description = description,
                supportsThinking = supportsThinking,
                supportsFileUploads = supportsFileUploads,
                supportsVision = supportsVision
            )
        } else {
            val file = File(path)
            return if (file.exists()) {
                getModelInfoForFile(file)
            } else {
                null
            }
        }
    }

    fun getSavedModels(): List<ModelInfo> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val paths = prefs.getStringSet(KEY_ALL_MODELS, emptySet()) ?: emptySet()
        return paths.mapNotNull { path ->
            getModelInfoForPath(path)
        }.sortedBy { it.displayName }
    }

    fun refreshAvailableModels() {
        _availableModels.value = getSavedModels()
    }

    private fun createEngineForModel(modelInfo: ModelInfo): ChatEngine {
        return if (modelInfo.isRemote) {
            OllamaChatEngine(
                rawUrl = modelInfo.remoteUrl ?: "",
                modelName = modelInfo.remoteModelName,
                apiKey = modelInfo.apiKey
            )
        } else {
            LlamaCppChatEngine(modelInfo.path)
        }
    }

    fun updateModelMetadata(
        path: String,
        customName: String?,
        description: String?,
        supportsThinking: Boolean,
        supportsFileUploads: Boolean,
        supportsVision: Boolean,
        remoteUrl: String? = null,
        remoteModelName: String? = null,
        apiKey: String? = null
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        val key = path.hashCode().toString()

        if (!customName.isNullOrBlank()) editor.putString("meta_name_$key", customName.trim()) else editor.remove("meta_name_$key")
        if (!description.isNullOrBlank()) editor.putString("meta_desc_$key", description.trim()) else editor.remove("meta_desc_$key")
        editor.putBoolean("meta_thinking_$key", supportsThinking)
        editor.putBoolean("meta_files_$key", supportsFileUploads)
        editor.putBoolean("meta_vision_$key", supportsVision)

        if (!remoteUrl.isNullOrBlank()) {
            editor.putString("meta_remote_url_$key", remoteUrl.trim())
        }
        if (remoteModelName != null) {
            if (remoteModelName.isNotBlank()) editor.putString("meta_remote_model_$key", remoteModelName.trim()) else editor.remove("meta_remote_model_$key")
        }
        if (apiKey != null) {
            if (apiKey.isNotBlank()) editor.putString("meta_remote_api_key_$key", apiKey.trim()) else editor.remove("meta_remote_api_key_$key")
        }

        editor.apply()

        refreshAvailableModels()

        if (_currentModel.value.path == path) {
            val updated = getModelInfoForPath(path)
            if (updated != null) {
                _currentModel.value = updated
                chatEngine = createEngineForModel(updated)
            }
        }
    }

    /**
     * Speichert ein Remote / Link KI-Modell (z. B. Ollama / custom Gateway).
     */
    suspend fun saveRemoteModel(
        url: String,
        remoteModelName: String? = null,
        customName: String? = null,
        apiKey: String? = null,
        description: String? = null,
        supportsThinking: Boolean = false,
        supportsFileUploads: Boolean = false,
        supportsVision: Boolean = false
    ): Boolean = withContext(Dispatchers.IO) {
        _isLoading.value = true
        try {
            val cleanUrl = url.trim()
            if (cleanUrl.isBlank()) {
                _isLoading.value = false
                return@withContext false
            }

            val remoteId = "remote_${cleanUrl.hashCode()}_${System.currentTimeMillis()}"
            val key = remoteId.hashCode().toString()
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

            val editor = prefs.edit()
            editor.putBoolean("meta_is_remote_$key", true)
            editor.putString("meta_remote_url_$key", cleanUrl)
            if (!remoteModelName.isNullOrBlank()) editor.putString("meta_remote_model_$key", remoteModelName.trim()) else editor.remove("meta_remote_model_$key")
            if (!apiKey.isNullOrBlank()) editor.putString("meta_remote_api_key_$key", apiKey.trim()) else editor.remove("meta_remote_api_key_$key")
            if (!customName.isNullOrBlank()) editor.putString("meta_name_$key", customName.trim()) else editor.remove("meta_name_$key")
            if (!description.isNullOrBlank()) editor.putString("meta_desc_$key", description.trim()) else editor.remove("meta_desc_$key")
            editor.putBoolean("meta_thinking_$key", supportsThinking)
            editor.putBoolean("meta_files_$key", supportsFileUploads)
            editor.putBoolean("meta_vision_$key", supportsVision)
            editor.putLong("meta_added_date_$key", System.currentTimeMillis())

            val allModels = prefs.getStringSet(KEY_ALL_MODELS, emptySet())?.toMutableSet() ?: mutableSetOf()
            allModels.add(remoteId)
            editor.putStringSet(KEY_ALL_MODELS, allModels)
            editor.putString(KEY_LAST_MODEL_PATH, remoteId)
            editor.apply()

            val modelInfo = getModelInfoForPath(remoteId)
            if (modelInfo != null) {
                localModelPath = remoteId
                chatEngine = createEngineForModel(modelInfo)
                _currentModel.value = modelInfo
                refreshAvailableModels()
                resetInactivityTimer()
                Log.d(TAG, "Remote model saved and switched: $cleanUrl")
                true
            } else {
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save remote model", e)
            false
        } finally {
            _isLoading.value = false
        }
    }

    /**
     * Speichert ein neues lokales GGUF-Modell.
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
                .remove("meta_is_remote_$key")
                .remove("meta_remote_url_$key")
                .remove("meta_remote_model_$key")
                .remove("meta_remote_api_key_$key")
                .remove("meta_added_date_$key")
                .remove("meta_name_$key")
                .remove("meta_desc_$key")
                .remove("meta_thinking_$key")
                .remove("meta_files_$key")
                .remove("meta_vision_$key")
                .apply()

            // Datei vom Speicher löschen, falls lokal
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
            val modelInfo = getModelInfoForPath(path)
            if (modelInfo != null) {
                localModelPath = path
                chatEngine = createEngineForModel(modelInfo)
                _currentModel.value = modelInfo

                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.edit().putString(KEY_LAST_MODEL_PATH, path).apply()

                resetInactivityTimer()
                Log.d(TAG, "Switched to model: ${modelInfo.displayName} (Remote: ${modelInfo.isRemote})")

                if (modelInfo.isRemote) {
                    val engine = chatEngine
                    if (engine is OllamaChatEngine) {
                        val testRes = engine.testConnection()
                        Handler(Looper.getMainLooper()).post {
                            if (testRes.isSuccess) {
                                Toast.makeText(
                                    context,
                                    "Remote-Modell '${modelInfo.displayName}' ist verfügbar.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                Toast.makeText(
                                    context,
                                    "Remote-Modell '${modelInfo.displayName}' ist nicht verfügbar (Server nicht erreichbar).",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                }
            } else {
                Log.e(TAG, "Model info not found: $path")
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
        if (localModelPath != null && !_currentModel.value.isRemote) {
            Log.d(TAG, "Inactivity detected. Unloading native model to save RAM.")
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

    suspend fun testCurrentEngine(): Result<String> {
        return if (chatEngine is OllamaChatEngine) {
            chatEngine.testConnection()
        } else {
            Result.success("Not an Ollama engine")
        }
    }

    private fun loadPersistedModel() {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val path = prefs.getString(KEY_LAST_MODEL_PATH, null)
        
        if (path != null) {
            val modelInfo = getModelInfoForPath(path)
            if (modelInfo != null) {
                localModelPath = path
                _currentModel.value = modelInfo
                managerScope.launch {
                    _isLoading.value = true
                    try {
                        chatEngine = createEngineForModel(modelInfo)
                        Log.d(TAG, "Model path loaded from prefs: ${modelInfo.displayName}")
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to load persisted model: $path", e)
                        chatEngine = SimulatedChatEngine()
                        localModelPath = null
                        _currentModel.value = ModelInfo.SIMULATION
                    } finally {
                        _isLoading.value = false
                    }
                }
                return
            }
        }
        
        chatEngine = SimulatedChatEngine()
        _currentModel.value = ModelInfo.SIMULATION
        Log.d(TAG, "No valid model path loaded, using SimulatedChatEngine")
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
                    val modelInfo = getModelInfoForPath(targetPath)
                    if (modelInfo != null) {
                        val engine = createEngineForModel(modelInfo)
                        engine.generateResponse(messages)
                    } else {
                        Log.w(TAG, "Title model not found: $targetPath, falling back to current engine")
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
