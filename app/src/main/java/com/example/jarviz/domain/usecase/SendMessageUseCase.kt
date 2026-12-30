package com.example.jarviz.domain.usecase

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import com.example.jarviz.AppState
import com.example.jarviz.ChatMessage
import com.example.jarviz.ChatSession
import com.example.jarviz.ChatUiState
import com.example.jarviz.ModelManager
import com.example.jarviz.NotificationHelper
import com.example.jarviz.SessionManager
import com.example.jarviz.data.AttachmentStore
import com.example.jarviz.data.PdfProcessor
import com.example.jarviz.util.OcrHelper
import com.example.jarviz.domain.toolcall.ToolCallRecord
import com.example.jarviz.domain.toolcall.ToolCallStatus
import com.example.jarviz.model.Attachment

import com.example.jarviz.tools.ParsedToolCall
import com.example.jarviz.tools.ThinkModeState
import com.example.jarviz.tools.ToolArgs
import com.example.jarviz.tools.ToolCallParser
import com.example.jarviz.tools.ToolContext
import com.example.jarviz.tools.ToolPromptBuilder
import com.example.jarviz.tools.ToolRegistry
import com.example.jarviz.tools.ToolApprovalDecision
import com.example.jarviz.tools.ToolSecurityManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * UseCase für das Senden einer Nachricht an die KI.
 *
 * Der Tool-Loop ist deterministisch:
 *  1. Stream vollständig einsammeln
 *  2. einmalig parsen
 *  3. alle gefundenen Tool-Calls parallel ausführen
 *  4. Ergebnisse als Kontext-Nachricht anhängen (nur Working Memory, nicht die sichtbare History)
 *  5. wiederholen — Abbruch, sobald eine Iteration keine neuen Tool-Calls mehr produziert.
 */
