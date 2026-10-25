package com.example.jarvis.engine

import android.util.Log
import com.example.jarvis.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * ChatEngine Implementation für Ollama und OpenAI-kompatible Server/Gateways.
 * Unterstützt z. B. http://localhost:8000, Tailscale URLs (http://100.x.y.z:11434) etc.
 */
class OllamaChatEngine(
    private val rawUrl: String,
    private val modelName: String? = null,
    private val apiKey: String? = null
) : ChatEngine {

    private val TAG = "OllamaChatEngine"

    private fun getCandidateUrls(): List<String> {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return listOf("http://localhost:11434/api/chat")

        if (trimmed.endsWith("/api/chat") || trimmed.endsWith("/v1/chat/completions") || trimmed.endsWith("/api/generate")) {
            return listOf(trimmed)
        }

        val base = trimmed.removeSuffix("/")
        return listOf(
            "$base/api/chat",
            "$base/v1/chat/completions",
            base
        )
    }

    private fun buildJsonPayload(messages: List<ChatMessage>, stream: Boolean): JSONObject {
        val payload = JSONObject()
        val effectiveModel = if (!modelName.isNullOrBlank()) modelName.trim() else "default"
        payload.put("model", effectiveModel)
        payload.put("stream", stream)

        val jsonArray = JSONArray()
        for (msg in messages) {
            val msgObj = JSONObject()
            msgObj.put("role", if (msg.isUser) "user" else "assistant")
            msgObj.put("content", msg.text)
            jsonArray.put(msgObj)
        }
        payload.put("messages", jsonArray)
        return payload
    }

    override suspend fun generateResponse(messages: List<ChatMessage>): String = withContext(Dispatchers.IO) {
        val candidates = getCandidateUrls()
        var lastException: Exception? = null

        for (candidateUrl in candidates) {
            try {
                Log.d(TAG, "Trying generateResponse with candidate URL: $candidateUrl")
                val responseBuilder = StringBuilder()
                val payload = buildJsonPayload(messages, stream = true)

                val connection = (URL(candidateUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 10000
                    readTimeout = 60000
                    doInput = true
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Accept", "text/event-stream, application/json")
                    if (!apiKey.isNullOrBlank()) {
                        setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
                    }
                }

                connection.outputStream.use { os ->
                    os.write(payload.toString().toByteArray(Charsets.UTF_8))
                    os.flush()
                }

                val responseCode = connection.responseCode
                if (responseCode in 200..299) {
                    BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { reader ->
                        var line: String?
                        while (reader.readLine().also { line = it } != null) {
                            val token = parseTokenFromLine(line!!)
                            if (token != null) {
                                responseBuilder.append(token)
                            }
                        }
                    }
                    val result = responseBuilder.toString()
                    if (result.isNotBlank()) {
                        return@withContext result
                    }
                } else if (responseCode == 404 && candidates.size > 1) {
                    Log.w(TAG, "Candidate URL $candidateUrl returned 404, trying next candidate")
                    continue
                } else {
                    val errorText = try {
                        connection.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                    } catch (e: Exception) {
                        ""
                    }
                    throw Exception("HTTP $responseCode: ${connection.responseMessage}. $errorText")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error connecting to $candidateUrl: ${e.message}")
                lastException = e
            }
        }

        throw lastException ?: Exception("Verbindung fehlgeschlagen für $rawUrl")
    }

    override fun generateResponseStream(messages: List<ChatMessage>): Flow<String> = callbackFlow {
        val candidates = getCandidateUrls()
        var success = false
        var lastException: Exception? = null

        for (candidateUrl in candidates) {
            try {
                Log.d(TAG, "Streaming response from candidate URL: $candidateUrl")
                val payload = buildJsonPayload(messages, stream = true)

                val connection = (URL(candidateUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 10000
                    readTimeout = 120000
                    doInput = true
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Accept", "text/event-stream, application/json")
                    if (!apiKey.isNullOrBlank()) {
                        setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
                    }
                }

                connection.outputStream.use { os ->
                    os.write(payload.toString().toByteArray(Charsets.UTF_8))
                    os.flush()
                }

                val responseCode = connection.responseCode
                if (responseCode in 200..299) {
                    success = true
                    BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { reader ->
                        var line: String?
                        while (reader.readLine().also { line = it } != null) {
                            val token = parseTokenFromLine(line!!)
                            if (token != null && token.isNotEmpty()) {
                                trySend(token)
                            }
                        }
                    }
                    close()
                    break
                } else if (responseCode == 404 && candidates.size > 1) {
                    Log.w(TAG, "Candidate $candidateUrl returned 404, trying next")
                    continue
                } else {
                    val errorText = try {
                        connection.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                    } catch (e: Exception) {
                        ""
                    }
                    throw Exception("HTTP $responseCode: ${connection.responseMessage}. $errorText")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Streaming error on $candidateUrl: ${e.message}")
                lastException = e
            }
        }

        if (!success) {
            close(lastException ?: Exception("Verbindung fehlgeschlagen"))
        }

        awaitClose {
            // Clean up if scope is cancelled
        }
    }.flowOn(Dispatchers.IO)

    private fun parseTokenFromLine(line: String): String? {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return null
        val jsonStr = if (trimmed.startsWith("data: ")) trimmed.removePrefix("data: ").trim() else trimmed
        if (jsonStr == "[DONE]") return null

        return try {
            val json = JSONObject(jsonStr)

            // 1. Ollama /api/chat format: {"message": {"content": "..."}}
            if (json.has("message")) {
                val msgObj = json.optJSONObject("message")
                if (msgObj != null && msgObj.has("content")) {
                    return msgObj.optString("content")
                }
            }

            // 2. Ollama /api/generate format: {"response": "..."}
            if (json.has("response")) {
                return json.optString("response")
            }

            // 3. OpenAI /v1/chat/completions format: {"choices": [{"delta": {"content": "..."}}]}
            if (json.has("choices")) {
                val choices = json.optJSONArray("choices")
                if (choices != null && choices.length() > 0) {
                    val choice = choices.optJSONObject(0)
                    if (choice != null) {
                        val delta = choice.optJSONObject("delta")
                        if (delta != null && delta.has("content")) {
                            return delta.optString("content")
                        }
                        val text = choice.optString("text", "")
                        if (text.isNotEmpty()) return text
                    }
                }
            }

            null
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        try {
            val trimmed = rawUrl.trim().removeSuffix("/")
            val rootUrl = trimmed
                .removeSuffix("/api/chat")
                .removeSuffix("/v1/chat/completions")
                .removeSuffix("/v1")
                .removeSuffix("/api/generate")

            val url = URL("$rootUrl/")
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
            }
            Log.d(TAG,"connection $connection")

            val responseCode = connection.responseCode
            Log.d(TAG, "testConnection: $responseCode")
            if (responseCode in 200..299) {
                val responseText = connection.inputStream.bufferedReader().use { it.readText() }
                try {
                    val json = JSONObject(responseText)
                    val status = json.optString("status", "")
                    val service = json.optString("service", "")
                    if (status.equals("online", ignoreCase = true)) {
                        return@withContext Result.success("Status: $status | Service: ${service.ifBlank { "Jarvis Gateway" }} (Verbunden)")
                    } else if (responseText.isNotBlank()) {
                        return@withContext Result.success("Server erreichbar: $responseText")
                    }
                } catch (e: Exception) {
                    if (responseText.isNotBlank()) {
                        return@withContext Result.success("Server erreichbar: $responseText")
                    }
                }
            }

            Result.failure(Exception("Server nicht erreichbar (HTTP $responseCode)"))

        } catch (e: Exception) {

            Result.failure(e)

        }
    }
}
