package com.example.jarviz

import com.example.jarviz.tools.Tool
import com.example.jarviz.tools.ToolCallParser
import com.example.jarviz.tools.ToolContext
import com.example.jarviz.tools.ToolPromptBuilder
import com.example.jarviz.tools.ToolRegistry
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolCallingAndModelChainingTest {

    @Test
    fun testToolRegistryAndDefaultTools() {
        val webSearchTool = ToolRegistry.getTool("web:search")
        assertNotNull(webSearchTool)
        val openUrlTool = ToolRegistry.getTool("open:url")
        assertNotNull(openUrlTool)
    }

    @Test
    fun testDynamicCustomToolRegistration() {
        runBlocking {
            class CustomTestTool : Tool {
                override val tag: String = "custom:calculator"
                override val description: String = "Berechnet mathematische Ausdrücke."
                override val parameters: Map<String, Any> = mapOf("expr" to "string")
                override val securityLevel: com.example.jarviz.tools.ToolSecurityLevel = com.example.jarviz.tools.ToolSecurityLevel.HARMLESS

                override suspend fun execute(args: JSONObject, context: ToolContext): String {
                    return "Ergebnis: 42"
                }
            }

            val customTool = CustomTestTool()
            ToolRegistry.registerTool(customTool)

            val retrieved = ToolRegistry.getTool("custom:calculator")
            assertNotNull(retrieved)
            assertEquals("custom:calculator", retrieved?.tag)

            val result = retrieved?.execute(JSONObject(), ToolContext())
            assertEquals("Ergebnis: 42", result)
        }
    }

    @Test
    fun testToolPromptBuilder() {
        val instructions = ToolPromptBuilder.buildInstructions()
        assertTrue(instructions.contains("<web:search>"))
        assertTrue(instructions.contains("<open:url>"))
    }

    @Test
    fun testOpenUrlToolParsing() {
        val rawText = "Ich öffne die URL. <open:url>{\"url\": \"https://example.com\"}</open:url> Bitte warten."
        val calls = ToolCallParser.parseAllToolCalls(rawText)

        assertEquals(1, calls.size)
        val call = calls.first()
        assertEquals("open:url", call.tag)
        assertEquals("https://example.com", call.jsonArgs?.optString("text"))

        val cleaned = ToolCallParser.removeToolCalls(rawText)
        assertEquals("Ich öffne die URL.  Bitte warten.", cleaned)
    }

    @Test
    fun testOpenUrlToolRawStringParsing() {
        val rawText = "Ich lese den Link: <open:url>https://example.com</open:url> Mmoment."
        val calls = ToolCallParser.parseAllToolCalls(rawText)

        assertEquals(1, calls.size)
        val call = calls.first()
        assertEquals("open:url", call.tag)
        assertEquals("https://example.com", call.jsonArgs?.optString("text"))

        val cleaned = ToolCallParser.removeToolCalls(rawText)
        assertEquals("Ich lese den Link:  Mmoment.", cleaned)
    }

    @Test
    fun testToolCallParser() {
        val rawText = "Ich suche im Netz. <web:search>{\"query\": \"Android Studio\"}</web:search> Bitte warten."
        val calls = ToolCallParser.parseAllToolCalls(rawText)

        assertEquals(1, calls.size)
        val call = calls.first()
        assertEquals("web:search", call.tag)
        assertEquals("{\"query\": \"Android Studio\"}", call.jsonContent)

        val cleaned = ToolCallParser.removeToolCalls(rawText)
        assertEquals("Ich suche im Netz.  Bitte warten.", cleaned)
    }
}
