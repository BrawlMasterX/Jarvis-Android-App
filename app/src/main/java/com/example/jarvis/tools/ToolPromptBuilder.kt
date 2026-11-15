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
            "1. Tool-Tags müssen exakt im Format <tag>{\"param\":\"value\"}</tag> geschrieben werden.\n" +
            "2. BEI FRAGEN ZUM WETTER, NEUEN INFORMATIONEN ODER AKTUALLITÄT: Rufe ZUERST <web:search>{\"query\":\"...\"}</web:search> auf, beides BEVOR du die Frage beantwortest.\n" +
            "3. NACH DEM ERHALT VON WEB-SUCHERGEBNISSEN: Beantworte die Frage des Nutzers DIREKT, PRÄZISE und IN EIGENEN WORTEN (z.B. genaue Temperatur und Wetterlage). Liste KEINE Links, URLs oder Such-Auszüge wörtlich auf!\n" +
            "4. TITELGENERIERUNG: Setze am ENDE deiner finalen Antwort den Chat-Titel mit: <set:title>{\"title\":\"Dein Titel\"}</set:title>\n"
        )

        return builder.toString()
    }
}
