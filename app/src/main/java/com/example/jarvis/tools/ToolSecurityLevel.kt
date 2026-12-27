package com.example.jarvis.tools

import android.content.Context
import com.example.jarvis.AppSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Sicherheitsstufen für Tool-Ausführungen.
 *
 * Jedes [Tool] deklariert seine [Tool.securityLevel]:
 *  - Stufe 0 (HARMLESS) darf die KI IMMER ohne Rückfrage nutzen.
 *  - Stufe 1/2 werden über die Einstellungen ([ToolApprovalMode]) gesteuert:
 *    entweder [ToolApprovalMode.ALWAYS_ALLOW] oder [ToolApprovalMode.ASK] —
 *    im ASK-Modus bekommt der Nutzer bei jedem Versuch eine Freigabe-Dialog
 *    ([ToolSecurityManager.requestApproval]).
 */
enum class ToolSecurityLevel(val level: Int, val label: String) {
    /** 0 — Ungefährlich: keine Netzwerk- oder Dateizugriffe (Zeit, Mathe, Umrechnung). */
    HARMLESS(0, "Ungefährlich"),

    /** 1 — Gefährlich: Netzwerkzugriff oder Lesen privater Daten (Websuche, Bilder, URLs, Anhänge). */
    DANGEROUS(1, "Gefährlich"),

    /** 2 — Sehr gefährlich: noch stärkere Zugriffe (derzeit kein Tool; Reserviert für zukünftige Tools). */
    CRITICAL(2, "Sehr gefährlich");

    companion object {
        /** Toleranter Reverse-Mapping (z. B. für persistierte Einstellungen). */
        fun fromLevel(level: Int): ToolSecurityLevel = entries.firstOrNull { it.level == level } ?: HARMLESS
    }
}

/**
 * Wie die KI Werkzeuge einer Sicherheitsstufe nutzen darf (pro Stufe einstellbar
 * im Settings-Screen "Tools").
 */
enum class ToolApprovalMode(val label: String, val description: String) {
    /** KI darf nur nach Rückfrage (Dialog: Erlauben / Ablehnen / Immer erlauben). */
    ASK("Beim Nachfragen", "Die KI bekommt eine Freigabe-Dialog, sobald sie dieses Werkzeug nutzen will."),
    /** KI darf die Stufe ohne Rückfrage nutzen. */
    ALWAYS_ALLOW("Immer erlauben", "Die KI nutzt Werkzeuge dieser Stufe ohne Rückfrage.")
}

/** Antwort des Nutzers auf den Freigabe-Dialog. */
enum class ToolApprovalDecision {
    /** Genau diesen einen Aufruf erlauben. */
    ALLOW_ONCE,
    /** Ablehnen — das Werkzeug läuft nicht. */
    DENY,
    /** Erlauben und diese Stufe dauerhaft auf [ToolApprovalMode.ALWAYS_ALLOW] setzen. */
    ALWAYS_ALLOW
}

/**
 * Zentrale Steuerstelle der Tool-Sicherheitsstufen.
 *
 * Persistiert pro Stufe ([ToolApprovalMode]) in den App-Einstellungen und
 * vermittelt die Rückfrage-Anfrage der KI an die UI: [requestApproval] hält
 * die Ausführung der KI bis zur Nutzer-Entscheidung an; der
 * [ToolApprovalDialogHost] zeigt den Dialog und ruft [resolve] auf.
 */
object ToolSecurityManager {

    /** Genehmigungsmodus für eine Stufe (persistiert, Standard: ASK). */
    fun approvalMode(context: Context, level: ToolSecurityLevel): ToolApprovalMode =
        AppSettings.getToolApprovalMode(context, level)

    /** Genehmigungsmodus für eine Stufe setzen (Settings-Screen "Tools"). */
    fun setApprovalMode(context: Context, level: ToolSecurityLevel, mode: ToolApprovalMode) {
        AppSettings.setToolApprovalMode(context, level, mode)
    }

    /**
     * Darf das Tool OHNE Rückfrage ausgeführt werden?
     * Stufe 0 immer; Stufen 1/2 nur im Modus [ToolApprovalMode.ALWAYS_ALLOW].
     */
    fun allowsWithoutPrompt(context: Context, tool: Tool): Boolean =
        tool.securityLevel == ToolSecurityLevel.HARMLESS ||
            approvalMode(context, tool.securityLevel) == ToolApprovalMode.ALWAYS_ALLOW

    /** Offene Rückfrage-Anfrage der KI — vom UI ([ToolApprovalDialogHost]) beobachtet. */
    data class PendingApproval(
        val tag: String,
        val description: String,
        val level: ToolSecurityLevel
    )

    private val _pendingApproval = MutableStateFlow<PendingApproval?>(null)
    val pendingApproval: StateFlow<PendingApproval?> = _pendingApproval.asStateFlow()

    @Volatile
    private var pendingDecision: CompletableDeferred<ToolApprovalDecision>? = null

    /**
     * Fragt den Nutzer per Dialog nach der Nutzung eines Stufe-1/2-Tools und hält
     * die KI-Ausführung bis zur Entscheidung an. Bei [ToolApprovalDecision.ALWAYS_ALLOW]
     * wird der Modus der Stufe dauerhaft auf Erlauben gesetzt.
     */
    suspend fun requestApproval(context: Context, tool: Tool): ToolApprovalDecision {
        val deferred = CompletableDeferred<ToolApprovalDecision>()
        pendingDecision = deferred
        _pendingApproval.value = PendingApproval(tool.tag, tool.description, tool.securityLevel)
        val decision = try {
            deferred.await()
        } finally {
            pendingDecision = null
            _pendingApproval.value = null
        }
        if (decision == ToolApprovalDecision.ALWAYS_ALLOW) {
            setApprovalMode(context, tool.securityLevel, ToolApprovalMode.ALWAYS_ALLOW)
        }
        return decision
    }

    /** Vom UI aufrufen, wenn der Nutzer entschieden hat. */
    fun resolve(decision: ToolApprovalDecision) {
        pendingDecision?.complete(decision)
    }
}