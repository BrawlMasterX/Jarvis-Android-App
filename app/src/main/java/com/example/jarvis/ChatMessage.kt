package com.example.jarvis

import com.example.jarvis.domain.toolcall.ToolCallRecord
import com.example.jarvis.model.Attachment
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
    val stateChanges: List<String> = emptyList(),
    /**
     * Anhänge (Fotos/Dateien), die der Nutzer an diese Nachricht gehängt hat.
     * Die Bytes liegen im internen Storage (filesDir/attachments/<sessionId>/),
     * hier nur Metadaten + ggf. Text-Extrakt.
     */
    val attachments: List<Attachment> = emptyList(),
    /**
     * NUR zur Laufzeit: aufgelöste Base64-Bilder der [attachments], die von
     * SendMessageUseCase ausschließlich für den Engine-Context gesetzt werden.
     * Wird nie serialisiert und nie in der UI angezeigt.
     */
    val runtimeImages: List<String> = emptyList(),
    /**
     * Generierungsgeschwindigkeit in Tokens pro Sekunde (tok/s), aggregiert über alle Iterationen.
     */
    val tokensPerSecond: Float? = null,
    /**
     * Erstellungszeitpunkt der Nachricht (Epoch-Millisekunden). Wird in der
     * Aktionsleiste als Zeitstempel angezeigt (z. B. "23. Dez., 14:53").
     * 0 = unbekannt (z.B. bei Altdaten) — dann wird nichts angezeigt.
     */
    val timestamp: Long = System.currentTimeMillis()
)