class SendMessageUseCase @Inject constructor(
    private val modelManager: ModelManager,
    private val sessionManager: SessionManager,
    @ApplicationContext private val context: Context
) {

    private val TAG = "SendMessageUseCase"
    private val MAX_TOOL_ITERATIONS = 5
    /** Drossel für Disk-Writes während des Streamings (Write-Through, aber nicht pro Token). */
    private val PERSIST_THROTTLE_MS = 300L

    /** Zeichen-Limit pro Datei-Extrakt im Prompt-Kontext (schützt kleine Kontextfenster). */
    private val MAX_CHARS_PER_FILE = 3_000

    /** Gesamt-Budget für alle Datei-Extrakte einer Nutzernachricht. */
    private val MAX_TOTAL_INLINE_FILE_CHARS = 12_000

    /**
     * Schließt die Schließ-Tags nur echter TOOLS ab (nicht der State-Tags!).
     * State-Tags wie <think:active> dürfen die Generierung niemals beenden —
     * sonst wäre die Antwort ab der State-Wechsel-Stelle leer.
     *
     * BEWUSST COMPUTED (nicht lazy gecacht): zur Laufzeit neu registrierte Tools
     * (z. B. Tasker-Tools aus den Einstellungen) wirken sofort beim Hard-Stop.
     */
    private val toolClosingTags: List<String>
        get() {
            val baseTags = ToolRegistry.getToolTags().flatMap { tag ->
                val norm = tag.lowercase()
                val prefix = if (norm.contains(":")) norm.substringBefore(":") else null
                listOfNotNull(
                    "</$norm>",
                    "</${norm.replace(':', '_')}>",
                    "</${norm.replace(':', '-')}>",
                    prefix?.let { "</$it>" }
                )
            }
            return (baseTags + listOf("</tool_call>", "</tag>", "</>")).distinct()
        }

    /** Clientseitiger Hard-Stop: wirft, sobald ein vollständiger Tool-Call im Stream landet. */
    private class ToolCallStopSignal : Exception("Vollständiger Tool-Call empfangen — Generierung clientseitig gestoppt")

    suspend fun execute(
        scope: CoroutineScope,
        currentSession: ChatSession,
        text: String,
        onSessionUpdated: () -> Unit,
        onUiStateUpdate: (ChatUiState) -> Unit,
        initialUiState: ChatUiState,
        attachments: List<Attachment> = emptyList(),
        suppressCompletionNotification: Boolean = false
    ) {
        if (text.isBlank() && attachments.isEmpty()) return

        fun safeGetMessages(): List<ChatMessage> {
            return synchronized(currentSession.messages) {
                currentSession.messages.toList()
            }
        }

        // State gilt NUR pro Nachricht: jede neue Nutzernachricht startet im Normalmodus
        // (Denkmodus aus). Das Modell kann den Denkmodus pro Nachricht per State-Tag neu
        // einschalten — der State "lebt" nie über Nachrichtengrenzen hinweg.
        ThinkModeState.resetForNewUserMessage()

        // 1. Nutzernachricht hinzufügen
        val userMsg = ChatMessage(text = text, isUser = true, senderName = "Du", attachments = attachments)
        synchronized(currentSession.messages) {
            currentSession.messages.add(userMsg)
        }

        currentSession.lastUpdated = System.currentTimeMillis()
        sessionManager.updateSession(currentSession)
        onSessionUpdated()

        onUiStateUpdate(initialUiState.copy(
            activeSession = currentSession,
            chatHistory = safeGetMessages(),
            isLoading = true
        ))

        val isFirstMessage = safeGetMessages().count { it.isUser } == 1
        val isSimulation = modelManager.currentModel.value.isSimulation

        // Der initiale Titel eines Chats wird bei der allerersten Nachricht immer aus der
        // ersten Nutzernachricht übernommen (sonst bliebe "Neuer Chat" für immer stehen).
        // Im Simulationsmodus wird das Flag isInitialSimulationTitle gesetzt, damit die
        // Vorschlagsbubble zur KI-Titelgenerierung angezeigt wird.
        if (isFirstMessage) {
            currentSession.title = generateSimulationInitialTitle(text)
            currentSession.isInitialSimulationTitle = isSimulation
            sessionManager.updateSession(currentSession)
            onSessionUpdated()
        }

        // 2. Verbindungstest
        val activeModelName = modelManager.getLocalModelName() ?: "Simulations-KI"
        val baseErrorMsg = "Das ausgewählte Modell ($activeModelName) ist nicht erreichbar."
        try {
            val connectionResult = modelManager.testCurrentEngine()
            if (connectionResult.isFailure) {
                val detailMsg = connectionResult.exceptionOrNull()?.message ?: ""
                val fullError = if (detailMsg.isNotBlank()) "$baseErrorMsg ($detailMsg)" else "$baseErrorMsg Bitte wähle ein anderes Modell aus."
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(context, fullError, Toast.LENGTH_LONG).show()
                }
                onUiStateUpdate(initialUiState.copy(
                    activeSession = currentSession,
                    chatHistory = safeGetMessages(),
                    isLoading = false,
                    showModelSelectionSheet = true,
                    modelUnreachableError = fullError,
                    pendingAutoResendPrompt = text
                ))
                return
            }
        } catch (e: Exception) {
            val detailMsg = e.message ?: ""
            val fullError = if (detailMsg.isNotBlank()) "$baseErrorMsg ($detailMsg)" else "$baseErrorMsg Bitte wähle ein anderes Modell aus."
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(context, fullError, Toast.LENGTH_LONG).show()
            }
            onUiStateUpdate(initialUiState.copy(
                activeSession = currentSession,
                chatHistory = safeGetMessages(),
                isLoading = false,
                showModelSelectionSheet = true,
                modelUnreachableError = fullError,
                pendingAutoResendPrompt = text
            ))
            return
        }

        // 3. Working Context für das LLM aufbauen (System-Prompt + bereinigte History)
        val basePersona = "Du bist Jarviz, ein intelligenter KI-Assistent. Antworte immer präzise, freundlich und auf Deutsch."
        val toolInstructions = ToolPromptBuilder.buildInstructions(
            // State-Tag-Anleitung (z. B. <think:active>) nur für Thinking-fähige Modelle,
            // sonst gilt immer /no_think bzw. think=false.
            enableThinking = ThinkModeState.modelSupportsThinking
        )
        val urlRegex = Regex("""https?://[^\s)\]}",']+|www\.[^\s)\]}",']+|[a-zA-Z0-9-]+\.(de|com|org|net|info|io|gov|edu|at|ch|co|uk)(/[^\s)\]}",']*)?""")
        val userUrlMatch = urlRegex.find(text)?.value
        val initialUrlReinforcement = if (userUrlMatch != null) {
            val cleanUrl = when {
                userUrlMatch.startsWith("http://", ignoreCase = true) || userUrlMatch.startsWith("https://", ignoreCase = true) -> userUrlMatch
                userUrlMatch.startsWith("www.", ignoreCase = true) -> "https://$userUrlMatch"
                else -> "https://$userUrlMatch"
            }
            "\n\nWICHTIGE DIREKTIVE: Der Nutzer hat eine konkrete URL angegeben ('$cleanUrl'). Gib KEINEN freien Antwort-Text und KEINE Erklärung aus. Du MUSST JETZT SOFORT das Werkzeug <open:url>{\"text\":\"$cleanUrl\"}</open:url> aufrufen, um den Seiteninhalt zu laden!"
        } else ""

        val fullSystemPrompt = "$basePersona$toolInstructions$initialUrlReinforcement"
        val workingContext = buildWorkingContext(currentSession, fullSystemPrompt)

        val toolContext = ToolContext(
            sessionId = currentSession.id,
            modelName = activeModelName,
            appContext = context
        )

        // 4. Deterministische Tool-Schleife
        var aiMsg = ChatMessage(text = "", isUser = false, senderName = "KI ($activeModelName)")
        val toolRecords = mutableListOf<ToolCallRecord>()
        var introText = ""
        // State-Tags, die das Modell in GENAU dieser Nutzernachricht gewechselt hat
        // (nur für die Anzeige als kleines Feld im Verlauf, analog zu Tool-Cards).
        val appliedStateTags = mutableListOf<String>()
        val generationStartMs = System.currentTimeMillis()
        var totalGeneratedChars = 0

        try {
            var iteration = 0
            var keepLooping = true

            while (iteration < MAX_TOOL_ITERATIONS && keepLooping) {
                iteration++
                Log.d(TAG, "--- Loop-Iteration $iteration/$MAX_TOOL_ITERATIONS ---")

                // System-Prompt bei JEDER Iteration neu bauen: So sieht das Modell
                // immer den echten Live-State ('[AKTIVER STATE] ... AKTIV/INAKTIV')
                // und versucht nicht, einen bereits aktiven Denkmodus erneut
                // anzuschalten (kein redundantes "erst wechseln, dann denken").
                if (workingContext.isNotEmpty() &&
                    !workingContext[0].isUser && workingContext[0].senderName == "System"
                ) {
                    val freshInstructions = ToolPromptBuilder.buildInstructions(
                        enableThinking = ThinkModeState.modelSupportsThinking
                    )
                    val urlRegex = Regex("""https?://[^\s)\]}",']+|www\.[^\s)\]}",']+|[a-zA-Z0-9-]+\.(de|com|org|net|info|io|gov|edu|at|ch|co|uk)(/[^\s)\]}",']*)?""")
                    val userUrlMatch = if (toolRecords.isEmpty()) urlRegex.find(text)?.value else null
                    val urlReinforcement = if (userUrlMatch != null) {
                        val cleanUrl = when {
                            userUrlMatch.startsWith("http://", ignoreCase = true) || userUrlMatch.startsWith("https://", ignoreCase = true) -> userUrlMatch
                            userUrlMatch.startsWith("www.", ignoreCase = true) -> "https://$userUrlMatch"
                            else -> "https://$userUrlMatch"
                        }
                        "\n\nWICHTIGE DIREKTIVE: Der Nutzer hat eine konkrete URL angegeben ('$cleanUrl'). Gib KEINEN freien Antwort-Text und KEINE Erklärung aus. Du MUSST JETZT SOFORT das Werkzeug <open:url>{\"text\":\"$cleanUrl\"}</open:url> aufrufen, um den Seiteninhalt zu laden!"
                    } else ""

                    val freshSystemPrompt = "$basePersona$freshInstructions$urlReinforcement"
                    if (freshSystemPrompt.isNotBlank()) {
                        workingContext[0] = ChatMessage(
                            text = freshSystemPrompt.trim(),
                            isUser = false,
                            senderName = "System"
                        )
                    }
                }

                var accumulatedText = ""
                // Denkprozess separat mitlaufen lassen (wird als Denkblock angezeigt,
                // nicht in der sichtbaren Antwort-Blase).
                var accumulatedThinking = ""
                val previousThinking = if (iteration > 1) aiMsg.thinkingText else null
                var lastPersistMs = 0L
                var stateChangeDetected = false

                try {
                    modelManager.chatStream(workingContext.toList()).collect { event ->
                    if (event.chunk.isNotEmpty()) {
                        accumulatedText += event.chunk
                        totalGeneratedChars += event.chunk.length
                    }
                    if (event.thinkingChunk.isNotEmpty()) {
                        accumulatedThinking += event.thinkingChunk
                        totalGeneratedChars += event.thinkingChunk.length
                    }

                    // State-Tags werden live angewendet, sobald ihr Öffnungs-Tag vollständig
                    // gestreamt wurde. Dadurch wirkt der Wechsel sofort und kann eine neue
                    // Iteration auslösen.
                    val detectedStateTags = ToolCallParser.extractStreamingStateTags(accumulatedText)
                    if (detectedStateTags.isNotEmpty() && ThinkModeState.applyDetectedTags(detectedStateTags)) {
                        stateChangeDetected = true
                        recordStateChange(appliedStateTags)
                        Log.d(TAG, "Live-State-Wechsel: $detectedStateTags -> Denkmodus ${if (ThinkModeState.thinkModeActive) "AN" else "AUS"}")
                    }

                    // HARD STOP (wie der PC-TagStreamParser): Sobald ein vollständiger
                    // Tool-Call (Schließ-Tag) im Stream steht, beenden wir die Generierung
                    // clientseitig sofort — unabhängig davon, ob der Server "stop" unterstützt.
                    if (toolClosingTags.any { accumulatedText.contains(it) }) {
                        throw ToolCallStopSignal()
                    }

                    // Inline <think>...-Tags im Antworttext in den Denkblock ausgliedern
                    // und Tool-Tags für die Anzeige entfernen.
                    val split = ToolCallParser.splitThinking(accumulatedText)
                    val currentIterThinking = listOf(accumulatedThinking, split.thinking)
                        .filter { it.isNotBlank() }
                        .joinToString("\n\n")

                    val fullThinking = if (!previousThinking.isNullOrBlank()) {
                        if (currentIterThinking.isNotBlank()) {
                            "$previousThinking\n\n---\n\n$currentIterThinking"
                        } else {
                            previousThinking
                        }
                    } else {
                        currentIterThinking
                    }

                    val cleanCurrentText = ToolCallParser.removeToolCalls(split.answer, isStreaming = true)
                    if (iteration == 1) {
                        aiMsg = aiMsg.copy(
                            text = cleanCurrentText,
                            thinkingText = fullThinking.ifBlank { null },
                            toolCalls = toolRecords.toList(),
                            stateChanges = appliedStateTags.toList()
                        )
                    } else {
                        aiMsg = aiMsg.copy(
                            postToolText = cleanCurrentText,
                            thinkingText = fullThinking.ifBlank { null },
                            toolCalls = toolRecords.toList(),
                            stateChanges = appliedStateTags.toList()
                        )
                    }
                    upsertAiMessage(currentSession, aiMsg)

                    // Disk-I/O gedrosselt (write-through, aber nicht pro Token)
                    val now = System.currentTimeMillis()
                    if (now - lastPersistMs >= PERSIST_THROTTLE_MS) {
                        lastPersistMs = now
                        sessionManager.updateSession(currentSession)
                        onSessionUpdated()
                    }

                    onUiStateUpdate(initialUiState.copy(
                        activeSession = currentSession,
                        chatHistory = safeGetMessages(),
                        isLoading = true
                    ))
                }
                } catch (_: ToolCallStopSignal) {
                    Log.d(TAG, "Hard-Stop: Generierung nach vollständigem Tool-Call clientseitig beendet")
                }

                // FINALIZE: Der Stream dieser Iteration ist abgeschlossen (natürlich beendet
                // oder per Tool-Call gestoppt). Abgeschlossene Tool-Calls werden aus dem
                // sichtbaren Text entfernt; ein NIE geschlossener Tool-Tag-Rest wird hier
                // einmalig als normaler Fließtext sichtbar — keine Nachbearbeitung,
                // sondern warten bis es klar ist, dann alles auf einmal.
                val finalIterationText = ToolCallParser.removeToolCalls(
                    ToolCallParser.splitThinking(accumulatedText).answer,
                    isStreaming = false
                )
                aiMsg = if (iteration == 1) {
                    aiMsg.copy(text = finalIterationText)
                } else {
                    aiMsg.copy(postToolText = finalIterationText)
                }

                // State-Tags wie <think:active></think:active> werden — genau wie Tools —
                // im Textverlauf gelesen (Pendant zum STATE_REGISTRY im PC-Gateway).
                // Wirken nur, wenn das gewählte Modell Thinking unterstützt; sonst bleibt
                // ThinkModeState dauerhaft aus (=> immer /no_think bzw. think=false).
                val detectedStateTags = ToolCallParser.extractStateTags(accumulatedText)
                if (detectedStateTags.isNotEmpty()) {
                    stateChangeDetected = ThinkModeState.applyDetectedTags(detectedStateTags) || stateChangeDetected
                    recordStateChange(appliedStateTags)
                    Log.d(TAG, "State-Tags erkannt: $detectedStateTags -> Denkmodus ${if (ThinkModeState.thinkModeActive) "AN" else "AUS"}")
                }

                // Am Ende jeder Iteration hart persistieren (write-through, ohne Verzögerung)
                sessionManager.updateSession(currentSession)
                onSessionUpdated()
                Log.d(TAG, "Iteration $iteration beendet. Stream-Länge: ${accumulatedText.length}, Denken-Länge: ${accumulatedThinking.length}, Denkmodus-State: ${if (ThinkModeState.thinkModeActive) "AN" else "AUS"}")

                // Hinweis: Calls mit kaputten Args werden hier NICHT verworfen —
                // ihr Fehler-Feedback geht der KI als ERROR-Record zurück (Self-Correction).
                val executableCalls = ToolCallParser.parseAllToolCalls(accumulatedText)
                Log.d(TAG, "Gefundene Tool-Calls außerhalb von Gedankengängen: ${executableCalls.map { it.tag }}")

                if (executableCalls.isEmpty()) {
                    if (stateChangeDetected && iteration < MAX_TOOL_ITERATIONS) {
                        Log.d(TAG, "State-Wechsel erkannt -> erneuter Modellaufruf mit aktuellem Denkmodus")
                        workingContext.add(
                            ChatMessage(
                                text = "Der State-Wechsel wurde übernommen. Antworte jetzt entsprechend dem aktiven State.",
                                isUser = true,
                                senderName = "System"
                            )
                        )
                        continue
                    }
                    Log.d(TAG, "Keine Tool-Calls mehr -> Schleife beendet")
                    break
                }

                // Alle Calls parallel ausführen
                val newRecords = coroutineScope {
                    executableCalls.map { call ->
                        async { executeToolCall(call, toolContext) }
                    }.awaitAll()
                }
                toolRecords.addAll(newRecords)

                val cleanText = ToolCallParser.removeToolCalls(accumulatedText, isStreaming = false)
                if (iteration == 1) {
                    introText = cleanText
                }

                // Zwischenstand sofort in der History persistieren:
                // Nachricht der KI vor dem Tool-Call + vollständige Tool-Records überleben jetzt schon einen Absturz.
                aiMsg = aiMsg.copy(toolCalls = toolRecords.toList(), stateChanges = appliedStateTags.toList())
                upsertAiMessage(currentSession, aiMsg)
                sessionManager.updateSession(currentSession)
                onSessionUpdated()
                onUiStateUpdate(initialUiState.copy(
                    activeSession = currentSession,
                    chatHistory = safeGetMessages(),
                    isLoading = true
                ))

                val dataCalls = newRecords
                keepLooping = dataCalls.isNotEmpty() && iteration < MAX_TOOL_ITERATIONS

                if (keepLooping) {
                    // 1) Die Nachricht der KI VOR dem Tool-Call bleibt im Kontext (Rolle: assistant)
                    if (introText.isNotBlank()) {
                        workingContext.add(
                            ChatMessage(text = introText, isUser = false, senderName = "KI")
                        )
                    }
                    // 2) Erzwungene neue Eingabe (Rolle: user) mit den Tool-Ergebnissen + History
                    workingContext.add(
                        ChatMessage(
                            text = buildToolResultContext(dataCalls),
                            isUser = true,
                            senderName = "System"
                        )
                    )
                }
            }

            val generationEndMs = System.currentTimeMillis()
            val durationSec = (generationEndMs - generationStartMs) / 1000.0f
            val estimatedTokens = maxOf(1, totalGeneratedChars / 4)
            val tps = if (durationSec > 0.05f) estimatedTokens / durationSec else 0f
            if (tps > 0f) {
                aiMsg = aiMsg.copy(tokensPerSecond = tps)
                upsertAiMessage(currentSession, aiMsg)
            }

            // Session speichern & UI finalisieren
            currentSession.lastUpdated = System.currentTimeMillis()
            sessionManager.updateSession(currentSession)
            onSessionUpdated()

            onUiStateUpdate(initialUiState.copy(
                activeSession = currentSession,
                chatHistory = safeGetMessages(),
                isLoading = false
            ))

            // Im Live-Redemodus wird bewusst KEINE Benachrichtigung geschickt,
            // auch wenn die App nicht im "Chat" ist (VoiceModeActivity liegt davor).
            val shouldNotify = !suppressCompletionNotification &&
                (!AppState.isAppInForeground || AppState.currentActiveSessionId != currentSession.id)
            if (shouldNotify) {
                NotificationHelper.showChatFinishedNotification(context, currentSession)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            if (aiMsg.text.isNotBlank() || !aiMsg.postToolText.isNullOrBlank()) {
                upsertAiMessage(currentSession, aiMsg)
                currentSession.lastUpdated = System.currentTimeMillis()
                if (sessionManager.getSession(currentSession.id) != null) {
                    sessionManager.updateSession(currentSession)
                    onSessionUpdated()
                }
            } else {
                synchronized(currentSession.messages) {
                    currentSession.messages.removeIf { it.id == aiMsg.id }
                }
            }
            throw e
        } catch (e: Exception) {
            if (aiMsg.text.isBlank() && aiMsg.postToolText.isNullOrBlank()) {
                val modelUnreachableError = "Das ausgewählte Modell ($activeModelName) ist nicht erreichbar. Bitte wähle ein anderes Modell aus."
                synchronized(currentSession.messages) {
                    currentSession.messages.removeIf { it.id == aiMsg.id }
                }
                currentSession.lastUpdated = System.currentTimeMillis()
                if (sessionManager.getSession(currentSession.id) != null) {
                    sessionManager.updateSession(currentSession)
                    onSessionUpdated()
                }
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(context, modelUnreachableError, Toast.LENGTH_LONG).show()
                }
                onUiStateUpdate(initialUiState.copy(
                    activeSession = currentSession,
                    chatHistory = safeGetMessages(),
                    isLoading = false,
                    showModelSelectionSheet = true,
                    modelUnreachableError = modelUnreachableError,
                    pendingAutoResendPrompt = text
                ))
                return
            }

            val errorText = if (aiMsg.text.isNotBlank()) aiMsg.text + "\n[Fehler: ${e.message}]" else "Fehler: ${e.message}"
            aiMsg = aiMsg.copy(text = errorText)
            upsertAiMessage(currentSession, aiMsg)

            currentSession.lastUpdated = System.currentTimeMillis()
            if (sessionManager.getSession(currentSession.id) != null) {
                sessionManager.updateSession(currentSession)
                onSessionUpdated()
            }

            onUiStateUpdate(initialUiState.copy(
                activeSession = currentSession,
                chatHistory = safeGetMessages(),
                isLoading = false
            ))
        }

        // Titel-Generierung erfolgt ausschließlich ohne zusätzlichen KI-Aufruf (0ms Fallback)
        // oder durch das Tool <set:title>, um Ressourcen und Antwortzeiten der Maschine zu schonen.
    }

    // --- Helpers ---

    /**
     * Setzt die Antwort einer bestehenden AI-Nachricht NAHTLOS fort
     * ("Fortsetzen"-Symbol in der Aktionsleiste).
     *
     * Der Working Context enthält die komplette (bereits sichtbare) History —
     * damit das Modell seine eigene, unterbrochene Antwort als Assistenz-Teil
     * sieht. Zusätzlich wird eine versteckte Anweisung (Rolle: user/System) ans
     * Ende gehängt, die zur nahtlosen Fortsetzung ohne Text-Wiederholung auffordert.
     *
     * Die neu generierten Tokens werden live an die bestehende Nachricht angehängt
     * (kein neuer Chat-Eintrag). Tool-Calls werden für die Anzeige bereinigt,
     * hier (bewusst) NICHT ausgeführt — Fortsetzen dient der Vervollständigung
     * einer Textantwort.
     */
    suspend fun continueResponse(
        scope: CoroutineScope,
        currentSession: ChatSession,
        aiMessageId: String,
        onSessionUpdated: () -> Unit,
        onUiStateUpdate: (ChatUiState) -> Unit,
        initialUiState: ChatUiState
    ) {
        fun safeGetMessages(): List<ChatMessage> = synchronized(currentSession.messages) {
            currentSession.messages.toList()
        }

        // Ziel-Nachricht prüfen: Suche UND Zugriff müssen im selben synchronisierten
        // Block erfolgen (die Liste kann sich dazwischen ändern → IOOBE-Race).
        val targetMsg = synchronized(currentSession.messages) {
            val targetIndex = currentSession.messages.indexOfFirst { it.id == aiMessageId && !it.isUser }
            if (targetIndex == -1) null else currentSession.messages[targetIndex]
        }
        if (targetMsg == null) return

        // Sichtbarer (bereits generierter) Teil der unterbrochenen Antwort
        val baseText = listOfNotNull(
            targetMsg.text.takeIf { it.isNotBlank() },
            targetMsg.postToolText?.takeIf { it.isNotBlank() }
        ).joinToString("\n\n")

        // Verbindungstest (analog zu execute)
        try {
            val connectionResult = modelManager.testCurrentEngine()
            if (connectionResult.isFailure) {
                throw connectionResult.exceptionOrNull() ?: Exception("Modell nicht erreichbar")
            }
        } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(context, "Das ausgewählte Modell ist nicht erreichbar. Fortsetzen fehlgeschlagen.", Toast.LENGTH_LONG).show()
            }
            onUiStateUpdate(initialUiState.copy(
                activeSession = currentSession,
                chatHistory = safeGetMessages(),
                isLoading = false,
                showModelSelectionSheet = true
            ))
            return
        }

        // Working Context: bereinigte History + System-Prompt; die unterbrochene
        // AI-Antwort steckt bereits als Assistenz-Nachricht im Kontext.
        val basePersona = "Du bist Jarviz, ein intelligenter KI-Assistent. Antworte immer präzise, freundlich und auf Deutsch."
        val toolInstructions = ToolPromptBuilder.buildInstructions(
            enableThinking = ThinkModeState.modelSupportsThinking
        )
        val workingContext = buildWorkingContext(currentSession, "$basePersona$toolInstructions")

        // Versteckte Fortsetzungs-Anweisung als letzte (Nutzer-)Rolle.
        // Der Prompt muss unmissverständlich klarstellen: Nur den FEHLENDEN Rest ausgeben,
        // niemals bereits vorhandenen Text wiederholen (sonst entsteht bei wiederholtem
        // "Fortsetzen" eine Duplikation).
        val tail = baseText.takeLast(500)
        workingContext.add(
            ChatMessage(
                text = "DEINE LETZTE ANTWORT WURDE UNTERBROCHEN.\n" +
                    "WICHTIGE REGELN FÜR DIE FORTSETZUNG:\n" +
                    "1. Gib AUSSCHLIESSLICH den noch fehlenden Rest der Antwort aus.\n" +
                    "2. Wiederhole auf keinen Fall Text, der bereits in der Antwort steht (keine letzten Wörter, keine Sätze noch einmal).\n" +
                    "3. Beginne exakt an der Stelle, an der die Antwort aufgehört hat – nahtlos, ohne Lücke, aber ohne Wiederholung.\n" +
                    "4. Beende die Antwort sinnvoll und vollständig.\n" +
                    "Die Antwort endete zuletzt mit: \"…$tail\"",
                isUser = true,
                senderName = "System"
            )
        )

        var accumulatedText = ""
        var accumulatedThinking = ""
        var lastPersistMs = 0L
        var totalGeneratedChars = 0

        try {
            modelManager.chatStream(workingContext.toList()).collect { event ->
                if (event.chunk.isNotEmpty()) {
                    accumulatedText += event.chunk
                    totalGeneratedChars += event.chunk.length
                }
                if (event.thinkingChunk.isNotEmpty()) {
                    accumulatedThinking += event.thinkingChunk
                    totalGeneratedChars += event.thinkingChunk.length
                }

                val split = ToolCallParser.splitThinking(accumulatedText)
                val cleanContinuation = ToolCallParser.removeToolCalls(split.answer, isStreaming = true)
                val newThinking = listOfNotNull(
                    targetMsg.thinkingText?.takeIf { it.isNotBlank() },
                    accumulatedThinking.ifBlank { null },
                    split.thinking.ifBlank { null }
                ).distinct().joinToString("\n\n").ifBlank { null }

                // Separator zwischen bestehendem Text und neuer Fortsetzung, damit kein
                // Zeilenumbruch fehlt. Überlappung (Modell wiederholt bereits vorhandenen
                // Text bei wiederholtem "Fortsetzen") wird entfernt, damit sich nichts doppelt anfügt.
                val cleanTail = stripContinuationOverlap(baseText, cleanContinuation)
                val joinedText = if (cleanTail.isNotBlank()) "$baseText\n$cleanTail" else baseText
                synchronized(currentSession.messages) {
                    val idx = currentSession.messages.indexOfFirst { it.id == aiMessageId }
                    if (idx != -1) {
                        currentSession.messages[idx] = currentSession.messages[idx].copy(
                            text = joinedText,
                            thinkingText = newThinking
                        )
                    }
                }

                val now = System.currentTimeMillis()
                if (now - lastPersistMs >= PERSIST_THROTTLE_MS) {
                    lastPersistMs = now
                    sessionManager.updateSession(currentSession)
                    onSessionUpdated()
                }

                onUiStateUpdate(initialUiState.copy(
                    activeSession = currentSession,
                    chatHistory = safeGetMessages(),
                    isLoading = true
                ))
            }

            // FINALIZE: Abgeschlossene Tool-Calls entfernen, nie geschlossene Tag-Reste
            // als normalen Text sichtbar machen — einmalig, ohne Nachbearbeitung.
            val finalContinuation = ToolCallParser.removeToolCalls(
                ToolCallParser.splitThinking(accumulatedText).answer,
                isStreaming = false
            )
            val finalTail = stripContinuationOverlap(baseText, finalContinuation)
            val finalJoinedText = if (finalTail.isNotBlank()) "$baseText\n$finalTail" else baseText
            synchronized(currentSession.messages) {
                val idx = currentSession.messages.indexOfFirst { it.id == aiMessageId }
                if (idx != -1) {
                    currentSession.messages[idx] = currentSession.messages[idx].copy(text = finalJoinedText)
                }
            }

            // Final persistieren
            currentSession.lastUpdated = System.currentTimeMillis()
            sessionManager.updateSession(currentSession)
            onSessionUpdated()
            onUiStateUpdate(initialUiState.copy(
                activeSession = currentSession,
                chatHistory = safeGetMessages(),
                isLoading = false
            ))
        } catch (e: kotlinx.coroutines.CancellationException) {
            // Teil-Content bleibt erhalten (live in-place persistiert)
            if (sessionManager.getSession(currentSession.id) != null) {
                sessionManager.updateSession(currentSession)
                onSessionUpdated()
            }
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Fortsetzen der Antwort fehlgeschlagen", e)
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(context, "Fortsetzen fehlgeschlagen: ${e.message}", Toast.LENGTH_LONG).show()
            }
            sessionManager.updateSession(currentSession)
            onSessionUpdated()
            onUiStateUpdate(initialUiState.copy(
                activeSession = currentSession,
                chatHistory = safeGetMessages(),
                isLoading = false
            ))
        }
    }


    /**
     * Baut den Working Context für das LLM: bereinigte Vergangenheits-Messages
     * (inkl. postToolText der KI!), die aktuelle Nutzernachricht und den
     * System-Prompt mit Tool-Dokumentation als einzige, konsistente System-Anleitung.
     *
     * Kontext-Strategie für Anhänge (wie bei ChatGPT/Gemini/Claude):
     *  1. Fotos der AKTUELLEN Nutzernachricht werden als echte Bilder (Base64 →
     *     [ChatMessage.runtimeImages]) übergeben — nur wenn das Modell Vision kann.
     *  2. Anhänge älterer Nachrichten bleiben nur als Text-Platzhalter im Kontext
     *     (spart das Kontextfenster; der Nutzer kann sie jederzeit erneut anhängen).
     *  3. Textdateien werden (wenn das Modell Datei-Uploads unterstützt) als
     *     gekürzter Textextrakt inline gestellt; der volle Inhalt liegt am Disk
     *     und ist per <fetch:attachment> abrufbar.
     */
    private suspend fun buildWorkingContext(session: ChatSession, toolInstructions: String): MutableList<ChatMessage> {
        val allMessages = synchronized(session.messages) { session.messages.toList() }
        val ctx = mutableListOf<ChatMessage>()

        // Capability-Flags des aktiven Modells (aus den Modelleinstellungen).
        // supportsVision ist bei AICore/Jetzt korrekt true: Gemini Nano akzeptiert ImageParts nativ.
        val currentModelInfo = modelManager.currentModel.value
        val supportsVision = currentModelInfo.supportsVision
        val supportsFiles = currentModelInfo.supportsFileUploads
        // Laufendes Zeichen-Budget für Datei-Extrakte (gegen überfüllte Kontextfenster).
        var fileBudget = MAX_TOTAL_INLINE_FILE_CHARS

        val pastMessages = if (allMessages.size > 1) allMessages.dropLast(1) else emptyList()
        for (msg in pastMessages) {
            if (!msg.isUser && msg.senderName != "System") {
                val cleaned = ToolCallParser.removeToolCalls(msg.text)
                val merged = cleaned.ifBlank { msg.text }
                val post = msg.postToolText?.takeIf { it.isNotBlank() }
                val finalText = if (post != null) "$merged\n$post".trim() else merged
                // Leere KI-Nachrichten (reine Tool-Calls) bewusst weglassen — der Kontext soll nicht mit
                // Leerzeichen/Tool-Restmüll geflutet werden.
                if (finalText.isNotBlank()) {
                    ctx.add(msg.copy(text = finalText))
                }
            } else if (msg.isUser && msg.attachments.isNotEmpty()) {
                val pastRuntimeImages = mutableListOf<String>()
                val fileTexts = mutableListOf<String>()
                for (att in msg.attachments) {
                    when {
                        // normalizePhoto: TYP oder Mime/Endung entscheiden, damit ein
                        // per Datei-Import gewähltes Foto nie als "Datei" durchrutscht.
                        AttachmentStore.isPhotoAttachment(att) -> {
                            val photoFile = AttachmentStore.findAttachmentFile(context, att.fileName)?.takeIf { it.exists() }
                            if (photoFile != null) {
                                if (supportsVision) {
                                    pastRuntimeImages.add(android.util.Base64.encodeToString(photoFile.readBytes(), android.util.Base64.NO_WRAP))
                                }
                                val ocrText = OcrHelper.extractTextFromFile(photoFile).trim()
                                if (ocrText.isNotBlank()) {
                                    val capped = ocrText.take(minOf(MAX_CHARS_PER_FILE, fileBudget))
                                    if (capped.isNotEmpty()) {
                                        fileTexts.add("[📷 Foto \"${att.originalName}\" (OCR-Text):\n$capped]")
                                        fileBudget = (fileBudget - capped.length).coerceAtLeast(0)
                                    }
                                } else {
                                    fileTexts.add("[📷 Foto \"${att.originalName}\"]")
                                }
                            }
                        }
                        isPdfAttachment(att) -> {
                            val pdfFile = AttachmentStore.findAttachmentFile(context, att.fileName)?.takeIf { it.exists() }
                            if (pdfFile != null) {
                                // Text-PDF: kompletter Textextrakt; Scan-PDF: OCR der ersten 10 Seiten
                                val text = withContext(Dispatchers.IO) {
                                    PdfProcessor.extractEmbeddedText(pdfFile)
                                        .takeIf { PdfProcessor.hasUsableEmbeddedText(it) }
                                        ?: PdfProcessor.extractTextFromPdf(pdfFile)
                                }.trim()
                                if (text.isNotBlank()) {
                                    val capped = text.take(minOf(MAX_CHARS_PER_FILE, fileBudget))
                                    if (capped.isNotEmpty()) {
                                        fileTexts.add("[📄 PDF \"${att.originalName}\":]\n$capped")
                                        fileBudget = (fileBudget - capped.length).coerceAtLeast(0)
                                    }
                                }
                            }
                        }
                        isAudioAttachment(att) -> {
                            val audioFile = AttachmentStore.findAttachmentFile(context, att.fileName)?.takeIf { it.exists() }
                            if (audioFile != null) {
                                val audioSummary = withContext(Dispatchers.IO) {
                                    com.example.jarviz.audio.AudioFileTranscriber.transcribeAndGetSummary(context, audioFile)
                                }
                                val capped = audioSummary.take(minOf(MAX_CHARS_PER_FILE, fileBudget))
                                if (capped.isNotEmpty()) {
                                    fileTexts.add(capped)
                                    fileBudget = (fileBudget - capped.length).coerceAtLeast(0)
                                }
                            }
                        }
                        else -> {
                            val extract = cappedFileExtract(att, fileBudget)
                            if (extract != null) {
                                if (AttachmentStore.isAudioAttachment(att)) {
                                    fileTexts.add(extract)
                                } else {
                                    fileTexts.add("[📄 Datei \"${att.originalName}\":]\n$extract")
                                }
                                fileBudget = (fileBudget - extract.length).coerceAtLeast(0)
                            }
                        }
                    }
                }
                val parts = listOf(msg.text, fileTexts.joinToString("\n\n")).filter { it.isNotBlank() }
                val finalText = parts.joinToString("\n\n")
                ctx.add(msg.copy(text = finalText, runtimeImages = pastRuntimeImages, attachments = emptyList()))
            } else if (msg.text.isNotBlank()) {
                ctx.add(msg)
            }
        }
        allMessages.lastOrNull()?.let { last ->
            if (last.isUser && last.attachments.isNotEmpty()) {
                val runtimeImages = mutableListOf<String>()
                val inlineTexts = mutableListOf<String>()

                for (att in last.attachments) {
                    when {
                        // Foto + Vision-Modell → echtes Bild (AICore ImagePart / Ollama images)
                        // normalizePhoto: TYP oder Mime/Endung entscheiden, damit ein
                        // per Datei-Import gewähltes Foto nie als "Datei" durchrutscht.
                        AttachmentStore.isPhotoAttachment(att) -> {
                            val file = AttachmentStore.findAttachmentFile(context, att.fileName)?.takeIf { it.exists() }
                            if (file != null) {
                                if (supportsVision) {
                                    runtimeImages.add(android.util.Base64.encodeToString(file.readBytes(), android.util.Base64.NO_WRAP))
                                }
                                val ocrText = OcrHelper.extractTextFromFile(file).trim()
                                if (ocrText.isNotBlank()) {
                                    val capped = ocrText.take(minOf(MAX_CHARS_PER_FILE, fileBudget))
                                    if (capped.isNotEmpty()) {
                                        inlineTexts.add("[📷 Foto \"${att.originalName}\" (OCR-Text):\n$capped]")
                                        fileBudget = (fileBudget - capped.length).coerceAtLeast(0)
                                    }
                                } else {
                                    inlineTexts.add("[📷 Foto \"${att.originalName}\"]")
                                }
                            }
                        }
                        // PDF: Text-PDF → kompletter Textextrakt (Cap nimmt ggf. nur den Anfang);
                        // Scan-PDF → erste 10 Seiten als Bilder (Vision) bzw. OCR (Text-Modell).
                        isPdfAttachment(att) -> {
                            val pdfFile = AttachmentStore.findAttachmentFile(context, att.fileName)?.takeIf { it.exists() }
                            if (pdfFile != null) {
                                val embedded = withContext(Dispatchers.IO) { PdfProcessor.extractEmbeddedText(pdfFile) }
                                if (PdfProcessor.hasUsableEmbeddedText(embedded)) {
                                    val capped = embedded.trim().take(minOf(MAX_CHARS_PER_FILE, fileBudget))
                                    if (capped.isNotEmpty()) {
                                        inlineTexts.add("[📄 PDF \"${att.originalName}\":]\n$capped")
                                        fileBudget = (fileBudget - capped.length).coerceAtLeast(0)
                                    }
                                } else if (supportsVision) {
                                    // Scan-PDF: echte Seiten als JPEG-Base64-Bilder (erste 10 Seiten)
                                    val pages = withContext(Dispatchers.IO) { PdfProcessor.renderPagesAsImages(pdfFile) }
                                    pages.forEach { page -> runtimeImages.add(bitmapToJpegBase64(page)) }
                                } else {
                                    // Scan-PDF + Text-Modell: OCR der ersten 10 Seiten
                                    val text = withContext(Dispatchers.IO) { PdfProcessor.extractTextFromPdf(pdfFile) }.trim()
                                    if (text.isNotBlank()) {
                                        val capped = text.take(minOf(MAX_CHARS_PER_FILE, fileBudget))
                                        if (capped.isNotEmpty()) {
                                            inlineTexts.add("[📄 PDF \"${att.originalName}\" (OCR):]\n$capped")
                                            fileBudget = (fileBudget - capped.length).coerceAtLeast(0)
                                        }
                                    }
                                }
                            }
                        }
                        // Normale Datei → gekappter Textextrakt
                        // Audio: Sprach-Transkription direkt beim Senden ausführen
                        isAudioAttachment(att) -> {
                            val audioFile = AttachmentStore.findAttachmentFile(context, att.fileName)?.takeIf { it.exists() }
                            if (audioFile != null) {
                                val audioSummary = withContext(Dispatchers.IO) {
                                    com.example.jarviz.audio.AudioFileTranscriber.transcribeAndGetSummary(context, audioFile)
                                }
                                val capped = audioSummary.take(minOf(MAX_CHARS_PER_FILE, fileBudget))
                                if (capped.isNotEmpty()) {
                                    inlineTexts.add(capped)
                                    fileBudget = (fileBudget - capped.length).coerceAtLeast(0)
                                }
                            }
                        }
                        else -> {
                            val extract = cappedFileExtract(att, fileBudget)
                            if (extract != null) {
                                if (AttachmentStore.isAudioAttachment(att)) {
                                    inlineTexts.add(extract)
                                } else {
                                    inlineTexts.add("[📄 Datei \"${att.originalName}\":]\n$extract")
                                }
                                fileBudget = (fileBudget - extract.length).coerceAtLeast(0)
                            }
                        }
                    }
                }

                val fileTexts = inlineTexts.joinToString("\n\n")
                val parts = listOfNotNull(
                    last.text.takeIf { it.isNotBlank() },
                    fileTexts.takeIf { it.isNotBlank() }
                )
                val finalText = parts.joinToString("\n\n")
                if (finalText.isNotBlank() || runtimeImages.isNotEmpty()) {
                    ctx.add(last.copy(text = finalText, runtimeImages = runtimeImages, attachments = emptyList()))
                }
            } else if (last.text.isNotBlank()) {
                ctx.add(last)
            }
        }

        if (toolInstructions.isNotBlank()) {
            // Einzelne System-Anleitung ganz vorne: konsistenter Systemkontext für jedes Modell.
            ctx.add(0, ChatMessage(text = toolInstructions.trim(), isUser = false, senderName = "System"))
        }
        return ctx
    }

    /** true, wenn der Anhang ein PDF ist (Mime-Typ oder Endung). */
    private fun isPdfAttachment(att: Attachment): Boolean =
        att.mimeType?.contains("pdf", ignoreCase = true) == true ||
            att.originalName.endsWith(".pdf", ignoreCase = true)

    /** true, wenn der Anhang eine Audio-Datei ist (Mime-Typ oder Endung). */
    private fun isAudioAttachment(att: Attachment): Boolean =
        AttachmentStore.isAudioAttachment(att)

    /**
     * Gekappter Text eines Datei-Anhangs für den Prompt. Nutzt ausschließlich
     * [AttachmentStore.promptTextFor] — das schließt Binärformate ohne Extrakt
     * automatisch aus (keine rohen Bytes im Kontext).
     */
    private fun cappedFileExtract(att: Attachment, remainingBudget: Int): String? {
        if (remainingBudget <= 0) return null
        return AttachmentStore.promptTextFor(context, att, minOf(MAX_CHARS_PER_FILE, remainingBudget))
            ?.trim()
            ?.ifBlank { null }
    }

    /** Encodiert ein Bitmap als JPEG-Base64 (NO_WRAP) — für PDF-Seitenbilder in runtimeImages. */
    private fun bitmapToJpegBase64(bitmap: android.graphics.Bitmap): String {
        val stream = java.io.ByteArrayOutputStream()
        bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, stream)
        bitmap.recycle()
        return android.util.Base64.encodeToString(stream.toByteArray(), android.util.Base64.NO_WRAP)
    }

    private fun formatBytes(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(java.util.Locale.getDefault(), "%.1f KB", bytes / 1024.0)
        else -> String.format(java.util.Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))
    }

    /**
     * Führt einen einzelnen Tool-Call aus und wrapped das Ergebnis strukturiert in einen Record.
     */
    private suspend fun executeToolCall(call: ParsedToolCall, toolContext: ToolContext): ToolCallRecord {
        val startedAt = System.currentTimeMillis()
        val tool = ToolRegistry.getTool(call.tag)

        if (tool == null) {
            Log.w(TAG, "Tool <${call.tag}> nicht registriert")
            return ToolCallRecord(
                tag = call.tag,
                args = call.jsonContent,
                status = ToolCallStatus.SKIPPED,
                result = "Tool nicht verfügbar",
                startedAt = startedAt,
                finishedAt = System.currentTimeMillis()
            )
        }

        // Sicherheits-Gate: Stufe 0 läuft immer. Stufen 1/2 nur im Modus
        // "Immer erlauben" — sonst bekommt der Nutzer hier einen Freigabe-Dialog
        // (Erlauben / Ablehnen / Immer erlauben). Bei Ablehnung wird das Tool
        // nicht ausgeführt und das Modell soll es nicht erneut versuchen.
        if (!ToolSecurityManager.allowsWithoutPrompt(context, tool)) {
            val decision = ToolSecurityManager.requestApproval(context, tool)
            // Nur bei ausdrücklicher Ablehnung verwerfen — ALLOW_ONCE UND ALWAYS_ALLOW
            // sind beide Erlaubnisse (Always-Allow setzt den Modus bereits in requestApproval).
            if (decision == ToolApprovalDecision.DENY) {
                Log.w(TAG, "Tool <${call.tag}> vom Nutzer abgelehnt (Sicherheitsstufe ${tool.securityLevel.level})")
                return ToolCallRecord(
                    tag = call.tag,
                    args = call.jsonContent,
                    status = ToolCallStatus.SKIPPED,
                    result = "Vom Nutzer abgelehnt: Sicherheitsstufe ${tool.securityLevel.level} (${tool.securityLevel.label}). Rufe dieses Werkzeug NICHT erneut auf.",
                    startedAt = startedAt,
                    finishedAt = System.currentTimeMillis()
                )
            }
        }

        if (call.jsonArgs == null) {
            // Kaputtes JSON der KI: korrigierende Fehlermeldung ans Modell zurückgeben,
            // damit die KI ihren Fehler im nächsten Durchlauf merkt und korrigiert.
            Log.w(TAG, "Ungültige Argumente für Tool <${call.tag}>: ${call.jsonContent}")
            return ToolCallRecord(
                tag = call.tag,
                args = call.jsonContent,
                status = ToolCallStatus.ERROR,
                result = ToolArgs.invalidArgsFeedback(call.tag),
                startedAt = startedAt,
                finishedAt = System.currentTimeMillis()
            )
        }

        return try {
            val result = tool.execute(call.jsonArgs, toolContext)
            Log.d(TAG, "Tool <${call.tag}> OK (Länge ${result.length})")
            ToolCallRecord(
                tag = call.tag,
                args = call.jsonContent,
                status = ToolCallStatus.SUCCESS,
                result = result,
                startedAt = startedAt,
                finishedAt = System.currentTimeMillis()
            )
        } catch (e: Exception) {
            Log.e(TAG, "Tool <${call.tag}> fehlgeschlagen", e)
            ToolCallRecord(
                tag = call.tag,
                args = call.jsonContent,
                status = ToolCallStatus.ERROR,
                result = e.message ?: e.javaClass.simpleName,
                startedAt = startedAt,
                finishedAt = System.currentTimeMillis()
            )
        }
    }

    /**
     * Fasst alle Daten-Tool-Ergebnisse einer Iteration zu einer sauberen Kontext-Nachricht zusammen.
     */
    private fun buildToolResultContext(records: List<ToolCallRecord>): String {
        val sb = StringBuilder()
        var hasError = false
        for (record in records) {
            sb.append("[Suchergebnis <${record.tag}>]:\n")
            if (record.status == ToolCallStatus.SUCCESS) {
                val res = record.result.orEmpty().take(1200)
                sb.append(res)
            } else {
                hasError = true
                sb.append("Fehler (${record.status}): ${record.result}")
            }
            sb.append("\n\n")
        }
        if (hasError) {
            sb.append(
                "WICHTIGE ANWEISUNG: Mindestens ein Tool-Aufruf war fehlerhaft (siehe oben). " +
                "Korrigiere die Argumente zu gültigem JSON mit genau diesem Format und wiederhole den Aufruf: " +
                "<tool>{\"${ToolArgs.CANONICAL_KEY}\":\"...\"}</tool>"
            )
        } else {
            sb.append(
                "WICHTIGE ANWEISUNG: Beantworte die Frage des Nutzers auf Basis dieser Suchergebnisse SOFORT, kurz und präzise (maximal 2-3 Sätze). Gib direkt die gesuchte Information an."
            )
        }
        return sb.toString()
    }

    private fun upsertAiMessage(session: ChatSession, msg: ChatMessage) {
        synchronized(session.messages) {
            val index = session.messages.indexOfFirst { it.id == msg.id }
            if (index != -1) {
                session.messages[index] = msg
            } else {
                session.messages.add(msg)
            }
        }
    }

    /**
     * Merkt sich den aktuell aktiven State-Tag für die Anzeige im Verlauf
     * (kleines Feld an der AI-Message, analog zu Tool-Cards). Doppelt wird nie
     * geloggt — pro Nachricht wird jeder gewechselte State nur einmal angezeigt.
     */
    private fun recordStateChange(appliedStateTags: MutableList<String>) {
        val currentTag = ThinkModeState.activeTag
        if (currentTag !in appliedStateTags) {
            appliedStateTags.add(currentTag)
        }
    }

    /**
     * Entfernt eine sich wiederholende Überlappung am Anfang von [continuation]:
     * Falls [continuation] mit Text beginnt, der bereits am Ende von [baseText] steht
     * (z. B. weil das Modell bei wiederholtem "Fortsetzen" das letzte Satzende noch einmal
     * ausgibt), wird dieser überlappende Prefix entfernt, sodass sich Text nicht doppelt anfügt.
     * Sucht nur bis zu [MAX_OVERLAP_LEN] Zeichen, um die Performance zu begrenzen.
     */
    private fun stripContinuationOverlap(baseText: String, continuation: String): String {
        if (continuation.isBlank() || baseText.isBlank()) return continuation
        val maxLen = minOf(baseText.length, continuation.length, MAX_OVERLAP_LEN)
        var overlap = 0
        for (len in 1..maxLen) {
            if (baseText.endsWith(continuation.substring(0, len))) {
                overlap = len
            }
        }
        return continuation.substring(overlap)
    }

    private companion object {
        /** Maximale Überlappungslänge, die geprüft wird (ausreichend für ein bis zwei wiederholte Sätze). */
        const val MAX_OVERLAP_LEN = 300
    }

    private fun sanitizeTitle(raw: String): String {
        val noTools = ToolCallParser.removeToolCalls(raw)
        val clean = noTools
            .replace(Regex("""<[^>]*>"""), "")
            .trim(' ', ',', ':', '"', '\'', '`', '-', '.', '!', '<', '>')
            .take(40)
        return clean.ifBlank { "Chat" }
    }

    private fun generateSimulationInitialTitle(prompt: String): String {
        val clean = prompt.trim()
            .replace(Regex("""^(hallo|hi|hey|guten tag|bitte|kannst du|kannst du mir|wie|was|warum|wo|wer|welche|welcher|welches)\b""", RegexOption.IGNORE_CASE), "")
            .trim(' ', '?', '!', '.', ',', ':', ';', '-')

        val target = clean.ifBlank { prompt.trim() }
        if (target.isBlank()) return "Neuer Chat"

        val words = target.split(Regex("""\s+""")).take(5)
        var title = words.joinToString(" ")
        if (title.length > 35) {
            title = title.substring(0, 35).trimEnd()
        }
        val formatted = title.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        return sanitizeTitle(formatted)
    }
}