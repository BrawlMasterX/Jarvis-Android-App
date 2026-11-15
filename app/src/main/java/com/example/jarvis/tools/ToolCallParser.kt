package com.example.jarvis.tools

import org.json.JSONObject

/**
 * Repräsentiert einen im Text erkannten Tool-Call.
 */
data class ParsedToolCall(
    val tag: String,
    val jsonContent: String,
    val jsonArgs: JSONObject?,
    val fullMatchedText: String,
    val startIndex: Int,
    val endIndex: Int,
)

/**
 * Parser für das Erfassen von Inline-Tool-Tags im Format <tag>{"param":"value"}</tag>.
 */
object ToolCallParser {

    private const val TAG = "ToolCallParser"
    // Regex für <tag>JSON</tag> (unterstützt auch Varianten wie </tag-name>, </set:title> oder unvollständige Schließ-Tags)
    private val TOOL_TAG_REGEX = Regex("""<([a-zA-Z0-9_:]+)>\s*(\{.*?\})\s*(</[a-zA-Z0-9_:-]+>|)""", RegexOption.DOT_MATCHES_ALL)

    private fun safeLogW(msg: String, e: Throwable?) {
        try {
            android.util.Log.w(TAG, msg, e)
        } catch (_: Throwable) {
            println("[$TAG] $msg: ${e?.message}")
        }
    }

    fun parseAllToolCalls(text: String): List<ParsedToolCall> {
        val matches = TOOL_TAG_REGEX.findAll(text)
        val result = mutableListOf<ParsedToolCall>()

        for (match in matches) {
            val tag = match.groupValues[1]
            val jsonContent = match.groupValues[2]
            val fullMatch = match.value

            if (jsonContent.isBlank()) continue

            // Bereinige fehlerhafte, halluzinierte Schließ-Tags innerhalb des JSON-Strings
            val cleanedJsonContent = jsonContent
                .replace(Regex("""</[a-zA-Z0-9_:-]+>"""), "")
                .trim()

            var jsonArgs = try {
                JSONObject(cleanedJsonContent)
            } catch (e: Exception) {
                safeLogW("Fehler beim Parsen von JSON in Tag <$tag>: $jsonContent", e)
                null
            }

            // Fallback-Extraktion per Regex, falls JSONObject() bei fehlerhaft formatierter KI-Ausgabe fehlschlägt
            if (jsonArgs == null) {
                if (tag == "set:title") {
                    val titleMatch = Regex("""["']title["']\s*:\s*["']([^"']+)""", RegexOption.IGNORE_CASE).find(jsonContent)
                    if (titleMatch != null) {
                        val titleVal = titleMatch.groupValues[1].trim()
                        if (titleVal.isNotBlank()) {
                            jsonArgs = JSONObject().put("title", titleVal)
                        }
                    }
                } else if (tag == "web:search") {
                    val queryMatch = Regex("""["']query["']\s*:\s*["']([^"']+)""", RegexOption.IGNORE_CASE).find(jsonContent)
                    if (queryMatch != null) {
                        val queryVal = queryMatch.groupValues[1].trim()
                        if (queryVal.isNotBlank()) {
                            jsonArgs = JSONObject().put("query", queryVal)
                        }
                    }
                }
            }

            result.add(
                ParsedToolCall(
                    tag = tag,
                    jsonContent = jsonContent,
                    jsonArgs = jsonArgs,
                    fullMatchedText = fullMatch,
                    startIndex = match.range.first,
                    endIndex = match.range.last + 1,
                )
            )
        }

        // Ergänzende Fallback-Suche speziell für <set:title>... (falls die KI kein valides JSON innerhalb des Tags verwendet)
        if (result.none { it.tag == "set:title" }) {
            val titleTagRegex = Regex("""<set:title>(.*?)(</set:title>|</set-title>|</title>|>|$)""", RegexOption.DOT_MATCHES_ALL)
            val titleMatch = titleTagRegex.find(text)
            if (titleMatch != null) {
                val rawVal = titleMatch.groupValues[1]
                    .replace(Regex("""^\s*\{?\s*["']?title["']?\s*:\s*["']?"""), "")
                    .replace(Regex("""["']?\s*\}?\s*$"""), "")
                    .trim()
                if (rawVal.isNotBlank() && !rawVal.contains("param") && rawVal.length <= 60) {
                    val fallbackJsonArgs = try { JSONObject().put("title", rawVal) } catch (_: Exception) { null }
                    if (fallbackJsonArgs != null) {
                        result.add(
                            ParsedToolCall(
                                tag = "set:title",
                                jsonContent = "{\"title\":\"$rawVal\"}",
                                jsonArgs = fallbackJsonArgs,
                                fullMatchedText = titleMatch.value,
                                startIndex = titleMatch.range.first,
                                endIndex = titleMatch.range.last + 1
                            )
                        )
                    }
                }
            }
        }

        return result
    }

    /**
     * Entfernt Tool-Tags aus dem Text zur sauberen Anzeige.
     */
    fun removeToolCalls(text: String): String {
        val cleaned = TOOL_TAG_REGEX.replace(text, "")
        val danglingRegex = Regex("""<([a-zA-Z0-9_:]+)>\s*\{.*?$""", RegexOption.DOT_MATCHES_ALL)
        return danglingRegex.replace(cleaned, "").trim()
    }
}
