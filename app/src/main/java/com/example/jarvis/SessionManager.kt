package com.example.jarvis

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class SessionManager(private val context: Context) {

    private val TAG = "SessionManager"
    private val SESSIONS_FILE_NAME = "chat_sessions.json"

    /**
     * Loads all chat sessions from the internal storage.
     */
    fun getSessions(): List<ChatSession> {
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
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load sessions", e)
            emptyList()
        }
    }

    /**
     * Saves the entire list of sessions to internal storage.
     */
    @Synchronized
    fun saveSessions(sessions: List<ChatSession>) {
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
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save sessions", e)
        }
    }

    fun addSession(session: ChatSession) {
        val sessions = getSessions().toMutableList()
        sessions.removeIf { it.id == session.id }
        sessions.add(0, session)
        saveSessions(sessions)
    }

    fun deleteSession(sessionId: String) {
        val sessions = getSessions().toMutableList()
        if (sessions.removeIf { it.id == sessionId }) {
            saveSessions(sessions)
        }
    }

    fun updateSession(updatedSession: ChatSession) {
        val sessions = getSessions().toMutableList()
        val index = sessions.indexOfFirst { it.id == updatedSession.id }
        if (index != -1) {
            sessions[index] = updatedSession
        } else {
            sessions.add(0, updatedSession)
        }
        saveSessions(sessions)
    }

    fun updateSessionTitle(sessionId: String, newTitle: String) {
        val sessions = getSessions().toMutableList()
        val session = sessions.find { it.id == sessionId }
        if (session != null) {
            session.title = newTitle.trim().ifEmpty { "Neuer Chat" }
            session.lastUpdated = System.currentTimeMillis()
            saveSessions(sessions)
        }
    }

    fun togglePinSession(sessionId: String) {
        val sessions = getSessions().toMutableList()
        val session = sessions.find { it.id == sessionId }
        if (session != null) {
            session.isPinned = !session.isPinned
            saveSessions(sessions)
        }
    }

    fun moveSessionToFolder(sessionId: String, folderName: String?) {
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

        val messagesArray = JSONArray()
        val currentMsgs = synchronized(session.messages) { session.messages.toList() }
        for (msg in currentMsgs) {
            val msgJson = JSONObject()
            msgJson.put("id", msg.id)
            msgJson.put("text", msg.text)
            msgJson.put("isUser", msg.isUser)
            msgJson.put("senderName", msg.senderName)
            if (msg.thought != null) {
                msgJson.put("thought", msg.thought)
            } else {
                msgJson.put("thought", JSONObject.NULL)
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

        val messages = mutableListOf<ChatMessage>()
        val messagesArray = json.getJSONArray("messages")
        for (i in 0 until messagesArray.length()) {
            val msgJson = messagesArray.getJSONObject(i)
            val thought = if (msgJson.has("thought") && !msgJson.isNull("thought")) msgJson.getString("thought") else null
            messages.add(
                ChatMessage(
                    id = msgJson.optString("id", UUID.randomUUID().toString()),
                    text = msgJson.optString("text", ""),
                    isUser = msgJson.optBoolean("isUser", false),
                    senderName = msgJson.optString("senderName", "KI"),
                    thought = thought
                )
            )
        }

        return ChatSession(id, title, messages, lastUpdated, isPinned, folder)
    }
}
