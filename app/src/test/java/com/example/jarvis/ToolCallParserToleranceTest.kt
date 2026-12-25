package com.example.jarvis

import com.example.jarvis.tools.ToolCallParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Testet die Toleranz des ToolCallParsers gegenueber Varianten kleiner lokaler Modelle.
 */
class ToolCallParserToleranceTest {

    @Test
    fun testToolCallsInsideThinkBlockAreIgnored() {
        val text = "Ich denke nach. <web:search>{\"query\":\"berlin weather\"}</web:search> Ende."
        val calls = ToolCallParser.parseAllToolCalls(text)

        assertEquals(1, calls.size)
        val call = calls.first()
        assertEquals("web:search", call.tag)
        assertNotNull(call.jsonArgs)
        assertEquals("berlin weather", call.jsonArgs?.optString("text"))

        val cleaned = ToolCallParser.removeToolCalls(text)
        assertEquals("Ich denke nach.  Ende.", cleaned)
    }

    @Test
    fun testOrphanedClosingTagIsRemovedFromDisplayText() {
        val text = "Hallo! Wie geht es dir?\n</web:search"
        val cleaned = ToolCallParser.removeToolCalls(text)
        assertFalse(cleaned.contains("web:search"))
        assertFalse(cleaned.contains("</"))
        assertEquals("Hallo! Wie geht es dir?", cleaned)
    }
}
