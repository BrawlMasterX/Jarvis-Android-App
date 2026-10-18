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
    
    private var localModelPath: String? = null
    private var chatEngine: ChatEngine = SimulatedChatEngine()
    
    // UI State tracking
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val managerScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var inactivityJob: Job? = null
    
    init {
        loadPersistedModel()
    }

    /**
     * Speichert ein neues Modell. Dies ist eine suspend Funktion, damit sie 
     * den UI-Thread während des Kopierens und Ladens nicht blockiert.
     */
    suspend fun saveModelUri(uri: Uri): Boolean = withContext(Dispatchers.IO) {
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

            val localFile = FileUtil.copyUriToInternalStorage(context, uri, fileName)
            
            if (localFile != null) {
                val newPath = localFile.absolutePath
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                
                // 1. Update die Liste aller Modelle
                val allModels = prefs.getStringSet(KEY_ALL_MODELS, emptySet())?.toMutableSet() ?: mutableSetOf()
                allModels.add(newPath)
                
                // 2. Setze dieses Modell als das zuletzt genutzte
                prefs.edit()
                    .putString(KEY_LAST_MODEL_PATH, newPath)
                    .putStringSet(KEY_ALL_MODELS, allModels)
                    .apply()
                
                // 3. Engine wechseln (schon im IO Context)
                localModelPath = newPath
                chatEngine = LlamaCppChatEngine(newPath)
                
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
            // Datei vom Speicher löschen
            val file = File(path)
            if (file.exists()) {
                val deleted = file.delete()
                Log.d(TAG, "File deleted: $path (Success: $deleted)")
            }

            if (localModelPath == path) {
                localModelPath = null
                chatEngine = SimulatedChatEngine()
                resetInactivityTimer()
            }
            
            val lastUsed = prefs.getString(KEY_LAST_MODEL_PATH, null)
            if (lastUsed == path) {
                prefs.edit().remove(KEY_LAST_MODEL_PATH).apply()
            }
            
            prefs.edit().putStringSet(KEY_ALL_MODELS, allModels).apply()
            Log.d(TAG, "Model removed from list: $path")
        }
    }

    fun switchModel(path: String) {
        if (localModelPath == path) return

        managerScope.launch {
            _isLoading.value = true
            try {
                localModelPath = path
                chatEngine = LlamaCppChatEngine(path)
                resetInactivityTimer()
                Log.d(TAG, "Switched to model: $path")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to switch to model: $path", e)
                chatEngine = SimulatedChatEngine()
                localModelPath = null
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun switchToSimulation() {
        managerScope.launch {
            _isLoading.value = true
            try {
                localModelPath = null
                chatEngine = SimulatedChatEngine()
                resetInactivityTimer()
                Log.d(TAG, "Switched to Simulation mode")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to switch to simulation mode", e)
            } finally {
                _isLoading.value = false
            }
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
        }
    }

    fun getLocalModelName(): String? {
        return localModelPath?.let { 
            val name = File(it).name
            name.substringBeforeLast(".")
        }
    }

    fun getModelDisplayName(): String {
        return getLocalModelName() ?: "Simulations-Modus (Kein GGUF Modell)"
    }

    private fun loadPersistedModel() {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val path = prefs.getString(KEY_LAST_MODEL_PATH, null)
        
        if (path != null && File(path).exists()) {
            localModelPath = path
            managerScope.launch {
                _isLoading.value = true
                try {
                    chatEngine = LlamaCppChatEngine(path)
                    Log.d(TAG, "Model path loaded from prefs: $path")
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to load persisted model: $path", e)
                    chatEngine = SimulatedChatEngine()
                    localModelPath = null
                } finally {
                    _isLoading.value = false
                }
            }
        } else {
            chatEngine = SimulatedChatEngine()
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
