package com.example.jarvis.domain.usecase

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.annotation.RequiresApi
import com.example.jarvis.AppState
import com.example.jarvis.ChatMessage
import com.example.jarvis.ChatSession
import com.example.jarvis.ChatUiState
import com.example.jarvis.ModelManager
import com.example.jarvis.NotificationHelper
import com.example.jarvis.SessionManager
import com.example.jarvis.tools.ToolCallParser
import com.example.jarvis.tools.ToolContext
import com.example.jarvis.tools.ToolPromptBuilder
import com.example.jarvis.tools.ToolRegistry
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * UseCase für das Senden einer Nachricht an die KI.
 * Steuert Orchestrierung zwischen ChatSession, Tool Calling Pipeline, ModelManager und SessionManager.
 */
class SendMessageUseCase @Inject constructor(
    private val modelManager: ModelManager,
    private val sessionManager: SessionManager,
    @ApplicationContext private val context: Context
) {

    private val TAG = "SendMessageUseCase"
    private val MAX_TOOL_ITERATIONS = 5

    @RequiresApi(Build.VERSION_CODES.N)
    suspend fun execute(
        scope: CoroutineScope,
        currentSession: ChatSession,
        text: String,
        onSessionUpdated: () -> Unit,
        onUiStateUpdate: (ChatUiState) -> Unit,
        initialUiState: ChatUiState
    ) {
        if (text.isBlank()) return

        fun safeGetMessages(): List<ChatMessage> {
            return synchronized(currentSession.messages) {
                currentSession.messages.toList()
            }
        }

        // 1. Nutzernachricht hinzufügen
        val userMsg = ChatMessage(text = text, isUser = true, senderName = "Du")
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

        val userMessageCount = safeGetMessages().count { it.isUser }
        val isFirstMessage = (currentSession.title == "Neuer Chat" || currentSession.title == "Chat") && userMessageCount == 1

        // 2. Verbindungstest
        val activeModelName = modelManager.getLocalModelName() ?: "Simulations-KI"
        val errorMsg = "Das ausgewählte Modell ($activeModelName) ist nicht erreichbar. Bitte wähle ein anderes Modell aus."
        try {
            val connectionResult = modelManager.testCurrentEngine()
            if (connectionResult.isFailure) {
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(context, errorMsg, Toast.LENGTH_LONG).show()
                }
                onUiStateUpdate(initialUiState.copy(
                    activeSession = currentSession,
                    chatHistory = safeGetMessages(),
                    isLoading = false,
                    showModelSelectionSheet = true,
                    modelUnreachableError = errorMsg,
                    pendingAutoResendPrompt = text
                ))
                return
            }
        } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(context, errorMsg, Toast.LENGTH_LONG).show()
            }
            onUiStateUpdate(initialUiState.copy(
                activeSession = currentSession,
                chatHistory = safeGetMessages(),
                isLoading = false,
                showModelSelectionSheet = true,
                modelUnreachableError = errorMsg,
                pendingAutoResendPrompt = text
            ))
            return
        }

        // 3. System-Prompt mit Tool-Dokumentation erstellen
        val toolInstructions = ToolPromptBuilder.buildInstructions(includeTitleInstruction = isFirstMessage)

        val allMessages = safeGetMessages()
        val pastMessages = if (allMessages.size > 1) allMessages.dropLast(1) else emptyList()
        val latestUserMessage = allMessages.lastOrNull()

        val workingContextMessages = mutableListOf<ChatMessage>()

        // Vergangene Nachrichten bereinigt von alten Tool-Tags in den LLM-Kontext einfügen,
        // damit die KI nicht durch alte Tool-Calls aus früheren Antworten verwirrt wird:
        for (msg in pastMessages) {
            if (!msg.isUser && msg.senderName != "System") {
                val cleanHistoryText = ToolCallParser.removeToolCalls(msg.text)
                workingContextMessages.add(msg.copy(text = cleanHistoryText.ifBlank { msg.text }))
            } else {
                workingContextMessages.add(msg)
            }
        }
        if (latestUserMessage != null) {
            workingContextMessages.add(latestUserMessage)
        }

        if (toolInstructions.isNotBlank()) {
            val existingSysIndex = workingContextMessages.indexOfFirst { !it.isUser && it.senderName == "System" }
            if (existingSysIndex != -1) {
                val sysMsg = workingContextMessages[existingSysIndex]
                workingContextMessages[existingSysIndex] = sysMsg.copy(text = sysMsg.text + toolInstructions)
            } else {
                workingContextMessages.add(0, ChatMessage(text = toolInstructions, isUser = false, senderName = "System"))
            }
        }

        val toolContext = ToolContext(
            sessionId = currentSession.id,
            modelName = activeModelName,
            onTitleUpdated = { newTitle ->
                currentSession.title = newTitle
                currentSession.lastUpdated = System.currentTimeMillis()
                sessionManager.updateSession(currentSession)
                onSessionUpdated()
                onUiStateUpdate(initialUiState.copy(
                    activeSession = currentSession.copy(),
                    chatHistory = safeGetMessages()
                ))
            }
        )

        // 4. Streaming & Inline Tool Calling Schleife
        var aiMsg = ChatMessage(text = "", isUser = false, senderName = "KI ($activeModelName)")
        var iterationCount = 0
        var previousTurnsText = ""
        val executedTagMatches = mutableSetOf<String>()

        try {
            while (iterationCount < MAX_TOOL_ITERATIONS) {
                iterationCount++
                Log.d(TAG, "--- Starte ReAct-Iteration $iterationCount/$MAX_TOOL_ITERATIONS ---")
                var accumulatedText = ""
                var accumulatedThought = ""

                modelManager.chatStream(workingContextMessages).collect { event ->
                    if (event.chunk.isNotEmpty()) {
                        accumulatedText += event.chunk
                    }
                    if (event.thinking.isNotEmpty()) {
                        accumulatedThought += event.thinking
                    }

                    val fullDisplayText = if (previousTurnsText.isNotBlank()) {
                        if (accumulatedText.isNotBlank()) "$previousTurnsText\n\n$accumulatedText" else previousTurnsText
                    } else {
                        accumulatedText
                    }

                    aiMsg = aiMsg.copy(
                        text = fullDisplayText,
                        thought = accumulatedThought.ifBlank { null }
                    )

                    synchronized(currentSession.messages) {
                        val index = currentSession.messages.indexOfFirst { it.id == aiMsg.id }
                        if (index != -1) {
                            currentSession.messages[index] = aiMsg
                        } else {
                            currentSession.messages.add(aiMsg)
                        }
                    }

                    onUiStateUpdate(initialUiState.copy(
                        activeSession = currentSession.copy(),
                        chatHistory = safeGetMessages(),
                        isLoading = true
                    ))
                }

                Log.d(TAG, "Iteration $iterationCount beendet. Stream-Text:\n$accumulatedText")

                // Am Ende des jeweiligen Streams Tool-Calls analysieren
                val parsedCalls = ToolCallParser.parseAllToolCalls(accumulatedText)
                val executableCalls = parsedCalls.filter { it.jsonArgs != null }

                Log.d(TAG, "Gefundene Tool-Calls in Iteration $iterationCount: ${executableCalls.map { it.tag }}")

                if (executableCalls.isEmpty()) {
                    Log.d(TAG, "Keine executable Tool-Calls in Iteration $iterationCount -> Beende Schleife")
                    break
                }

                var hasExecutedDataTool = false
                var hasExecutedTitleTool = false

                for (call in executableCalls) {
                    if (executedTagMatches.contains(call.fullMatchedText)) {
                        Log.d(TAG, "Tool-Call <${call.tag}> '${call.fullMatchedText}' bereits ausgeführt -> überspringe")
                        continue
                    }
                    executedTagMatches.add(call.fullMatchedText)

                    val tool = ToolRegistry.getTool(call.tag)
                    if (tool != null && call.jsonArgs != null) {
                        Log.d(TAG, "Führe Tool <${call.tag}> aus mit Args: ${call.jsonArgs}")

                        if (call.tag == "set:title") {
                            try {
                                tool.execute(call.jsonArgs, toolContext)
                                hasExecutedTitleTool = true
                                Log.d(TAG, "Action-Tool set:title erfolgreich ausgeführt")
                            } catch (e: Exception) {
                                Log.e(TAG, "Fehler beim Ausführen von set:title", e)
                            }
                        } else {
                            val result = try {
                                tool.execute(call.jsonArgs, toolContext)
                            } catch (e: Exception) {
                                "Fehler beim Ausführen des Tools <${call.tag}>: ${e.message}"
                            }

                            Log.d(TAG, "Tool-Rückgabewert für <${call.tag}> (Länge ${result.length}):\n$result")

                            workingContextMessages.add(
                                ChatMessage(
                                    text = accumulatedText,
                                    isUser = false,
                                    senderName = "KI"
                                )
                            )
                            workingContextMessages.add(
                                ChatMessage(
                                    text = "[Web-Suchergebnisse für <${call.tag}>]:\n$result\n\nWICHTIG: Verwende diese Informationen, um die Frage des Nutzers DIREKT, KONKRET und IN EIGENEN WORTEN zu beantworten (z.B. genaue Temperatur und Wetterlage). Liste KEINE Links, URLs oder Such-Auszüge wörtlich auf!",
                                    isUser = false,
                                    senderName = "System"
                                )
                            )

                            if (accumulatedText.isNotBlank()) {
                                previousTurnsText = if (previousTurnsText.isNotBlank()) "$previousTurnsText\n\n$accumulatedText" else accumulatedText
                            }

                            hasExecutedDataTool = true
                            break
                        }
                    } else {
                        Log.w(TAG, "Tool <${call.tag}> ist in ToolRegistry nicht registriert!")
                    }
                }

                if (!hasExecutedDataTool) {
                    // Falls im 1. Turn nur set:title ausgeführt wurde und die KI noch keine inhaltliche Antwort/Websuche geliefert hat:
                    val isQueryRequiringAnswer = text.contains("wetter", ignoreCase = true) ||
                            text.contains("morgen", ignoreCase = true) ||
                            text.contains("heute", ignoreCase = true) ||
                            text.contains("suche", ignoreCase = true) ||
                            text.contains("news", ignoreCase = true) ||
                            text.contains("nachrichten", ignoreCase = true) ||
                            accumulatedText.isBlank() ||
                            accumulatedText.length < 50

                    if (hasExecutedTitleTool && iterationCount == 1 && isQueryRequiringAnswer) {
                        Log.d(TAG, "Title gesetzt, aber keine inhaltliche Antwort/Websuche -> Fordere KI auf, Websuche auszuführen und zu antworten")
                        workingContextMessages.add(
                            ChatMessage(
                                text = accumulatedText,
                                isUser = false,
                                senderName = "KI"
                            )
                        )
                        workingContextMessages.add(
                            ChatMessage(
                                text = "[System]: Du hast den Titel der Chat-Sitzung gesetzt. Führe nun falls nötig eine Websuche mit <web:search>{\"query\":\"...\"}</web:search> durch und beantworte die Frage des Nutzers vollständig.",
                                isUser = false,
                                senderName = "System"
                            )
                        )
                        if (accumulatedText.isNotBlank()) {
                            previousTurnsText = if (previousTurnsText.isNotBlank()) "$previousTurnsText\n\n$accumulatedText" else accumulatedText
                        }
                        continue
                    }

                    Log.d(TAG, "Keine neuen Daten-Tools in Iteration $iterationCount ausgeführt -> Beende Schleife")
                    break
                }
            }

            // Automatischer Fallback-Titel, falls die KI nach der 1. Nachricht keinen Titel gesetzt hat
            if (currentSession.title == "Neuer Chat" || currentSession.title == "Chat") {
                val fallbackTitle = generateFallbackTitle(text)
                if (fallbackTitle.isNotBlank()) {
                    currentSession.title = fallbackTitle
                    Log.d(TAG, "Fallback-Titel automatisch gesetzt: '$fallbackTitle'")
                }
            }

            // Stream beenden & Session speichern
            currentSession.lastUpdated = System.currentTimeMillis()
            sessionManager.updateSession(currentSession)
            onSessionUpdated()

            onUiStateUpdate(initialUiState.copy(
                activeSession = currentSession.copy(),
                chatHistory = safeGetMessages(),
                isLoading = false
            ))

            val shouldNotify = !AppState.isAppInForeground || AppState.currentActiveSessionId != currentSession.id
            if (shouldNotify) {
                NotificationHelper.showChatFinishedNotification(context, currentSession)
            }

        } catch (e: kotlinx.coroutines.CancellationException) {
            if (aiMsg.text.isNotBlank() || !aiMsg.thought.isNullOrBlank()) {
                synchronized(currentSession.messages) {
                    val index = currentSession.messages.indexOfFirst { it.id == aiMsg.id }
                    if (index != -1) {
                        currentSession.messages[index] = aiMsg
                    } else {
                        currentSession.messages.add(aiMsg)
                    }
                }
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
            if (aiMsg.text.isBlank() && aiMsg.thought.isNullOrBlank()) {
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
            synchronized(currentSession.messages) {
                val index = currentSession.messages.indexOfFirst { it.id == aiMsg.id }
                if (index != -1) {
                    currentSession.messages[index] = aiMsg
                } else {
                    currentSession.messages.add(aiMsg)
                }
            }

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
    }

    private fun generateFallbackTitle(prompt: String): String {
        val clean = prompt.trim()
            .replace(Regex("""^(hallo|hi|hey|guten tag|bitte|kannst du|kannst du mir|wie|was|warum|wo|wer|welche|welcher|welches)\b""", RegexOption.IGNORE_CASE), "")
            .trim(' ', '?', '!', '.', ',', ':', ';', '-')

        val target = clean.ifBlank { prompt.trim() }
        if (target.isBlank()) return "Chat"

        val words = target.split(Regex("""\s+""")).take(5)
        var title = words.joinToString(" ")
        if (title.length > 35) {
            title = title.substring(0, 35).trimEnd()
        }
        return title.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
}
