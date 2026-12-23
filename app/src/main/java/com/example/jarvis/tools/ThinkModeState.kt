package com.example.jarvis.tools

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Android-Pendant zum STATE_REGISTRY im PC-Gateway (chat.py):
 * Inline-State-Tags, die das Modell wie Tools DIREKT in seinen Antworttext schreibt,
 * um seinen Denk-Modus live umzuschalten (z. B. <think:active></think:active>).
 *
 * - [modelSupportsThinking]: Capability des aktuell gewählten Modells (aus den
 *   Modell-Einstellungen). Ist sie false, wird IMMER /no_think bzw. think=false
 *   gesendet und kein State-Tag wirkt.
 * - [thinkModeActive]: Der aktuell aktive State. Gilt NUR pro Nachricht: bei
 *   jeder neuen Nutzernachricht setzt [resetForNewUserMessage] den State auf
 *   "normal:mode" zurück — das Modell muss den Denkmodus dann pro Nachricht
 *   neu einschalten.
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

    /**
     * Observierbarer Live-State für die UI. So kann ein State-Wechsel animiert
     * werden, sobald das Modell den Tag tatsächlich geschrieben hat.
     */
    private val _state = MutableStateFlow(ThinkModeStateValue("normal:mode", false))
    val state: StateFlow<ThinkModeStateValue> = _state.asStateFlow()

    /** Der aktuell aktive Denk-State als Key (für Parser und UI). */
    @Volatile
    var activeTag: String = "normal:mode"
        private set

    /** Ob der Denk-Modus laut aktuellem State gerade aktiv ist. */
    @Volatile
    var thinkModeActive: Boolean = false
        private set

    data class ThinkModeStateValue(
        val activeTag: String,
        val isActive: Boolean
    )

    /**
     * Setzt die Thinking-Capability des gerade gewählten Modells.
     * Wird das Modell gewechselt, gilt für das neue Modell von vornherein
     * "Denken aus" — es sei denn, es unterstützt Thinking und der Model
     * schreibt selbst <think:active>.
     */
    fun setModelSupportsThinking(supports: Boolean) {
        if (modelSupportsThinking != supports) {
            Log.d(TAG, "Thinking-Capability des Modells geändert: $supports")
        }
        modelSupportsThinking = supports
        if (!supports) {
            setActiveTag("normal:mode", force = true)
        }
    }

    /** Alle registrierten State-Tag-Namen (für Prompt-Anleitung und Tag-Bereinigung). */
    fun stateTags(): Set<String> = stateRegistry.keys.toSet()

    /** Spezifikation eines registrierten State-Tags (für UI-Labels), null falls unbekannt. */
    fun specFor(tag: String): StateSpec? = stateRegistry[normalizeTag(tag)]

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
        val previousTag = activeTag
        val previousValue = thinkModeActive
        setActiveTag(spec.tag, force = false)
        val changed = previousTag != activeTag || previousValue != thinkModeActive
        if (changed) {
            Log.d(TAG, "State-Tag <${spec.tag}> erkannt -> Denkmodus ${if (thinkModeActive) "AKTIV" else "INAKTIV"}")
        }
        return changed
    }

    /**
     * Setzt den State auf Normalmodus zurück. Wird bei JEDER neuen Nutzernachricht
     * aufgerufen (siehe SendMessageUseCase): State-Wechsel gelten damit nur pro
     * Nachricht. Sobald der Nutzer wieder selbst schreibt, ist der Zustand wieder
     * "normal" (kein Denken) — das Modell schaltet den Denkmodus pro Nachricht neu.
     */
    fun resetForNewUserMessage() {
        val wasActive = thinkModeActive || activeTag != "normal:mode"
        setActiveTag("normal:mode", force = true)
        if (wasActive) {
            Log.i(TAG, "Neue Nutzernachricht -> State-Reset auf <normal:mode> (Denkmodus INAKTIV)")
        }
    }

    private fun setActiveTag(tag: String, force: Boolean) {
        val spec = stateRegistry[tag] ?: return
        val previousTag = activeTag
        val previousValue = thinkModeActive
        if (!force && previousTag == tag && previousValue == spec.activatesThinking) {
            return
        }

        activeTag = tag
        thinkModeActive = spec.activatesThinking
        _state.value = ThinkModeStateValue(tag, spec.activatesThinking)

        Log.i(
            TAG,
            "State-Wechsel: <$previousTag> -> <$tag> | " +
                "Denkmodus ${if (previousValue) "AKTIV" else "INAKTIV"} -> " +
                "${if (spec.activatesThinking) "AKTIV" else "INAKTIV"}"
        )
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
            "5. Der State gilt NUR für DIESE eine Nachricht: bei der nächsten Nutzernachricht beginnt " +
            "das Modell wieder im Normalmodus. Der aktuell aktive State steht am Ende des System-Prompts.\n" +
            "6. WICHTIG: Steht am Ende '[AKTIVER STATE] Denkmodus: AKTIV', dann ist der Denkmodus bereits " +
            "eingeschaltet — schreibe in dem Fall KEINEN <think:active>-Tag. Wechsle nur, wenn der " +
            "angezeigte State nicht dem entspricht, was die Aufgabe braucht.\n"
        )
        sb.append("[AKTIVER STATE] Denkmodus: ${if (thinkModeActive) "AKTIV" else "INAKTIV"}\n")
        return sb.toString()
    }
}