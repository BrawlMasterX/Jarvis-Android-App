package com.example.jarvis

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import com.example.jarvis.engine.ChainChatEngine
import com.example.jarvis.engine.ChatEngine
import com.example.jarvis.engine.ChatStreamEvent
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

        val titleTiming = prefs.getString("meta_title_timing_$key", "after") ?: "after"
        val titleModelPath = prefs.getString("meta_title_model_$key", "__self__")

        return base.copy(
            customName = customName,
            description = description,
            supportsThinking = supportsThinking,
            supportsFileUploads = supportsFileUploads,
            supportsVision = supportsVision,
            titleTiming = titleTiming,
            titleModelPath = titleModelPath
        )
    }

    fun getModelInfoForPath(path: String): ModelInfo? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return ModelInfo.fromPrefs(path, prefs)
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
        return when (modelInfo) {
            is ModelInfo.Local -> LlamaCppChatEngine(modelInfo.path)
            is ModelInfo.Ollama -> OllamaChatEngine(rawUrl = modelInfo.url, modelName = modelInfo.modelName, apiKey = null)
            is ModelInfo.JarvisPc -> OllamaChatEngine(rawUrl = modelInfo.url, modelName = null, apiKey = null)
            is ModelInfo.Chain -> ChainChatEngine(modelInfo.modelPaths) { path: String -> getModelInfoForPath(path) }
            is ModelInfo.Simulation -> SimulatedChatEngine()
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
        titleTiming: String? = null,
        titleModelPath: String? = null,
        chainPaths: List<String>? = null
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = path.hashCode().toString()

        val modelInfo = getModelInfoForPath(path)
        if (modelInfo != null) {
            val updated = when (modelInfo) {
                is ModelInfo.Local -> modelInfo.copy(
                    customName = customName?.ifBlank { null },
                    description = description?.ifBlank { null },
                    supportsThinking = supportsThinking,
                    supportsFileUploads = supportsFileUploads,
                    supportsVision = supportsVision,
                    titleTiming = titleTiming ?: modelInfo.titleTiming,
                    titleModelPath = titleModelPath ?: modelInfo.titleModelPath
                )
                is ModelInfo.Ollama -> modelInfo.copy(
                    customName = customName?.ifBlank { null },
                    url = remoteUrl ?: modelInfo.url,
                    modelName = remoteModelName?.ifBlank { null },
                    description = description?.ifBlank { null },
                    supportsThinking = supportsThinking,
                    supportsFileUploads = supportsFileUploads,
                    supportsVision = supportsVision,
                    titleTiming = titleTiming ?: modelInfo.titleTiming,
                    titleModelPath = titleModelPath ?: modelInfo.titleModelPath
                )
                is ModelInfo.JarvisPc -> modelInfo.copy(
                    customName = customName?.ifBlank { null },
                    url = remoteUrl ?: modelInfo.url,
                    description = description?.ifBlank { null },
                    supportsThinking = supportsThinking,
                    supportsFileUploads = supportsFileUploads,
                    supportsVision = supportsVision,
                    titleTiming = titleTiming ?: modelInfo.titleTiming,
                    titleModelPath = titleModelPath ?: modelInfo.titleModelPath
                )
                is ModelInfo.Chain -> {
                    val newPaths = chainPaths ?: modelInfo.modelPaths
                    val firstModelInfo = if (newPaths.isNotEmpty()) getModelInfoForPath(newPaths.first()) else null
                    val tThinking = firstModelInfo?.supportsThinking ?: modelInfo.supportsThinking
                    val tFiles = firstModelInfo?.supportsFileUploads ?: modelInfo.supportsFileUploads
                    val tVision = firstModelInfo?.supportsVision ?: modelInfo.supportsVision

                    modelInfo.copy(
                        customName = customName?.ifBlank { null },
                        description = description?.ifBlank { null },
                        modelPaths = newPaths,
                        supportsThinking = tThinking,
                        supportsFileUploads = tFiles,
                        supportsVision = tVision,
                        titleTiming = titleTiming ?: modelInfo.titleTiming,
                        titleModelPath = titleModelPath ?: modelInfo.titleModelPath
                    )
                }
                is ModelInfo.Simulation -> modelInfo
            }
            updated.saveToPrefs(prefs, key)
            refreshAvailableModels()

            if (_currentModel.value.id == path) {
                _currentModel.value = updated
                chatEngine = createEngineForModel(updated)
            }
        }
    }

    /**
     * Speichert ein Remote / Link KI-Modell (z. B. Ollama / Jarvis PC).
     */
    suspend fun saveRemoteModel(
        url: String,
        remoteModelName: String? = null,
        customName: String? = null,
        apiKey: String? = null,
        description: String? = null,
        supportsThinking: Boolean = false,
        supportsFileUploads: Boolean = false,
        supportsVision: Boolean = false,
        modelType: String = "ollama"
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

            val name = if (!customName.isNullOrBlank()) customName else if (!remoteModelName.isNullOrBlank()) remoteModelName else cleanUrl

            val modelInfo: ModelInfo = if (modelType == "jarvisPC") {
                ModelInfo.JarvisPc(
                    id = remoteId,
                    name = name,
                    customName = customName,
                    url = cleanUrl,
                    description = description,
                    supportsThinking = supportsThinking,
                    supportsFileUploads = supportsFileUploads,
                    supportsVision = supportsVision
                )
            } else {
                ModelInfo.Ollama(
                    id = remoteId,
                    name = name,
                    customName = customName,
                    url = cleanUrl,
                    modelName = remoteModelName,
                    description = description,
                    supportsThinking = supportsThinking,
                    supportsFileUploads = supportsFileUploads,
                    supportsVision = supportsVision
                )
            }

            modelInfo.saveToPrefs(prefs, key)

            val allModels = prefs.getStringSet(KEY_ALL_MODELS, emptySet())?.toMutableSet() ?: mutableSetOf()
            allModels.add(remoteId)
            prefs.edit()
                .putStringSet(KEY_ALL_MODELS, allModels)
                .putString(KEY_LAST_MODEL_PATH, remoteId)
                .apply()

            localModelPath = remoteId
            chatEngine = createEngineForModel(modelInfo)
            _currentModel.value = modelInfo
            refreshAvailableModels()
            resetInactivityTimer()
            Log.d(TAG, "Remote model saved and switched: $cleanUrl")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save remote model", e)
            false
        } finally {
            _isLoading.value = false
        }
    }

    /**
     * Speichert ein Modell-Ketten-Modell (Fallback-Kette).
     */
    suspend fun saveChainModel(
        modelPaths: List<String>,
        customName: String? = null,
        description: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        _isLoading.value = true
        try {
            if (modelPaths.isEmpty()) {
                _isLoading.value = false
                return@withContext false
            }

            val firstModelPath = modelPaths.firstOrNull()
            val firstModelInfo = if (firstModelPath != null) getModelInfoForPath(firstModelPath) else null

            val supportsThinking = firstModelInfo?.supportsThinking ?: false
            val supportsFileUploads = firstModelInfo?.supportsFileUploads ?: false
            val supportsVision = firstModelInfo?.supportsVision ?: false

            val titleTiming = firstModelInfo?.titleTiming ?: "after"
            val titleModelPath = firstModelInfo?.titleModelPath ?: "__self__"

            val chainId = "chain_${System.currentTimeMillis()}"
            val key = chainId.hashCode().toString()
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

            val name = if (!customName.isNullOrBlank()) customName else "Modell-Kette (${modelPaths.size})"

            val modelInfo = ModelInfo.Chain(
                id = chainId,
                name = name,
                customName = customName,
                modelPaths = modelPaths,
                description = description,
                supportsThinking = supportsThinking,
                supportsFileUploads = supportsFileUploads,
                supportsVision = supportsVision,
                titleTiming = titleTiming,
                titleModelPath = titleModelPath
            )

            modelInfo.saveToPrefs(prefs, key)

            val allModels = prefs.getStringSet(KEY_ALL_MODELS, emptySet())?.toMutableSet() ?: mutableSetOf()
            allModels.add(chainId)
            prefs.edit()
                .putStringSet(KEY_ALL_MODELS, allModels)
                .putString(KEY_LAST_MODEL_PATH, chainId)
                .apply()

            localModelPath = chainId
            chatEngine = createEngineForModel(modelInfo)
            _currentModel.value = modelInfo
            refreshAvailableModels()
            resetInactivityTimer()
            Log.d(TAG, "Chain model saved and switched: $chainId")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save chain model", e)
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
                
                updateModelMetadata(
                    path = newPath,
                    customName = customName,
                    description = description,
                    supportsThinking = supportsThinking,
                    supportsFileUploads = supportsFileUploads,
                    supportsVision = supportsVision
                )

                val allModels = prefs.getStringSet(KEY_ALL_MODELS, emptySet())?.toMutableSet() ?: mutableSetOf()
                allModels.add(newPath)
                
                prefs.edit()
                    .putString(KEY_LAST_MODEL_PATH, newPath)
                    .putStringSet(KEY_ALL_MODELS, allModels)
                    .apply()
                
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
                .remove("meta_title_timing_$key")
                .remove("meta_title_model_$key")
                .apply()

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
            delay(5 * 60 * 1000)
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

    fun chatStream(messages: List<ChatMessage>): Flow<ChatStreamEvent> {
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
        val targetPath = if (modelPath.isNullOrBlank() || modelPath == "__self__" || modelPath == "__current__") "__current__" else modelPath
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

    fun getCurrentEngine(): ChatEngine = chatEngine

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
