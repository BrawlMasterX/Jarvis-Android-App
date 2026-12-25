package com.example.jarvis

import android.content.Context

import android.util.Log
import com.example.jarvis.domain.toolcall.ToolCallRecord
import com.example.jarvis.domain.toolcall.toJsonArray
import com.example.jarvis.domain.toolcall.toolCallRecordFromJson
import com.example.jarvis.model.Attachment
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Persistiert Chat-Sessions als JSON in den internen Speicher (chat_sessions.json).
 *
 * Schreibstrategie: Write-Through — jede Änderung (Nachricht, Titel, Pin, Ordner)
 * wird sofort auf den Disk geschrieben, damit nichts bei einem Absturz verloren geht.
 * Alle öffentlichen Methoden sind @Synchronized, da Streaming- und UI-Thread parallel
 * schreiben. Ein In-Memory-Cache vermeidet bei jedem Update einen kompletten Disk-Read.
 */
class SessionManager(private val context: Context) {

    private val TAG = "SessionManager"
    private val SESSIONS_FILE_NAME = "chat_sessions.json"

    // --- Write-Through: Jede Änderung wird sofort persistiert (kein Debounce) ---
    // Alle öffentlichen Methoden sind @Synchronized, damit parallele Aufrufe
    // (z. B. Streaming-Thread + UI-Thread) nicht gleichzeitig in pendingUpdates
    // oder in die Datei schreiben.
    private val pendingUpdates = LinkedHashMap<String, ChatSession>()

    // In-Memory-Cache: vermeidet bei jedem Write-Through-Update einen kompletten
    // Disk-Read + JSON-Parse der gesamten Session-Datei.
    @Volatile
    private var cachedSessions: List<ChatSession>? = null

    /**
     * Loads all chat sessions from the internal storage.
     */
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
            // Sort: Pinned first (by lastUpdated), then unpinned (by lastUpdated)
            sessions.sortedWith(compareByDescending<ChatSession> { it.isPinned }.thenByDescending { it.lastUpdated })
                .also { cachedSessions = it }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load sessions", e)
            emptyList()
        }
    }

    /**
     * Saves the entire list of sessions to internal storage (atomic write).
     */
    @Synchronized
    private fun saveSessions(sessions: List<ChatSession>) {
        try {
            val jsonArray = JSONArray()
            for (session in sessions) {
                jsonArray.put(serializeSession(session))
            }
            val file = File(context.filesDir, SESSIONS_FILE_NAME)
            val tmpFile = File(context.filesDir, "$SESSIONS_FILE_NAME.tmp")
            tmpFile.writeText(jsonArray.toString())
            if (tmpFile.exists()) {
                if (file.exists()) file.delete()
                tmpFile.renameTo(file)
            }
            // Cache in derselben Sortierung wie getSessions() aktualisieren.
            cachedSessions = sessions.sortedWith(compareByDescending<ChatSession> { it.isPinned }.thenByDescending { it.lastUpdated })
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save sessions", e)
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

    /**
     * Markiert eine Session als geändert und schreibt sie SOFORT (write-through) auf den Disk.
     * Keine Verzögerung: jede Nachricht, jeder Titel, jeder Tool-Call überlebt einen Absturz.
     */
    @Synchronized
    fun updateSession(updatedSession: ChatSession) {
        pendingUpdates[updatedSession.id] = updatedSession
        flushPendingUpdates()
    }

    /**
     * Schreibt alle ausstehenden updateSession()-Änderungen sofort auf den Disk.
     */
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
    fun updateSessionTitle(sessionId: String, newTitle: String, isInitialSimulationTitle: Boolean = false) {
        flushPendingUpdates()
        val sessions = getSessions().toMutableList()
        val session = sessions.find { it.id == sessionId }
        if (session != null) {
            session.title = newTitle.trim().ifEmpty { "Neuer Chat" }
            session.isInitialSimulationTitle = isInitialSimulationTitle
            // Wichtig: lastUpdated wird hier NICHT gesetzt — die Reihenfolge der
            // Sessionliste ändert sich nur durch neue Nachrichten, nicht durch
            // reine Titel-Änderungen.
            saveSessions(sessions)
        }
    }

    @Synchronized
    fun togglePinSession(sessionId: String) {
        flushPendingUpdates()
        val sessions = getSessions().toMutableList()
        val session = sessions.find { it.id == sessionId }
        if (session != null) {
            session.isPinned = !session.isPinned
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

    // --- Serialization Helpers ---

    private fun serializeSession(session: ChatSession): JSONObject {
        val json = JSONObject()
        json.put("id", session.id)
        json.put("title", session.title)
        json.put("lastUpdated", session.lastUpdated)
        json.put("isPinned", session.isPinned)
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
        val folder = if (json.has("folder") && !json.isNull("folder")) json.getString("folder") else null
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

            val (finalThinking, cleanedText) = if (!isUser && (rawText.contains("<think", ignoreCase = true) || rawText.contains("<thought", ignoreCase = true) || rawText.contains("<reasoning", ignoreCase = true))) {
                val split = com.example.jarvis.tools.ToolCallParser.splitThinking(rawText)
                val textClean = com.example.jarvis.tools.ToolCallParser.removeToolCalls(split.answer)
                val combinedThink = listOfNotNull(savedThinkingText, split.thinking.ifBlank { null })
                    .distinct()
                    .joinToString("\n\n")
                    .ifBlank { null }
                Pair(combinedThink, textClean)
            } else {
                Pair(savedThinkingText, if (isUser) rawText else com.example.jarvis.tools.ToolCallParser.removeToolCalls(rawText))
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
                    attachments = Attachment.fromJsonArray(msgJson.optJSONArray("attachments"))
                )
            )
        }

        return ChatSession(id, title, messages, lastUpdated, isPinned, folder, isInitialSimulationTitle)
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