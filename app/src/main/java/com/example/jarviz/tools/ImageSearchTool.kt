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
 * Echte, direkte und hochrelevante Bildersuche:
 * Sucht über Websuche nach Top-Quellen (z.B. Wikipedia, Fachportale) und extrahiert
 * deren OpenGraph-Vorschaubilder (og:image), um garantierte, hochqualitative und
 * thematisch passende Fotos (z.B. echte Hunde bei "hund") direkt im Chat anzuzeigen.
 */
class ImageSearchTool : Tool {

    private val TAG = "ImageSearchTool"

    override val tag: String = "image:search"
    /** Sicherheitsstufe 1 — accesses the network (external data transfer). */
    override val securityLevel: ToolSecurityLevel = ToolSecurityLevel.DANGEROUS
    override val description: String =
        "Sucht im Internet nach hochqualitativen Fotos und liefert direkte Bild-URLs zur sofortigen Anzeige im Chat."
    override val parameters: Map<String, Any> = mapOf(
        ToolArgs.CANONICAL_KEY to mapOf(
            "type" to "string",
            "description" to "Der Suchbegriff für die Bildersuche (z.B. 'Hunde', 'Sportwagen' oder 'Eiffelturm')"
        )
    )

    override val promptRules: String = """
        BILDER-SUCHE (<image:search>):
        - Rufe <image:search> auf, wenn der Nutzer nach Fotos, Bildern oder visuellen Darstellungen fragt.
        - WICHTIG: Die gefundenen Fotos werden automatisch direkt als scrollbare Bildergalerie im Chat angezeigt. Du musst KEINE Bild-URLs oder Markdown-Bilder in deinen Text schreiben!
        - Beispiel: Nutzer fragt "Zeige mir Bilder von Hunden"
          Deine Antwort: <image:search>{"text":"Hunde"}</image:search>
    """.trimIndent()

    data class SearchResultItem(
        val title: String,
        val url: String,
        val domain: String
    )

    override suspend fun execute(args: JSONObject, context: ToolContext): String {
        val query = (ToolArgs.extractValue(args) ?: "").trim()
        Log.d(TAG, "ImageSearchTool.execute mit query='$query'")

        if (query.isBlank()) {
            val err = ToolArgs.invalidArgsFeedback(tag)
            Log.w(TAG, err)
            throw IllegalArgumentException(err)
        }

        return withContext(Dispatchers.IO) {
            try {
                val searchUrl = "https://html.duckduckgo.com/html/?q=${URLEncoder.encode("$query foto bild", "UTF-8")}"
                val response = Jsoup.connect(searchUrl)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                    .header("Accept-Language", "de-DE,de;q=0.9,en;q=0.8")
                    .timeout(2500)
                    .execute()

                if (response.statusCode() !in 200..299) {
                    return@withContext "Keine Fotos für '$query' gefunden."
                }

                val doc = response.parse()
                val elements = doc.select("div.result:not(.result--ad)")
                val candidates = mutableListOf<SearchResultItem>()

                for (el in elements) {
                    if (candidates.size >= 6) break
                    val titleEl = el.selectFirst("a.result__a") ?: continue
                    val title = titleEl.text().trim()
                    val cleanUrl = extractRealUrl(titleEl.attr("href")).trim()
                    if (cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
                        val domain = runCatching { URI(cleanUrl).host?.removePrefix("www.") }.getOrNull() ?: cleanUrl
                        candidates.add(SearchResultItem(title, cleanUrl, domain))
                    }
                }

                if (candidates.isEmpty()) {
                    return@withContext "Keine Fotos für '$query' gefunden."
                }

                // Parallel fetch og:image from top candidates
                val imageUrls = withTimeoutOrNull(2500L.milliseconds) {
                    coroutineScope {
                        candidates.map { item ->
                            async(Dispatchers.IO) {
                                runCatching {
                                    val pageDoc = Jsoup.connect(item.url)
                                        .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                                        .header("Accept-Language", "de-DE,de;q=0.9")
                                        .timeout(2000)
                                        .followRedirects(true)
                                        .get()

                                    val ogImage = pageDoc.select("meta[property=og:image]").attr("content").ifBlank {
                                        pageDoc.select("meta[name=twitter:image]").attr("content")
                                    }
                                    if (ogImage.isNotBlank() && (ogImage.startsWith("http://") || ogImage.startsWith("https://"))) {
                                        ogImage
                                    } else null
                                }.getOrNull()
                            }
                        }.awaitAll().filterNotNull()
                    }
                } ?: emptyList()

                val uniqueImages = imageUrls.distinct().take(4)

                if (uniqueImages.isEmpty()) {
                    return@withContext "Keine Fotos für '$query' gefunden."
                }

                val sourcesArray = JSONArray()
                val imagesArray = JSONArray()

                candidates.take(uniqueImages.size).forEach { item ->
                    sourcesArray.put(JSONObject().apply {
                        put("title", item.title)
                        put("url", item.url)
                        put("domain", item.domain)
                    })
                }

                uniqueImages.forEach { imgUrl ->
                    imagesArray.put(imgUrl)
                }

                val metaBlock = JSONObject().apply {
                    put("sources", sourcesArray)
                    put("images", imagesArray)
                }.toString()

                buildString {
                    appendLine("<!--WEB_META:$metaBlock-->")
                    appendLine("Hier sind Fotos zu \"$query\":")
                }
            } catch (e: Exception) {
                val err = "Fehler bei der Bildersuche: ${e.message ?: "Unbekannter Fehler"}"
                Log.e(TAG, err, e)
                err
            }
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
