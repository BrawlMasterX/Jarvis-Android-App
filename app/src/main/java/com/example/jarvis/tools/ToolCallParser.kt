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
    // Regex für <tag>JSON</tag>
    private val TOOL_TAG_REGEX = Regex("""<([a-zA-Z0-9_:]+)>\s*(\{.*?\})\s*</\1>""", RegexOption.DOT_MATCHES_ALL)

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

            val jsonArgs = try {
                JSONObject(jsonContent)
            } catch (e: Exception) {
                safeLogW("Fehler beim Parsen von JSON in Tag <$tag>: $jsonContent", e)
                null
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

        return result
    }

    /**
     * Entfernt Tool-Tags aus dem Text zur sauberen Anzeige.
     */
    fun removeToolCalls(text: String): String {
        return TOOL_TAG_REGEX.replace(text, "").trim()
    }
}
