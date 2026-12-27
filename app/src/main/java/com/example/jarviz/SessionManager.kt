package com.example.jarviz

import android.content.Context
import android.util.Log
import com.example.jarviz.domain.toolcall.ToolCallRecord
import com.example.jarviz.domain.toolcall.toJsonArray
import com.example.jarviz.domain.toolcall.toolCallRecordFromJson
import com.example.jarviz.model.Attachment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Persistiert Chat-Sessions als JSON in den internen Speicher (chat_sessions.json).
 */
class SessionManager(private val context: Context) {

    private val TAG = "SessionManager"
    private val SESSIONS_FILE_NAME = "chat_sessions.json"

    private val pendingUpdates = LinkedHashMap<String, ChatSession>()

    @Volatile
    private var cachedSessions: List<ChatSession>? = null

    private val _sessionsFlow = MutableStateFlow<List<ChatSession>>(emptyList())
    val sessionsFlow: StateFlow<List<ChatSession>> = _sessionsFlow.asStateFlow()

    /**
     * Eigener Scope für das Persistieren auf Disk: Datei-I/O läuft auf [Dispatchers.IO],
     * damit kein Save den Main-Thread blockiert. Der In-Memory-State
     * (cachedSessions / _sessionsFlow) bleibt synchron aktuell.
     */
    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Serialisiert parallele Disk-Writes, damit tmp-Datei und Umbenennung sich nicht gegenseitig stören. */
    private val persistMutex = Mutex()

    init {
        _sessionsFlow.value = getSessions()
    }

    @Synchronized
    fun reload(): List<ChatSession> {
        cachedSessions = null
        val sessions = getSessions()
        _sessionsFlow.value = sessions
        return sessions
    }

    @Synchronized
    fun getSessions(): List<ChatSession> {
        cachedSessions?.let { return it }

        val file = File(context.filesDir, SESSIONS_FILE_NAME)
        if (!file.exists()) return emptyList()

        return try {
            val jsonString = file.readText()
            val jsonArray = JSONArray(jsonString)
            val sessions = mutableListOf<ChatSession>()

            for (i in 0 until jsonArray.length()) {
                sessions.add(parseSession(jsonArray.getJSONObject(i)))
            }
            // Sort: Favoriten first, then by lastUpdated descending
            sessions.sortedWith(
                compareByDescending<ChatSession> { it.folder == "Favoriten" }
                    .thenByDescending { it.lastUpdated }
            ).also { cachedSessions = it }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load sessions", e)
            emptyList()
        }
    }

    @Synchronized
    private fun saveSessions(sessions: List<ChatSession>) {
        // State synchron im Speicher aktuell halten (Main-Thread-sicher).
        val sorted = sessions.sortedWith(
            compareByDescending<ChatSession> { it.folder == "Favoriten" }
                .thenByDescending { it.lastUpdated }
        )
        cachedSessions = sorted
        _sessionsFlow.value = sorted

        // Serialisierung ist reine CPU-Arbeit und bleibt synchron; nur das Datei-I/O
        // wird in den Persist-Scope (Dispatchers.IO) verlagert.
        val jsonString: String = try {
            val jsonArray = JSONArray()
            for (session in sessions) {
                jsonArray.put(serializeSession(session))
            }
            jsonArray.toString()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to serialize sessions", e)
            return
        }

        persistScope.launch {
            try {
                persistMutex.withLock { writeSessionsAtomically(jsonString) }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save sessions", e)
            }
        }
    }

    /**
     * Atomarer Austausch: Neuer Inhalt landet zuerst in der tmp-Datei; die aktuelle
     * Datei wird dann nach .bak umbenannt und tmp -> Zieldatei. Schlägt ein Schritt
     * fehl, wird das Backup zurückgerenamt (kein Datenverlust wie bei delete()-vor-rename).
     */
    private fun writeSessionsAtomically(jsonString: String) {
        val file = File(context.filesDir, SESSIONS_FILE_NAME)
        val tmpFile = File(context.filesDir, "$SESSIONS_FILE_NAME.tmp")
        val backupFile = File(context.filesDir, "$SESSIONS_FILE_NAME.bak")
        tmpFile.writeText(jsonString)
        if (file.exists()) {
            if (backupFile.exists()) backupFile.delete()
            if (!file.renameTo(backupFile)) {
                tmpFile.delete()
                error("Backup-Rename fehlgeschlagen: $file -> ${backupFile.path}")
            }
        }
        if (!tmpFile.renameTo(file)) {
            // Rollback: alte Datei aus dem Backup wiederherstellen.
            if (!backupFile.renameTo(file)) {
                Log.e(TAG, "Atomarer Save fehlgeschlagen UND Rollback ist fehlgeschlagen")
            }
            error("Rename tmp -> Zieldatei fehlgeschlagen: ${tmpFile.path} -> ${file.path}")
        }
    }

