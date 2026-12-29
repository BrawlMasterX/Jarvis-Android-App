package com.example.jarviz.tools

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
 *  - Tag-Namen-Varianten: <web_search>, <web-search> werden normalisiert.
 *  - Parameter-Namen-Varianten: "title", "query", "param", "params", "value", "name", "text" ...
 *    werden — einheitlich für ALLE Tools — auf den kanonischen Schlüssel
 *    "text" gemappt (siehe [ToolArgs]).
 *  - Schadhaftes JSON (fehlende Anführungszeichen, verwaiste Schließ-Tags) wird per
 *    Regex-Fallback extrahiert, statt den Call zu verwerfen.
 *  - Verschachtelte JSON-Objekte werden über balancierte Klammern präzise extrahiert.
 *  - Denkblöcke (<think>...</think>) und unvollständige <think>-Aufrufe werden zu 100% gefiltert und blendet Gedanken vollständig aus.
 */
object ToolCallParser {

    private const val TAG = "ToolCallParser"

    // Regex für das Auffinden von Eröffnungs-Tags <tag>
    private val OPEN_TAG_REGEX = Regex("""<([a-zA-Z0-9_:-]+)>""")

    // Fallback-Regex für <tag>INHALT</tag> (unterstützt JSON, URLs, rohen Text und unvollständige Schließ-Tags)
    private val TOOL_TAG_FALLBACK_REGEX = Regex("""<([a-zA-Z0-9_:-]+)>\s*(.*?)\s*(</[a-zA-Z0-9_:-]+>|$)""", RegexOption.DOT_MATCHES_ALL)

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

    // Hart kanonisierte Fallback-Tags, auch wenn die Registry (vorübergehend) leer ist.
    private val FALLBACK_KNOWN_TAGS = setOf("web:search", "web_search", "web-search", "open:url", "open_url", "open-url")

