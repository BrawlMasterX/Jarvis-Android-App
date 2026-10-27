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
 * Implementation of [ChatEngine] that uses llama.cpp via JNI.
 */
class LlamaCppChatEngine(private val modelPath: String) : ChatEngine {
    
    private val TAG = "LlamaCppChatEngine"

    init {
        Log.d(TAG, "Initializing LlamaCppChatEngine with model path: $modelPath")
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

    private fun constructPrompt(messages: List<ChatMessage>): String {
        val maxPromptChars = 80000 // Safely fits within 32k token context
        val currentMessages = messages.toList()
        if (currentMessages.isEmpty()) return ""

        val totalChars = currentMessages.sumOf { it.text.length }
        if (totalChars <= maxPromptChars) {
            return currentMessages.joinToString("\n") { msg ->
                if (msg.isUser) "User: ${msg.text}" else "${msg.senderName}: ${msg.text}"
            }
        }

        // Sliding window: Keep first message (initial instruction/context) and latest messages that fit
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
        return resultList.joinToString("\n") { msg ->
            val prefix = when {
                msg.isUser -> "User:"
                msg.senderName == "System" || msg.senderName.startsWith("Tool") -> "System:"
                else -> "Assistant:"
            }
            "$prefix ${msg.text}"
        }
    }

    private external fun nativeChat(modelPath: String, prompt: String): String
    private external fun nativeChatStream(modelPath: String, prompt: String, callback: TokenCallback)

    companion object {
        init {
            System.loadLibrary("jarvis_native")
        }
    }
}
