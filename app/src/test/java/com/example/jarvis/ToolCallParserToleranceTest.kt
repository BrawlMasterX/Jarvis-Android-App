package com.example.jarvis

import com.example.jarvis.tools.ToolCallParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Testet die Toleranz des ToolCallParsers gegenüber Varianten kleiner lokaler Modelle:
 *  - Tag-Namen-Varianten: <set_title>, <set-title>
 *  - Parameter-Key-Varianten: "param", "params" statt "title"
 *  - verwaiste & abgeschnittene Schließ-Tags im Anzeigetext (z. B. </web:search, </set:title)
 *  - Ignorieren von Tool-Calls innerhalb von Denk-Blöcken (<think>...</think>)
 *  - Korrektes Parsen von verschachteltem JSON in Tool-Parametern
 */
class ToolCallParserToleranceTest {

    @Test
    fun testSetTitleUnderscoreVariantIsNormalized() {
        val text = "Hallo! Wie kann ich dir helfen? <set_title>{\"title\":\"Kandel Wetter\"}</set_title>"
        val calls = ToolCallParser.parseAllToolCalls(text)

        assertEquals(1, calls.size)
        assertEquals("set:title", calls.first().tag)
        assertEquals("Kandel Wetter", calls.first().jsonArgs?.optString("title"))
    }

    @Test
    fun testSetTitleHyphenVariantIsNormalized() {
        val text = "Antworttext <set-title>{\"title\":\"Wettervorhersage\"}</set-title>"
        val calls = ToolCallParser.parseAllToolCalls(text)

        assertEquals(1, calls.size)
        assertEquals("set:title", calls.first().tag)
        assertEquals("Wettervorhersage", calls.first().jsonArgs?.optString("title"))
    }

    @Test
    fun testParamKeyIsAcceptedAsTitle() {
        val text = "Hallo! <set:title>{\"param\":\"Kandel Wetter\"}</set:title>"
        val calls = ToolCallParser.parseAllToolCalls(text)

        assertEquals(1, calls.size)
        assertEquals("set:title", calls.first().tag)
        assertEquals("Kandel Wetter", calls.first().jsonArgs?.optString("title"))
    }

    @Test
    fun testNestedParamsObjectIsAcceptedAsTitle() {
        val text = "Hallo! <set:title>{\"params\":{\"title\":\"Kandel Wetter\"}}</set:title>"
        val calls = ToolCallParser.parseAllToolCalls(text)

        assertEquals(1, calls.size)
        assertEquals("set:title", calls.first().tag)
        assertEquals("Kandel Wetter", calls.first().jsonArgs?.optString("title"))
    }

    @Test
    fun testUnquotedKeyJsonValueIsAccepted() {
        val text = "Hallo! <set:title>{title: 'Kandel Wetter'}</set:title>"
        val calls = ToolCallParser.parseAllToolCalls(text)

        assertEquals(1, calls.size)
        assertEquals("Kandel Wetter", calls.first().jsonArgs?.optString("title"))
    }

    @Test
    fun testOrphanedClosingTagIsRemovedFromDisplayText() {
        // Der Bug aus dem Screenshot: </set:title> sickerte als Klartext durch
        val text = "Hallo! Wie kann ich dir heute helfen?\n</set:title>"
        val cleaned = ToolCallParser.removeToolCalls(text)

        assertFalse(cleaned.contains("set:title"))
        assertFalse(cleaned.contains("</"))
        assertEquals("Hallo! Wie kann ich dir heute helfen?", cleaned)
    }

    @Test
    fun testTruncatedClosingTagWithoutBracketIsRemovedFromDisplayText() {
        // Bug 1: Abgeschnittene Schließ-Tags ohne finales '>' wie </web:search oder </set:title leaken nicht mehr
        val text1 = "Aktuelles Wetter in Berlin ist 15°C.\n</web:search"
        val cleaned1 = ToolCallParser.removeToolCalls(text1)
        assertEquals("Aktuelles Wetter in Berlin ist 15°C.", cleaned1)

        val text2 = "Titel wurde angepasst.\n</set:title"
        val cleaned2 = ToolCallParser.removeToolCalls(text2)
        assertEquals("Titel wurde angepasst.", cleaned2)
    }

