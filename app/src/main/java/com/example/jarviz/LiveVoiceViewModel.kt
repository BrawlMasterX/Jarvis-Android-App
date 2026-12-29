package com.example.jarviz

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jarviz.audio.LiveSttManager
import com.example.jarviz.audio.TtsPlayer
import com.example.jarviz.domain.toolcall.ToolCallRecord
import com.example.jarviz.domain.usecase.SendMessageUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Phasen des Live-Redemodus — steuern Orb-Animation, Statuszeile und Mikrofon. */
enum class LiveVoicePhase { IDLE, LISTENING, THINKING, SPEAKING, ERROR }

/** Aggregierter UI-Zustand des Live-Redemodus. */
data class LiveVoiceUiState(
    val phase: LiveVoicePhase = LiveVoicePhase.IDLE,
    /** Live-Mitlauf des Gesprochenen (Google Partial-Results). */
    val userPartial: String = "",
    /** Der zuletzt verstandene Satz des Nutzers. */
    val lastUserText: String? = null,
    /** Der gerade gestreamte Antworttext der KI (wächst satzweise). */
    val aiStreamText: String = "",
    /** Tool-Calls der laufenden Antwort — werden NUR angezeigt, nie vorgelesen. */
    val toolCalls: List<ToolCallRecord> = emptyList(),
    val errorMessage: String? = null,
    val modelName: String? = null
)

/**
 * Herzstück des Live-Redemodus (ChatGPT/Gemini-Style):
 *
 *  1. [LiveSttManager] lauscht kontinuierlich mit Googles eingebauter Spracherkennung.
 *  2. Jeder erkannte finale Satz wird über [SendMessageUseCase] an das Modell gesendet —
 *     dieselbe Pipeline wie im normalen Chat: VOLLER TOOL-ZUGRIIFF (Tool-Loop,
 *     Denk-Modus, State-Tags), Persistenz als echter Chat im Session-Drawer.
 *  3. Die KI redet WHILE sie schreibt: Sobald ein ganzer Satz im Stream vollständig ist,
 *     wird er per TtsPlayer (USAGE_ASSISTANT = "KI-Assistent"-Audio) eingereiht —
 *     nie halbe Sätze. Tool-Calls werden bewusst NIE ausgesprochen, nur angezeigt.
 *  4. Während die KI spricht ist das Mikrofon stumm (kein Echo); wenn der letzte Satz
 *     verklungen ist, hört Jarviz automatisch weiter.
 */
