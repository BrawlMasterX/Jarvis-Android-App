package com.example.jarviz

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.UUID

/**
 * Eine Chat-Session.
 */
class ChatSession(
    val id: String = UUID.randomUUID().toString(),
    initialTitle: String,
    val messages: MutableList<ChatMessage> = mutableListOf(),
    var lastUpdated: Long = System.currentTimeMillis(),
    var folder: String? = null,
    var isInitialSimulationTitle: Boolean = false
) {
    var title: String by mutableStateOf(initialTitle)
}
