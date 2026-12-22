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
 *
 * Tolerant gegenüber typischen Abweichungen kleiner lokaler Modelle:
 *  - Tag-Namen-Varianten: <set:title>, <set_title>, <set-title> werden normalisiert.
 *  - Parameter-Namen-Varianten: "title", "param", "params", "value", "name", "text" ...
 *    werden beim set:title-Tool auf den kanonischen Schlüssel "title" gemappt.
 *  - Schadhaftes JSON (fehlende Anführungszeichen, verwaiste Schließ-Tags) wird per
 *    Regex-Fallback extrahiert, statt den Call zu verwerfen.
 *  - Verschachtelte JSON-Objekte werden über balancierte Klammern präzise extrahiert.
 *  - Denkblöcke (<think>...</think>) und unvollständige <think>-Aufrufe werden zu 100% gefiltert und blendet Gedanken vollständig aus.
 */
object ToolCallParser {

    private const val TAG = "ToolCallParser"

    // Regex für das Auffinden von Eröffnungs-Tags <tag>
    private val OPEN_TAG_REGEX = Regex("""<([a-zA-Z0-9_:-]+)>""")

    // Fallback-Regex für <tag>JSON</tag> (unterstützt auch Varianten wie </tag-name>, </set:title> oder unvollständige Schließ-Tags)
    private val TOOL_TAG_FALLBACK_REGEX = Regex("""<([a-zA-Z0-9_:-]+)>\s*(\{.*?\})\s*(</[a-zA-Z0-9_:-]+>|)""", RegexOption.DOT_MATCHES_ALL)

    // Entfernt Denk-(Think)-Blöcke: sowohl gepaarte <think>...</think> als auch unvollständige <think>... am Textende sofort beim Streaming.
    // Der Negative-Lookahead (?![\w:-]) schützt State-Tags wie <think:active>
    // davor, als Denk-Block fehlinterpretiert zu werden (analog PC-TagStreamParser).
    private val THINK_BLOCK_REGEX = Regex(
        """\s*<(?:think|thinking|thought|reasoning)(?![\w:-])[^>]*>.*?(?:</(?:think|thinking|thought|reasoning)(?![\w:-])>|$)|\s*</?(?:think|thinking|thought|reasoning)(?![\w:-])>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )

    // Extrahiert den Inhalt abgeschlossener Denk-Blöcke, damit der Denkprozess
    // separat angezeigt werden kann (ausklappbarer Denkblock in der UI).
    private val THINK_CONTENT_REGEX = Regex(
        """<(?:think|thinking|thought|reasoning)(?![\w:-])[^>]*>(.*?)</(?:think|thinking|thought|reasoning)(?![\w:-])>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )

    // Öffnendes Denk-Tag (für Suche nach ungeschlossenem Tag am Streaming-Ende)
    private val OPEN_THINK_TAG_REGEX = Regex(
        """<(?:think|thinking|thought|reasoning)(?![\w:-])[^>]*>""",
        RegexOption.IGNORE_CASE
    )