    @Synchronized
    fun addSession(session: ChatSession) {
        flushPendingUpdates()
        val sessions = getSessions().toMutableList()
        sessions.removeIf { it.id == session.id }
        sessions.add(0, session)
        saveSessions(sessions)
    }

    @Synchronized
    fun deleteSession(sessionId: String) {
        flushPendingUpdates()
        val sessions = getSessions().toMutableList()
        if (sessions.removeIf { it.id == sessionId }) {
            saveSessions(sessions)
        }
    }

    @Synchronized
    fun updateSession(updatedSession: ChatSession) {
        pendingUpdates[updatedSession.id] = updatedSession
        flushPendingUpdates()
    }

    @Synchronized
    fun flushPendingUpdates() {
        if (pendingUpdates.isEmpty()) return

        val updates = LinkedHashMap(pendingUpdates)
        pendingUpdates.clear()

        val sessions = getSessions().toMutableList()
        for ((_, session) in updates) {
            val index = sessions.indexOfFirst { it.id == session.id }
            if (index != -1) {
                sessions[index] = session
            } else {
                sessions.add(0, session)
            }
        }
        saveSessions(sessions)
    }

    @Synchronized
    fun updateSessionTitle(sessionId: String, newTitle: String, isInitialSimulationTitle: Boolean? = null) {
        flushPendingUpdates()
        val sessions = getSessions().toMutableList()
        val session = sessions.find { it.id == sessionId }
        if (session != null) {
            session.title = newTitle.trim().ifEmpty { "Neuer Chat" }
            // null = vorhandenen Wert erhalten (Beim bloßen Umbenennen darf das Flag
            // nicht stillschweigend auf false zurückgesetzt werden).
            if (isInitialSimulationTitle != null) {
                session.isInitialSimulationTitle = isInitialSimulationTitle
            }
            saveSessions(sessions)
        }
    }

    @Synchronized
    fun moveSessionToFolder(sessionId: String, folderName: String?) {
        flushPendingUpdates()
        val sessions = getSessions().toMutableList()
        val session = sessions.find { it.id == sessionId }
        if (session != null) {
            session.folder = folderName?.trim()?.ifEmpty { null }
            saveSessions(sessions)
        }
    }

    fun getSession(sessionId: String): ChatSession? {
        return getSessions().find { it.id == sessionId }
    }

    private fun serializeSession(session: ChatSession): JSONObject {
        val json = JSONObject()
        json.put("id", session.id)
        json.put("title", session.title)
        json.put("lastUpdated", session.lastUpdated)
        json.put("folder", session.folder ?: JSONObject.NULL)
        json.put("isInitialSimulationTitle", session.isInitialSimulationTitle)

        val messagesArray = JSONArray()
        val currentMsgs = synchronized(session.messages) { session.messages.toList() }
        for (msg in currentMsgs) {
            val msgJson = JSONObject()
            msgJson.put("id", msg.id)
            msgJson.put("text", msg.text)
            msgJson.put("isUser", msg.isUser)
            msgJson.put("senderName", msg.senderName)
            msgJson.put("timestamp", msg.timestamp)
            if (msg.postToolText != null) {
                msgJson.put("postToolText", msg.postToolText)
            } else {
                msgJson.put("postToolText", JSONObject.NULL)
            }
            if (!msg.thinkingText.isNullOrBlank()) {
                msgJson.put("thinkingText", msg.thinkingText)
            }
            if (msg.toolCalls.isNotEmpty()) {
                msgJson.put("toolCalls", msg.toolCalls.toJsonArray())
            }
            if (msg.stateChanges.isNotEmpty()) {
                msgJson.put("stateChanges", JSONArray(msg.stateChanges))
            }
            if (msg.attachments.isNotEmpty()) {
                msgJson.put("attachments", Attachment.toJsonArray(msg.attachments))
            }
            msgJson.put("tokensPerSecond", msg.tokensPerSecond ?: JSONObject.NULL)
            messagesArray.put(msgJson)
        }
        json.put("messages", messagesArray)
        return json
    }

