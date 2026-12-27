package com.example.jarviz.tools

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URLEncoder

/**
 * Echte, direkte Bildersuche (über Bing Images & Wikimedia API):
 * Liefert genau 3 direkte Foto-URLs, die sofort als Bilder im Chat angezeigt werden.
 */
class ImageSearchTool : Tool {

    private val TAG = "ImageSearchTool"

    override val tag: String = "image:search"
    /** Sicherheitsstufe 1 — accesses the network (external data transfer). */
    override val securityLevel: ToolSecurityLevel = ToolSecurityLevel.DANGEROUS
    override val description: String =
        "Sucht im Internet direkt nach echten Fotos und liefert 3 direkte Bild-URLs zur Anzeige im Chat."
    override val parameters: Map<String, Any> = mapOf(
        ToolArgs.CANONICAL_KEY to mapOf(
            "type" to "string",
            "description" to "Der Suchbegriff für die Bildersuche (z.B. 'pandas', 'Sportwagen' oder 'Eiffelturm')"
        )
    )

    override val promptRules: String = """
        BILDER-SUCHE (<image:search>):
        - Rufe <image:search> auf, wenn der Nutzer nach Fotos, Bildern oder visuellen Darstellungen fragt.
        - WICHTIG: Füge die erhaltenen Bild-URLs im Format ![Foto](URL) direkt in deine Antwort an den Nutzer ein, damit sie als Bilder dargestellt werden.
        - Beispiel: Nutzer fragt "Zeige mir Bilder von Pandas"
          Deine Antwort: <image:search>{"text":"pandas"}</image:search>
    """.trimIndent()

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
                val images = fetchDirectImages(query, maxCount = 3)
                if (images.isEmpty()) {
                    return@withContext "Keine Fotos für '$query' gefunden."
                }

                val sourcesArray = JSONArray()
                val imagesArray = JSONArray()
                val textBuilder = StringBuilder()

                textBuilder.appendLine("Hier sind 3 Fotos zu \"$query\":\n")
                images.forEachIndexed { idx, imgUrl ->
                    imagesArray.put(imgUrl)
                    sourcesArray.put(JSONObject().apply {
                        put("title", "Foto ${idx + 1}")
                        put("url", imgUrl)
                        put("domain", "image")
                    })
                    textBuilder.appendLine("![Foto ${idx + 1}]($imgUrl)")
                }

                val metaBlock = JSONObject().apply {
                    put("sources", sourcesArray)
                    put("images", imagesArray)
                }.toString()

                buildString {
                    appendLine("<!--WEB_META:$metaBlock-->")
                    append(textBuilder.toString().trim())
                }
            } catch (e: Exception) {
                val err = "Fehler bei der Bildersuche: ${e.message ?: "Unbekannter Fehler"}"
                Log.e(TAG, err, e)
                err
            }
        }
    }

    private fun fetchDirectImages(query: String, maxCount: Int = 3): List<String> {
        val encodedQuery = URLEncoder.encode(query, "UTF-8")

        // 1. Bing Images Search (Parsing des JSON `m`-Attributs)
        try {
            val bingUrl = "https://www.bing.com/images/search?q=$encodedQuery"
            val doc = Jsoup.connect(bingUrl)
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                .header("Accept-Language", "de-DE,de;q=0.9,en;q=0.8")
                .timeout(3000)
                .get()

            val elements = doc.select("a.iusc")
            val list = mutableListOf<String>()

            for (el in elements) {
                if (list.size >= maxCount) break
                val mAttr = el.attr("m")
                if (mAttr.isBlank()) continue
                val imgUrl = runCatching { JSONObject(mAttr).optString("murl") }.getOrNull()
                    ?: Regex(""""murl"\s*:\s*"([^"]+)"""").find(mAttr)?.groupValues?.get(1)

                if (!imgUrl.isNullOrBlank() && (imgUrl.startsWith("http://") || imgUrl.startsWith("https://"))) {
                    list.add(imgUrl)
                }
            }

            if (list.isNotEmpty()) {
                Log.d(TAG, "Bing Images lieferte ${list.size} Fotos für '$query'")
                return list
            }
        } catch (e: Exception) {
            Log.w(TAG, "Bing Images Suche fehlgeschlagen: ${e.message}")
        }

        // 2. Fallback: Wikimedia Commons API (100% verlässlich für freie hochauflösende Fotos)
        try {
            val wikiUrl = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrsearch=$encodedQuery&gsrnamespace=6&prop=imageinfo&iiprop=url&format=json"
            val wikiDoc = Jsoup.connect(wikiUrl)
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .ignoreContentType(true)
                .timeout(3000)
                .get()

            val jsonObj = JSONObject(wikiDoc.text())
            val pages = jsonObj.optJSONObject("query")?.optJSONObject("pages")
            if (pages != null) {
                val wikiList = mutableListOf<String>()
                val keys = pages.keys()
                while (keys.hasNext()) {
                    if (wikiList.size >= maxCount) break
                    val key = keys.next()
                    val page = pages.optJSONObject(key)
                    val infoArr = page?.optJSONArray("imageinfo")
                    val infoObj = infoArr?.optJSONObject(0)
                    val url = infoObj?.optString("url")
                    if (!url.isNullOrBlank() && (url.startsWith("http://") || url.startsWith("https://"))) {
                        wikiList.add(url)
                    }
                }
                if (wikiList.isNotEmpty()) {
                    Log.d(TAG, "Wikimedia API lieferte ${wikiList.size} Fotos für '$query'")
                    return wikiList
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Wikimedia Fallback fehlgeschlagen: ${e.message}")
        }

        return emptyList()
    }
}
