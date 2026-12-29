package com.example.jarviz

import com.example.jarviz.tools.Tool
import com.example.jarviz.tools.ToolCallParser
import com.example.jarviz.tools.ToolContext
import com.example.jarviz.tools.ToolRegistry
import com.example.jarviz.tools.ToolSecurityLevel
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Testet die Toleranz und Striktheit des ToolCallParsers.
 * Alle Tools benötigen IMMER ein Öffnungs- und Schließ-Tag.
 */
class ToolCallParserToleranceTest {

    @Before
    fun setUp() {
        ToolRegistry.registerTool(object : Tool {
            override val tag = "tasker:test"
            override val description = "Test Tasker Tool"
            override val parameters = emptyMap<String, Any>()
            override val securityLevel = ToolSecurityLevel.HARMLESS
            override suspend fun execute(args: JSONObject, context: ToolContext) = "OK"
        })
    }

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
    fun testTaskerToolWithClosingTagIsParsed() {
        val text = "Starte Aktion <tasker:test></tasker:test> Fertig."
        val calls = ToolCallParser.parseAllToolCalls(text)

        assertEquals(1, calls.size)
        assertEquals("tasker:test", calls.first().tag)

        val cleaned = ToolCallParser.removeToolCalls(text, isStreaming = false)
        assertEquals("Starte Aktion  Fertig.", cleaned)
    }

    @Test
    fun testTaskerToolWithoutClosingTagIsNotParsed() {
        val text = "Starte Aktion <tasker:test> Fertig."
        val calls = ToolCallParser.parseAllToolCalls(text)

        assertTrue("Unvollständiger Tasker-Call ohne Schließ-Tag darf NICHT geparst werden", calls.isEmpty())
    }

    @Test
    fun testTaskerToolIsBufferedWhileStreamingUntilClosed() {
        val streamingUnclosed = "Starte Aktion <tasker:test> Noch nicht fertig"
        val visibleUnclosed = ToolCallParser.removeToolCalls(streamingUnclosed, isStreaming = true)

        assertEquals("Starte Aktion", visibleUnclosed)
        assertFalse(visibleUnclosed.contains("<tasker:test>"))

        val streamingClosed = "Starte Aktion <tasker:test></tasker:test> Fertig."
        val visibleClosed = ToolCallParser.removeToolCalls(streamingClosed, isStreaming = true)

        assertEquals("Starte Aktion  Fertig.", visibleClosed)
    }
}