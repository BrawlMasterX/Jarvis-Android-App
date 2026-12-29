package com.example.jarviz

import com.example.jarviz.tools.Tool
import com.example.jarviz.tools.ToolCallParser
import com.example.jarviz.tools.ToolContext
import com.example.jarviz.tools.ToolRegistry
import com.example.jarviz.tools.ToolSecurityLevel
import org.json.JSONObject
import org.junit.Assert.assertEquals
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
    fun testParametricToolsWithoutClosingTagAreNotParsed() {
        // Tools mit Parametern (wie web:search) ohne Schließ-Tag dürfen niemals geparst werden (verhindert Fehl-Trigger bei Doku)
        val text = "Hier ist <web:search> ohne Schließ-Tag."
        val calls = ToolCallParser.parseAllToolCalls(text)
        assertTrue(calls.isEmpty())
    }

    @Test
    fun testTaskerToolWithoutClosingTagIsNotParsed() {
        val text = "Starte Aktion <tasker:test> Fertig."
        val calls = ToolCallParser.parseAllToolCalls(text)
        assertTrue("Tasker-Tool ohne Schließ-Tag darf nicht geparst werden", calls.isEmpty())
    }
}