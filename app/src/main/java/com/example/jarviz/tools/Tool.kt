package com.example.jarviz.tools

import android.content.Context
import org.json.JSONObject

/**
 * Kontext-Informationen für die Tool-Ausführung.
 */
data class ToolContext(
    val sessionId: String? = null,
    val modelName: String? = null,
    val onStateChanged: ((String, String) -> Unit)? = null,
    /** App-weiter Context (für Dateizugriffe, z.B. ReadAttachmentTool). */
    val appContext: Context? = null
)

/**
 * Schnittstelle für ein ausführenbares Tool.
 * Jedes Tool kapselt seinen eigenen Tag, seine Beschreibung, Parameter-Schema und Ausführungslogik.
 */
interface Tool {
    val tag: String
    val description: String
    val parameters: Map<String, Any>

    /**
     * Optionale, tool-eigene Anleitung für den System-Prompt.
     * Der [ToolPromptBuilder] sammelt diese Rules generisch aus der Registry ein —
     * new Tool = Rules hier pflegen, der Builder bleibt tool-agnostisch.
     */
    val promptRules: String get() = ""

    /**
     * Sicherheitsstufe dieses Tools (0 = ungefährlich, 1 = gefährlich, 2 = sehr gefährlich).
     * Jeder Tool muss seine Stufe explizit angeben — der [ToolSecurityManager]
     * blockiert Tools, deren Stufe über der erlaubten Höchststufe liegt.
     */
    val securityLevel: ToolSecurityLevel

    suspend fun execute(args: JSONObject, context: ToolContext): String
}
