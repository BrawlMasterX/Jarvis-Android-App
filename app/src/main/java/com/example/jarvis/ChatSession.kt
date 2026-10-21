package com.example.jarvis

import java.util.UUID

data class ChatSession(
    val id: String = UUID.randomUUID().toString(),
    var title: String,
    val messages: MutableList<ChatMessage> = mutableListOf(),
    var lastUpdated: Long = System.currentTimeMillis(),
    var isPinned: Boolean = false,
    var folder: String? = null
)
