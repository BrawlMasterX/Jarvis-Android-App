package com.example.jarvis.tools

/**
 * Generiert eine kurze, präzise Tool-Anleitung für den System-Prompt.
 * Optimal für kleine lokale Modelle (Qwen 3.5 4B, Llama 3) auf Mobilgeräten.
 */
object ToolPromptBuilder {

    /**
     * @param enableThinking Ob das aktuell gewählte Modell Thinking unterstützt.
     *        Nur dann wird der STATE-TAG-Abschnitt (z. B. <think:active>) in den
     *        System-Prompt aufgenommen — analog build_instructions() im PC-Gateway.
     */
    fun buildInstructions(
        includeTitleInstruction: Boolean = false,
        enableThinking: Boolean = false
    ): String {
        val tools = ToolRegistry.getRegisteredTools()
        // State-Tag-Anleitung (Denk-Modus-Steuerung) nur bei Thinking-fähigen Modellen.
        val stateInstructions = if (enableThinking) ThinkModeState.buildStateInstructions() else ""
        if (tools.isEmpty() && !includeTitleInstruction && stateInstructions.isEmpty()) return ""

        val sb = StringBuilder()
        sb.append("\n\n---\nWERKZEUGE:\n")

        for (spec in tools) {
            sb.append("- <${spec.tag}>{\"${ToolArgs.CANONICAL_KEY}\":\"...\"}</${spec.tag}> — ${spec.description}\n")
        }

        sb.append(
            "\nREGELN FÜR WERKZEUGE:\n" +
            "1. Nutze das <web:search>-Tool NUR dann, wenn der Benutzer ausdrücklich nach aktuellen Nachrichten, Live-Informationen oder einer Websuche fragt.\n" +
            "2. Verwende KEINE Tools bei normalen Unterhaltungen, Begrüßungen, Erklärungen oder allgemeinem Wissen.\n" +
            "3. Format für Tool-Aufrufe (falls erforderlich) — IMMER GENAU SO, mit gültigem JSON und dem Schlüssel \"${ToolArgs.CANONICAL_KEY}\":\n" +
            "   <web:search>{\"${ToolArgs.CANONICAL_KEY}\":\"Suchbegriff\"}</web:search>\n" +
            "4. Antworte ansonsten direkt, natürlich und auf Deutsch in eigenen Worten.\n"
        )

        if (includeTitleInstruction) {
            sb.append("5. Setze ganz am Ende der finalen Antwort den Chat-Titel — gleiches JSON-Format wie beim Websuchen: <set:title>{\"${ToolArgs.CANONICAL_KEY}\":\"Dein Titel\"}</set:title>\n")
        }

        // State-Tag-Anleitung (Denk-Modus-Steuerung) nur bei Thinking-fähigen Modellen.
        sb.append(stateInstructions)

        return sb.toString()
    }
}
