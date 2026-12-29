package com.example.jarviz.tools

/**
 * Generiert eine kurze, präzise Tool-Anleitung für den System-Prompt.
 * Optimal für kleine lokale Modelle (Qwen 3.5 4B, Llama 3) auf Mobilgeräten.
 *
 * Bewusst TOOL-AGNOSTISCH: Der Builder enthält selbst KEIN Tool-Wissen.
 * Beschreibung und Regeln kommen ausschließlich von den Tools selbst
 * ([Tool.description] und [Tool.promptRules]) und werden hier nur generisch
 * aus der [ToolRegistry] eingesammelt.
 */
object ToolPromptBuilder {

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
            sb.append("\n\nWERKZEUGE UNTERSTÜTZT & MEHRFACH-AUFRUFE (CHAINING):\n")
            sb.append("Du hast Zugriff auf externe Werkzeuge. Um ein Werkzeug zu benutzen, antworte NUR mit dem vollständigen Tag-Aufruf im Format <tag>...</tag> (inklusive Öffnungs- und Schließ-Tag!).\n")
            sb.append("WICHTIG: Jedes Tool — auch parameterlose Tools wie Tasker-Tools — MUSS IMMER mit dem entsprechenden Schließ-Tag beendet werden (Beispiel: <tasker:torchon></tasker:torchon>), da sonst der Aufruf fehlschlägt und nicht ausgeführt wird!\n")
            sb.append("MEHRFACH-NUTZUNG: Du darfst Werkzeuge auch MEHRMALS NACHEINANDER in aufeinanderfolgenden Schritten aufrufen (z.B. mehrere Websuchen nacheinander für verschiedene Quellen, oder mehrere mathematische Berechnungen schrittweise).\n\n")

            for (spec in tools) {
                if (spec.parameters.isEmpty()) {
                    // Paramaterloses Tool (z. B. Tasker): Call-Format ohne JSON-Inhalt.
                    sb.append("- <${spec.tag}></${spec.tag}> — ${spec.description} (ohne Parameter)\n")
                } else {
                    sb.append("- <${spec.tag}>{\"${ToolArgs.CANONICAL_KEY}\":\"...\"}</${spec.tag}> — ${spec.description}\n")
                }
            }

            val ruleBlocks = tools
                .map { it.promptRules.trim() }
                .filter { it.isNotEmpty() }
            if (ruleBlocks.isNotEmpty()) {
                sb.append("\nWICHTIGE REGELN UNTERSTÜTZTE WERKZEUGE:\n")
                sb.append(ruleBlocks.joinToString("\n\n"))
                sb.append('\n')
            }

            if (stateInstructions.isNotBlank()) {
                sb.append("\n").append(stateInstructions)
            }
        }

        return sb.toString()
    }
}