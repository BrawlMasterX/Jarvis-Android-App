package com.example.jarvis.tools

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Allgemeine Websuche über DuckDuckGo HTML.
 * Bietet schnelle, präzise Suchergebnisse für beliebige Anfragen.
 *
 * Nutzt — wie alle Tools — denselben kanonischen Argument-Schlüssel "text"
 * (siehe [ToolArgs]); Key-Varianten der KI (query, title, value, ...) werden
 * tolerant gemappt. Ungültige Argumente werfen mit korrigierender Fehlermeldung.
 */
class WebSearchTool : Tool {

    private val TAG = "WebSearchTool"

    override val tag: String = "web:search"
    override val description: String = "Durchsucht das Internet nach aktuellen Informationen (Wetter, Nachrichten, Ereignisse, Daten, Fakten)."
    override val parameters: Map<String, Any> = mapOf(
        ToolArgs.CANONICAL_KEY to mapOf(
            "type" to "string",
            "description" to "Die präzise Suchanfrage für das Internet"
        )
    )

    override suspend fun execute(args: JSONObject, context: ToolContext): String {
        val query = (ToolArgs.extractValue(args) ?: "").trim()
        Log.d(TAG, "WebSearchTool.execute aufgerufen mit query='$query'")

        if (query.isBlank()) {
            // Korrigierende Fehlermeldung: wird als ERROR-Record an das Modell
            // zurückgespielt, damit die KI ihren Fehler merkt und korrigiert.
            val err = ToolArgs.invalidArgsFeedback(tag)
            Log.w(TAG, err)
            throw IllegalArgumentException(err)
        }

        return withContext(Dispatchers.IO) {
            try {
                val searchResult = searchDuckDuckGo(query)
                Log.d(TAG, "Suchergebnis erfolgreich abgerufen (Länge ${searchResult.length})")
                searchResult
            } catch (e: Exception) {
                val err = "Fehler bei der Websuche für '$query': ${e.message}"
                Log.e(TAG, err, e)
                err
            }
        }
    }

    private data class SearchResultItem(
        val title: String,
        val snippet: String,
        val url: String
    )

    private fun searchDuckDuckGo(query: String, maxResults: Int = 3): String {
        val searchUrl = "https://html.duckduckgo.com/html/?q=${URLEncoder.encode(query, "UTF-8")}"
        Log.d(TAG, "Lade DuckDuckGo Suche: $searchUrl")

        val doc = Jsoup.connect(searchUrl)
            .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
            .timeout(4000)
            .get()

        val resultsElements = doc.select(".result")
        val items = mutableListOf<SearchResultItem>()

        for (element in resultsElements) {
            if (items.size >= maxResults) break
            val titleEl = element.select("a.result__a").first()
            val snippetEl = element.select(".result__snippet").first()

            if (titleEl != null) {
                val title = titleEl.text().trim().take(80)
                val rawUrl = titleEl.attr("href")
                val cleanUrl = extractRealUrl(rawUrl)
                val snippet = snippetEl?.text()?.trim()?.take(180) ?: ""

                if (cleanUrl.isNotBlank() && snippet.isNotBlank()) {
                    items.add(SearchResultItem(title = title, snippet = snippet, url = cleanUrl))
                }
            }
        }

        if (items.isEmpty()) {
            return "Keine aktuellen Suchergebnisse für '$query' gefunden."
        }

        val sb = StringBuilder()
        sb.append("Web-Suchergebnisse für '$query':\n")

        for ((index, item) in items.withIndex()) {
            sb.append("${index + 1}. ${item.title}: ${item.snippet}\n")
        }

        return sb.toString().trim()
    }

    private fun extractRealUrl(ddgHref: String): String {
        return if (ddgHref.contains("uddg=")) {
            try {
                val start = ddgHref.indexOf("uddg=") + 5
                var end = ddgHref.indexOf("&", start)
                if (end == -1) end = ddgHref.length
                URLDecoder.decode(ddgHref.substring(start, end), "UTF-8")
            } catch (_: Exception) {
                ddgHref
            }
        } else {
            ddgHref
        }
    }
}