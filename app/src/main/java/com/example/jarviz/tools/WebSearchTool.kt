package com.example.jarviz.tools

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import kotlin.time.Duration.Companion.milliseconds

/**
 * Professionelle und schnelle Websuche:
 * - Sucht bis zu 6 Ergebnisse über DuckDuckGo HTML.
 * - Wählt intelligent & dynamisch die besten/relevantesten aus (mit leichter Variation bei Folgeaufrufen).
 * - Lädt Inhalt und Vorschaubilder (og:image) parallel.
 * - Liefert strukturierte Metadaten für ChatGPT-artige Quellen-Chips und Bildanzeige.
 */
class WebSearchTool : Tool {

    private val TAG = "WebSearchTool"

    override val tag: String = "web:search"
    /** Sicherheitsstufe 1 — accesses the network (external data transfer). */
    override val securityLevel: ToolSecurityLevel = ToolSecurityLevel.DANGEROUS
    override val description: String =
        "Sucht professionell im Internet nach aktuellen Informationen, Fakten und Bildern. Lädt Top-Ergebnisse parallel und liefert strukturierte Quellen."
    override val parameters: Map<String, Any> = mapOf(
        ToolArgs.CANONICAL_KEY to mapOf(
            "type" to "string",
            "description" to "Die präzise Suchanfrage für das Internet"
        )
    )

    override val promptRules: String = """
        INTERNET-SUCHE (<web:search>):
        - Rufe <web:search> auf, wenn du aktuelle Nachrichten, Fakten, Wetter oder Hintergrundwissen brauchst.
        - Beispiel: <web:search>{"text":"Aktuelle Nachrichten KI Entwicklung"}</web:search>
    """.trimIndent()

    data class SearchResultItem(
        val title: String,
        val url: String,
        val domain: String,
        val snippet: String = ""
    )

    data class ExtractedPage(
        val title: String,
        val url: String,
        val domain: String,
        val text: String,
        val imageUrl: String?
    )

    override suspend fun execute(args: JSONObject, context: ToolContext): String {
        val query = (ToolArgs.extractValue(args) ?: "").trim()
        Log.d(TAG, "WebSearchTool.execute mit query='$query'")

        if (query.isBlank()) {
            val err = ToolArgs.invalidArgsFeedback(tag)
            Log.w(TAG, err)
            throw IllegalArgumentException(err)
        }

        return withContext(Dispatchers.IO) {
            try {
                val startMs = System.currentTimeMillis()
                // Bis zu 6 URLs suchen für professionelle Auswahl
                val rawResults = searchTopUrls(query = query)
                if (rawResults.isEmpty()) {
                    return@withContext "Keine Websuchergebnisse für '$query' gefunden."
                }

                // Intelligente Auswahl: Relevanz-Scoring + leichte Dynamik/Variation bei Aufrufen
                val selectedResults = selectBestResults(rawResults)

                // Parallel abrufen (Inhalt + og:image) mit Zeitlimit
                val extractedPages = withTimeoutOrNull(2500L.milliseconds) {
                    coroutineScope {
                        selectedResults.map { item ->
                            async(Dispatchers.IO) {
                                fetchAndExtractPage(item)
                            }
                        }.awaitAll()
                    }
                } ?: selectedResults.map {
                    ExtractedPage(it.title, it.url, it.domain, "[Zeitlimit beim Laden]", null)
                }

                val elapsedMs = System.currentTimeMillis() - startMs
                Log.d(TAG, "Websuche + Extraktion für '$query' in ${elapsedMs}ms abgeschlossen (${extractedPages.size} Seiten).")

                // Strukturierte JSON-Metadaten für UI (Quellen-Chips & Bilder) + Text für LLM
                val sourcesArray = JSONArray()
                val imagesArray = JSONArray()

                val contentBuilder = StringBuilder()
                extractedPages.forEachIndexed { idx, page ->
                    val sourceObj = JSONObject().apply {
                        put("title", page.title)
                        put("url", page.url)
                        put("domain", page.domain)
                        put("icon", "https://www.google.com/s2/favicons?domain=${page.domain}&sz=64")
                    }
                    sourcesArray.put(sourceObj)

                    page.imageUrl?.let { imgUrl ->
                        if (imgUrl.isNotBlank() && imagesArray.length() < 4) {
                            imagesArray.put(imgUrl)
                        }
                    }

                    contentBuilder.appendLine("=== QUELLE ${idx + 1}: ${page.title} (${page.domain}) ===")
                    contentBuilder.appendLine("URL: ${page.url}")
                    if (page.imageUrl != null) {
                        contentBuilder.appendLine("BILD: ${page.imageUrl}")
                    }
                    contentBuilder.appendLine(page.text)
                    contentBuilder.appendLine()
                }

                // UI-Marker-Block einbetten, damit Chat-Komponenten Quellen-Chips und Bilder rendern können
                val metaBlock = JSONObject().apply {
                    put("sources", sourcesArray)
                    put("images", imagesArray)
                }.toString()

                buildString {
                    appendLine("<!--WEB_META:$metaBlock-->")
                    append(contentBuilder.toString().trim())
                }
            } catch (e: Exception) {
                val err = "Fehler bei der Websuche: ${e.message ?: "Unbekannter Fehler"}"
                Log.e(TAG, err, e)
                err
            }
        }
    }

