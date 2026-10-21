package com.example.jarvis

import java.util.UUID

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isUser: Boolean,
    val senderName: String = "KI",
    val thought: String? = null
)

