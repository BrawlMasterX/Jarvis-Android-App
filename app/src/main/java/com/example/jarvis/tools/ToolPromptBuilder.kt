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
        val stateInstructions = if (enableThinking) ThinkModeState.buildStateInstructions() else ""
        val thinkingActive = enableThinking && ThinkModeState.thinkModeActive

        val sb = StringBuilder()

        if (!thinkingActive) {
            sb.append("\n\nWICHTIG: Antworte direkt und präzise OHNE <think>-Tags oder Denkprozess.")
        }

        if (tools.isNotEmpty() || includeTitleInstruction || stateInstructions.isNotEmpty()) {
            sb.append("\n\nWERKZEUGE:\n")

            for (spec in tools) {
                sb.append("- <${spec.tag}>{\"${ToolArgs.CANONICAL_KEY}\":\"...\"}</${spec.tag}> — ${spec.description}\n")
            }

            sb.append(
                "Regel: Nutze <web:search> nur bei explizitem Suchwunsch. Format: <web:search>{\"${ToolArgs.CANONICAL_KEY}\":\"Suchbegriff\"}</web:search>\n"
            )

            if (includeTitleInstruction) {
                sb.append("Format für Titel am Ende: <set:title>{\"${ToolArgs.CANONICAL_KEY}\":\"Titel\"}</set:title>\n")
            }

            if (stateInstructions.isNotBlank()) {
                sb.append(stateInstructions)
            }
        }

        return sb.toString()
    }
}
