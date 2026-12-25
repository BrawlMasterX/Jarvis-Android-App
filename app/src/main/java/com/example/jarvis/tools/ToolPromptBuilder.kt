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
        enableThinking: Boolean = false
    ): String {
        val tools = ToolRegistry.getRegisteredTools()
        val stateInstructions = if (enableThinking) ThinkModeState.buildStateInstructions() else ""
        val thinkingActive = enableThinking && ThinkModeState.thinkModeActive

        val sb = StringBuilder()

        if (!thinkingActive) {
            sb.append("\n\nWICHTIG: Antworte direkt und präzise OHNE <think>-Tags oder Denkprozess.")
        }

        if (tools.isNotEmpty() || stateInstructions.isNotEmpty()) {
            sb.append("\n\nWERKZEUGE UNTERSTÜTZT:\n")
            sb.append("Du hast Zugriff auf externe Werkzeuge. Um ein Werkzeug zu benutzen, antworte NUR mit dem Tag-Aufruf im Format <tag>{\"text\":\"...\"}</tag>.\n\n")

            for (spec in tools) {
                sb.append("- <${spec.tag}>{\"${ToolArgs.CANONICAL_KEY}\":\"...\"}</${spec.tag}> — ${spec.description}\n")
            }

            sb.append("\nWICHTIGE REGELN UNTERSTÜTZTE WERKZEUGE:\n")
            sb.append("1. WEBSEITE / URL ÖFFNEN (<open:url>):\n")
            sb.append("   - Wenn der Nutzer eine Webadresse (http://, https:// oder www.) nennt oder dich bittet eine Webseite/einen Link zu lesen, DARFST DU DIE URL NICHT EINFACH REPETIEREN ODER SAGEN DASS DU SIE NICHT ÖFFNEN KANNST.\n")
            sb.append("   - Du MUSST SOFORT das Werkzeug <open:url> aufrufen!\n")
            sb.append("   - Beispiel: Nutzer fragt \"Was steht auf https://example.com/seite?\"\n")
            sb.append("     Deine Antwort: <open:url>{\"text\":\"https://example.com/seite\"}</open:url>\n\n")

            sb.append("2. INTERNET-SUCHE (<web:search>):\n")
            sb.append("   - Wenn du aktuelle Informationen, Nachrichten oder Fakten aus dem Netz brauchst, rufe <web:search> auf.\n")
            sb.append("   - Beispiel: Nutzer fragt \"Wie wird das Wetter morgen in Berlin?\"\n")
            sb.append("     Deine Antwort: <web:search>{\"text\":\"Wetter morgen Berlin\"}</web:search>\n")

            if (stateInstructions.isNotBlank()) {
                sb.append("\n").append(stateInstructions)
            }
        }

        return sb.toString()
    }
}
