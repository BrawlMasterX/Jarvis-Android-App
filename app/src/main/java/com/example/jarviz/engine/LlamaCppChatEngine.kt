package com.example.jarviz.engine

import android.util.Log
import com.example.jarviz.ChatMessage
import com.example.jarviz.tools.ThinkModeState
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
 * Thinking-Verhalten: [enableThinking] ist die Capability des Modells (aus den
 * Modell-Einstellungen). Solange das Modell kein Thinking unterstützt (oder der
 * Denk-Modus-State inaktiv ist), wird /no_think an die letzte Nutzernachricht
 * angehängt. Thinking-unterstützte Modelle können per State-Tag <think:active>
 * selbst in den Denk-Modus wechseln.
 */
class LlamaCppChatEngine(
    private val modelPath: String,
    enableThinking: Boolean = false
) : ChatEngine {
    
    private val TAG = "LlamaCppChatEngine"

    init {
        // Capability des Modells an den globalen State-Handler melden (wie STATE_REGISTRY im Gateway).
        ThinkModeState.setModelSupportsThinking(enableThinking)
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
        // Konsistent zu OllamaChatEngine: Exception loggen und erneut werfen —
        // Fehler sollen nicht als normaler Antwort-String "Error: ..." in den
        // Chatverlauf einfließen. Der einzige Produktions-Caller (ModelManager.chat,
        // app/src/main/java/com/example/jarviz/ModelManager.kt) fängt die Exception
        // bereits mit try/catch ab und formatiert sie dort.
        try {
            val prompt = constructPrompt(messages)
            val thinkingActive = ThinkModeState.modelSupportsThinking && ThinkModeState.thinkModeActive
            nativeChat(modelPath, prompt, disableThinking = !thinkingActive)
        } catch (e: Exception) {
            Log.e(TAG, "Error during native chat", e)
            throw e
        }
    }

    override fun generateResponseStream(messages: List<ChatMessage>): Flow<ChatStreamEvent> = callbackFlow {
        val prompt = constructPrompt(messages)
        val thinkingActive = ThinkModeState.modelSupportsThinking && ThinkModeState.thinkModeActive
        val disableThinking = !thinkingActive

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
            nativeChatStream(modelPath, prompt, callback, disableThinking)
        } catch (e: Exception) {
            close(e)
        }

        awaitClose {
            // Cleanup on cancellation
            // TODO: Blockierender JNI-Call (nativeChatStream) kann bei Collector-
            // Abbruch nicht unterbrochen werden. Pruefung der nativen Schicht
            // (app/src/main/cpp/native-lib.cpp): Es existiert KEIN Abort-/Interrupt-
            // Mechanismus (kein Cancellation-Token, keine Interrupt-faehige Warte-
            // schleife). Daher kann hier nur abgelehnt werden — keine erfundene
            // Native-API. Sobald die Native-Schicht einen Abort liefert (z. B.
            // nativeAbortChatStream() mit Atomic-Flag in der Generationsschleife),
            // ihn hier aufrufen.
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
        if (messages.isEmpty()) return ""

        // Safely fits within 32k token context.
        val maxPromptChars = 80000
        val listToProcess = if (messages.sumOf { it.text.length } <= maxPromptChars) {
            messages
        } else {
            truncateMessagesToBudget(messages, maxPromptChars)
        }

        // Reasoning-Direktive für lokale Modelle: /no_think schaltet das Denken bei
        // allen Qwen/Llama/DeepSeek-artigen Modellen in llama.cpp ab.
        // Regel: Nur wenn das Modell Thinking unterstützt UND der Denk-Modus-State
        // aktiv ist (State-Tag <think:active> im Textverlauf), bleibt /no_think weg.
        val thinkingActive = ThinkModeState.modelSupportsThinking && ThinkModeState.thinkModeActive
        val lastUserIndex = if (!thinkingActive) listToProcess.indexOfLast { it.isUser } else -1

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


    /**
     * Kürzt die Chronik auf ein Zeichen-Budget für das Kontextfenster:
     * - Eine führende System-Nachricht (Tool-Anweisungen) bleibt ganz vorne erhalten
     *   und wird bei Übergröße hart gekürzt, damit das Modell die Tool-Regeln nie verliert.
     * - Die letzte Nutzernachricht (die eigentliche Frage) bleibt immer im Prompt und
     *   wird bei Übergröße hart gekürzt — so geht die aktuelle Frage nie verloren.
     * - Ältere Nachrichten werden von hinten ergänzt, solange sie ins Budget passen.
     */
    private fun truncateMessagesToBudget(messages: List<ChatMessage>, maxChars: Int): List<ChatMessage> {
        val lastUserIdx = messages.indexOfLast { it.isUser }

        // Führende System-Nachricht (Tool-Anweisungen) vorne halten.
        val head = messages.firstOrNull()
            ?.takeIf { !it.isUser && it.senderName == "System" }
            ?.let { first -> if (first.text.length > maxChars) first.copy(text = first.text.take(maxChars)) else first }

        val tail = ArrayDeque<ChatMessage>()
        var accChars = head?.text?.length?.toLong() ?: 0L
        var i = messages.lastIndex
        while (i >= 0) {
            // Index 0 wurde bereits als head übernommen (falls vorhanden) — nicht doppelt aufnehmen.
            if (i == 0 && head != null) break
            // Nur die letzte Nutzernachricht darf das Budget im Notfall sprengen.
            if (i != lastUserIdx && accChars + messages[i].text.length > maxChars) break
            val msg = messages[i]
            val effective = if (msg.text.length > maxChars && i == lastUserIdx) {
                msg.copy(text = msg.text.takeLast(maxChars))
            } else {
                msg
            }
            tail.addFirst(effective)
            accChars += effective.text.length
            i--
        }

        return buildList {
            head?.let { add(it) }
            addAll(tail)
        }
    }

    private external fun nativeChat(modelPath: String, prompt: String, disableThinking: Boolean): String
    private external fun nativeChatStream(modelPath: String, prompt: String, callback: TokenCallback, disableThinking: Boolean)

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
            System.loadLibrary("jarviz_native")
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