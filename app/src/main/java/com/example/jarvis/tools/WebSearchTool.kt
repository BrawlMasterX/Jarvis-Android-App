package com.example.jarvis.tools

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URLDecoder
import java.net.URLEncoder
import kotlin.time.Duration.Companion.milliseconds

/**
 * Sucht bis zu 3 URLs über DuckDuckGo HTML und lädt + extrahiert alle 3 parallel
 * mit bis zu 1.500 Zeichen Haupttext pro Treffer.
 */
class WebSearchTool : Tool {

    private val TAG = "WebSearchTool"

    override val tag: String = "web:search"
    override val description: String =
        "Sucht im Internet nach Informationen und lädt den Haupttext der Top-3-Ergebnisse parallel. Benutze es immer, wenn du zu einem Thema fehlenden Kontext hast."
    override val parameters: Map<String, Any> = mapOf(
        ToolArgs.CANONICAL_KEY to mapOf(
            "type" to "string",
            "description" to "Die präzise Suchanfrage für das Internet"
        )
    )

    /** Tool-eigene Prompt-Regeln — vom ToolPromptBuilder generisch eingesammelt. */
    override val promptRules: String = """
        INTERNET-SUCHE (<web:search>):
        - Wenn du aktuelle Informationen, Nachrichten oder Fakten aus dem Netz brauchst, rufe <web:search> auf.
        - Beispiel: Nutzer fragt "Wie wird das Wetter morgen in Berlin?"
          Deine Antwort: <web:search>{"text":"Wetter morgen Berlin"}</web:search>
    """.trimIndent()

    private data class SearchResultItem(
        val title: String,
        val url: String
    )

    override suspend fun execute(args: JSONObject, context: ToolContext): String {
        val query = (ToolArgs.extractValue(args) ?: "").trim()
        Log.d(TAG, "WebSearchTool.execute aufgerufen mit query='$query'")

        if (query.isBlank()) {
            val err = ToolArgs.invalidArgsFeedback(tag)
            Log.w(TAG, err)
            throw IllegalArgumentException(err)
        }

        return withContext(Dispatchers.IO) {
            try {
                val startMs = System.currentTimeMillis()
                val results = searchTopUrls(query = query, maxResults = 3) // Einstellung wie viele Seiten
                if (results.isEmpty()) {
                    return@withContext "Keine Ergebnisse gefunden."
                }

                // Alle 3 URLs parallel abrufen und Haupttext extrahieren (mit hartem Zeitlimit für die Gruppe)
                val extractedSections = withTimeoutOrNull(2200L.milliseconds) {
                    coroutineScope {
                        results.mapIndexed { idx, item ->
                            async(Dispatchers.IO) {
                                try {
                                    val pageText = fetchAndExtractText(item.url, maxChars = 1500) // Einstellung wie viele Zeichen pro Seite
                                    buildString {
                                        appendLine("=== ERGEBNIS ${idx + 1}: ${item.title} ===")
                                        appendLine("URL: ${item.url}")
                                        append(pageText)
                                    }
                                } catch (e: Exception) {
                                    Log.w(TAG, "Fehler bei URL ${item.url}: ${e.message}")
                                    buildString {
                                        appendLine("=== ERGEBNIS ${idx + 1}: ${item.title} ===")
                                        appendLine("URL: ${item.url}")
                                        append("[Konnte URL nicht laden]")
                                    }
                                }
                            }
                        }.awaitAll()
                    }
                }

                val elapsedMs = System.currentTimeMillis() - startMs
                Log.d(TAG, "Parallele Suche + Extraktion für '$query' dauerte ${elapsedMs}ms")

                if (extractedSections == null || extractedSections.isEmpty()) {
                    "Zeitlimit bei der Websuche für '$query' überschritten."
                } else {
                    extractedSections.joinToString("\n\n").trim()
                }
            } catch (e: Exception) {
                val err = "Fehler bei der Websuche: ${e.message ?: "Unbekannter Fehler"}"
                Log.e(TAG, err, e)
                err
            }
        }
    }

    private fun searchTopUrls(query: String, maxResults: Int): List<SearchResultItem> {
        val searchUrl = "https://html.duckduckgo.com/html/?q=${URLEncoder.encode(query, "UTF-8")}"
        val response = Jsoup.connect(searchUrl)
            .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
            .header("Accept-Language", "de-DE,de;q=0.9,en;q=0.8")
            .timeout(2000)
            .execute()

        if (response.statusCode() !in 200..299) {
            return emptyList()
        }

        val doc = response.parse()
        val elements = doc.select("div.result:not(.result--ad)")
        val items = mutableListOf<SearchResultItem>()

        for (el in elements) {
            if (items.size >= maxResults) break
            val titleEl = el.selectFirst("a.result__a") ?: continue
            val title = titleEl.text().trim().ifBlank { "Ohne Titel" }
            val cleanUrl = extractRealUrl(titleEl.attr("href")).trim()

            if (cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
                items.add(SearchResultItem(title = title, url = cleanUrl))
            }
        }

        return items
    }

    private fun fetchAndExtractText(url: String, maxChars: Int): String {
        return try {
            val doc = Jsoup.connect(url)
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                .header("Accept-Language", "de-DE,de;q=0.9,en;q=0.8")
                .timeout(1800)
                .followRedirects(true)
                .get()

            // Typisches Rauschen vor der Textextraktion entfernen
            doc.select("script, style, noscript, iframe, svg, nav, footer, header, aside, form").remove()

            val mainContainer = doc.selectFirst("article")
                ?: doc.selectFirst("main")
                ?: doc.body()

            val paragraphs = mainContainer?.select("p, h1, h2, h3, li")
                ?.mapNotNull { el ->
                    val t = el.text().replace(Regex("\\s+"), " ").trim()
                    if (t.length >= 20) t else null
                }
                ?.joinToString("\n")
                .orEmpty()

            val cleanText = if (paragraphs.isNotBlank()) {
                paragraphs
            } else {
                mainContainer?.text()?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
            }

            if (cleanText.isBlank()) {
                "[Konnte keinen Text extrahieren]"
            } else {
                cleanText.take(maxChars)
            }
        } catch (_: Exception) {
            "[Konnte URL nicht laden]"
        }
    }

    private fun extractRealUrl(ddgHref: String): String {
        val normalized = if (ddgHref.startsWith("//")) "https:$ddgHref" else ddgHref
        return if (normalized.contains("uddg=")) {
            try {
                val start = normalized.indexOf("uddg=") + 5
                var end = normalized.indexOf("&", start)
                if (end == -1) end = normalized.length
                URLDecoder.decode(normalized.substring(start, end), "UTF-8")
            } catch (_: Exception) {
                normalized
            }
        } else {
            normalized
        }
    }
}
