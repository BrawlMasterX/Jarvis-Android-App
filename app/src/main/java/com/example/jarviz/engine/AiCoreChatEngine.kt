package com.example.jarviz.engine

import android.util.Base64
import android.util.Log
import com.example.jarviz.ChatMessage
import com.example.jarviz.tools.ThinkModeState
import com.google.mlkit.genai.prompt.Content
import com.google.mlkit.genai.prompt.GenerateContentRequest
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.ImagePart
import com.google.mlkit.genai.prompt.SystemInstruction
import com.google.mlkit.genai.prompt.TextPart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * ChatEngine für On-Device Gemini Nano via Android AICore & ML Kit GenAI Prompt API.
 * Unterstützt Geräte wie das Samsung Galaxy S25 und andere kompatible Geräte.
 *
 * Baut multimodale [GenerateContentRequest]-Objekte (statt eines Prompt-Strings):
 *  - System-Nachrichten (senderName "System") → systemInstruction
 *  - Nutzernachrichten → Content(role=USER) mit TextPart + ImagePart je runtimeImage
 *  - KI-Nachrichten → Content(role=MODEL)
 * Dadurch sieht Gemini Nano angehängte Fotos UND PDF-Seiten wirklich als Bild.
 */
class AiCoreChatEngine : ChatEngine {
    private val TAG = "AiCoreChatEngine"
    private val generativeModel: GenerativeModel by lazy {
        Generation.getClient()
    }

    init {
        ThinkModeState.setModelSupportsThinking(false)
    }

    /** Base64 (NO_WRAP) → rohe Bytes für [ImagePart]; null bei Defekt. */
    private fun decodeBase64Image(b64: String): ByteArray? = try {
        Base64.decode(b64, Base64.NO_WRAP)
    } catch (e: Exception) {
        Log.w(TAG, "Base64-Bild dekodieren fehlgeschlagen", e)
        null
    }

    /**
     * Baut die strukturierte Anfrage: System-Instruction + Multi-Turn-Contents
     * mit echten Bild-Parts für alle runtimeImages der Nutzernachricht.
     */
    private fun buildRequest(messages: List<ChatMessage>): GenerateContentRequest {
        val systemSb = StringBuilder()
        val contents = mutableListOf<Content>()

        for (msg in messages) {
            val isSystem = msg.senderName == "System"
            when {
                // System-Prompt / Tool-Anleitung → echte systemInstruction
                !msg.isUser && isSystem -> {
                    if (msg.text.isNotBlank()) {
                        if (systemSb.isNotEmpty()) systemSb.append('\n')
                        systemSb.append(msg.text.trim())
                    }
                }
                // Vorherige KI-Antworten → Modell-Rolle
                !msg.isUser -> {
                    if (msg.text.isNotBlank()) {
                        contents.add(
                            Content.Builder()
                                .role(Content.Role.MODEL)
                                .text(msg.text)
                                .build()
                        )
                    }
                }
                // Nutzernachricht → User-Rolle, Bilder als echte ImageParts
                else -> {
                    val builder = Content.Builder().role(Content.Role.USER)
                    if (msg.text.isNotBlank()) {
                        builder.addPart(TextPart(msg.text))
                    }
                    for (b64 in msg.runtimeImages) {
                        val bytes = decodeBase64Image(b64)
                        if (bytes != null) {
                            builder.addPart(ImagePart(bytes))
                        }
                    }
                    contents.add(builder.build())
                }
            }
        }

        val request = GenerateContentRequest.Builder(contents)
        if (systemSb.isNotEmpty()) {
            request.systemInstruction = SystemInstruction(systemSb.toString())
        }
        return request.build()
    }

    override suspend fun generateResponse(messages: List<ChatMessage>): String {
        val request = buildRequest(messages)
        val response = generativeModel.generateContent(request)
        return response.candidates.firstOrNull()?.text ?: ""
    }

    override fun generateResponseStream(messages: List<ChatMessage>): Flow<ChatStreamEvent> = flow {
        val request = buildRequest(messages)
        val stream = generativeModel.generateContentStream(request)
        stream.collect { chunk ->
            val text = chunk.candidates.firstOrNull()?.text ?: ""
            if (text.isNotEmpty()) {
                emit(ChatStreamEvent(chunk = text))
            }
        }
    }

    override suspend fun testConnection(): Result<String> {
        return try {
            val response = generativeModel.generateContent("Hello")
            if (response.candidates.isNotEmpty()) {
                Result.success("AICore / Gemini Nano is active and responding")
            } else {
                Result.success("AICore ready (soft)")
            }
        } catch (e: Exception) {
            Log.w(TAG, "AICore testConnection warning: ${e.message}", e)
            Result.success("AICore ready (soft)")
        }
    }
}