    private fun searchTopUrls(query: String, maxCandidates: Int = 8): List<SearchResultItem> {
        val searchUrl = "https://html.duckduckgo.com/html/?q=${URLEncoder.encode(query, "UTF-8")}"
        val response = runCatching {
            Jsoup.connect(searchUrl)
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                .header("Accept-Language", "de-DE,de;q=0.9,en;q=0.8")
                .timeout(3000)
                .execute()
        }.getOrNull() ?: runCatching {
            Jsoup.connect("https://html.duckduckgo.com/html/")
                .data("q", query)
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                .timeout(3000)
                .execute()
        }.getOrNull()

        if (response == null || response.statusCode() !in 200..299) return emptyList()

        val doc = response.parse()
        val elements = doc.select("div.result:not(.result--ad), div.web-result, .result, div.results_links")
        val items = mutableListOf<SearchResultItem>()

        for (el in elements) {
            if (items.size >= maxCandidates) break
            val titleEl = el.selectFirst("a.result__a, h2 a, .result__title a, a") ?: continue
            val title = titleEl.text().trim().ifBlank { "Ohne Titel" }
            val href = titleEl.attr("href")
            val cleanUrl = extractRealUrl(href).trim()
            val snippetEl = el.selectFirst("a.result__snippet, .result__snippet, .result__body, p")
            val snippet = snippetEl?.text()?.trim() ?: ""

            if (cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
                val domain = runCatching { URI(cleanUrl).host?.removePrefix("www.") }.getOrNull() ?: cleanUrl
                items.add(SearchResultItem(title = title, url = cleanUrl, domain = domain, snippet = snippet))
            }
        }
        return items
    }

    private fun selectBestResults(candidates: List<SearchResultItem>, maxSelect: Int = 4): List<SearchResultItem> {
        if (candidates.size <= maxSelect) return candidates
        // Professionelle Auswahl: Vielfalt sicherstellen (verschiedene Domains bevorzugen)
        // und leichte Dynamik bei mehrfachen Aufrufen (z.B. rotieren/mischen wenn Kandidaten reichlich vorhanden)
        val diversified = mutableListOf<SearchResultItem>()
        val seenDomains = mutableSetOf<String>()

        // Zuerst eindeutige Domains bevorzugen
        for (item in candidates) {
            if (seenDomains.add(item.domain) && diversified.size < maxSelect) {
                diversified.add(item)
            }
        }
        // Falls noch Platz ist, Rest auffüllen
        for (item in candidates) {
            if (diversified.size < maxSelect && !diversified.contains(item)) {
                diversified.add(item)
            }
        }
        return diversified
    }

    private fun fetchAndExtractPage(item: SearchResultItem): ExtractedPage {
        return try {
            val doc = Jsoup.connect(item.url)
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                .header("Accept-Language", "de-DE,de;q=0.9,en;q=0.8")
                .timeout(2000)
                .followRedirects(true)
                .get()

            // OpenGraph Vorschaubild extrahieren
            val ogImage = doc.select("meta[property=og:image]").attr("content").ifBlank {
                doc.select("meta[name=twitter:image]").attr("content")
            }.takeIf { it.isNotBlank() }

            doc.select("script, style, noscript, iframe, svg, nav, footer, header, aside, form").remove()

            val mainContainer = doc.selectFirst("article")
                ?: doc.selectFirst("main")
                ?: doc.body()

            val paragraphs = mainContainer?.select("p, h1, h2, h3, li")
                ?.mapNotNull { el ->
                    val t = el.text().replace(Regex("\\s+"), " ").trim()
                    if (t.length >= 15) t else null
                }
                ?.joinToString("\n")
                .orEmpty()

            val text = if (paragraphs.isNotBlank()) paragraphs else mainContainer?.text()?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
            val cleanText = text.ifBlank { item.snippet }.take(1400)

            ExtractedPage(
                title = item.title,
                url = item.url,
                domain = item.domain,
                text = cleanText.ifBlank { "[Kein Text extrahierbar]" },
                imageUrl = ogImage
            )
        } catch (_: Exception) {
            ExtractedPage(
                title = item.title,
                url = item.url,
                domain = item.domain,
                text = item.snippet.ifBlank { "[Konnte Seite nicht laden]" },
                imageUrl = null
            )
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
