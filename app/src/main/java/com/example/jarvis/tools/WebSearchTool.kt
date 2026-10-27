package com.example.jarvis.tools

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Tool zum Durchsuchen des Internets (kostenlos via DuckDuckGo & Jsoup).
 */
class WebSearchTool : Tool {

    private val TAG = "WebSearchTool"

    override val tag: String = "web:search"
    override val description: String = "Durchsucht das Internet nach aktuellen Informationen und liefert relevante Suchergebnisse als Text."
    override val parameters: Map<String, Any> = mapOf(
        "query" to mapOf(
            "type" to "string",
            "description" to "Die Suchanfrage"
        )
    )

    override suspend fun execute(args: JSONObject, context: ToolContext): String {
        val rawQuery = try { args.optString("query", "") } catch (_: Throwable) { "" } ?: ""
        val query = rawQuery.trim()
        Log.d(TAG, "WebSearchTool.execute aufgerufen mit query='$query'")

        if (query.isBlank()) {
            val err = "Fehler: Parameter 'query' fehlt oder ist leer."
            Log.w(TAG, err)
            return err
        }

        // Netzwerkarbeit auf den IO-Thread verlegen
        return withContext(Dispatchers.IO) {
            try {
                val searchResult = searchAndScrape(query)
                Log.d(TAG, "WebSearchTool Suchergebnis erfolgreich abgerufen (Länge ${searchResult.length}):\n$searchResult")
                searchResult
            } catch (e: Exception) {
                val err = "Fehler bei der Websuche für '$query': ${e.message}"
                Log.e(TAG, err, e)
                err
            }
        }
    }

    private data class SearchResultItem(
        val url: String,
        val title: String,
        val snippet: String,
        var content: String = ""
    )

    private fun searchAndScrape(query: String, maxPages: Int = 5): String {
        val searchUrl = "https://html.duckduckgo.com/html/?q=${URLEncoder.encode(query, "UTF-8")}"
        Log.d(TAG, "Lade DuckDuckGo Suche: $searchUrl")

        val doc = Jsoup.connect(searchUrl)
            .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
            .timeout(8000)
            .get()

        val resultsElements = doc.select(".result")
        Log.d(TAG, "DuckDuckGo HTML geladen. Anzahl .result Elemente: ${resultsElements.size}")

        val items = mutableListOf<SearchResultItem>()

        for (element in resultsElements) {
            if (items.size >= maxPages) break
            val titleEl = element.select("a.result__a").first()
            val snippetEl = element.select(".result__snippet").first()

            if (titleEl != null) {
                val title = titleEl.text().trim()
                val rawUrl = titleEl.attr("href")
                val cleanUrl = extractRealUrl(rawUrl)
                val snippet = snippetEl?.text()?.trim() ?: ""

                if (cleanUrl.isNotBlank() && cleanUrl.startsWith("http")) {
                    items.add(SearchResultItem(url = cleanUrl, title = title, snippet = snippet))
                    Log.d(TAG, "Treffer gefunden: '$title' -> $cleanUrl")
                }
            }
        }

        if (items.isEmpty()) {
            val msg = "Keine Suchergebnisse für '$query' gefunden."
            Log.w(TAG, msg)
            return msg
        }

        val sb = StringBuilder()
        sb.append("Suchergebnisse für '$query':\n\n")

        for ((index, item) in items.withIndex()) {
            var extractedText = ""
            try {
                Log.d(TAG, "Scrape Seite (${index + 1}/${items.size}): ${item.url}")
                val pageDoc = Jsoup.connect(item.url)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .timeout(5000)
                    .get()

                pageDoc.select("script, style, nav, footer, header, aside, form, iframe").remove()
                extractedText = pageDoc.select("p, h1, h2, h3, article").text().take(3000).trim()
                Log.d(TAG, "Seite ${item.url} geparst, Länge: ${extractedText.length} Zeichen")
            } catch (e: Exception) {
                Log.w(TAG, "Konnte ${item.url} nicht scrapen (${e.message}), nutze Snippet Fallback")
            }

            val finalContent = if (extractedText.isNotBlank()) {
                extractedText
            } else if (item.snippet.isNotBlank()) {
                item.snippet
            } else {
                "[Inhalt konnte nicht geladen werden]"
            }

            sb.append("=== ERGEBNIS ${index + 1}: ${item.title} ===\n")
            sb.append("URL: ${item.url}\n")
            sb.append("Inhalt: $finalContent\n\n")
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
