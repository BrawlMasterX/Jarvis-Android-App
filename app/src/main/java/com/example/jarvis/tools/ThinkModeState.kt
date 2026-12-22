package com.example.jarvis.tools

import android.util.Log

/**
 * Android-Pendant zum STATE_REGISTRY im PC-Gateway (chat.py):
 * Inline-State-Tags, die das Modell wie Tools DIREKT in seinen Antworttext schreibt,
 * um seinen Denk-Modus live umzuschalten (z. B. <think:active></think:active>).
 *
 * - [modelSupportsThinking]: Capability des aktuell gewählten Modells (aus den
 *   Modell-Einstellungen). Ist sie false, wird IMMER /no_think bzw. think=false
 *   gesendet und kein State-Tag wirkt.
 * - [thinkModeActive]: Der aktuell aktive State. Bleibt aktiv, bis ein anderer
 *   State-Tag ihn ändert (siehe Python-Gateway).
 */
object ThinkModeState {
    private const val TAG = "ThinkModeState"

    /** Spezifikation eines State-Tags (wie StateSpec im Python-Gateway). */
    data class StateSpec(
        val tag: String,
        val description: String,
        val activatesThinking: Boolean
    )

    /** Registry der State-Tags — analog STATE_REGISTRY in chat.py. */
    private val stateRegistry: LinkedHashMap<String, StateSpec> = linkedMapOf(
        "think:active" to StateSpec(
            tag = "think:active",
            description = "Aktiviert den Denkmodus (Thinking ON). NUR für komplexe Aufgaben " +
                "(Mathe, Logik, Code, mehrstufige Planung). NICHT bei Smalltalk, Meinungsfragen " +
                "oder einfachen Fragen.",
            activatesThinking = true
        ),
        "normal:mode" to StateSpec(
            tag = "normal:mode",
            description = "Deaktiviert den Denkmodus und kehrt in den Normal-Modus zurück.",
            activatesThinking = false
        )
    )

    /** Ob das aktuell gewählte Modell Thinking unterstützt (Modell-Einstellung). */
    @Volatile
    var modelSupportsThinking: Boolean = false
        private set

    /** Ob der Denk-Modus laut aktuellem State gerade aktiv ist. */
    @Volatile
    var thinkModeActive: Boolean = false
        private set

    /**
     * Setzt die Thinking-Capability des gerade gewählten Modells.
     * Wird das Modell gewechselt, gilt für das neue Modell von vornherein
     * "Denken aus" — es sei denn, es unterstützt Thinking und der Model
     * schreibt selbst <think:active>.
     */
    fun setModelSupportsThinking(supports: Boolean) {
        if (modelSupportsThinking != supports) {
            Log.d(TAG, "Thinking-Capability des Modellschanged: $supports")
        }
        modelSupportsThinking = supports
        if (!supports) {
            thinkModeActive = false
        }
    }

    /** Alle registrierten State-Tag-Namen (für Prompt-Anleitung und Tag-Bereinigung). */
    fun stateTags(): Set<String> = stateRegistry.keys.toSet()

    /** Normalisiert Namens-Varianten (think_active, think-active) auf den registrierten Tag. */
    fun normalizeTag(tag: String): String {
        if (tag.isEmpty()) return tag
        val collapsed = tag.replace('_', ':').replace('-', ':')
        return if (stateRegistry.containsKey(collapsed)) collapsed else tag
    }

    /**
     * Wendet einen im Antworttext erkannten State-Tag an.
     * Wirkt nur, wenn das gewählte Modell Thinking unterstützt.
     * @return true, wenn sich der State dadurch geändert hat.
     */
    fun handleStateTag(rawTag: String): Boolean {
        if (!modelSupportsThinking) return false
        val spec = stateRegistry[normalizeTag(rawTag)] ?: return false
        val newValue = spec.activatesThinking
        if (thinkModeActive == newValue) return false
        thinkModeActive = newValue
        Log.d(TAG, "State-Tag <${spec.tag}> erkannt -> Denkmodus ${if (newValue) "AKTIV" else "INAKTIV"}")
        return true
    }

    /** Wendet mehrere erkannte State-Tags an; liefert true bei mindestens einer State-Änderung. */
    fun applyDetectedTags(tags: Collection<String>): Boolean {
        var changed = false
        for (tag in tags) {
            if (handleStateTag(tag)) changed = true
        }
        return changed
    }

    /**
     * Baut den State-Tag-Abschnitt für den System-Prompt
     * (Pendant zu build_instructions() im Python-Gateway).
     * Leer, wenn das aktuelle Modell kein Thinking unterstützt.
     */
    fun buildStateInstructions(): String {
        if (!modelSupportsThinking) return ""

        val sb = StringBuilder()
        sb.append("\n\n---\n")
        sb.append("LIVE-STEUERUNG (STATE-TAGS):\n")
        sb.append("Du kannst deinen Denk-Modus mit Inline-State-Tags steuern. Setze einen State-Tag ")
        sb.append("ganz am ANFANG deiner Antwort, bevor du Text schreibst:\n")
        for (spec in stateRegistry.values) {
            sb.append("- <${spec.tag}></${spec.tag}> — ${spec.description}\n")
        }
        sb.append(
            "\nWichtige Regeln für State-Tags:\n" +
            "1. Verwende State-Tags exakt nach dem Schema <tag_name></tag_name> (immer öffnen UND schließen).\n" +
            "2. State-Tags sind interne Steuerbefehle und dürfen nicht erklärt oder angekündigt werden.\n" +
            "3. Setze einen State-Tag nur ganz am ANFANG deiner Antwort, bevor du Text schreibst.\n" +
            "4. Aktiviere den Denkmodus NUR bei komplexen Aufgaben (Mathe, Logik, Code, mehrstufige Planung), " +
            "nicht bei Smalltalk oder einfachen Fragen.\n" +
            "5. Der gewählte State bleibt aktiv, bis ein anderer State ihn verändert. " +
            "Der aktuell aktive State steht am Ende des System-Prompts - wiederhole ihn nie.\n"
        )
        sb.append("[AKTIVER STATE] Denkmodus: ${if (thinkModeActive) "AKTIV" else "INAKTIV"}\n")
        return sb.toString()
    }
}