    // Einzelne Denk-Öffnungs-/Schließ-Tags.
    private val THINK_TAG_ONLY_REGEX = Regex(
        """</?(?:think|thinking|thought|reasoning)(?![\w:-])[^>]*>""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Trennt den Denkprozess vom Antworttext.
     *
     * - Abgeschlossene Denk-Blöcke (<think>...</think>, <thought>...</thought>, etc.)
     *   werden gesammelt und mit "\n\n" gejoint.
     * - Ein offener (noch nicht geschlossener) Block am Textende — typisch
     *   während des Streamings — gilt als "laufendes Denken" und wird ebenfalls
     *   in den Denkblock extrahiert.
     */
    fun splitThinking(text: String): SplitThinking {
        val thinkingParts = mutableListOf<String>()
        var answer = text

        // 1. Abgeschlossene Denk-Blöcke extrahieren
        THINK_CONTENT_REGEX.findAll(answer).forEach { m ->
            m.groupValues[1].trim().takeIf { it.isNotEmpty() }?.let { thinkingParts.add(it) }
        }
        answer = THINK_CONTENT_REGEX.replace(answer, "")

        // 2. Unvollständigen Rest-Block am Ende behandeln: alles ab dem letzten
        //    Öffnungs-Tag ohne passenden Close-Tag ist "laufendes Denken".
        val lastOpenMatch = OPEN_THINK_TAG_REGEX.findAll(answer).lastOrNull()
        if (lastOpenMatch != null) {
            val lastOpenIndex = lastOpenMatch.range.first
            val segment = answer.substring(lastOpenIndex)
            val streamingThought = THINK_TAG_ONLY_REGEX.replace(segment, "").trim()
            if (streamingThought.isNotEmpty()) {
                thinkingParts.add(streamingThought)
            }
            answer = answer.substring(0, lastOpenIndex)
        }

        return SplitThinking(
            thinking = thinkingParts.joinToString("\n\n"),
            answer = answer
        )
    }

    /** Ergebnis von [splitThinking]: getrennter Denkprozess und finale Antwort. */
    data class SplitThinking(val thinking: String, val answer: String)

    /** Keys, die kleine Modelle anstelle von "title" für [SetTitleTool] verwenden. */
    private val TITLE_KEY_ALIASES = setOf(
        "title", "param", "params", "parameter", "value", "text", "name",
        "newtitle", "new_title", "new-title", "chatname", "chat_title", "chat-title"
    )

    // Hart kanonisierte Fallback-Tags, auch wenn die Registry (vorübergehend) leer ist.
    private val FALLBACK_KNOWN_TAGS = setOf("set:title", "set_title", "set-title", "web:search", "web_search", "web-search")

    // Key-Value-Fallback für fehlerhaftes JSON (Anführungszeichen beliebig, Keys varianteneristisch)
    private val TITLE_KEY_VALUE_REGEX = Regex(
        """["']?(?:title|params?|value|text|name|new_?title)["']?\s*[:=]\s*["']?([^\x0A\x0D"',{}\[\]]+)["']?""",
        RegexOption.IGNORE_CASE
    )

    private val QUERY_KEY_VALUE_REGEX = Regex(
        """["']?query["']?\s*[:=]\s*["']?([^\x0A\x0D"',{}\[\]]+)["']?""",
        RegexOption.IGNORE_CASE
    )

    private fun safeLogW(msg: String, e: Throwable?) {
        try {
            android.util.Log.w(TAG, msg, e)
        } catch (_: Throwable) {
            println("[$TAG] $msg: ${e?.message}")
        }
    }

    /**
     * Normalisiert Tag-Namens-Varianten (z. B. <set_title>, <set-title>) auf den
     * registrierten Tool-Tag-Namen (z. B. set:title). Unbekannte Tags bleiben unverändert.
     */
    fun normalizeTag(tag: String): String {
        if (tag.isEmpty()) return tag
        if (ToolRegistry.getTool(tag) != null) return tag
        val collapsed = tag.replace('_', '-').replace('-', ':')
        return if (ToolRegistry.getTool(collapsed) != null) collapsed else tag
    }

    /**
     * Extrahiert einen Titel aus beliebigen Tool-Args, egal unter welchem Key das
     * Modell ihn liefert ("title", "param", "params", "value", ...).
     */
    fun extractTitleFromArgs(args: JSONObject?): String? {
        if (args == null) return null
        // Direkter Treffer auf einen Alias-Key (case-insensitive); verschachtelte Objekte werden durchsucht
        for (key in args.keys()) {
            if (TITLE_KEY_ALIASES.contains(key.lowercase().trim())) {
                val value = args.opt(key)
                if (value is JSONObject) {
                    extractTitleFromArgs(value)?.let { return it }
                } else {
                    val asString = value?.toString()?.trim().orEmpty()
                    if (asString.isNotBlank() && asString != "null") return asString
                }
            }
        }
        return null
    }

    /** Mapt die Args des set:title auf den kanonischen Schlüssel "title", falls ein Titel erkennbar ist. */
    private fun canonicalizeTitleArgs(args: JSONObject?): JSONObject? {
        val title = extractTitleFromArgs(args)
        return if (title != null) JSONObject().put("title", title) else args
    }

    /** Key-Value-Fallback für kaputtes JSON: liefert kanonische Args oder null. */
    private fun argsFromKeyValues(json: String, pattern: Regex, canonicalKey: String): JSONObject? {
        val match = pattern.find(json) ?: return null
        val value = match.groupValues[1].trim()
        return if (value.isNotBlank()) JSONObject().put(canonicalKey, value) else null
    }

    /**
     * Extrahiert ein balanciertes JSON-Objekt {...} inklusive aller verschachtelten geschweiften Klammern.
     * Liefert Paar aus (JSON-String, Ende-Index) oder null, falls keine balancierten Klammern gefunden wurden.
     */
    private fun extractBalancedJson(text: String, startFrom: Int): Pair<String, Int>? {
        var firstBraceIndex = -1
        for (i in startFrom until text.length) {
            val c = text[i]
            if (c == '{') {
                firstBraceIndex = i
                break
            } else if (!c.isWhitespace()) {
                return null
            }
        }
        if (firstBraceIndex == -1) return null

        var depth = 0
        var inDoubleQuote = false
        var inSingleQuote = false
        var escape = false

        for (i in firstBraceIndex until text.length) {
            val c = text[i]

            if (escape) {
                escape = false
                continue
            }

            if (c == '\\' && (inDoubleQuote || inSingleQuote)) {
                escape = true
                continue
            }

            if (c == '"' && !inSingleQuote) {
                inDoubleQuote = !inDoubleQuote
                continue
            }

            if (c == '\'' && !inDoubleQuote) {
                inSingleQuote = !inSingleQuote
                continue
            }

            if (!inDoubleQuote && !inSingleQuote) {
                if (c == '{') {
                    depth++
                } else if (c == '}') {
                    depth--
                    if (depth == 0) {
                        val jsonStr = text.substring(firstBraceIndex, i + 1)
                        return Pair(jsonStr, i + 1)
                    }
                }
            }
        }
        return null
    }

    fun parseAllToolCalls(text: String): List<ParsedToolCall> {
        // Denkblöcke vor der Erfassung von Tool-Calls entfernen, um halluzinierte Calls in <think> zu ignorieren
        val textWithoutThink = THINK_BLOCK_REGEX.replace(text, "")
        val result = mutableListOf<ParsedToolCall>()
        val matches = OPEN_TAG_REGEX.findAll(textWithoutThink)

        for (match in matches) {
            val rawTag = match.groupValues[1]
            val tag = normalizeTag(rawTag)

            // Nur registrierte oder typische Tool-Tags verarbeiten
            val isKnownTag = ToolRegistry.getTool(tag) != null || tag in FALLBACK_KNOWN_TAGS
            if (!isKnownTag) continue

            val tagStartIndex = match.range.first
            val openTagEndIndex = match.range.last + 1

            val balancedJsonResult = extractBalancedJson(textWithoutThink, openTagEndIndex)
            var jsonContent: String
            var fullMatch: String
            var matchEndIndex: Int

            if (balancedJsonResult != null) {
                jsonContent = balancedJsonResult.first
                var currentEnd = balancedJsonResult.second

                // Nach optionalem Schließ-Tag suchen
                val remainingText = textWithoutThink.substring(currentEnd)
                val closingTagRegex = Regex("""^\s*</[a-zA-Z0-9_:-]+>""")
                val closingMatch = closingTagRegex.find(remainingText)
                if (closingMatch != null) {
                    currentEnd += closingMatch.range.last + 1
                }
                matchEndIndex = currentEnd
                fullMatch = textWithoutThink.substring(tagStartIndex, matchEndIndex)
            } else {
                // Fallback: non-greedy Regex-Matching für unvollständiges/fehlerhaftes JSON
                val fallbackMatch = TOOL_TAG_FALLBACK_REGEX.find(textWithoutThink, tagStartIndex)
                if (fallbackMatch != null && fallbackMatch.range.first == tagStartIndex) {
                    jsonContent = fallbackMatch.groupValues[2]
                    fullMatch = fallbackMatch.value
                    matchEndIndex = fallbackMatch.range.last + 1
                } else {
                    continue
                }
            }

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

            // Fallback-Extraktion, falls JSONObject() bei fehlerhaft formatierter KI-Ausgabe fehlschlägt
            if (jsonArgs == null) {
                jsonArgs = when (tag) {
                    "set:title" -> argsFromKeyValues(jsonContent, TITLE_KEY_VALUE_REGEX, "title")
                    "web:search" -> argsFromKeyValues(jsonContent, QUERY_KEY_VALUE_REGEX, "query")
                    else -> null
                }
            }

            // Titel-Args kanonisieren: akzeptiert title/param/params/value/... als Key
            if (tag == "set:title") {
                jsonArgs = canonicalizeTitleArgs(jsonArgs)
            }

            result.add(
                ParsedToolCall(
                    tag = tag,
                    jsonContent = jsonContent,
                    jsonArgs = jsonArgs,
                    fullMatchedText = fullMatch,
                    startIndex = tagStartIndex,
                    endIndex = matchEndIndex,
                )
            )
        }

        // Ergänzende Fallback-Suche speziell für <set:title> (und Varianten), falls die KI
        // kein JSON innerhalb des Tags verwendet, z. B. <set:title>Kandel Wetter</set:title>
        if (result.none { it.tag == "set:title" } && ToolRegistry.getTool("set:title") != null) {
            val titleTagRegex = Regex(
                """<set[:_-]title>(.*?)(</set[:_-]title>|</title>|>|$)""",
                RegexOption.DOT_MATCHES_ALL
            )
            val titleMatch = titleTagRegex.find(textWithoutThink)
            if (titleMatch != null) {
                val rawVal = titleMatch.groupValues[1]
                    .replace(Regex("""^\s*\{?\s*["']?(?:title|param(?:s)?|value|name|text)["']?\s*[:=]\s*["']?"""), "")
                    .replace(Regex("""["']?\s*\}?\s*$"""), "")
                    .trim()
                if (rawVal.isNotBlank() && rawVal.length <= 60) {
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
     * Erkennt bekannte State-Tags (z. B. <think:active>) im Antworttext —
     * State-Tags werden, genau wie Tools, direkt im Textverlauf gelesen.
     * Wirkt nur, wenn das gewählte Modell Thinking unterstützt.
     */
    fun extractStateTags(text: String): Set<String> {
        if (!ThinkModeState.modelSupportsThinking) return emptySet()
        val known = ThinkModeState.stateTags()
        val found = mutableSetOf<String>()
        for (m in OPEN_TAG_REGEX.findAll(text)) {
            val normalized = ThinkModeState.normalizeTag(m.groupValues[1])
            if (normalized in known) found.add(normalized)
        }
        return found
    }

    /**
     * Erkennt state transitions live during the stream. A state is considered
     * committed as soon as its opening tag is complete; this avoids waiting for
     * a closing tag or the end of the model generation.
     */
    fun extractStreamingStateTags(text: String): Set<String> {
        if (!ThinkModeState.modelSupportsThinking) return emptySet()
        val known = ThinkModeState.stateTags()
        val found = linkedSetOf<String>()
        for (m in OPEN_TAG_REGEX.findAll(text)) {
            val normalized = ThinkModeState.normalizeTag(m.groupValues[1])
            if (normalized in known) found.add(normalized)
        }
        return found
    }

    /**
     * Entfernt Tool-Tags aus dem Text zur sauberen Anzeige:
     * vollständige <tag>{...}</tag>-Aufrufe, verwaiste Einzel-Tags (</set:title>, <set_title>),
     * abgeschnittene Schließ-Tags (</web:search), unvollständige Aufrufe am Textende
     * und State-Tags (z. B. <think:active></think:active>).
     */
    fun removeToolCalls(text: String): String {
        val withoutThink = THINK_BLOCK_REGEX.replace(text, "")
        val cleaned = TOOL_TAG_FALLBACK_REGEX.replace(withoutThink, "")
        val withoutOrphans = ORPHAN_TOOL_TAG_REGEX.replace(cleaned, "")
        val withoutStateTags = STATE_TAG_REGEX.replace(withoutOrphans, "")
        val danglingRegex = Regex("""<([a-zA-Z0-9_:-]+)>\s*\{.*$""", RegexOption.DOT_MATCHES_ALL)
        val withoutDangling = danglingRegex.replace(withoutStateTags, "")
        // Trailing abgeschnittene Schließ- oder Öffnungs-Tags am Textende entfernen (z. B. </web:search oder </set:title)
        val trailingTruncatedRegex = Regex("""</?[a-zA-Z0-9_:-]*$""")
        return trailingTruncatedRegex.replace(withoutDangling, "").trim()
    }

    /** State-Tags aller ThinkModeState-Spezifikationen inkl. Namens-Varianten. */
    private val STATE_TAG_REGEX: Regex by lazy {
        val variants = ThinkModeState.stateTags()
            .flatMap { listOf(it, it.replace(':', '_'), it.replace(':', '-')) }
            .toSet()
        Regex("""</?(?:${variants.joinToString("|") { Regex.escape(it) }})(?:>|(?=[\s\n\r]|$))""")
    }

    /** Verwaiste Einzel-Tags aller registrierten Tools inkl. Namens-Varianten und fehlendem closing '>'. */
    private val ORPHAN_TOOL_TAG_REGEX: Regex by lazy {
        val variants = ToolRegistry.getAllTags()
            .flatMap { listOf(it, it.replace(':', '_'), it.replace('-', ':'), it.replace(':', '-')) }
            .toSet() + setOf("set:title", "set_title", "set-title", "web:search", "web_search", "web-search", "title", "tool_call")
        Regex("""</?(?:${variants.joinToString("|") { Regex.escape(it) }})(?:>|(?=[\s\n\r]|$))""")
    }
}
