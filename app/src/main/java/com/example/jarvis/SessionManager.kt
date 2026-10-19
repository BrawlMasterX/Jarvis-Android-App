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
            sessions.sortedByDescending { it.lastUpdated }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load sessions", e)
            emptyList()
        }
    }

    /**
     * Saves the entire list of sessions to internal storage.
     */
    fun saveSessions(sessions: List<ChatSession>) {
        try {
            val jsonArray = JSONArray()
            for (session in sessions) {
                jsonArray.put(serializeSession(session))
            }
            val file = File(context.filesDir, SESSIONS_FILE_NAME)
            file.writeText(jsonArray.toString())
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

    fun getSession(sessionId: String): ChatSession? {
        return getSessions().find { it.id == sessionId }
    }

    // --- Serialization Helpers ---

    private fun serializeSession(session: ChatSession): JSONObject {
        val json = JSONObject()
        json.put("id", session.id)
        json.put("title", session.title)
        json.put("lastUpdated", session.lastUpdated)

        val messagesArray = JSONArray()
        for (msg in session.messages) {
            val msgJson = JSONObject()
            msgJson.put("id", msg.id)
            msgJson.put("text", msg.text)
            msgJson.put("isUser", msg.isUser)
            msgJson.put("senderName", msg.senderName)
            messagesArray.put(msgJson)
        }
        json.put("messages", messagesArray)
        return json
    }

    private fun parseSession(json: JSONObject): ChatSession {
        val id = json.getString("id")
        val title = json.getString("title")
        val lastUpdated = json.getLong("lastUpdated")

        val messages = mutableListOf<ChatMessage>()
        val messagesArray = json.getJSONArray("messages")
        for (i in 0 until messagesArray.length()) {
            val msgJson = messagesArray.getJSONObject(i)
            messages.add(
                ChatMessage(
                    id = msgJson.optString("id", UUID.randomUUID().toString()),
                    text = msgJson.getString("text"),
                    isUser = msgJson.getBoolean("isUser"),
                    senderName = msgJson.optString("senderName", "KI")
                )
            )
        }

        return ChatSession(id, title, messages, lastUpdated)
    }
}
