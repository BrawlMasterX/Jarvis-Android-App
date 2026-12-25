package com.example.jarvis

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.UUID

/**
 * Eine Chat-Session.
 *
 * [title] ist snapshot-gestützt (mutableStateOf): Jede Composable-Stelle, die
 * den Titel liest (Drawer-History links, TopBar), recomposet SOFORT bei
 * Änderungen — unabhängig davon, ob der StateFlow der Session-Liste ein neues
 * Event emittiert (StateFlow dedupliziert sonst identische Listen-Referenzen,
 * wodurch umbenannte Sessions in der History "eingefroren" wirkten).
 */
class ChatSession(
    val id: String = UUID.randomUUID().toString(),
    initialTitle: String,
    val messages: MutableList<ChatMessage> = mutableListOf(),
    var lastUpdated: Long = System.currentTimeMillis(),
    var isPinned: Boolean = false,
    var folder: String? = null,
    var isInitialSimulationTitle: Boolean = false
) {
    var title: String by mutableStateOf(initialTitle)
}