package com.example.jarvis

import com.example.jarvis.engine.OllamaChatEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OllamaChatEngineTest {

    @Test
    fun testOllamaChatEngineInitialization() {
        val engine = OllamaChatEngine(
            rawUrl = "http://192.168.178.100:11434",
            modelName = "qwen4:35b-a3b"
        )
        assertNotNull(engine)
    }

    @Test
    fun testOllamaChatEngineWithTrailingSlashesAndSubpaths() {
        val engine1 = OllamaChatEngine(rawUrl = "http://192.168.178.100:11434/api/chat/")
        val engine2 = OllamaChatEngine(rawUrl = "192.168.178.100:11434/v1")
        assertNotNull(engine1)
        assertNotNull(engine2)
    }

    @Test
    fun testUnreachableServerFailsFastWithDescriptiveError() = runBlocking {
        // Verbindungsversuch an einen ungültigen Port
        val engine = OllamaChatEngine(rawUrl = "http://127.0.0.1:59999")
        val startTime = System.currentTimeMillis()
        val result = engine.testConnection()
        val duration = System.currentTimeMillis() - startTime

        assertTrue("Ergebnis muss ein Fehler sein", result.isFailure)
        val errorMessage = result.exceptionOrNull()?.message ?: ""
        assertTrue("Fehlermeldung sollte Details über den Verbindungsfehler enthalten, war aber: $errorMessage",
            errorMessage.contains("Verbindung verweigert") ||
                    errorMessage.contains("Zeitüberschreitung") ||
                    errorMessage.contains("Verbindungsfehler")
        )
        // Sollte schnell fehlschlagen und nicht 30 Sekunden lang hängen
        assertTrue("Verbindungstest dauerte $duration ms (sollte unter 6000ms sein)", duration < 6000)
    }
}
