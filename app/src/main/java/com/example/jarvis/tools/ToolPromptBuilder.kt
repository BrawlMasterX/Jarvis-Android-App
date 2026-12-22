package com.example.jarvis.tools

/**
 * Generiert eine kurze, präzise Tool-Anleitung für den System-Prompt.
 * Optimal für kleine lokale Modelle (Qwen 3.5 4B, Llama 3) auf Mobilgeräten.
 */
object ToolPromptBuilder {

    fun buildInstructions(
        includeTitleInstruction: Boolean = false,
        @Suppress("UNUSED_PARAMETER") enableThinking: Boolean = false
    ): String {
        val tools = ToolRegistry.getRegisteredTools()
        if (tools.isEmpty() && !includeTitleInstruction) return ""

        val sb = StringBuilder()
        sb.append("\n\n---\nWERKZEUGE:\n")

        for (spec in tools) {
            sb.append("- <${spec.tag}>{\"query\":\"suchbegriff\"}</${spec.tag}> — ${spec.description}\n")
        }

        sb.append(
            "\nREGELN FÜR WERKZEUGE:\n" +
            "1. Nutze das <web:search>-Tool NUR dann, wenn der Benutzer ausdrücklich nach aktuellen Nachrichten, Live-Informationen oder einer Websuche fragt.\n" +
            "2. Verwende KEINE Tools bei normalen Unterhaltungen, Begrüßungen, Erklärungen oder allgemeinem Wissen.\n" +
            "3. Format für Tool-Aufrufe (falls erforderlich):\n" +
            "   <web:search>{\"query\":\"Suchbegriff\"}</web:search>\n" +
            "4. Antworte ansonsten direkt, natürlich und auf Deutsch in eigenen Worten.\n"
        )

        if (includeTitleInstruction) {
            sb.append("5. Setze ganz am Ende der finalen Antwort den Chat-Titel: <set:title>{\"title\":\"Dein Titel\"}</set:title>\n")
        }

        return sb.toString()
    }
}
