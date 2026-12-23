package com.example.jarvis.engine

import android.util.Log
import com.example.jarvis.ChatMessage
import com.example.jarvis.ModelInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * ChatEngine-Implementierung für eine Modell-Fallback-Kette (Chain).
 *
 * Ablauf: Modell 1 wird probiert; schlägt es fehl, wird automatisch auf Modell 2 usw.
 * zurückgefallen. Das erfolgreich ausgeführte Modell wird in [lastSuccessfulModelInfo]
 * gemerkt (Vererbung der Titelseinstellungen).
 *
 * WICHTIG (Bugfix): Die Engines werden nur EINMAL pro Ketten-Instanz erzeugt (lazy Cache).
 * Vorher wurde [getEngines] bei JEDER Chat-Anfrage neu aufgerufen — jeder
 * [LlamaCppChatEngine]-Konstruktor lädt dabei sofort das Modell in den RAM und
 * jeder [OllamaChatEngine]-Konstruktor setzt [com.example.jarvis.tools.ThinkModeState]
 * global (was u. a. den Denkmodus-Aktiv-State zurücksetzt). Das erzeugte pro Anfrage
 * einen Performance-Killer und konnte die Thinking-Capability verfälschen.
 */
class ChainChatEngine(
    private val modelPaths: List<String>,
    private val modelInfoProvider: (String) -> ModelInfo?
) : ChatEngine {

    private val TAG = "ChainChatEngine"
    private val FALLBACK_NOTICE = "Hinweis: Du läufst aktuell als lokales Fallback-Modell, da der Primary-Server nicht erreichbar war. Halte deine Antworten präzise und ressourcenschonend."

    var lastSuccessfulModelInfo: ModelInfo? = null
        private set

    /**
     * Gebaut wird genau EINMAL (by lazy): Engine-Konstruktoren haben Seiteneffekte
     * (RAM-Laden, globaler ThinkModeState) — daher dürfen sie nicht pro Anfrage
     * neu erzeugt werden.
     */
    private val cachedEngines: List<Triple<String, ModelInfo, ChatEngine>> by lazy { buildEngines() }

    /** Liefert die (einmalig gebauten) Engines der Kette in Konfigurationsreihenfolge. */
    private fun getEngines(): List<Triple<String, ModelInfo, ChatEngine>> = cachedEngines

    /** Baut aus den konfigurierten Pfaden die konkreten Engine-Instanzen (einmalig, siehe [cachedEngines]). */
    private fun buildEngines(): List<Triple<String, ModelInfo, ChatEngine>> {
        return modelPaths.mapNotNull { path ->
            val info = modelInfoProvider(path)
            if (info != null) {
                val engine = when (info) {
                    is ModelInfo.Local -> LlamaCppChatEngine(info.path, enableThinking = info.supportsThinking)
                    is ModelInfo.Ollama -> OllamaChatEngine(rawUrl = info.url, modelName = info.modelName, apiKey = null, enableThinking = info.supportsThinking)
                    is ModelInfo.JarvisPc -> OllamaChatEngine(rawUrl = info.url, modelName = null, apiKey = null, enableThinking = info.supportsThinking)
                    is ModelInfo.Simulation -> SimulatedChatEngine()
                    is ModelInfo.Chain -> null
                }
                if (engine != null) Triple(path, info, engine) else null
            } else null
        }
    }

    private fun prepareFallbackMessages(messages: List<ChatMessage>): List<ChatMessage> {
        val mutable = messages.toMutableList()
        val existingSystemIndex = mutable.indexOfFirst { !it.isUser && it.senderName == "System" }
        if (existingSystemIndex != -1) {
            val existingMsg = mutable[existingSystemIndex]
            mutable[existingSystemIndex] = existingMsg.copy(
                text = existingMsg.text + "\n\n" + FALLBACK_NOTICE
            )
        } else {
            mutable.add(0, ChatMessage(text = FALLBACK_NOTICE, isUser = false, senderName = "System"))
        }
        return mutable
    }

    override suspend fun generateResponse(messages: List<ChatMessage>): String = withContext(Dispatchers.IO) {
        val engines = getEngines()
        if (engines.isEmpty()) {
            return@withContext "Error: Keine gültigen Modelle in der Kette konfiguriert."
        }

        var lastException: Exception? = null
        for ((index, item) in engines.withIndex()) {
            val (path, info, engine) = item
            try {
                Log.d(TAG, "Trying chain model path (index $index): $path")
                val isFallback = index > 0
                val effectiveMessages = if (isFallback && (info is ModelInfo.Local || !info.isRemote)) {
                    prepareFallbackMessages(messages)
                } else messages

                val response = engine.generateResponse(effectiveMessages)
                if (response.isNotBlank() && !response.startsWith("Error:")) {
                    lastSuccessfulModelInfo = info
                    return@withContext response
                } else if (response.startsWith("Error:")) {
                    throw Exception(response)
                }
                lastSuccessfulModelInfo = info
                return@withContext response
            } catch (e: Exception) {
                Log.w(TAG, "Chain model $path failed: ${e.message}, trying next model in chain", e)
                lastException = e
            }
        }

        throw lastException ?: Exception("Alle Modelle in der Kette sind fehlgeschlagen.")
    }

    override fun generateResponseStream(messages: List<ChatMessage>): Flow<ChatStreamEvent> = flow {
        val engines = getEngines()
        if (engines.isEmpty()) {
            emit(ChatStreamEvent(chunk = "Error: Keine gültigen Modelle in der Kette konfiguriert."))
            return@flow
        }

        var success = false
        var lastException: Exception? = null

        for ((index, item) in engines.withIndex()) {
            val (path, info, engine) = item
            try {
                Log.d(TAG, "Streaming from chain model path (index $index): $path")
                val isFallback = index > 0
                val effectiveMessages = if (isFallback && (info is ModelInfo.Local || !info.isRemote)) {
                    prepareFallbackMessages(messages)
                } else messages

                engine.generateResponseStream(effectiveMessages).collect { event ->
                    emit(event)
                }
                lastSuccessfulModelInfo = info
                success = true
                break
            } catch (e: Exception) {
                Log.w(TAG, "Chain streaming failed on model $path: ${e.message}, trying next", e)
                lastException = e
            }
        }

        if (!success) {
            throw lastException ?: Exception("Alle Modelle in der Kette (Stream) sind fehlgeschlagen.")
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        val engines = getEngines()
        if (engines.isEmpty()) {
            return@withContext Result.failure(Exception("Keine gültigen Modelle in der Kette."))
        }
        val results = mutableListOf<String>()
        for ((path, _, engine) in engines) {
            val res = engine.testConnection()
            if (res.isSuccess) {
                results.add("$path: ${res.getOrNull()}")
            } else {
                results.add("$path: Fehlgeschlagen (${res.exceptionOrNull()?.message})")
            }
        }
        Result.success("Ketten-Test (${engines.size} Modelle):\n" + results.joinToString("\n"))
    }
}
