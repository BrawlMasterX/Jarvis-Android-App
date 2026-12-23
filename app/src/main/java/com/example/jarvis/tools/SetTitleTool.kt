package com.example.jarvis.tools

import org.json.JSONObject

/**
 * Tool / StateTag zum direkten Setzen des Titels der aktuellen Chat-Sitzung.
 *
 * Nutzt — wie alle Tools — denselben kanonischen Argument-Schlüssel "text"
 * (siehe [ToolArgs]); Key-Varianten der KI (title, query, value, ...) werden
 * tolerant gemappt. Ungültige Argumente werfen mit korrigierender Fehlermeldung.
 */
class SetTitleTool : Tool {
    override val tag: String = "set:title"
    override val description: String = "Setzt den Titel der aktuellen Chat-Sitzung (2-5 Wörter). Verwende dieses Werkzeug am ENDE deiner finalen Antwort an den Nutzer."
    override val parameters: Map<String, Any> = mapOf(
        ToolArgs.CANONICAL_KEY to mapOf(
            "type" to "string",
            "description" to "Der prägnante Titel für den Chat (2-5 Wörter)"
        )
    )

    override suspend fun execute(args: JSONObject, context: ToolContext): String {
        val title = (ToolArgs.extractValue(args) ?: "").trim()
        if (title.isBlank()) {
            // Korrigierende Fehlermeldung: wird als ERROR-Record an das Modell
            // zurückgespielt, damit die KI ihren Fehler merkt und korrigiert.
            throw IllegalArgumentException(ToolArgs.invalidArgsFeedback(tag))
        }
        context.onTitleUpdated?.invoke(title)
        return "Titel wurde auf '$title' gesetzt."
    }
}