    @Test
    fun testToolCallsInsideThinkBlockAreIgnored() {
        // Bug 3: Tool-Calls innerhalb von <think>...</think> werden nicht zur Ausführung gefiltert
        val text = "<think>Ich könnte suchen: <web:search>{\"query\":\"berlin weather\"}</web:search></think>Das Wetter ist schön."
        val calls = ToolCallParser.parseAllToolCalls(text)

        assertTrue(calls.isEmpty())
        val cleaned = ToolCallParser.removeToolCalls(text)
        assertEquals("Das Wetter ist schön.", cleaned)
    }

    @Test
    fun testNestedJsonObjectInToolArgsIsParsedCorrectly() {
        // Bug 4: Verschachteltes JSON mit mehreren geschweiften Klammern bricht nicht am ersten '}'
        val text = "Suche läuft: <web:search>{\"query\":\"Android\",\"options\":{\"lang\":\"de\",\"limit\":5}}</web:search>"
        val calls = ToolCallParser.parseAllToolCalls(text)

        assertEquals(1, calls.size)
        val call = calls.first()
        assertEquals("web:search", call.tag)
        assertNotNull(call.jsonArgs)
        assertEquals("Android", call.jsonArgs?.optString("query"))
        assertNotNull(call.jsonArgs?.optJSONObject("options"))
        assertEquals("de", call.jsonArgs?.optJSONObject("options")?.optString("lang"))
    }

    @Test
    fun testOrphanedOpeningTagVariantsAreRemoved() {
        val text = "<set_title>Antwort</set-title> Rest"
        val cleaned = ToolCallParser.removeToolCalls(text)

        assertFalse(cleaned.contains("set_title"))
        assertFalse(cleaned.contains("set-title"))
        assertTrue(cleaned.contains("Rest"))
    }

    @Test
    fun testPlainContentWithoutJsonStillSetsTitle() {
        val text = "Hier ist die Antwort. <set:title>Kandel Wetter</set:title>"
        val calls = ToolCallParser.parseAllToolCalls(text)

        assertEquals(1, calls.size)
        assertEquals("set:title", calls.first().tag)
        assertNotNull(calls.first().jsonArgs)
        assertEquals("Kandel Wetter", calls.first().jsonArgs?.optString("title"))
    }

    @Test
    fun testSplitThinkingClosedBlock() {
        val text = "<think>Ich überlege mir die Antwort...</think>Hier ist die Antwort."
        val result = ToolCallParser.splitThinking(text)

        assertEquals("Ich überlege mir die Antwort...", result.thinking)
        assertEquals("Hier ist die Antwort.", result.answer)
    }

    @Test
    fun testSplitThinkingStreamingUnclosedBlock() {
        val text = "<think>Ich überlege mir gerade live die Antwort..."
        val result = ToolCallParser.splitThinking(text)

        assertEquals("Ich überlege mir gerade live die Antwort...", result.thinking)
        assertEquals("", result.answer)
    }

    @Test
    fun testSplitThinkingTagVariants() {
        val text1 = "<thought>Gedanke 1</thought>Antwort 1"
        val res1 = ToolCallParser.splitThinking(text1)
        assertEquals("Gedanke 1", res1.thinking)
        assertEquals("Antwort 1", res1.answer)

        val text2 = "<reasoning>Gedanke 2</reasoning>Antwort 2"
        val res2 = ToolCallParser.splitThinking(text2)
        assertEquals("Gedanke 2", res2.thinking)
        assertEquals("Antwort 2", res2.answer)

        val text3 = "<thinking>Laufender Gedanke..."
        val res3 = ToolCallParser.splitThinking(text3)
        assertEquals("Laufender Gedanke...", res3.thinking)
        assertEquals("", res3.answer)
    }

    @Test
    fun testSplitThinkingMultipleBlocks() {
        val text = "<think>Schritt 1</think>Zwischentext<thought>Schritt 2..."
        val result = ToolCallParser.splitThinking(text)

        assertEquals("Schritt 1\n\nSchritt 2...", result.thinking)
        assertEquals("Zwischentext", result.answer)
    }
}
