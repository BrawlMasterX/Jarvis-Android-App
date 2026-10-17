package com.example.jarvis

data class ChatMessage(
    var text: String,
    val isUser: Boolean,
    val senderName: String = "KI"
)
