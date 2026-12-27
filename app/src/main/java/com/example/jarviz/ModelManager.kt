package com.example.jarviz

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import com.example.jarviz.engine.AiCoreChatEngine
import com.example.jarviz.engine.ChatEngine
import com.example.jarviz.engine.ChatStreamEvent
import com.example.jarviz.engine.LlamaCppChatEngine
import com.example.jarviz.engine.OllamaChatEngine
import com.example.jarviz.engine.SimulatedChatEngine
import com.example.jarviz.tools.ThinkModeState
import com.example.jarviz.util.FileUtil
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import java.io.File

/**
 * Zentrale Verwaltung aller KI-Modelle (lokal, Ollama, Simulation).
 *
 * Aufgaben:
 *  - Persistenz: Modell-Metadaten in SharedPreferences, Chat-Modelle als Dateipfade.
 *  - Engine-Lebenzyklus: [createEngineForModel] baut die passende [ChatEngine] und meldet
 *    die Thinking-Capability des Modells an [com.example.jarviz.tools.ThinkModeState].
 *  - RAM-Verwaltung lokaler Modelle: 5-Minuten-Inaktivitätstimer, manuelles Entladen,
 *    Vorab-Laden beim App-Start ([preloadModel]).
 *  - Status-Beobachtung für die UI über StateFlows ([currentModel], [isLoading], [modelStatus]).
 */
class ModelManager(private val context: Context) {
    
    private val TAG = "ModelManager"
    private val PREFS_NAME = "ai_model_prefs"
    private val KEY_LAST_MODEL_PATH = "last_used_model_path"
    private val KEY_ALL_MODELS = "all_model_paths"

    // Die Engine-State-Felder werden aus mehreren Threads gelesen/geschrieben
    // (Dispatchers.Default für Switching, Dispatchers.IO für Chat, UI-Thread für Status).
    // @Volatile stellt sicher, dass Writes aller Threads sofort sichtbar sind.
    @Volatile
    private var localModelPath: String? = null
    @Volatile
    private var chatEngine: ChatEngine = SimulatedChatEngine()
    
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _currentModel = MutableStateFlow<ModelInfo>(ModelInfo.Simulation)
    val currentModel: StateFlow<ModelInfo> = _currentModel.asStateFlow()

    private val _availableModels = MutableStateFlow<List<ModelInfo>>(emptyList())
    val availableModels: StateFlow<List<ModelInfo>> = _availableModels.asStateFlow()

    private val _modelStatus = MutableStateFlow(ModelStatusInfo())
    val modelStatus: StateFlow<ModelStatusInfo> = _modelStatus.asStateFlow()

    private val managerScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var inactivityJob: Job? = null
    private var countdownJob: Job? = null
    private var ollamaPollingJob: Job? = null
    @Volatile
    var userManuallyUnloaded: Boolean = false
        private set
    
    init {
        refreshAvailableModels()
        loadPersistedModel()
        preloadModel()
    }

