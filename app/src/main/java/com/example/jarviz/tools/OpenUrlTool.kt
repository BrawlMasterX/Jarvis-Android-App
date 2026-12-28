package com.example.jarviz.tools

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.jsoup.Jsoup

/**
 * Tool <open:url>: Lädt den Haupttext einer angegebenen Webseite via Jsoup.
 * Vom Aufbau und der Textextraktion analog zu [WebSearchTool].
 */
class OpenUrlTool : Tool {

    private companion object {
        private const val TAG = "OpenUrlTool"
        private const val MAX_CHARS = 8_000
    }

    override val tag: String = "open:url"
    /** Sicherheitsstufe 1 — accesses the network (external data transfer). */
    override val securityLevel: ToolSecurityLevel = ToolSecurityLevel.DANGEROUS
    override val description: String =
        "Lädt und liest den Textinhalt einer Webadresse/URL. Du MUSST dieses Werkzeug aufrufen, wenn eine URL (http/https/www) vorhanden ist oder du den Inhalt einer Webseite/eines Links lesen sollst."

    override val parameters: Map<String, Any> = mapOf(
        ToolArgs.CANONICAL_KEY to mapOf(
            "type" to "string",
            "description" to "Die vollständige URL der Webseite (z. B. https://example.com)",
        ),
    )

    /** Tool-eigene Prompt-Regeln — vom ToolPromptBuilder generisch eingesammelt. */
    override val promptRules: String = """
        WEBSEITE / URL ÖFFNEN (<open:url>):
        - Wenn der Nutzer eine Webadresse (http://, https:// oder www.) nennt oder dich bittet eine Webseite/einen Link zu lesen, DARFST DU DIE URL NICHT EINFACH REPETIEREN ODER SAGEN DASS DU SIE NICHT ÖFFNEN KANNST.
        - Du MUSST SOFORT das Werkzeug <open:url> aufrufen!
        - Beispiel: Nutzer fragt "Was steht auf https://example.com/seite?"
          Deine Antwort: <open:url>{"text":"https://example.com/seite"}</open:url>
    """.trimIndent()

    override suspend fun execute(args: JSONObject, context: ToolContext): String {
        val rawUrl = (ToolArgs.extractValue(args) ?: "").trim()
        Log.d(TAG, "OpenUrlTool.execute aufgerufen mit url='$rawUrl'")

        if (rawUrl.isBlank()) {
            val err = ToolArgs.invalidArgsFeedback(tag)
            Log.w(TAG, err)
            throw IllegalArgumentException(err)
        }

        val url = normalizeUrl(rawUrl)

        return withContext(Dispatchers.IO) {
            try {
                fetchAndExtractText(url)
            } catch (e: Exception) {
                val err = "Fehler beim Laden der URL '$url': ${e.message ?: "Unbekannter Fehler"}"
                Log.e(TAG, err, e)
                err
            }
        }
    }

    private fun normalizeUrl(input: String): String {
        val trimmed = input.trim()
        return if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
            "https://$trimmed"
        } else {
            trimmed
        }
    }

    private fun fetchAndExtractText(url: String): String {
        return try {
            val response = Jsoup.connect(url)
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,image/apng,*/*;q=0.8")
                .header("Accept-Language", "de-DE,de;q=0.9,en-US;q=0.8,en;q=0.7")
                .header("Accept-Encoding", "gzip, deflate, br")
                .header("Cache-Control", "no-cache")
                .timeout(6000)
                .followRedirects(true)
                .ignoreHttpErrors(true)
                .execute()

            if (response.statusCode() == 403 || response.statusCode() == 401) {
                return "Fehler beim Aufrufen der URL $url: HTTP error Status=${response.statusCode()} Forbidden/Unauthorized. Diese Webseite (z. B. mit Bot-Schutz oder Cloudflare) blockiert automatisierte Zugriffe. Bitte den Nutzer bitten, den Text direkt einzufügen."
            }
            if (response.statusCode() !in 200..299) {
                return "Fehler beim Aufrufen der URL $url: HTTP error Status=${response.statusCode()}"
            }

            val doc = response.parse()

            // Typisches Rauschen vor der Textextraktion entfernen
            doc.select("script, style, noscript, iframe, svg, nav, footer, header, aside, form").remove()

            val title = doc.title().trim()

            val mainContainer = doc.selectFirst("article")
                ?: doc.selectFirst("main")
                ?: doc.body()

            val paragraphs = mainContainer.select("p, h1, h2, h3, h4, li")
                .mapNotNull { el ->
                    val t = el.text().replace(Regex("\\s+"), " ").trim()
                    if (t.length >= 15) t else null
                }
                .joinToString("\n")

            val cleanText = paragraphs.ifBlank {
                mainContainer.text().replace(Regex("\\s+"), " ").trim()
            }

            val textToReturn = if (cleanText.isBlank()) {
                "[Konnte keinen Text aus der Webseite extrahieren]"
            } else {
                cleanText.take(MAX_CHARS)
            }

            buildString {
                if (title.isNotBlank()) {
                    appendLine("=== WEBSEITE: $title ===")
                }
                appendLine("URL: $url")
                append(textToReturn)
            }
        } catch (e: Exception) {
            "Fehler beim Aufrufen der URL $url: ${e.message ?: "Verbindung fehlgeschlagen"}"
        }
    }
}
