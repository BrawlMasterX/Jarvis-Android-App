package com.example.jarvis.tools

import org.json.JSONObject

/**
 * Tool / StateTag zum direkten Setzen des Titels der aktuellen Chat-Sitzung.
 */
class SetTitleTool : Tool {
    override val tag: String = "set:title"
    override val description: String = "Setzt den Titel der aktuellen Chat-Sitzung. Soll in der ersten Nachricht benutzt werden und wenn sich das gespeäch der konservation ändert. Benutze es immer am Ende der Nachrricht."
    override val parameters: Map<String, Any> = mapOf(
        "title" to mapOf(
            "type" to "string",
            "description" to "Der prägnante Titel für den Chat (2-5 Wörter)"
        )
    )

    override suspend fun execute(args: JSONObject, context: ToolContext): String {
        val rawTitle = try { args.optString("title", "") } catch (_: Throwable) { "" } ?: ""
        val title = rawTitle.trim()
        if (title.isNotBlank()) {
            context.onTitleUpdated?.invoke(title)
            return "Titel wurde auf '$title' gesetzt."
        }
        return "Fehler: Parameter 'title' ist leer."
    }
}
