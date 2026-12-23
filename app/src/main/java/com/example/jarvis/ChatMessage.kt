package com.example.jarvis

import com.example.jarvis.domain.toolcall.ToolCallRecord
import java.util.UUID

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isUser: Boolean,
    val senderName: String = "KI",
    /**
     * Strukturierte Tool-Calls, die diese AI-Message ausgelöst hat.
     * Leer bei User-Messages und bei AI-Antworten ohne Tool-Nutzung.
     */
    val toolCalls: List<ToolCallRecord> = emptyList(),
    /**
     * Text nach ausgeführten Tool-Calls (z.B. die finale Antwort nach Websuche).
     */
    val postToolText: String? = null,
    /**
     * Ausgeklapperter Denkprozess (Reasoning) der KI, extrahiert aus den
     * Denk-Blöcken der Antwort. Null/leer, wenn das Modell nicht gedankt hat
     * oder Denken für das Modell deaktiviert ist.
     */
    val thinkingText: String? = null,
    /**
     * State-Tags, die das Modell in GENAU dieser Nachricht gewechselt hat
     * (z.B. "think:active"). Dient nur der Anzeige als kleines Feld im Verlauf —
     * der State gilt pro Nachricht und wird bei jeder neuen Nutzernachricht
     * auf "normal:mode" zurückgesetzt.
     */
    val stateChanges: List<String> = emptyList()
)