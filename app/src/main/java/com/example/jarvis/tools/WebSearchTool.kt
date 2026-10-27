package com.example.jarvis.tools

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Tool zum Durchsuchen des Internets (kostenlos via DuckDuckGo & Jsoup).
 */
class WebSearchTool : Tool {
    override val tag: String = "web:search"
    override val description: String = "Durchsucht das Internet nach aktuellen Informationen und liefert Webseiten-Inhalte als JSON."
    override val parameters: Map<String, Any> = mapOf(
        "query" to mapOf(
            "type" to "string",
            "description" to "Die Suchanfrage"
        )
    )

    override suspend fun execute(args: JSONObject, context: ToolContext): String {
        val rawQuery = try { args.optString("query", "") } catch (_: Throwable) { "" } ?: ""
        val query = rawQuery.trim()
        if (query.isBlank()) {
            return "Fehler: Parameter 'query' fehlt oder ist leer."
        }

        // Netzwerkarbeit auf den IO-Thread verlegen
        return withContext(Dispatchers.IO) {
            try {
                searchAndScrapeToJSON(query)
            } catch (e: Exception) {
                JSONObject().apply {
                    put("error", "Fehler bei der Websuche: ${e.message}")
                }.toString()
            }
        }
    }

    private fun searchAndScrapeToJSON(query: String, maxPages: Int = 3): String {
        val searchUrl = "https://html.duckduckgo.com/html/?q=${URLEncoder.encode(query, "UTF-8")}"
        val jsonArray = JSONArray()

        // 1. DuckDuckGo Suchergebnisse abrufen
        val doc = Jsoup.connect(searchUrl)
            .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            .timeout(5000)
            .get()

        val resultsElements = doc.select(".result")
        val linksToScrape = mutableListOf<Pair<String, String>>()

        for (element in resultsElements) {
            if (linksToScrape.size >= maxPages) break
            val titleEl = element.select("a.result__a").first()

            if (titleEl != null) {
                val title = titleEl.text()
                val rawUrl = titleEl.attr("href")
                val cleanUrl = extractRealUrl(rawUrl)

                if (cleanUrl.isNotBlank() && cleanUrl.startsWith("http")) {
                    linksToScrape.add(Pair(cleanUrl, title))
                }
            }
        }

        // 2. Webseiten besuchen und Inhalte extrahieren
        for ((url, title) in linksToScrape) {
            try {
                val pageDoc = Jsoup.connect(url)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
                    .timeout(4000)
                    .get()

                // Störende Elemente entfernen
                pageDoc.select("script, style, nav, footer, header, aside, form").remove()

                // Reinen Text holen und begrenzen (damit das LLM-Kontextfenster nicht platzt)
                val pageText = pageDoc.select("p, h1, h2, h3").text().take(3500)

                if (pageText.isNotBlank()) {
                    val pageObject = JSONObject().apply {
                        put("url", url)
                        put("title", title)
                        put("content", pageText)
                    }
                    jsonArray.put(pageObject)
                }
            } catch (_: Exception) {
                // Einzelne nicht erreichbare Seiten überspringen
            }
        }

        // Als JSON-String zurückgeben
        return jsonArray.toString()
    }

    // Hilfsfunktion zum Bereinigen der DuckDuckGo-Umleitungslinks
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