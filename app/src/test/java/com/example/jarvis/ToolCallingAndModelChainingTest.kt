package com.example.jarvis

import com.example.jarvis.engine.ChainChatEngine
import com.example.jarvis.tools.SetTitleTool
import com.example.jarvis.tools.Tool
import com.example.jarvis.tools.ToolCallParser
import com.example.jarvis.tools.ToolContext
import com.example.jarvis.tools.ToolPromptBuilder
import com.example.jarvis.tools.ToolRegistry
import com.example.jarvis.tools.WebSearchTool
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolCallingAndModelChainingTest {

    @Test
    fun testToolRegistryAndDefaultTools() {
        val setTitleTool = ToolRegistry.getTool("set:title")
        assertNotNull(setTitleTool)
        assertTrue(setTitleTool is SetTitleTool)
    }

    @Test
    fun testDynamicCustomToolRegistration() {
        runBlocking {
            class CustomTestTool : Tool {
                override val tag: String = "custom:calculator"
                override val description: String = "Berechnet mathematische Ausdrücke."
                override val parameters: Map<String, Any> = mapOf("expr" to "string")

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
        val instructions = ToolPromptBuilder.buildInstructions(includeTitleInstruction = true)
        assertTrue(instructions.contains("<web:search>"))
        assertTrue(instructions.contains("<set:title>"))
        assertTrue(instructions.lowercase().contains("titelgenerierung"))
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

    @Test
    fun testSetTitleParsingAndCleaning() {
        val userPromptSnippet = "Wie kann ich Ihnen helfen? <set:title>{\"title\":\"Heute: Wettervoraussage für Morgen\"}</set-title>"
        val calls = ToolCallParser.parseAllToolCalls(userPromptSnippet)

        assertEquals(1, calls.size)
        val call = calls.first()
        assertEquals("set:title", call.tag)
        assertEquals("{\"title\":\"Heute: Wettervoraussage für Morgen\"}", call.jsonContent)

        val cleaned = ToolCallParser.removeToolCalls(userPromptSnippet)
        assertEquals("Wie kann ich Ihnen helfen?", cleaned)
    }

    @Test
    fun testMalformedJsonTitleParsingFallback() {
        val malformedSnippet = "Wettersuche <set:title>{\"title\":\"Kandel Wetter\"</title>}</set:title>"
        val calls = ToolCallParser.parseAllToolCalls(malformedSnippet)

        assertEquals(1, calls.size)
        val call = calls.first()
        assertEquals("set:title", call.tag)
        assertNotNull(call.jsonArgs)
    }

    @Test
    fun testStateTagTitleUpdate() {
        runBlocking {
            var updatedTitle: String? = null
            val context = ToolContext(onTitleUpdated = { newTitle ->
                updatedTitle = newTitle
            })

            val customSetTitle = object : Tool {
                override val tag: String = "set:title"
                override val description: String = "Setzt Titel"
                override val parameters: Map<String, Any> = emptyMap()

                override suspend fun execute(args: JSONObject, context: ToolContext): String {
                    context.onTitleUpdated?.invoke("Kotlin Android Dev")
                    return "OK"
                }
            }

            customSetTitle.execute(JSONObject(), context)
            assertEquals("Kotlin Android Dev", updatedTitle)
        }
    }

    @Test
    fun testChainChatEngineFallbackExecution() {
        runBlocking {
            val simulationModel1 = ModelInfo.Simulation(id = "sim_1", name = "Sim Primary")
            val simulationModel2 = ModelInfo.Simulation(id = "sim_2", name = "Sim Fallback")

            val testChainEngine = ChainChatEngine(
                modelPaths = listOf("sim_1", "sim_2"),
                modelInfoProvider = { path ->
                    when (path) {
                        "sim_1" -> simulationModel1
                        "sim_2" -> simulationModel2
                        else -> null
                    }
                }
            )

            val messages = listOf(ChatMessage(text = "Hallo AI", isUser = true))
            val response = testChainEngine.generateResponse(messages)
            assertTrue(response.isNotBlank())
        }
    }
}
