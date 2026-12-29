package com.example.jarviz

import com.example.jarviz.tools.ToolCallParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Testet die Streaming-Puffer-/Flush-Logik von [ToolCallParser.removeToolCalls]:
 * Tool-Calls können nicht verschachtelt sein — ein zweites Öffnungs-Tag flusht
 * den Puffer davor als normalen Text durch.
 *
 * Hinweis: web:search ist ein HARTEFallback-Tag des Parsers und damit auch ohne
 * geladene Registry testbar; es hat Parameter, verlangt also JSON + Schließ-Tag.
 */
class ToolCallStreamingFlushTest {

    @Test
    fun testNormalCompleteToolCallIsHiddenWhileStreaming() {
        // (1) Normaler, vollständiger Tool-Call: während des Streamings unsichtbar.
        val text = """Hallo <web:search>{"text":"berlin"}</web:search> ende."""
        val visible = ToolCallParser.removeToolCalls(text, isStreaming = true)

        assertTrue(visible.contains("Hallo"))
        assertTrue(visible.contains("ende."))
        assertFalse(visible.contains("web:search"))
    }

    @Test
    fun testSecondOpenTagFlushesBufferBeforeIt() {
        // (2) Ungeschlossenes Öffnungs-Tag + zweites Öffnungs-Tag + Schließ-Tag:
        // Das erste (ungeschlossene) Öffnungs-Tag ist kein Call und wird als Text
        // durchgelassen; das zweite ist ein vollständiger Call und verschwindet.
        val text = """<web:search>foo <web:search>{"text":"a"}</web:search> bar"""
        val visible = ToolCallParser.removeToolCalls(text, isStreaming = true)

        // Genau EIN Öffnungs-Tag bleibt als Rohtext sichtbar (das erste),
        // der vollständige zweite Call ist entfernt, nachfolgender Text da.
        assertEquals(1, visible.split("<web:search>").size - 1)
        assertFalse(visible.contains("</web:search>"))
        assertTrue(visible.contains("bar"))
    }

    @Test
    fun testTagSplitAcrossChunkBoundariesIsBufferedNotFlushed() {
        // (3) Geteiltes Tag über Chunk-Grenzen hinweg: ein Teil-Präfix (<web) am
        // Chunk-Ende darf NICHT fälschlich durchgelassen werden — ab dem Präfix
        // wird gepuffert, erst der vollständige Call löst den Puffer auf.
        val full = """Hallo <web:search>{"text":"a"}</web:search> ende"""

        assertEquals("Hallo", ToolCallParser.removeToolCalls("Hallo <web", isStreaming = true))
        assertEquals("Hallo", ToolCallParser.removeToolCalls("""Hallo <web:search>{"text":""", isStreaming = true))

        val done = ToolCallParser.removeToolCalls(full, isStreaming = true)
        assertFalse(done.contains("web:search"))
        assertTrue(done.contains("ende"))
    }

    @Test
    fun testUnclosedTagUntilStreamEndIsShownAsPlainText() {
        // (4) Ungeschlossenes Tag bis Stream-Ende: während des Streamings verborgen,
        // am Ende (isStreaming = false) als normaler Fließtext ausgegeben — kein Call.
        val text = """Hallo <web:search>{"text":"a""""

        assertEquals("Hallo", ToolCallParser.removeToolCalls(text, isStreaming = true).trim())

        val final = ToolCallParser.removeToolCalls(text, isStreaming = false)
        assertTrue(final.contains("<web:search>"))
        assertTrue(ToolCallParser.parseAllToolCalls(text).none { it.tag == "web:search" })
    }
}