    private fun getModelInfoForFile(file: File): ModelInfo {
        val base = ModelInfo.fromFile(file)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = file.absolutePath.hashCode().toString()

        val customName = prefs.getString("meta_name_$key", null)
        val description = prefs.getString("meta_desc_$key", null)
        val supportsFileUploads = prefs.getBoolean("meta_files_$key", false)
        val supportsVision = prefs.getBoolean("meta_vision_$key", false)
        val supportsThinking = prefs.getBoolean("meta_thinking_$key", false)

        return base.copy(
            customName = customName,
            description = description,
            supportsFileUploads = supportsFileUploads,
            supportsVision = supportsVision,
            supportsThinking = supportsThinking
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
        // Thinking-Capability des gewählten Modells an den globalen State-Handler melden
        // (Pendant zum STATE_REGISTRY im PC-Gateway). Sonst gilt immer: /no_think bzw. think=false.
        ThinkModeState.setModelSupportsThinking(modelInfo.supportsThinking)
        return when (modelInfo) {
            is ModelInfo.Local -> LlamaCppChatEngine(modelInfo.path, enableThinking = modelInfo.supportsThinking)
            is ModelInfo.Ollama -> OllamaChatEngine(rawUrl = modelInfo.url, modelName = modelInfo.modelName, apiKey = null, enableThinking = modelInfo.supportsThinking)
            is ModelInfo.AiCore -> AiCoreChatEngine()
            is ModelInfo.Simulation -> SimulatedChatEngine()
        }
    }

    /**
     * Überprüft, ob AICore / Gemini Nano auf dem Gerät (z.B. Samsung S25) verfügbar ist.
     */
    suspend fun checkAiCoreAvailability(): Result<String> = withContext(Dispatchers.IO) {
        try {
            val engine = AiCoreChatEngine()
            engine.testConnection()
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Speichert das AICore Modell in der Modellbibliothek.
     */
    suspend fun saveAiCoreModel(): Boolean = withContext(Dispatchers.IO) {
        _isLoading.value = true
        try {
            val aicoreId = "aicore_system_model"
            val key = aicoreId.hashCode().toString()
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

            val modelInfo = ModelInfo.AiCore(
                id = aicoreId,
                name = "AICore",
                customName = null,
                description = "Google's lokale KI Nano 4 Fast",
                supportsFileUploads = true,
                supportsVision = true,
                supportsThinking = false,
                addedDate = System.currentTimeMillis()
            )

            modelInfo.saveToPrefs(prefs, key)

            val allModels = prefs.getStringSet(KEY_ALL_MODELS, emptySet())?.toMutableSet() ?: mutableSetOf()
            allModels.add(aicoreId)
            prefs.edit()
                .putStringSet(KEY_ALL_MODELS, allModels)
                .putString(KEY_LAST_MODEL_PATH, aicoreId)
                .apply()

            localModelPath = aicoreId
            chatEngine = AiCoreChatEngine()
            _currentModel.value = modelInfo
            refreshAvailableModels()
            resetInactivityTimer()
            Log.d(TAG, "AICore model saved and switched")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save AICore model", e)
            false
        } finally {
            _isLoading.value = false
        }
    }

    fun updateModelMetadata(
        path: String,
        customName: String?,
        description: String?,
        supportsFileUploads: Boolean,
        supportsVision: Boolean,
        supportsThinking: Boolean = false,
        remoteUrl: String? = null,
        remoteModelName: String? = null
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = path.hashCode().toString()

        val modelInfo = getModelInfoForPath(path)
        if (modelInfo != null) {
            val updated = when (modelInfo) {
                is ModelInfo.Local -> modelInfo.copy(
                    customName = customName?.ifBlank { null },
                    description = description?.ifBlank { null },
                    supportsFileUploads = supportsFileUploads,
                    supportsVision = supportsVision,
                    supportsThinking = supportsThinking
                )
                is ModelInfo.Ollama -> modelInfo.copy(
                    customName = customName?.ifBlank { null },
                    url = remoteUrl ?: modelInfo.url,
                    modelName = remoteModelName?.ifBlank { null },
                    description = description?.ifBlank { null },
                    supportsFileUploads = supportsFileUploads,
                    supportsVision = supportsVision,
                    supportsThinking = supportsThinking
                )
                is ModelInfo.AiCore -> modelInfo.copy(
                    customName = customName?.ifBlank { null },
                    description = description?.ifBlank { null },
                    supportsFileUploads = supportsFileUploads,
                    supportsVision = supportsVision,
                    supportsThinking = supportsThinking
                )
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
     * Speichert ein Remote / Ollama-Modell.
     */
    suspend fun saveRemoteModel(
        url: String,
        remoteModelName: String? = null,
        customName: String? = null,
        description: String? = null,
        supportsFileUploads: Boolean = false,
        supportsVision: Boolean = false,
        supportsThinking: Boolean = false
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

            val modelInfo: ModelInfo = ModelInfo.Ollama(
                id = remoteId,
                name = name,
                customName = customName,
                url = cleanUrl,
                modelName = remoteModelName,
                description = description,
                supportsFileUploads = supportsFileUploads,
                supportsVision = supportsVision,
                supportsThinking = supportsThinking
            )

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
     * Speichert ein neues lokales GGUF-Modell.
     */
    suspend fun saveModelUri(
        uri: Uri,
        customName: String? = null,
        description: String? = null,
        supportsFileUploads: Boolean = false,
        supportsVision: Boolean = false,
        supportsThinking: Boolean = false,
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
                    supportsFileUploads = supportsFileUploads,
                    supportsVision = supportsVision,
                    supportsThinking = supportsThinking
                )

                val allModels = prefs.getStringSet(KEY_ALL_MODELS, emptySet())?.toMutableSet() ?: mutableSetOf()
                allModels.add(newPath)
                
                prefs.edit()
                    .putString(KEY_LAST_MODEL_PATH, newPath)
                    .putStringSet(KEY_ALL_MODELS, allModels)
                    .apply()
                
                localModelPath = newPath
                // Bugfix: enableThinking wurde bisher nicht durchgereicht — beim Import eines lokalen
                // Thinking-Modells ging die Capability verloren (ThinkModeState wurde im Engine-
                // Konstruktor auf false zurückgesetzt). Jetzt korrekt übergeben.
                chatEngine = LlamaCppChatEngine(newPath, enableThinking = supportsThinking)
                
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
                // Alt-Daten bereinigen: verwaiste Metadaten früherer Versionen (insbes. Ketten-Pfade).
                .remove("meta_model_type_$key")
                .remove("meta_chain_paths_$key")
                .apply()

            val file = File(path)
            if (file.exists()) {
                val deleted = file.delete()
                Log.d(TAG, "File deleted: $path (Success: $deleted)")
            }

            if (localModelPath == path) {
                localModelPath = null
                (chatEngine as? LlamaCppChatEngine)?.unloadModelFromRam()
                chatEngine = SimulatedChatEngine()
                _currentModel.value = ModelInfo.Simulation
                isEngineLoaded = true
                // Bugfix: Alte Status-Jobs abbrechen (insbes. den 5s-Ollama-Poll-Loop)
                // und das Status-Tracking für das neue aktuelle Modell neu starten —
                // analog zu switchModel()/switchToSimulation().
                ollamaPollingJob?.cancel()
                startStatusTrackingForCurrentModel()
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
        if (localModelPath == path && !_currentModel.value.isSimulation && isEngineLoaded) return@withContext

        _isLoading.value = true
        userManuallyUnloaded = false
        try {
            val modelInfo = getModelInfoForPath(path)
            if (modelInfo != null) {
                localModelPath = path
                chatEngine = createEngineForModel(modelInfo)
                _currentModel.value = modelInfo
                isEngineLoaded = modelInfo.isRemote || modelInfo.isSimulation

                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.edit().putString(KEY_LAST_MODEL_PATH, path).apply()

                startStatusTrackingForCurrentModel()
                Log.d(TAG, "Switched to model: ${modelInfo.displayName} (Remote: ${modelInfo.isRemote})")
            } else {
                Log.e(TAG, "Model info not found: $path")
                switchToSimulation()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to switch to model: $path", e)
            (chatEngine as? LlamaCppChatEngine)?.unloadModelFromRam()
            chatEngine = SimulatedChatEngine()
            localModelPath = null
            _currentModel.value = ModelInfo.Simulation
            isEngineLoaded = true
            startStatusTrackingForCurrentModel()
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun switchToSimulation() = withContext(Dispatchers.Default) {
        _isLoading.value = true
        try {
            localModelPath = null
            (chatEngine as? LlamaCppChatEngine)?.unloadModelFromRam()
            chatEngine = SimulatedChatEngine()
            _currentModel.value = ModelInfo.Simulation
            isEngineLoaded = true

            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().remove(KEY_LAST_MODEL_PATH).apply()

            startStatusTrackingForCurrentModel()
            Log.d(TAG, "Switched to Simulation mode")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to switch to simulation mode", e)
        } finally {
            _isLoading.value = false
        }
    }

    private fun startStatusTrackingForCurrentModel() {
        inactivityJob?.cancel()
        countdownJob?.cancel()
        ollamaPollingJob?.cancel()

        val current = _currentModel.value

        when (current) {
            is ModelInfo.AiCore -> {
                _modelStatus.value = ModelStatusInfo(
                    state = ModelEngineState.AICORE,
                    modelName = current.displayName,
                    remainingSeconds = -1,
                    systemMemoryInfo = getSystemMemoryUsageInfo()
                )
            }
            is ModelInfo.Simulation -> {
                _modelStatus.value = ModelStatusInfo(
                    state = ModelEngineState.SIMULATION,
                    modelName = "Simulations-Modus",
                    remainingSeconds = -1,
                    systemMemoryInfo = getSystemMemoryUsageInfo()
                )
            }
            is ModelInfo.Ollama -> {
                startOllamaPolling(current)
            }
            is ModelInfo.Local -> {
                if (isEngineLoaded) {
                    resetInactivityTimer(300)
                } else {
                    _modelStatus.value = ModelStatusInfo(
                        state = ModelEngineState.UNLOADED,
                        modelName = current.displayName,
                        remainingSeconds = 0,
                        systemMemoryInfo = getSystemMemoryUsageInfo()
                    )
                }
            }
        }
    }

    private fun startOllamaPolling(model: ModelInfo.Ollama) {
        ollamaPollingJob?.cancel()
        ollamaPollingJob = managerScope.launch {
            while (isActive) {
                refreshOllamaStatus(model)
                delay(5000L)
            }
        }
    }

    private suspend fun refreshOllamaStatus(model: ModelInfo.Ollama) {
        val engine = chatEngine as? OllamaChatEngine
        if (engine == null) {
            _modelStatus.value = ModelStatusInfo(
                state = ModelEngineState.UNLOADED,
                modelName = model.displayName,
                remainingSeconds = -1,
                isRemote = true,
                systemMemoryInfo = "Ollama PS: Server nicht erreichbar"
            )
            return
        }
        val targetName = model.modelName ?: model.name
        val loadedDetails = engine.getLoadedModelsDetails()
        val matched = loadedDetails.firstOrNull {
            engine.isModelMatch(targetName, it.name) || engine.isModelMatch(targetName, it.model)
        }

        if (matched != null) {
            val remSec = matched.remainingSeconds
            _modelStatus.value = ModelStatusInfo(
                state = ModelEngineState.LOADED,
                modelName = model.displayName,
                remainingSeconds = remSec,
                isRemote = true,
                systemMemoryInfo = "Ollama PS: Modell aktiv im VRAM/RAM (${matched.name})"
            )
        } else {
            _modelStatus.value = ModelStatusInfo(
                state = ModelEngineState.UNLOADED,
                modelName = model.displayName,
                remainingSeconds = -1,
                isRemote = true,
                systemMemoryInfo = "Ollama PS: Modell im Standby (nicht geladen)"
            )
        }
    }

    suspend fun refreshLiveModelStatus() = withContext(Dispatchers.IO) {
        val current = _currentModel.value
        when (current) {
            is ModelInfo.AiCore -> {
                _modelStatus.value = ModelStatusInfo(
                    state = ModelEngineState.AICORE,
                    modelName = current.displayName,
                    remainingSeconds = -1,
                    systemMemoryInfo = getSystemMemoryUsageInfo()
                )
            }
            is ModelInfo.Simulation -> {
                _modelStatus.value = ModelStatusInfo(
                    state = ModelEngineState.SIMULATION,
                    modelName = "Simulations-Modus",
                    remainingSeconds = -1,
                    systemMemoryInfo = getSystemMemoryUsageInfo()
                )
            }
            is ModelInfo.Ollama -> {
                refreshOllamaStatus(current)
            }
            is ModelInfo.Local -> {
                val currentRemaining = if (isEngineLoaded && unloadTargetTimeMs > 0) {
                    maxOf(0L, (unloadTargetTimeMs - System.currentTimeMillis()) / 1000L).toInt()
                } else if (isEngineLoaded) 300 else 0
                _modelStatus.value = ModelStatusInfo(
                    state = if (isEngineLoaded) ModelEngineState.LOADED else ModelEngineState.UNLOADED,
                    modelName = current.displayName,
                    remainingSeconds = currentRemaining,
                    systemMemoryInfo = getSystemMemoryUsageInfo()
                )
            }
        }
    }

    @Volatile
    private var isEngineLoaded: Boolean = false
    @Volatile
    private var unloadTargetTimeMs: Long = 0L

    fun getSystemMemoryUsageInfo(): String {
        val base = try {
            val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
            val memoryInfo = android.app.ActivityManager.MemoryInfo()
            activityManager?.getMemoryInfo(memoryInfo)
            val availGb = memoryInfo.availMem / (1024.0 * 1024.0 * 1024.0)
            val totalGb = memoryInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
            String.format(java.util.Locale.getDefault(), "System-RAM: %.2f GB frei / %.2f GB gesamt", availGb, totalGb)
        } catch (_: Throwable) {
            ""
        }
        val llama = getLlamaCppMemoryInfo()
        return if (llama.isNotEmpty()) "$base\n$llama" else base
    }

    /**
     * Echte, abgefragte llama.cpp-Werte (Aequivalent zu "ollama ps"):
     * Tensor-Groesse, Parameterzahl und echter Prozess-RAM aus /proc/self/status.
     */
    private fun getLlamaCppMemoryInfo(): String {
        val engine = chatEngine as? LlamaCppChatEngine ?: return ""
        val stats = engine.getNativeMemoryStats() ?: return ""
        val locale = java.util.Locale.getDefault()
        val gb = 1024.0 * 1024.0 * 1024.0
        return String.format(
            locale,
            "llama.cpp: Modell-Tensoren: %.2f GB · %.1fM Parameter · Prozess-RAM: %.2f GB (Höchstwert %.2f GB)",
            stats.tensorBytes / gb,
            stats.paramCount / 1_000_000.0,
            stats.processVmRssKb / 1024.0 / 1024.0,
            stats.processVmHwmKb / 1024.0 / 1024.0
        )
    }

    fun resetInactivityTimer(durationSeconds: Int = 300) {
        inactivityJob?.cancel()
        countdownJob?.cancel()

        val current = _currentModel.value

        if (current is ModelInfo.AiCore) {
            _modelStatus.value = ModelStatusInfo(
                state = ModelEngineState.AICORE,
                modelName = current.displayName,
                remainingSeconds = -1,
                systemMemoryInfo = getSystemMemoryUsageInfo()
            )
            return
        }

        if (current.isSimulation) {
            _modelStatus.value = ModelStatusInfo(
                state = ModelEngineState.SIMULATION,
                modelName = "Simulations-Modus",
                remainingSeconds = -1,
                systemMemoryInfo = getSystemMemoryUsageInfo()
            )
            return
        }

        if (current is ModelInfo.Ollama) {
            startOllamaPolling(current)
            return
        }

        // Timer startet ERST, wenn das Modell wirklich im RAM geladen ist
        val llamaEngine = chatEngine as? LlamaCppChatEngine
        val stats = llamaEngine?.getNativeMemoryStats()
        if (stats == null || !stats.loaded) {
            Log.w(TAG, "resetInactivityTimer ignoriert: Modell ist noch nicht wirklich im RAM geladen.")
            return
        }

        isEngineLoaded = true
        unloadTargetTimeMs = System.currentTimeMillis() + (durationSeconds * 1000L)

        val initialRemaining = durationSeconds
        _modelStatus.value = ModelStatusInfo(
            state = ModelEngineState.LOADED,
            modelName = current.displayName,
            remainingSeconds = initialRemaining,
            systemMemoryInfo = getSystemMemoryUsageInfo()
        )

        countdownJob = managerScope.launch {
            while (isEngineLoaded) {
                val now = System.currentTimeMillis()
                val remaining = maxOf(0L, (unloadTargetTimeMs - now) / 1000L).toInt()

                if (remaining <= 0) {
                    unloadModel()
                    break
                }

                _modelStatus.value = ModelStatusInfo(
                    state = ModelEngineState.LOADED,
                    modelName = current.displayName,
                    remainingSeconds = remaining,
                    systemMemoryInfo = getSystemMemoryUsageInfo()
                )
                delay(1000L)
            }
        }
    }

    fun unloadModelManually() {
        Log.d(TAG, "Manuelles Entladen des Modells angefordert.")
        userManuallyUnloaded = true
        unloadModel()
    }

    fun checkAndAutoLoadOnResume() {
        val current = _currentModel.value
        if (!current.isSimulation && !current.isRemote && !userManuallyUnloaded && !isEngineLoaded) {
            Log.d(TAG, "App resumed on MainActivity: auto-loading model into RAM.")
            preloadModel()
        }
    }

    private fun unloadModel() {
        inactivityJob?.cancel()
        countdownJob?.cancel()
        ollamaPollingJob?.cancel()
        unloadTargetTimeMs = 0L

        if (!_currentModel.value.isRemote && !_currentModel.value.isSimulation) {
            Log.d(TAG, "Unloading native model engine from RAM.")
            (chatEngine as? LlamaCppChatEngine)?.unloadModelFromRam()
            LlamaCppChatEngine.forceUnloadNativeModel()
            isEngineLoaded = false
            chatEngine = SimulatedChatEngine()
            _modelStatus.value = ModelStatusInfo(
                state = ModelEngineState.UNLOADED,
                modelName = _currentModel.value.displayName,
                remainingSeconds = 0,
                systemMemoryInfo = getSystemMemoryUsageInfo()
            )
        }
    }

    fun preloadModel() {
        val current = _currentModel.value
        when (current) {
            is ModelInfo.AiCore -> {
                _modelStatus.value = ModelStatusInfo(
                    state = ModelEngineState.AICORE,
                    modelName = current.displayName,
                    remainingSeconds = -1,
                    systemMemoryInfo = getSystemMemoryUsageInfo()
                )
            }
            is ModelInfo.Ollama -> {
                userManuallyUnloaded = false
                managerScope.launch(Dispatchers.IO) {
                    _modelStatus.value = ModelStatusInfo(
                        state = ModelEngineState.LOADING,
                        modelName = current.displayName,
                        remainingSeconds = -1,
                        isRemote = true,
                        systemMemoryInfo = "Ollama API: Vorladen wird angefordert (5 Min)..."
                    )
                    val engine = chatEngine as? OllamaChatEngine
                    val success = engine?.preloadModel(current.modelName, keepAlive = "5m") ?: false
                    Log.d(TAG, "Ollama preload result: $success")
                    refreshOllamaStatus(current)
                    startOllamaPolling(current)
                }
            }
            is ModelInfo.Local -> {
                userManuallyUnloaded = false
                managerScope.launch(Dispatchers.IO) {
                    _modelStatus.value = ModelStatusInfo(
                        state = ModelEngineState.LOADING,
                        modelName = current.displayName,
                        remainingSeconds = -1,
                        systemMemoryInfo = getSystemMemoryUsageInfo()
                    )
                    try {
                        ensureEngineLoaded()
                        resetInactivityTimer(300)
                        Log.d(TAG, "Modell beim Start vorab geladen (5 Min RAM-Timer aktiv): ${current.displayName}")
                    } catch (e: Exception) {
                        Log.e(TAG, "Fehler beim Vorab-Laden des Modells", e)
                        _modelStatus.value = ModelStatusInfo(
                            state = ModelEngineState.UNLOADED,
                            modelName = current.displayName,
                            remainingSeconds = 0,
                            systemMemoryInfo = getSystemMemoryUsageInfo()
                        )
                    }
                }
            }
            is ModelInfo.Simulation -> {
                _modelStatus.value = ModelStatusInfo(
                    state = ModelEngineState.SIMULATION,
                    modelName = "Simulations-Modus",
                    remainingSeconds = -1,
                    systemMemoryInfo = getSystemMemoryUsageInfo()
                )
            }
        }
    }

    private suspend fun ensureEngineLoaded() = withContext(Dispatchers.IO) {
        if (!isEngineLoaded) {
            val current = _currentModel.value
            if (!current.isSimulation && !current.isRemote) {
                Log.d(TAG, "Starte echtes Laden der Modell-Engine in den RAM: ${current.displayName}")
                _modelStatus.value = ModelStatusInfo(
                    state = ModelEngineState.LOADING,
                    modelName = current.displayName,
                    remainingSeconds = -1,
                    systemMemoryInfo = getSystemMemoryUsageInfo()
                )
                chatEngine = createEngineForModel(current)
                isEngineLoaded = true
                Log.d(TAG, "Echtes Laden abgeschlossen: ${current.displayName}")
            }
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
        ensureEngineLoaded()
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
                chatEngine = createEngineForModel(modelInfo)
                isEngineLoaded = false
                startStatusTrackingForCurrentModel()
                preloadModel()
                return
            }
        }
        
        chatEngine = SimulatedChatEngine()
        _currentModel.value = ModelInfo.Simulation
        isEngineLoaded = true
        startStatusTrackingForCurrentModel()
        Log.d(TAG, "No valid model path loaded, using SimulatedChatEngine")
    }
    
    suspend fun chat(messages: List<ChatMessage>): String {
        resetInactivityTimer()
        ensureEngineLoaded()
        // Bugfix: Fehler werden nicht mehr als "Error: ..."-String zurückgegeben
        // (der sonst z.B. vom ChatTitleGenerator als erfolgreicher Titel gewertet würde),
        // sondern nach dem Loggen erneut geworfen. Caller müssen try/catch um diesen
        // Aufruf haben (aktueller einziger Caller: ChatTitleGenerator.generateTitle).
        return try {
            chatEngine.generateResponse(messages)
        } catch (e: Exception) {
            Log.e(TAG, "Error during chat", e)
            throw e
        }
    }

    fun chatStream(messages: List<ChatMessage>): Flow<ChatStreamEvent> = flow {
        ensureEngineLoaded()
        resetInactivityTimer()
        emitAll(chatEngine.generateResponseStream(messages))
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
