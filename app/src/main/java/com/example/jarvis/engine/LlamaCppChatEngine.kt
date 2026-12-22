package com.example.jarvis.engine

import android.util.Log
import com.example.jarvis.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

interface TokenCallback {
    fun onToken(token: Any)
    fun onComplete()
    fun onError(error: String)
}

/**
 * Implementation of [ChatEngine] that uses llama.cpp via JNI with ChatML prompt formatting.
 * Schaltet Denken über /no_think im Prompt ab.
 */
class LlamaCppChatEngine(
    private val modelPath: String,
    var enableThinking: Boolean = false
) : ChatEngine {
    
    private val TAG = "LlamaCppChatEngine"

    init {
        Log.d(TAG, "Initializing LlamaCppChatEngine with model path: $modelPath")
        // ECHTES Vorab-Laden: Die Modell-Gewichte liegen sofort im RAM, sobald die Engine
        // existiert - nicht erst beim ersten Chat. Schlägt es fehl, faengt nativeChatStream
        // den lazy load weiterhin ab.
        val preloaded = try {
            nativeEnsureModelLoaded(modelPath)
        } catch (e: Throwable) {
            Log.w(TAG, "Native-Vorab-Laden fehlgeschlagen, lazy loading bleibt als Fallback aktiv", e)
            false
        }
        if (preloaded) {
            Log.d(TAG, "Modell-Gewichte wirklich im RAM: $modelPath")
        }
    }

    override suspend fun generateResponse(messages: List<ChatMessage>): String = withContext(Dispatchers.IO) {
        try {
            val prompt = constructPrompt(messages)
            nativeChat(modelPath, prompt)
        } catch (e: Exception) {
            Log.e(TAG, "Error during native chat", e)
            "Error: ${e.message}"
        }
    }

    override fun generateResponseStream(messages: List<ChatMessage>): Flow<ChatStreamEvent> = callbackFlow {
        val prompt = constructPrompt(messages)
        val callback = object : TokenCallback {
            override fun onToken(token: Any) {
                val decoded = when (token) {
                    is String -> token
                    is ByteArray -> String(token, Charsets.UTF_8)
                    else -> ""
                }
                trySend(ChatStreamEvent(chunk = decoded))
            }

            override fun onComplete() {
                close()
            }

            override fun onError(error: String) {
                close(Exception(error))
            }
        }

        try {
            nativeChatStream(modelPath, prompt, callback)
        } catch (e: Exception) {
            close(e)
        }

        awaitClose {
            // Cleanup on cancellation
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        if (modelPath.isNotBlank()) {
            Result.success("Model path provided: $modelPath")
        } else {
            Result.failure(Exception("Model path is empty"))
        }
    }

    /**
     * Constructs prompt using standard ChatML format (<|im_start|>role\n...<|im_end|>)
     * which Qwen, Llama, and other GGUF models natively expect for robust tool calling and role adherence.
     */
    private fun constructPrompt(messages: List<ChatMessage>): String {
        val maxPromptChars = 80000 // Safely fits within 32k token context
        val currentMessages = messages.toList()
        if (currentMessages.isEmpty()) return ""

        val totalChars = currentMessages.sumOf { it.text.length }
        val listToProcess = if (totalChars <= maxPromptChars) {
            currentMessages
        } else {
            val firstMsg = currentMessages.firstOrNull()
            val resultList = mutableListOf<ChatMessage>()
            if (firstMsg != null && firstMsg.isUser) {
                resultList.add(firstMsg)
            }
            val remaining = currentMessages.drop(if (firstMsg != null && firstMsg.isUser) 1 else 0)
            val recentMessages = mutableListOf<ChatMessage>()
            var accChars = resultList.sumOf { it.text.length }

            for (msg in remaining.reversed()) {
                if (accChars + msg.text.length > maxPromptChars) break
                recentMessages.add(0, msg)
                accChars += msg.text.length
            }
            resultList.addAll(recentMessages)
            resultList
        }

        // Reasoning-Direktive für lokale Modelle: /no_think schaltet das Denken bei
        // allen Qwen/Llama/DeepSeek-artigen Modellen in llama.cpp ab.
        // Das Trigger-Token am Ende der letzten Nutzernachricht schaltet den Denkmonolog aus.
        val lastUserIndex = if (!enableThinking) listToProcess.indexOfLast { it.isUser } else -1

        val sb = StringBuilder()
        for ((idx, originalMsg) in listToProcess.withIndex()) {
            val msg = if (idx == lastUserIndex && !originalMsg.text.contains("/no_think")) {
                originalMsg.copy(text = originalMsg.text + "\n/no_think")
            } else {
                originalMsg
            }
            val role = when {
                msg.isUser -> "user"
                msg.senderName == "System" || msg.senderName.startsWith("Tool") -> "system"
                else -> "assistant"
            }
            sb.append("<|im_start|>").append(role).append("\n").append(msg.text).append("<|im_end|>\n")
        }
        sb.append("<|im_start|>assistant\n")
        return sb.toString()
    }

    private external fun nativeChat(modelPath: String, prompt: String): String
    private external fun nativeChatStream(modelPath: String, prompt: String, callback: TokenCallback)

    /** Laedt das Modell sofort wirklich in den RAM (llama_model_load_from_file). */
    private external fun nativeEnsureModelLoaded(modelPath: String): Boolean

    /** Gibt das Modell wirklich aus dem RAM frei (llama_model_free). */
    private external fun nativeUnloadModel()

    /** Oeffentliche API: Modell aus dem RAM entladen (fuer ModelManager.unloadModel). */
    fun unloadModelFromRam() {
        try {
            nativeUnloadModel()
        } catch (e: Throwable) {
            Log.w(TAG, "Native-Unload fehlgeschlagen", e)
        }
    }

    /** JNI-Bruecke zu den echten llama.cpp-Statistiken (Aequivalent zu "ollama ps"). */
    private external fun nativeGetMemoryStats(): String

    /**
     * Echte, abgefragte Werte des geladenen Modells - keine Schaetzungen:
     * @param tensorBytes Exakte Groesse aller Modell-Tensoren (llama_model_size)
     * @param paramCount Echte Parameteranzahl des Modells
     * @param processVmRssKb Residenter Prozess-RAM aus /proc/self/status (inkl. gemappter Modelldatei)
     */
    data class NativeMemoryStats(
        val loaded: Boolean,
        val tensorBytes: Long = 0,
        val paramCount: Long = 0,
        val nCtxTrain: Long = 0,
        val processVmRssKb: Long = -1,
        val processVmHwmKb: Long = -1
    )

    /** Fragt die echten llama.cpp-Speicherwerte ab. Gibt null zurueck, falls kein Modell geladen ist oder ein Fehler auftrat. */
    fun getNativeMemoryStats(): NativeMemoryStats? = try {
        val json = org.json.JSONObject(nativeGetMemoryStats())
        NativeMemoryStats(
            loaded = json.optBoolean("loaded", false),
            tensorBytes = json.optLong("tensorBytes", 0),
            paramCount = json.optLong("paramCount", 0),
            nCtxTrain = json.optLong("nCtxTrain", 0),
            processVmRssKb = json.optLong("processVmRssKb", -1),
            processVmHwmKb = json.optLong("processVmHwmKb", -1)
        ).takeIf { it.loaded }
    } catch (_: Throwable) {
        null
    }

    companion object {
        init {
            System.loadLibrary("jarvis_native")
        }

        @JvmStatic
        private external fun nativeForceUnloadModel()

        fun forceUnloadNativeModel() {
            try {
                nativeForceUnloadModel()
            } catch (e: Throwable) {
                // ignore
            }
        }
    }
}