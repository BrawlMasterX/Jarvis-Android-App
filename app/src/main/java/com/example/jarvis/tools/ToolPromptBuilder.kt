package com.example.jarvis.tools

import org.json.JSONObject

/**
 * Generiert dynamisch die Tool-Dokumentation für den System-Prompt.
 */
object ToolPromptBuilder {

    fun buildInstructions(includeTitleInstruction: Boolean = false): String {
        val tools = ToolRegistry.getRegisteredTools()
        if (tools.isEmpty() && !includeTitleInstruction) return ""

        val builder = StringBuilder()
        builder.append("\n\n---\nDu hast Zugriff auf folgende Werkzeuge. Rufe sie auf, indem du den Tag DIREKT in den Text einbaust:\n")

        for (spec in tools) {
            builder.append("- <${spec.tag}>{\"param\":\"value\"}</${spec.tag}> — ${spec.description}\n")
            if (spec.parameters.isNotEmpty()) {
                val paramJson = JSONObject(spec.parameters).toString(2)
                builder.append("  Parameter-Schema:\n$paramJson\n")
            }
        }

        builder.append(
            "\nWichtige Regeln:\n" +
            "1. Tool-Tags müssen exakt geschrieben werden.\n" +
            "2. Inhalt MUSS ein gültiges JSON-Objekt sein.\n" +
            "3. Beispiel: <web:search>{\"query\":\"Wetter Berlin\"}</web:search>\n"
        )

        if (includeTitleInstruction) {
            builder.append(
                "4. Titelgenerierung: Erstelle für neue Chats am Ende deiner Antwort einen prägnanten Titel mit: <set:title>{\"title\":\"Mein Chat Titel\"}</set:title>\n"
            )
        }

        return builder.toString()
    }
}