    private fun parseSession(json: JSONObject): ChatSession {
        val id = json.getString("id")
        val title = json.getString("title")
        val lastUpdated = json.getLong("lastUpdated")
        val isPinned = json.optBoolean("isPinned", false)
        var folder = if (json.has("folder") && !json.isNull("folder")) json.getString("folder") else null

        // Migrate old isPinned to Favoriten folder
        if (isPinned && (folder == null || folder.isBlank())) {
            folder = "Favoriten"
        }

        val isInitialSimulationTitle = json.optBoolean("isInitialSimulationTitle", false)

        val messages = mutableListOf<ChatMessage>()
        val messagesArray = json.getJSONArray("messages")
        for (i in 0 until messagesArray.length()) {
            val msgJson = messagesArray.getJSONObject(i)
            val postToolText = if (msgJson.has("postToolText") && !msgJson.isNull("postToolText")) msgJson.getString("postToolText") else null
            val isUser = msgJson.optBoolean("isUser", false)
            val rawText = msgJson.optString("text", "")
            val savedThinkingText = msgJson.optString("thinkingText", "").ifBlank { null }
            val toolCalls = parseToolCalls(msgJson)
            val stateChanges = parseStateChanges(msgJson)
            val tokensPerSecond = if (msgJson.has("tokensPerSecond") && !msgJson.isNull("tokensPerSecond")) {
                msgJson.optDouble("tokensPerSecond").toFloat()
            } else {
                null
            }
            val timestamp = msgJson.optLong("timestamp", 0L)

            val (finalThinking, cleanedText) = if (!isUser && (rawText.contains("<think", ignoreCase = true) || rawText.contains("<thought", ignoreCase = true) || rawText.contains("<reasoning", ignoreCase = true))) {
                val split = com.example.jarviz.tools.ToolCallParser.splitThinking(rawText)
                val textClean = com.example.jarviz.tools.ToolCallParser.removeToolCalls(split.answer)
                val combinedThink = listOfNotNull(savedThinkingText, split.thinking.ifBlank { null })
                    .distinct()
                    .joinToString("\n\n")
                    .ifBlank { null }
                Pair(combinedThink, textClean)
            } else {
                Pair(savedThinkingText, if (isUser) rawText else com.example.jarviz.tools.ToolCallParser.removeToolCalls(rawText))
            }

            messages.add(
                ChatMessage(
                    id = msgJson.optString("id", UUID.randomUUID().toString()),
                    text = cleanedText,
                    isUser = isUser,
                    senderName = msgJson.optString("senderName", "KI"),
                    toolCalls = toolCalls,
                    postToolText = postToolText,
                    thinkingText = finalThinking,
                    stateChanges = stateChanges,
                    attachments = Attachment.fromJsonArray(msgJson.optJSONArray("attachments")),
                    tokensPerSecond = tokensPerSecond,
                    timestamp = timestamp
                )
            )
        }

        return ChatSession(id, title, messages, lastUpdated, folder, isInitialSimulationTitle)
    }

    private fun parseToolCalls(msgJson: JSONObject): List<ToolCallRecord> {
        if (!msgJson.has("toolCalls")) return emptyList()
        return try {
            val arr = msgJson.getJSONArray("toolCalls")
            (0 until arr.length()).map { toolCallRecordFromJson(arr.getJSONObject(it)) }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse toolCalls of message", e)
            emptyList()
        }
    }

    private fun parseStateChanges(msgJson: JSONObject): List<String> {
        if (!msgJson.has("stateChanges")) return emptyList()
        return try {
            val arr = msgJson.getJSONArray("stateChanges")
            (0 until arr.length()).map { arr.getString(it) }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse stateChanges of message", e)
            emptyList()
        }
    }
}