@HiltViewModel
class LiveVoiceViewModel @Inject constructor(
    private val modelManager: ModelManager,
    private val sessionManager: SessionManager,
    private val sendMessageUseCase: SendMessageUseCase,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    companion object {
        private const val TAG = "LiveVoiceViewModel"
        /** Sicherheits-Deadline, nach der wir das Mikrofon unabhängig vom TTS-Queue-Stand öffnen. */
        private const val QUEUE_DRAIN_TIMEOUT_MS = 20_000L
    }

    private val _uiState = MutableStateFlow(LiveVoiceUiState())
    val uiState: StateFlow<LiveVoiceUiState> = _uiState.asStateFlow()

    private val liveStt = LiveSttManager(appContext)

    /**
     * Die Session des laufenden Redemodus — wird von [SendMessageUseCase] persistiert.
     * Entweder eine VORHANDENE Chat-Session (Fortsetzung) oder ein neuer Chat
     * ("Live-Gespräch"), der nach dem Beenden im Session-Drawer auftaucht.
     */
    private var liveSession: ChatSession? = null

    /** ID der laufenden Live-Session — fürs "Beenden → im Chat landen". */
    val liveSessionId: String?
        get() = liveSession?.id

    private var generationJob: Job? = null
    private var pendingSentenceCount = 0
    private var sentenceCounter = 0

    /** Satzerkennung pro Antwort: bereits verarbeiteter Text + bereits gesprochene Satzanzahl. */
    private var processedTurnText = ""
    private var spokenSentenceCount = 0
    private var pendingRemainder = ""
    /** Startzeit der laufenden Nutzerrunde — filtert die RICHTIGE AI-Antwort aus der History. */
    private var turnStartTime = 0L

    init {
        liveStt.onFinalResult = ::onUserUtterance
        viewModelScope.launch {
            liveStt.partialText.collect { partial ->
                _uiState.update { it.copy(userPartial = partial) }
            }
        }
        viewModelScope.launch {
            liveStt.error.collect { error ->
                if (error != null) {
                    _uiState.update { it.copy(errorMessage = error) }
                }
            }
        }
        _uiState.update { it.copy(modelName = modelManager.currentModel.value.name) }
    }

    /**
     * Öffnet die Live-Sitzung: startet das Zuhören und verdrahtet das TTS-Queue-Callback.
     * @param sessionId vorhandene Session, die per Stimme FORTGESETZT werden soll;
     *                  null = neuer Chat ("Live-Gespräch").
     */
    fun startLiveSession(sessionId: String? = null) {
        TtsPlayer.setUtteranceDoneListener(appContext) { onSentenceFinished() }
        liveSession = sessionId?.let { sessionManager.getSession(it) }
            ?: ChatSession(initialTitle = "Live-Gespräch")
        _uiState.update { it.copy(phase = LiveVoicePhase.LISTENING, errorMessage = null) }
        liveStt.start()
    }

    /** Beendet die Live-Sitzung sauber (Activity.onDestroy). */
    fun endLiveSession() {
        generationJob?.cancel()
        generationJob = null
        liveSession = null
        liveStt.destroy()
        TtsPlayer.setUtteranceDoneListener(appContext, null)
        TtsPlayer.stop()
        resetTurnTracking()
        _uiState.update { it.copy(phase = LiveVoicePhase.IDLE, userPartial = "", aiStreamText = "", toolCalls = emptyList()) }
    }

    // MARK: - Eingabe

    private fun onUserUtterance(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        Log.d(TAG, "Nutzer spricht: $text")

        val session = liveSession ?: ChatSession(initialTitle = "Live-Gespräch").also { liveSession = it }
        resetTurnTracking()
        turnStartTime = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                phase = LiveVoicePhase.THINKING,
                lastUserText = text,
                userPartial = "",
                aiStreamText = "",
                toolCalls = emptyList(),
                errorMessage = null
            )
        }

        // Echo-Schutz: solange die KI antwortet/spricht, wird nicht zugehört.
        liveStt.setMuted(true)

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            try {
                // DIE VOLLE Chat-Pipeline: Tool-Loop, Denk-Modus, Persistenz — wie im Hauptchat.
                sendMessageUseCase.execute(
                    scope = viewModelScope,
                    currentSession = session,
                    text = text,
                    onSessionUpdated = { /* Drawer wird ohnehin bei onResume neu geladen */ },
                    onUiStateUpdate = { newState -> handleUseCaseState(newState) },
                    initialUiState = ChatUiState(),
                    // Im Redemodus keine "Chat fertig"-Benachrichtigung.
                    suppressCompletionNotification = true
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Live-Nachricht fehlgeschlagen", e)
                _uiState.update {
                    it.copy(
                        phase = LiveVoicePhase.ERROR,
                        errorMessage = "Jarviz konnte nicht antworten: ${e.message}"
                    )
                }
                liveStt.setMuted(false)
                delay(1200)
                if (_uiState.value.phase == LiveVoicePhase.ERROR) {
                    _uiState.update { it.copy(phase = LiveVoicePhase.LISTENING, errorMessage = null) }
                }
            }
        }
    }

    // MARK: - Streaming → satzweises Vorlesen + Tool-Anzeige

    private fun handleUseCaseState(state: ChatUiState) {
        // Die AI-Antwort der AKTUELLEN Runde: letzte Nicht-Nutzer-Nachricht, die nach
        // Rundenbeginn erstellt wurde (sonst würde die VORHERIGE Antwort fälschlich
        // erneut verarbeitet und vorgelesen).
        val aiMsg = state.chatHistory.lastOrNull { !it.isUser && it.timestamp >= turnStartTime }
        if (aiMsg != null) {
            // Tool-Calls werden NUR angezeigt (nie vorgelesen). aiMsg.text enthält
            // bereits bereinigten Text (Tool-Calls/Denk-Blöcke sind raus).
            _uiState.update { it.copy(toolCalls = aiMsg.toolCalls) }

            // Effektiver Antworttext: ab Iteration 2 liegt der Text in postToolText.
            val effective = aiMsg.postToolText?.takeIf { it.isNotBlank() } ?: aiMsg.text
            processStreamedText(effective)
            _uiState.update { it.copy(aiStreamText = effective) }
        }

        // Modell nicht erreichbar → SendMessageUseCase hat den Fehler im State abgelegt.
        state.modelUnreachableError?.let { error ->
            _uiState.update {
                it.copy(phase = LiveVoicePhase.ERROR, errorMessage = error, toolCalls = emptyList())
            }
            liveStt.setMuted(false)
            return
        }

        // Generierung fertig → Rest vorlesen, dann Mikrofon wieder öffnen.
        if (!state.isLoading) {
            generationJob = null
            val remainder = cleanForSpeech(pendingRemainder.trim())
            if (remainder.isNotBlank()) {
                pendingSentenceCount++
                TtsPlayer.speakSentence(appContext, remainder, "JarvizLiveSentence-${sentenceCounter++}")
            }
            pendingRemainder = ""
            viewModelScope.launch { waitForQueueDrainThenListen() }
        }
    }

    /**
     * Zerlegt den (monoton wachsenden) Stream-Text in abgeschlossene Sätze und reiht
     * nur NEU fertig gewordene Sätze in die TTS-Queue ein. Springt eine neue
     * Tool-Loop-Iteration den Text neu auf (postToolText), wird von vorne getrackt.
     */
    private fun processStreamedText(effectiveText: String) {
        if (!effectiveText.startsWith(processedTurnText)) {
            // Neuer Abschnitt (neue Iteration oder neue Turn): Tracking zurücksetzen.
            processedTurnText = ""
            spokenSentenceCount = 0
        }
        processedTurnText = effectiveText

        val (completed, rest) = splitCompletedSentences(effectiveText)
        pendingRemainder = rest
        if (completed.size > spokenSentenceCount) {
            val newSentences = completed.drop(spokenSentenceCount)
            spokenSentenceCount = completed.size
            newSentences.forEach { sentence ->
                val spoken = cleanForSpeech(sentence)
                if (spoken.isNotBlank()) {
                    pendingSentenceCount++
                    TtsPlayer.speakSentence(appContext, spoken, "JarvizLiveSentence-${sentenceCounter++}")
                }
            }
        }
    }

    /**
     * Wartet (pollend, mit Deadline) bis alle eingereihten Sätze verklungen sind —
     * danach geht das Mikrofon automatisch wieder auf.
     */
    private suspend fun waitForQueueDrainThenListen() {
        val deadline = System.currentTimeMillis() + QUEUE_DRAIN_TIMEOUT_MS
        while (pendingSentenceCount > 0 && System.currentTimeMillis() < deadline) {
            delay(150)
        }
        pendingSentenceCount = 0
        liveStt.setMuted(false)
        _uiState.update { it.copy(phase = LiveVoicePhase.LISTENING) }
    }

    private fun onSentenceFinished() {
        if (pendingSentenceCount > 0) pendingSentenceCount--
    }

    private fun resetTurnTracking() {
        processedTurnText = ""
        spokenSentenceCount = 0
        pendingRemainder = ""
    }

    // MARK: - Helpers

    /**
     * Zerlegt den Buffer in vollständig abgeschlossene Sätze + Rückstand.
     * Ein Satz gilt als komplett, wenn ein Satzende (. ! ? …) vom Space/Trennung
     * darauf gefolgt wird oder eine doppelte Leerzeile steht.
     */
    private fun splitCompletedSentences(text: String): Pair<List<String>, String> {
        val boundary = Regex("""[.!?…]+\s|\n\s*\n""")
        val completed = mutableListOf<String>()
        var last = 0
        for (match in boundary.findAll(text)) {
            val sentence = text.substring(last, match.range.first).trim()
            if (sentence.isNotEmpty()) completed.add(sentence)
            last = match.range.last + 1
        }
        return completed to text.substring(last)
    }

    /** Entfernt Markdown-Artefakte, damit die Sprachausgabe sauber bleibt. */
    private fun cleanForSpeech(text: String): String {
        return text
            .replace(Regex("[*_#`~>|]"), "")
            .replace(Regex("\\[(.*?)\\]\\((.*?)\\)"), "$1")
            .trim()
    }

    override fun onCleared() {
        super.onCleared()
        endLiveSession()
    }
}