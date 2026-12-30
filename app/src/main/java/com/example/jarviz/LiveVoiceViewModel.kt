package com.example.jarviz

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jarviz.audio.BargeInDetector
import com.example.jarviz.audio.LiveSttManager
import com.example.jarviz.audio.TtsPlayer
import com.example.jarviz.domain.toolcall.ToolCallRecord
import com.example.jarviz.domain.usecase.ChatTitleGenerator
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
import kotlinx.coroutines.withTimeoutOrNull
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
    val modelName: String? = null,
    /** Barge-In aktiv (Schalter: Tipp auf den Orb im Live-UI oder Live-Einstellungen). */
    val bargeInEnabled: Boolean = false,
    /** Titel der laufenden Live-Unterhaltung (wird automatisch per KI generiert). */
    val sessionTitle: String = "Live-Gespräch"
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
        /** Maximale Wartezeit auf die Abbruch-Persistenz der unterbrochenen Generierung (Barge-In). */
        private const val BARGE_IN_JOIN_TIMEOUT_MS = 3_000L
        /** Trennzeichen-Regex für Klauseln & Sätze (Komma, Punkt, Fragezeichen, etc.). */
        private val CLAUSE_DELIMITER_REGEX = Regex("""[,:;!?.…—\n]+\s|\n\s*\n""")
    }

    private val _uiState = MutableStateFlow(LiveVoiceUiState())
    val uiState: StateFlow<LiveVoiceUiState> = _uiState.asStateFlow()

    private val liveStt = LiveSttManager(appContext)
    /**
     * Dedizierter Low-Latency AudioRecord-VAD (ChatGPT-Voice-Stil) für zuverlässiges
     * Barge-In während laufender KI-Sprachausgabe. Läuft nur, solange die KI aktiv ist
     * und Barge-In eingeschaltet ist — währenddessen ist [liveStt] stummgeschaltet.
     */
    private val bargeInDetector = BargeInDetector(
        onSpeechDetected = {
            if (AppSettings.getBargeInEnabled(appContext) && isAiActive) {
                Log.d(TAG, "VAD Barge-In: Nutzer spricht -> KI-Ausgabe sofort stoppen")
                interruptCurrentGeneration()
            }
        }
    )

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
    private var displayedSpokenText = ""
    private var ttsCalibratedThisTurn = false
    /** Startzeit der laufenden Nutzerrunde — filtert die RICHTIGE AI-Antwort aus der History. */
    private var turnStartTime = 0L
    /**
     * Epoch der laufenden Nutzerrunde — wird bei JEDER Nutzerrunde hochgezählt.
     * Callbacks einer abgebrochenen (Barge-In) Generierung mit älterer Epoch werden verworfen.
     */
    private var turnEpoch = 0L
    /** Text aller von der KI in dieser Session gesprochenen Sätze (Basis des Echo-Filters). */
    private val aiSpokenTextBuffer = StringBuilder()
    private val spokenSentencesList = mutableListOf<String>()

    init {
        liveStt.onFinalResult = ::onUserUtterance
        liveStt.onSpeechBegan = null
        viewModelScope.launch {
            liveStt.partialText.collect { partial ->
                // Echo-Filter für Live-Untertitel: Keine eigenen gesprochenen Wörter der KI anzeigen
                if (isAiActive && isEchoOfAi(partial)) {
                    _uiState.update { it.copy(userPartial = "") }
                } else {
                    _uiState.update { it.copy(userPartial = partial) }
                }
            }
        }
        viewModelScope.launch {
            liveStt.error.collect { error ->
                if (error != null) {
                    _uiState.update { it.copy(errorMessage = error) }
                }
            }
        }
        _uiState.update {
            it.copy(
                modelName = modelManager.currentModel.value.name,
                bargeInEnabled = AppSettings.getBargeInEnabled(appContext)
            )
        }
    }

    /**
     * Öffnet die Live-Sitzung: startet das Zuhören und verdrahtet das TTS-Queue-Callback.
     * @param sessionId vorhandene Session, die per Stimme FORTGESETZT werden soll;
     *                  null = neuer Chat ("Live-Gespräch").
     */
    fun startLiveSession(sessionId: String? = null) {
        TtsPlayer.setUtteranceListeners(
            context = appContext,
            onStart = { utteranceId -> onSentenceStarted(utteranceId) },
            onDone = { utteranceId -> onSentenceFinished(utteranceId) }
        )
        val session = sessionId?.let { sessionManager.getSession(it) }
            ?: ChatSession(initialTitle = "Live-Gespräch")
        liveSession = session
        _uiState.update {
            it.copy(
                phase = LiveVoicePhase.LISTENING,
                errorMessage = null,
                sessionTitle = session.title
            )
        }
        liveStt.start()
    }

    /** Beendet die Live-Sitzung sauber (Activity.onDestroy). */
    fun endLiveSession() {
        bargeInDetector.stop()
        generationJob?.cancel()
        generationJob = null
        liveSession = null
        liveStt.destroy()
        TtsPlayer.setUtteranceListeners(appContext, null, null)
        TtsPlayer.stop()
        resetTurnTracking()
        aiSpokenTextBuffer.clear()
        spokenSentencesList.clear()
        _uiState.update { it.copy(phase = LiveVoicePhase.IDLE, userPartial = "", aiStreamText = "", toolCalls = emptyList()) }
    }

    // MARK: - Eingabe

    private fun onUserUtterance(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        Log.d(TAG, "Nutzer spricht: $text")

        val bargeIn = AppSettings.getBargeInEnabled(appContext)
        val aiBusy = isAiActive
        // Echo-Filter: recognition result besteht überwiegend aus der eigenen KI-Stimme → ignorieren.
        if (bargeIn && aiBusy && isEchoOfAi(text)) {
            Log.d(TAG, "Echo der KI — ignoriert: $text")
            return
        }
        // Barge-In: Nutzerwörter unterbrechen die laufende KI-Antwort.
        val interrupted = bargeIn && aiBusy
        val interruptedSpokenCount = if (interrupted) spokenSentenceCount else 0
        val interruptedSince = if (interrupted) turnStartTime else 0L

        val session = liveSession ?: ChatSession(initialTitle = "Live-Gespräch").also { liveSession = it }
        resetTurnTracking()
        turnEpoch++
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

        // SpeechRecognizer während der KI-Ausgabe immer pausieren:
        // - Barge-In AUS: klassischer Echo-Schutz.
        // - Barge-In AN: unser AudioRecord-VAD übernimmt das Mikrofon (kein Echo, kein NO_MATCH).
        liveStt.setMuted(true)
        if (bargeIn) {
            bargeInDetector.start()
        } else {
            bargeInDetector.stop()
        }

        val previousJob = generationJob
        generationJob = null
        previousJob?.cancel()
        val epoch = turnEpoch
        generationJob = viewModelScope.launch {
            if (interrupted) {
                // Deterministisch stoppen: TTS-Stopp → alte Generierung abwarten
                // (Partial-Persistenz wird fertiggestellt) → Antwort truncken + markieren.
                TtsPlayer.stop()
                pendingSentenceCount = 0
                withTimeoutOrNull(BARGE_IN_JOIN_TIMEOUT_MS) { previousJob?.join() }
                truncateInterruptedAiMessage(interruptedSpokenCount, interruptedSince)
            }
            try {
                // DIE VOLLE Chat-Pipeline: Tool-Loop, Denk-Modus, Persistenz — wie im Hauptchat.
                sendMessageUseCase.execute(
                    scope = viewModelScope,
                    currentSession = session,
                    text = text,
                    onSessionUpdated = { /* Drawer wird ohnehin bei onResume neu geladen */ },
                    onUiStateUpdate = { newState -> if (epoch == turnEpoch) handleUseCaseState(newState) },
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
                bargeInDetector.stop()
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
            // HINWEIS: aiStreamText wird bewusst NICHT direkt mit 'effective' überschrieben!
            // Es zeigt im UI exakt nur den Text an, der von der Sprachausgabe vorgelesen wird.
        }

        // Modell nicht erreichbar → SendMessageUseCase hat den Fehler im State abgelegt.
        state.modelUnreachableError?.let { error ->
            _uiState.update {
                it.copy(phase = LiveVoicePhase.ERROR, errorMessage = error, toolCalls = emptyList())
            }
            bargeInDetector.stop()
            liveStt.setMuted(false)
            return
        }

        // Generierung fertig → Rest vorlesen, Titel ggf. generieren, dann Mikrofon wieder öffnen.
        if (!state.isLoading) {
            generationJob = null
            val remainder = cleanForSpeech(pendingRemainder.trim())
            if (remainder.isNotBlank()) {
                recordSpokenWords(remainder)
                pendingSentenceCount++
                val sentenceId = sentenceCounter++
                spokenSentencesList.add(remainder)
                TtsPlayer.speakSentence(appContext, remainder, "JarvizLiveSentence-$sentenceId", currentTtsVolume())
            }
            pendingRemainder = ""
            maybeGenerateTitleForSession()
            viewModelScope.launch { waitForQueueDrainThenListen(turnEpoch) }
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
            displayedSpokenText = ""
            spokenSentencesList.clear()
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
                    recordSpokenWords(spoken)
                    pendingSentenceCount++
                    val sentenceId = sentenceCounter++
                    spokenSentencesList.add(spoken)
                    TtsPlayer.speakSentence(appContext, spoken, "JarvizLiveSentence-$sentenceId", currentTtsVolume())
                }
            }
        }
    }

    /**
     * Wird aufgerufen, wenn TTS mit dem Vorlesen eines neuen Satzes/Klausel beginnt.
     * Aktualisiert den UI-Text exakt synchron zum Vorlesestand.
     */
    private fun onSentenceStarted(utteranceId: String?) {
        if (utteranceId == null || !utteranceId.startsWith("JarvizLiveSentence-")) return
        if (!isAiActive) return
        if (!ttsCalibratedThisTurn && AppSettings.getBargeInEnabled(appContext)) {
            ttsCalibratedThisTurn = true
            bargeInDetector.notifyTtsStarted()
        }
        val idNumber = utteranceId.removePrefix("JarvizLiveSentence-").toIntOrNull() ?: return
        // Satz-Index in der aktuellen Turn ermitteln
        val indexInTurn = idNumber - (sentenceCounter - spokenSentencesList.size)
        if (indexInTurn in spokenSentencesList.indices) {
            val visibleText = spokenSentencesList.take(indexInTurn + 1).joinToString(" ")
            displayedSpokenText = visibleText
            _uiState.update { it.copy(aiStreamText = visibleText) }
        }
    }

    /**
     * Wartet (pollend, mit Deadline) bis alle eingereihten Sätze verklungen sind —
     * danach geht das Mikrofon automatisch wieder auf.
     */
    private suspend fun waitForQueueDrainThenListen(epoch: Long) {
        val deadline = System.currentTimeMillis() + QUEUE_DRAIN_TIMEOUT_MS
        while (pendingSentenceCount > 0 && System.currentTimeMillis() < deadline) {
            delay(150)
            // Neuere Runde gestartet (Barge-In) — dieser Wächter ist überflüssig.
            if (epoch != turnEpoch) return
        }
        if (epoch != turnEpoch) return
        pendingSentenceCount = 0
        bargeInDetector.stop()
        liveStt.setMuted(false)
        _uiState.update { it.copy(phase = LiveVoicePhase.LISTENING) }
    }

    private fun onSentenceFinished(utteranceId: String? = null) {
        if (pendingSentenceCount > 0) pendingSentenceCount--
    }

    private fun resetTurnTracking() {
        processedTurnText = ""
        spokenSentenceCount = 0
        pendingRemainder = ""
        displayedSpokenText = ""
        ttsCalibratedThisTurn = false
        spokenSentencesList.clear()
    }

    /** Schaltet Barge-In um (Sowohl Schalter im Live-UI als auch Einstellungen). */
    fun toggleBargeIn() {
        val enabled = !AppSettings.getBargeInEnabled(appContext)
        AppSettings.setBargeInEnabled(appContext, enabled)
        _uiState.update { it.copy(bargeInEnabled = enabled) }
        if (isAiActive) {
            if (enabled) {
                liveStt.setMuted(true)
                bargeInDetector.start()
            } else {
                bargeInDetector.stop()
            }
        }
    }

    /**
     * Gibt die TTS-Lautstärke zurück: sobald Barge-In aktiv ist, wird die KI-Stimme
     * um ca. -6 dB abgesenkt (Audio Ducking, 0.50f mit AEC / 0.40f ohne AEC).
     * Das halbiert die akustische Echo-Amplitude am Mikrofon, während deine eigene
     * Stimme bei voller Lautstärke sauber durchdringt.
     */
    private fun currentTtsVolume(): Float {
        if (!AppSettings.getBargeInEnabled(appContext)) return 1.0f
        return if (bargeInDetector.isHardwareAecAvailable) 0.50f else 0.40f
    }

    /**
     * Automatische Titelgenerierung gemäß App-Einstellung [AppSettings.getTitleAutoMode].
     */
    private fun maybeGenerateTitleForSession() {
        val mode = AppSettings.getTitleAutoMode(appContext)
        if (mode == TitleAutoMode.NEVER) return
        val session = liveSession ?: return
        val userMsgCount = synchronized(session.messages) { session.messages.count { it.isUser } }
        if (userMsgCount == 0) return
        if (mode == TitleAutoMode.INITIAL && userMsgCount > 1) return

        viewModelScope.launch {
            val result = ChatTitleGenerator.generateTitle(modelManager, session.messages)
            result.onSuccess { newTitle ->
                session.title = newTitle
                session.isInitialSimulationTitle = false
                sessionManager.updateSessionTitle(session.id, newTitle, isInitialSimulationTitle = false)
                _uiState.update { it.copy(sessionTitle = newTitle) }
                Log.d(TAG, "Live-Gespräch Titel generiert: $newTitle")
            }
        }
    }

    /**
     * Spielt die KI gerade (Generierung ODER TTS-Wiedergabe)? Die TTS-Ausgabe
     * läuft oft weiter, nachdem die Generierung fertig ist — genau dann trifft
     * aber das Echo ein, deshalb wird beides geprüft.
     */
    private val isAiActive: Boolean
        get() = generationJob?.isActive == true || pendingSentenceCount > 0 || TtsPlayer.isSpeaking.value

    /**
     * Tipp auf den großen Orb im Live-UI:
     * - Solange die KI aktiv ist: UNTERBRECHEN — egal ob der Schalter an ist
     *   (Antwort stoppt, wird getrimmt + markiert).
     * - Im Ruhezustand: den Barge-In-Schalter umschalten (dieselbe Preference
     *   wie in den Live-Einstellungen).
     */
    fun onOrbTapped() {
        if (isAiActive) {
            interruptCurrentGeneration()
            return
        }
        val enabled = !AppSettings.getBargeInEnabled(appContext)
        AppSettings.setBargeInEnabled(appContext, enabled)
        _uiState.update { it.copy(bargeInEnabled = enabled) }
    }

    /**
     * Sofortige Unterbrechung (per VAD-Barge-In oder Orb-Tipp):
     * 1. AudioRecord-VAD stoppen & Mikrofon synchron freigeben.
     * 2. TTS sofort beenden & SpeechRecognizer unmittelbar öffnen (keine Latenz!).
     * 3. Laufende Generierung abbrechen und getrimmte Antwort im Hintergrund speichern.
     */
    private fun interruptCurrentGeneration() {
        val spokenCount = spokenSentenceCount
        val since = turnStartTime
        turnEpoch++
        resetTurnTracking()
        bargeInDetector.stop()
        TtsPlayer.stop()
        pendingSentenceCount = 0
        val old = generationJob
        generationJob = null
        old?.cancel()
        val epochAfter = turnEpoch

        // Mikrofon sofort für den Nutzer öffnen, ohne auf Disk-Persistenz zu warten.
        liveStt.setMuted(false)
        _uiState.update { it.copy(phase = LiveVoicePhase.LISTENING, userPartial = "") }

        viewModelScope.launch {
            withTimeoutOrNull(BARGE_IN_JOIN_TIMEOUT_MS) { old?.join() }
            // Mittlerweile eine neuere Runde gestartet? Dann verwaltet diese ihren Zustand.
            if (epochAfter != turnEpoch) return@launch
            truncateInterruptedAiMessage(spokenCount, since)
        }
    }

    /** Gesprochene Wörter/Sätze für den Echo-Filter merken (session-weit). */
    private fun recordSpokenWords(text: String) {
        if (text.isBlank()) return
        aiSpokenTextBuffer.append(" ").append(text)
        if (aiSpokenTextBuffer.length > 8000) {
            aiSpokenTextBuffer.delete(0, 4000)
        }
    }

    // MARK: - Barge-In

    /**
     * Präziser Echo-Filter (Sequenz- & N-Gram-Abgleich):
     * Prüft, ob der vom STT erkannte Text eine durchgehende Sequenz des von der KI
     * vorgelesenen Textes ist. Verhindert Fehlalarme bei normalen Nutzersätzen
     * ("Stop", "Warte", "Kannst du das noch mal erklären?") zuverlässig.
     */
    private fun isEchoOfAi(text: String): Boolean {
        val normUser = text.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
        if (normUser.length < 3) return false
        val normAi = aiSpokenTextBuffer.toString().lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
        if (normAi.isBlank()) return false

        // 1. Exakte Substring-Prüfung (z. B. "ich kann dir gerne dabei helfen")
        if (normAi.contains(normUser)) return true

        // 2. 3-Wort-N-Gram-Prüfung für leicht abweichend/verzerrt erkannte Lautsprecher-Ausgaben
        val uWords = normUser.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (uWords.size < 3) return false

        val ngrams = (0..uWords.size - 3).map { i -> "${uWords[i]} ${uWords[i + 1]} ${uWords[i + 2]}" }
        val matches = ngrams.count { ngram -> normAi.contains(ngram) }
        return matches.toFloat() / ngrams.size >= 0.5f
    }



    /**
     * Trunkt die unterbrochene KI-Antwort auf den tatsächlich gesprochenen Teil und
     * speichert die Session dauerhaft auf Disk, damit der Verlauf und der Kontext
     * für die nächste Runde exakt an der Unterbrechung enden.
     */
    private fun truncateInterruptedAiMessage(spokenCount: Int, sinceTimestamp: Long) {
        val session = liveSession ?: return
        val msgIndex = session.messages.indexOfLast { !it.isUser && it.timestamp >= sinceTimestamp }
        if (msgIndex < 0) return
        val msg = session.messages[msgIndex]
        val source = msg.postToolText?.takeIf { it.isNotBlank() } ?: msg.text
        val truncatedByCount = buildSpokenTextSoFar(source, spokenCount)
        val textToKeep = if (truncatedByCount.isNotBlank()) truncatedByCount else displayedSpokenText
        val marked = if (textToKeep.isNotBlank()) {
            "$textToKeep …(vom Nutzer unterbrochen)"
        } else {
            "(vom Nutzer unterbrochen)"
        }
        val updatedMsg = msg.copy(text = marked, postToolText = null)
        session.messages[msgIndex] = updatedMsg
        sessionManager.updateSession(session)
        _uiState.update { it.copy(aiStreamText = marked) }
        Log.d(TAG, "Barge-In: KI-Antwort getrimmt und dauerhaft gespeichert: $marked")
    }

    private fun buildSpokenTextSoFar(text: String, clauseCount: Int): String {
        if (clauseCount <= 0) return ""
        var count = 0
        for (match in CLAUSE_DELIMITER_REGEX.findAll(text)) {
            count++
            if (count >= clauseCount) return text.take(match.range.last + 1).trim()
        }
        return text.trim()
    }

    // MARK: - Helpers

    /**
     * Zerlegt den Buffer in vollständig abgeschlossene Sätze + Rückstand.
     * Ein Satz gilt als komplett, wenn ein Satzende (. ! ? …) vom Space/Trennung
     * darauf gefolgt wird oder eine doppelte Leerzeile steht.
     */
    private fun splitCompletedSentences(text: String): Pair<List<String>, String> {
        val completed = mutableListOf<String>()
        var last = 0
        for (match in CLAUSE_DELIMITER_REGEX.findAll(text)) {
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