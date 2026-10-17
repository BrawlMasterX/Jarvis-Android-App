package com.example.jarvis.engine

import kotlinx.coroutines.flow.Flow

interface ChatEngine {
    suspend fun generateResponse(prompt: String): String
    fun generateResponseStream(prompt: String): Flow<String>
}
