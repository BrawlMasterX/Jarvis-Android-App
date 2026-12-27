package com.example.jarviz.tools

import com.example.jarviz.data.AttachmentStore
import org.json.JSONObject

/**
 * Tool <fetch:attachment>: holt sich das Modell selbst den vollen Inhalt eines
 * Anhangs aus der aktuellen Chat-Session ("sich nochmal holen", wenn es den
 * Inhalt später bra_oncebraucht).
 *
 * Der Suchbegriff wird tolerant gegen den internen Dateinamen ODER den
 * ursprünglichen Namen gematcht (case-insensitive Teiltreffer). Bei mehrfachen
 * Treffern listet das Tool die Kandidaten auf (Self-Correction-Muster wie
 * [ToolArgs.invalidArgsFeedback]).
 */
class ReadAttachmentTool : Tool {

    override val tag: String = "fetch:attachment"
    /**
     * Sicherheitsstufe 1 (DANGEROUS) — liest private Nutzerdateien der aktuellen
     * Chat-Session. Laut [ToolSecurityLevel] ist Stufe 1 genau die Stufe für
     * "Lesen privater Daten" (Websuche, Bilder, URLs, Anhänge); die frühere
     * KDoc-Angabe "Stufe 2" war irreführend — Stufe 2 (CRITICAL) ist weiterhin
     * für stärkere Zugriffe reserviert.
     */
    override val securityLevel: ToolSecurityLevel = ToolSecurityLevel.DANGEROUS
    override val description: String = "Lädt den vollen Inhalt einer früheren Datei der aktuellen Chat-Session. Nutze es, wenn der Nutzer sich auf einen früheren Datei-/Bild-Anhang bezieht und dessen Inhalt brauchst. Übergib den Dateinamen (oder einen eindeutigen Teil davon)."
    override val parameters: Map<String, Any> = mapOf(
        ToolArgs.CANONICAL_KEY to mapOf(
            "type" to "string",
            "description" to "Dateiname des Anhangs (Original- oder interner Name, Teiltreffer genügen)"
        )
    )

    /** Tool-eigene Prompt-Regeln — vom ToolPromptBuilder generisch eingesammelt. */
    override val promptRules: String = """
        ANHÄNGE LESEN (<fetch:attachment>):
        - Wenn sich der Nutzer auf einen früheren Datei-/Bild-Anhang bezieht und du dessen Inhalt brauchst, rufe <fetch:attachment> mit dem (Teil-)Namen der Datei auf.
    """.trimIndent()

    override suspend fun execute(args: JSONObject, context: ToolContext): String {
        val query = ToolArgs.extractValue(args)?.trim().orEmpty()
        val sessionId = context.sessionId
        val appContext = context.appContext
            ?: throw IllegalArgumentException("FEHLER: <fetch:attachment> ohne App-Kontext nicht ausführbar.")
        if (sessionId.isNullOrBlank()) {
            throw IllegalArgumentException("FEHLER: <fetch:attachment> ohne Session-Kontext nicht ausführbar.")
        }

        val dir = AttachmentStore.attachmentsDir(appContext, sessionId)
        val files = dir.listFiles()?.filter { it.isFile } ?: emptyList()
        if (files.isEmpty()) {
            return "Keine Anhänge in dieser Chat-Session vorhanden."
        }

        val matches = if (query.isBlank()) {
            files.toList()
        } else {
            files.filter { file ->
                file.name.contains(query, ignoreCase = true)
            }
        }

        return when {
            matches.isEmpty() -> {
                val available = files.joinToString(", ") { it.name.substringAfterLast('_', it.name) }
                "FEHLER: Kein Anhang passt zu '$query'. Vorhandene Anhänge: $available"
            }
            matches.size > 1 -> {
                val candidates = matches.joinToString(", ") { it.name.substringAfterLast('_', it.name) }
                "MEHRFACH-TREFFER (${matches.size}): $candidates — bitte genaueren Dateinamen angeben."
            }
            else -> {
                val file = matches.first()
                val display = file.name.substringAfterLast('_', file.name)
                val text = AttachmentStore.readTextFromFile(appContext, file, maxChars = MAX_CONTENT_CHARS)
                if (text != null) {
                    "[📄 Inhalt von \"$display\" (${file.length()} Bytes)]:\n$text"
                } else {
                    // Binärdatei (z.B. Foto/PDF): Metadaten + Hinweis.
                    "[📎 Anhang \"$display\": Binärdatei, ${file.length()} Bytes. " +
                        "Vollinhalt kann als Text nicht gelesen werden — bitte den Nutzer bitten, den Inhalt direkt zu teilen (z.B. Foto erneut anhängen).]"
                }
            }
        }
    }

    private companion object {
        /** Hartes Limit für den inline zurückgegebenen Text (schont das Kontextfenster). */
        const val MAX_CONTENT_CHARS = 20_000
    }
}