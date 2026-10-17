package com.example.jarvis.engine

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class SimulatedChatEngine : ChatEngine {
    override suspend fun generateResponse(prompt: String): String {
        delay(1000)
        return "AI Response to: \"$prompt\" (Simuliert)"
    }

    override fun generateResponseStream(prompt: String): Flow<String> = flow {
        val fullResponse = "AI Response to: \"$prompt\" (Simuliert)"
        for (word in fullResponse.split(" ")) {
            delay(100)
            emit("$word ")
        }
    }
}
