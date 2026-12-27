package com.example.jarviz.tools

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URI
import java.net.URLEncoder

/**
 * Bildersuche wie der "Bilder"-Reiter einer Suchmaschine (Bing, ohne API-Key).
 * Angezeigt werden die Vorschaubilder von Bing: direkte Bild-URLs, die
 * auch dann laden, wenn die Originalseite das Einbinden blockiert.
 */
class ImageSearchTool : Tool {

    override val tag: String = "image:search"

    /** Greift auf das Netzwerk zu. */
    override val securityLevel: ToolSecurityLevel = ToolSecurityLevel.DANGEROUS

    override val description: String =
        "Sucht Fotos im Internet und zeigt sie dem Nutzer direkt als Galerie im Chat."

    override val parameters: Map<String, Any> = mapOf(
        ToolArgs.CANONICAL_KEY to mapOf(
            "type" to "string",
            "description" to "Der Suchbegriff (z.B. 'Hund', 'Panda', 'roter Sportwagen')"
        )
    )

    override val promptRules: String = """
        BILDER-SUCHE (<image:search>):
        - Nur aufrufen, wenn der Nutzer Fotos oder Bilder sehen will.
        - Pro Anfrage genau EIN Aufruf. Die Fotos werden automatisch als Galerie angezeigt.
        - Nach dem Ergebnis antwortest du mit einem kurzen Satz, ohne URLs oder Markdown-Bilder.
        - Beispiel: <image:search>{"text":"Hund"}</image:search>
    """.trimIndent()

    private data class Photo(val imageUrl: String, val pageUrl: String, val title: String)

    override suspend fun execute(args: JSONObject, context: ToolContext): String {
        val query = (ToolArgs.extractValue(args) ?: "").trim()
        if (query.isBlank()) {
            throw IllegalArgumentException(ToolArgs.invalidArgsFeedback(tag))
        }

        return withContext(Dispatchers.IO) {
            try {
                val photos = search(query)
                if (photos.isEmpty()) {
                    return@withContext "Keine Fotos für '$query' gefunden. Sage das dem Nutzer und suche nicht erneut."
                }

                // sources[i] gehört immer zu images[i].
                val sources = JSONArray()
                val images = JSONArray()
                photos.forEach { photo ->
                    images.put(photo.imageUrl)
                    sources.put(JSONObject().apply {
                        put("title", photo.title)
                        put("url", photo.pageUrl)
                        put("domain", domainOf(photo.pageUrl))
                    })
                }
                val meta = JSONObject().put("sources", sources).put("images", images)

                "<!--WEB_META:$meta-->\n" +
                        "ERFOLG: ${photos.size} Fotos zu \"$query\" werden dem Nutzer angezeigt. " +
                        "Antworte ihm jetzt mit einem kurzen Satz."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Bildersuche fehlgeschlagen für '$query'", e)
                "Fehler bei der Bildersuche: ${e.message ?: "Unbekannter Fehler"}. Sage das dem Nutzer und suche nicht erneut."
            }
        }
    }

    private fun search(query: String): List<Photo> {
        val url = "https://www.bing.com/images/async" +
                "?q=${URLEncoder.encode(query, "UTF-8")}" +
                "&first=0&count=20&async=1&adlt=strict&mkt=de-DE"

        val doc = Jsoup.connect(url)
            .userAgent(USER_AGENT)
            .header("Accept-Language", "de-DE,de;q=0.9")
            .timeout(8000)
            .get()

        // Jedes Treffer-Element hat im Attribut "m" ein JSON mit den Bild-Infos.
        return doc.select("a.iusc")
            .mapNotNull { element ->
                runCatching {
                    val data = JSONObject(element.attr("m"))
                    val thumb = data.optString("turl")
                    if (!thumb.startsWith("https://")) return@runCatching null
                    Photo(
                        imageUrl = thumb,
                        pageUrl = data.optString("purl"),
                        // Bing markiert Suchwörter mit unsichtbaren Sonderzeichen
                        title = data.optString("t").replace(Regex("[\uE000\uE001]"), "").ifBlank { query }
                    )
                }.getOrNull()
            }
            .distinctBy { it.imageUrl }
            .take(MAX_PHOTOS)
    }

    private fun domainOf(url: String): String =
        runCatching { URI(url).host?.removePrefix("www.") }.getOrNull() ?: "bing.com"

    private companion object {
        const val TAG = "ImageSearchTool"
        const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
        const val MAX_PHOTOS = 5
    }
}