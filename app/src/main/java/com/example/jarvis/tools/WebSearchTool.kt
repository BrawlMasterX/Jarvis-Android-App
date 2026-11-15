package com.example.jarvis.tools

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Ultra-schnelles WebSearchTool: Nutzt ausschließlich DuckDuckGo-Snippets ohne Webseiten zu öffnen.
 */
class WebSearchTool : Tool {

    private val TAG = "WebSearchTool"

    override val tag: String = "web:search"
    override val description: String = "Durchsucht das Internet nach aktuellen Informationen (z.B. Wetter, Wettervorhersage, Nachrichten, aktuelle Ereignisse, Daten, Produkte, Fakten). Verwende dieses Werkzeug IMMER bei Fragen zum Wetter, aktuellen Geschehnissen oder Echtzeit-Daten."
    override val parameters: Map<String, Any> = mapOf(
        "query" to mapOf(
            "type" to "string",
            "description" to "Die präzise Suchanfrage für das Internet (z.B. 'Wetter Berlin morgen')"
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
        val url: String,
        val title: String,
        val snippet: String
    )

    private fun searchDuckDuckGo(query: String, maxResults: Int = 3): String {
        val searchUrl = "https://html.duckduckgo.com/html/?q=${URLEncoder.encode(query, "UTF-8")}"
        Log.d(TAG, "Lade DuckDuckGo Suche: $searchUrl")

        // Nur 1 einzelner Request – blitzschnell und absolut aktuell!
        val doc = Jsoup.connect(searchUrl)
            .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
            .timeout(5000)
            .get()

        val resultsElements = doc.select(".result")
        val items = mutableListOf<SearchResultItem>()

        for (element in resultsElements) {
            if (items.size >= maxResults) break
            val titleEl = element.select("a.result__a").first()
            val snippetEl = element.select(".result__snippet").first()

            if (titleEl != null) {
                val title = titleEl.text().trim()
                val rawUrl = titleEl.attr("href")
                val cleanUrl = extractRealUrl(rawUrl)
                val snippet = snippetEl?.text()?.trim() ?: ""

                if (cleanUrl.isNotBlank() && cleanUrl.startsWith("http")) {
                    items.add(SearchResultItem(url = cleanUrl, title = title, snippet = snippet))
                }
            }
        }

        if (items.isEmpty()) {
            return "Keine aktuellen Suchergebnisse für '$query' gefunden."
        }

        val sb = StringBuilder()
        sb.append("Gefundene Web-Informationen für '$query':\n\n")

        for ((index, item) in items.withIndex()) {
            sb.append("Auszug ${index + 1} (${item.title}):\n")
            sb.append("${item.snippet}\n\n")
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