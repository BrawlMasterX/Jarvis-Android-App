package com.example.jarviz.engine

import com.example.jarviz.ChatMessage
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Prüft die Bild-Payload-Strategie der [OllamaChatEngine]:
 *  - Ollama nativ (/api/chat): Base64-Bilder im "images"-Feld der Message.
 *  - OpenAI-kompatibel (/v1/chat/completions): content wird zu einem Array
 *    aus text- und image_url-Parts.
 */
class OllamaPayloadImagesTest {

    private fun userMessageWithImages(): ChatMessage = ChatMessage(
        text = "Was ist auf dem Bild?",
        isUser = true,
        senderName = "Du",
        runtimeImages = listOf("QUJDREVG")
    )

    @Test
    fun `native ollama chat payload puts base64 images on the message`() {
        val engine = OllamaChatEngine("http://127.0.0.1:11434")
        val payload = engine.buildJsonPayload(
            messages = listOf(userMessageWithImages()),
            stream = false,
            effectiveModel = "llava",
            isGenerateEndpoint = false,
            endpointUrl = "http://127.0.0.1:11434/api/chat"
        )
        val messages = payload.getJSONArray("messages")
        val msgObj = messages.getJSONObject(0)
        assertEquals("user", msgObj.getString("role"))
        assertEquals("Was ist auf dem Bild?", msgObj.getString("content"))
        val images = msgObj.getJSONArray("images")
        assertEquals(1, images.length())
        assertEquals("QUJDREVG", images.getString(0))
    }

    @Test
    fun `openai endpoint uses image_url content parts`() {
        val engine = OllamaChatEngine("http://127.0.0.1:8080")
        val payload = engine.buildJsonPayload(
            messages = listOf(userMessageWithImages()),
            stream = false,
            effectiveModel = "llava",
            isGenerateEndpoint = false,
            endpointUrl = "http://127.0.0.1:8080/v1/chat/completions"
        )
        val messages = payload.getJSONArray("messages")
        val content = messages.getJSONObject(0).getJSONArray("content")
        assertEquals(2, content.length())
        assertEquals("text", content.getJSONObject(0).getString("type"))
        assertEquals("Was ist auf dem Bild?", content.getJSONObject(0).getString("text"))
        assertEquals("image_url", content.getJSONObject(1).getString("type"))
        val url = content.getJSONObject(1).getJSONObject("image_url").getString("url")
        assertEquals("data:image/jpeg;base64,QUJDREVG", url)
    }

    @Test
    fun `messages without images keep plain string content`() {
        val engine = OllamaChatEngine("http://127.0.0.1:11434")
        val payload = engine.buildJsonPayload(
            messages = listOf(ChatMessage(text = "Hallo", isUser = true, senderName = "Du")),
            stream = false,
            effectiveModel = "llama3",
            isGenerateEndpoint = false,
            endpointUrl = "http://127.0.0.1:11434/api/chat"
        )
        val msgObj = payload.getJSONArray("messages").getJSONObject(0)
        assertEquals("Hallo", msgObj.getString("content"))
        org.junit.Assert.assertFalse(msgObj.has("images"))
    }
}