    // Key-Value-Fallback für fehlerhaftes JSON (Anführungszeichen beliebig, Keys variantentolerant).
    // Einheitlich für ALLE Tools: jede tolerierte Alias-Variante wird auf den kanonischen Key gemappt.
    private val UNIFIED_KEY_VALUE_REGEX = Regex(
        """["']?(?:${ToolArgs.ACCEPTED_ALIASES.joinToString("|") { Regex.escape(it) }})["']?\s*[:=]\s*["']?([^\x0A\x0D"',{}\[\]]+)["']?""",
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
     * Normalisiert Tag-Namens-Varianten (z. B. <web_search>, <web-search>) auf den
     * registrierten Tool-Tag-Namen (z. B. web:search). Unbekannte Tags bleiben unverändert.
     */
    fun normalizeTag(tag: String): String {
        if (tag.isEmpty()) return tag
        if (ToolRegistry.getTool(tag) != null) return tag
        val collapsed = tag.replace('_', '-').replace('-', ':')
        return if (ToolRegistry.getTool(collapsed) != null) collapsed else tag
    }

    /**
     * Extrahiert einen Wert aus beliebigen Tool-Args, egal unter welchem Key das
     * Modell ihn liefert — einheitlich für alle Tools via [ToolArgs].
     */
    fun extractTitleFromArgs(args: JSONObject?): String? = ToolArgs.extractValue(args)

    /** Key-Value-Fallback für kaputtes JSON: liefert kanonische Args oder null. */
    private fun argsFromKeyValues(json: String): JSONObject? {
        val match = UNIFIED_KEY_VALUE_REGEX.find(json) ?: return null
        val value = match.groupValues[1].trim()
        return if (value.isNotBlank()) JSONObject().put(ToolArgs.CANONICAL_KEY, value) else null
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

    private fun isMatchingClosingTag(openTag: String, closingTagRaw: String): Boolean {
        val openNorm = normalizeTag(openTag)
        val closingNorm = normalizeTag(closingTagRaw)
        if (closingNorm.isEmpty()) return true
        if (closingNorm == openNorm) return true
        if (closingNorm == "tool:call" || closingNorm == "tool_call" || closingNorm == "tag") return true
        if (openNorm.contains(":") && closingNorm == openNorm.substringBefore(":")) return true
        return false
    }

    fun parseAllToolCalls(text: String, allowUnclosedParamless: Boolean = false): List<ParsedToolCall> {
        val textWithoutThink = THINK_BLOCK_REGEX.replace(text, "")
        val result = mutableListOf<ParsedToolCall>()
        val matches = OPEN_TAG_REGEX.findAll(textWithoutThink).toList()

        var i = 0
        while (i < matches.size) {
            val match = matches[i]
            val rawTag = match.groupValues[1]
            val tag = normalizeTag(rawTag)

            val isKnownTag = ToolRegistry.getTool(tag) != null || tag in FALLBACK_KNOWN_TAGS
            if (!isKnownTag) {
                i++
                continue
            }

            val tagStartIndex = match.range.first
            val openTagEndIndex = match.range.last + 1

            val nextOpenTagIndex = if (i + 1 < matches.size) {
                val nextTag = normalizeTag(matches[i + 1].groupValues[1])
                if (ToolRegistry.getTool(nextTag) != null || nextTag in FALLBACK_KNOWN_TAGS) {
                    matches[i + 1].range.first
                } else null
            } else null

            val balancedJsonResult = extractBalancedJson(textWithoutThink, openTagEndIndex)

            var parsedCall: ParsedToolCall? = null

            // PFAD 1: Balanciertes JSON {...} zwischen Öffnungs- und Schließ-Tag
            if (balancedJsonResult != null) {
                val jsonContent = balancedJsonResult.first
                val currentEnd = balancedJsonResult.second

                val remainingText = textWithoutThink.substring(currentEnd)
                val closingTagRegex = Regex("""^\s*</\s*([a-zA-Z0-9_:-]*)\s*>""")
                val closingMatch = closingTagRegex.find(remainingText)

                if (closingMatch != null && isMatchingClosingTag(tag, closingMatch.groupValues[1])) {
                    val matchEndIndex = currentEnd + closingMatch.range.last + 1

                    if (nextOpenTagIndex == null || nextOpenTagIndex >= matchEndIndex) {
                        val fullMatch = textWithoutThink.substring(tagStartIndex, matchEndIndex)
                        val cleanedJsonContent = jsonContent
                            .replace(Regex("""</[a-zA-Z0-9_:-]+>"""), "")
                            .trim()

                        var jsonArgs = try {
                            JSONObject(cleanedJsonContent)
                        } catch (e: Exception) {
                            safeLogW("Fehler beim Parsen von JSON in Tag <$tag>: $jsonContent", e)
                            null
                        }

                        if (jsonArgs == null) {
                            jsonArgs = argsFromKeyValues(jsonContent)
                        }
                        if (jsonArgs == null && cleanedJsonContent.isNotBlank() && !cleanedJsonContent.startsWith("{")) {
                            jsonArgs = JSONObject().put(ToolArgs.CANONICAL_KEY, cleanedJsonContent)
                        }
                        jsonArgs = ToolArgs.canonicalize(jsonArgs)

                        parsedCall = ParsedToolCall(
                            tag = tag,
                            jsonContent = jsonContent,
                            jsonArgs = jsonArgs,
                            fullMatchedText = fullMatch,
                            startIndex = tagStartIndex,
                            endIndex = matchEndIndex,
                        )
                    }
                }
            }

            // PFAD 2: Parameterlose Tools (z. B. Tasker-Tools) oder Rohtext-Argumente (z. B. URLs/Suche ohne JSON)
            if (parsedCall == null) {
                val remainingText = textWithoutThink.substring(openTagEndIndex)
                val closingTagRegex = Regex("""</\s*([a-zA-Z0-9_:-]*)\s*>""")
                val closingMatch = closingTagRegex.find(remainingText)
                val registryTool = ToolRegistry.getTool(tag)
                val isParamless = registryTool != null && registryTool.parameters.isEmpty()

                val hasValidClosingTag = closingMatch != null && isMatchingClosingTag(tag, closingMatch.groupValues[1])

                if (hasValidClosingTag || (isParamless && allowUnclosedParamless)) {
                    val closingStartIndex = if (hasValidClosingTag) openTagEndIndex + closingMatch!!.range.first else openTagEndIndex
                    val matchEndIndex = if (hasValidClosingTag) openTagEndIndex + closingMatch!!.range.last + 1 else openTagEndIndex

                    if (nextOpenTagIndex == null || nextOpenTagIndex >= matchEndIndex) {
                        val fullMatch = textWithoutThink.substring(tagStartIndex, matchEndIndex)
                        val rawContent = if (hasValidClosingTag) textWithoutThink.substring(openTagEndIndex, closingStartIndex).trim() else ""

                        val jsonContent: String
                        var jsonArgs: JSONObject?

                        if (rawContent.isBlank()) {
                            jsonContent = "{}"
                            jsonArgs = JSONObject()
                        } else {
                            val cleanedContent = rawContent.replace(Regex("""</[a-zA-Z0-9_:-]+>"""), "").trim()
                            var parsedJson: JSONObject? = if (cleanedContent.startsWith("{")) {
                                try { JSONObject(cleanedContent) } catch (_: Exception) { null }
                            } else null

                            if (parsedJson == null) {
                                parsedJson = argsFromKeyValues(cleanedContent)
                            }
                            if (parsedJson == null && cleanedContent.isNotBlank()) {
                                parsedJson = JSONObject().put(ToolArgs.CANONICAL_KEY, cleanedContent)
                            }
                            jsonContent = if (cleanedContent.startsWith("{")) cleanedContent else rawContent
                            jsonArgs = ToolArgs.canonicalize(parsedJson)
                        }

                        parsedCall = ParsedToolCall(
                            tag = tag,
                            jsonContent = jsonContent,
                            jsonArgs = jsonArgs,
                            fullMatchedText = fullMatch,
                            startIndex = tagStartIndex,
                            endIndex = matchEndIndex,
                        )
                    }
                }
            }

            if (parsedCall != null) {
                result.add(parsedCall)
            }
            i++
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
     * Entfernt valide Tool-Tags aus dem Text zur sauberen Anzeige.
     *
     * STREAMING-VERHALTEN (isStreaming = true) — Puffer-/Flush-Logik:
     *  - Solange ein öffnen des Tool-Tags erkannt wurde, dessen Schließ-Tag noch
     *    nicht im Text angekommen ist, wird ab diesem Tag alles verborgen (gepuffert).
     *  - FLUSH BEI ERNEUTEM ÖFFNUNGS-TAG: Tool-Calls können nicht verschachtelt
     *    sein. Erscheint ein zweites Öffnungs-Tag, bevor das erste geschlossen wurde,
     *    ist das erste kein gültiger Call → alles VOR dem zweiten Öffnungs-Tag wird
     *    sofort als normaler Text durchgelassen; der Puffer beginnt ab dem zweiten
     *    Öffnungs-Tag.
     *  - Ende der Generierung (isStreaming = false): ein verbliebener, ungeschlossener
     *    Öffnungs-Tag wird wie normaler Fließtext ausgegeben — kein Tool-Call.
     */
    fun removeToolCalls(text: String, isStreaming: Boolean = false): String {
        val withoutThink = THINK_BLOCK_REGEX.replace(text, "")
        val validCalls = parseAllToolCalls(text, allowUnclosedParamless = !isStreaming)

        if (isStreaming) {
            // PUFFERN: Ab dem LETZTEN bekannten Öffnungs-Tag verbergen, sofern dieses
            // Öffnungs-Tag nicht bereits Teil eines aufgelösten Calls ist.
            val lastOpenPos = findLastKnownToolTagStart(withoutThink)
            val holdsUnclosedTag = lastOpenPos != null &&
                validCalls.none { it.startIndex <= lastOpenPos && lastOpenPos < it.endIndex }
            if (holdsUnclosedTag) {
                var prefix = withoutThink.substring(0, lastOpenPos)
                // Vollständig aufgelöste Calls VOR dem Puffer-Start entfernen.
                for (call in validCalls) {
                    if (call.endIndex <= lastOpenPos) {
                        prefix = prefix.replace(call.fullMatchedText, "")
                    }
                }
                return STATE_TAG_REGEX.replace(prefix, "").trim()
            }
        }

        var cleaned = withoutThink
        for (call in validCalls) {
            cleaned = cleaned.replace(call.fullMatchedText, "")
        }
        return STATE_TAG_REGEX.replace(cleaned, "").trim()
    }

    /** Alle bekannten Tag-Namen-Varianten (inkl. Namens-Umschreibungen), kleingeschrieben. */
    private fun pendingTagVariants(): List<String> =
        (ToolRegistry.getAllTags() + setOf(
            "web:search", "web_search", "web-search",
            "open:url", "open_url", "open-url",
            "get:time", "get_time", "tool_call"
        ))
            .flatMap { listOf(it, it.replace(':', '_'), it.replace('-', ':'), it.replace(':', '-')) }
            .map { it.lowercase() }
            .toSet()
            .toList()

    /**
     * Startposition des LETZTEN bekannten Tool-Öffnungs-Tags im Text — oder null,
     * wenn kein bekanntes Öffnungs-Muster vorkommt.
     *
     * "Letzte"-Semantik (Flush-Logik): Tool-Calls können nicht verschachtelt sein —
     * ein Öffnungs-Tag, auf das ein weiteres Öffnungs-Tag folgt, ist kein gültiger
     * Call und soll als normaler Text durchgelassen werden. Nur das LETZTE
     * Öffnungs-Tag kann gerade noch einen laufenden (ungeöffneten) Call halten.
     *
     * Prüft dynamisch gegen die AKTUELLE Registry und erkennt sowohl Teil-Präfixe
     * (<web:se) als auch vollständige Öffnungs-Tags (<web:search>).
     */
    private fun findLastKnownToolTagStart(text: String): Int? {
        val variants = pendingTagVariants()
        var lastIdx = -1
        var idx = text.indexOf('<')
        while (idx != -1) {
            // Ignoriere Schließ-Tags </...
            if (idx + 1 < text.length && text[idx + 1] == '/') {
                idx = text.indexOf('<', idx + 1)
                continue
            }
            var end = idx + 1
            while (end < text.length) {
                val c = text[end]
                if (c == '>' || c.isWhitespace()) break
                end++
            }
            val name = text.substring(idx + 1, end).lowercase()
            if (name.isNotEmpty() && variants.any { it.startsWith(name) }) {
                lastIdx = idx
            }
            idx = text.indexOf('<', idx + 1)
        }
        return if (lastIdx >= 0) lastIdx else null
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
            .toSet() + setOf("web:search", "web_search", "web-search", "open:url", "open_url", "open-url", "tool_call")
        Regex("""</?(?:${variants.joinToString("|") { Regex.escape(it) }})(?:>|(?=[\s\n\r]|$))""")
    }
}
