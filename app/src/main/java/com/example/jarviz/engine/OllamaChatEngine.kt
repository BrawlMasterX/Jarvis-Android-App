package com.example.jarviz.engine

import android.util.Log
import com.example.jarviz.ChatMessage
import com.example.jarviz.tools.ThinkModeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicReference

data class OllamaLoadedModelDetails(
    val name: String,
    val model: String,
    val expiresAt: String?,
    val remainingSeconds: Int
)

/**
 * ChatEngine-Implementierung für Ollama und alle OpenAI-kompatiblen Server/Gateways.
 *
 * Unterstützte Ziel-Typen (wird automatisch über Kandidaten-Endpunkte erkannt):
 *  - Ollama nativ:            http://host:11434           (Endpunkte /api/chat, /api/generate)
 *  - OpenAI-kompatibel:       http://host:port/v1         (Endpunkt /v1/chat/completions)
 *  - Gateways/Tailscale:      beliebige Basis-URL mit oder ohne Pfad-Suffix
 *
 * Think-Steuerung (wichtig für das Verständnis des "think"-Flags im Payload):
 *  1. [ThinkModeState] ist ein globaler State-Handler. Ob überhaupt gedacht werden darf,
 *     entscheidet [enableThinking] (Capability des Modells aus den Modell-Einstellungen).
 *  2. Pro Nutzernachricht beginnt der Denkmodus INAKTIV ([ThinkModeState.resetForNewUserMessage]).
 *     Die erste Anfrage einer Nachricht enthält deshalb "think": false.
 *  3. Schreibt das Modell selbst den State-Tag <think:active> in seine Antwort, erkannt
 *     [com.example.jarviz.domain.usecase.SendMessageUseCase] das live und löst eine
 *     weitere Loop-Iteration aus — DIESE Anfrage enthält dann "think": true.
 *     Der State wirkt nie über Nachrichtengrenzen hinweg (bewusstes Design).
 */
class OllamaChatEngine(
    private val rawUrl: String,
    private val modelName: String? = null,
    private val apiKey: String? = null,
    enableThinking: Boolean = false
) : ChatEngine {

    private val TAG = "OllamaChatEngine"

    init {
        // Capability des Modells an den globalen State-Handler melden.
        // ACHTUNG: Jedes Konstrukt dieser Engine überschreibt den globalen State!
        // Deshalb gibt es KEINE Wegwerf-Instanzen nur für Hilfslogik mehr
        // (siehe Companion-Objekt: cleanBaseUrl() ist eine pure Funktion).
        ThinkModeState.setModelSupportsThinking(enableThinking)
    }

    /**
     * Ermittelt die bereinigte Basis-URL des Ollama-Servers ohne Pfadsuffixe wie /api/chat, /v1 etc.
     * Delegiert an die pure Companion-Funktion [OllamaChatEngine.cleanBaseUrl].
     */
    private fun getCleanBaseUrl(): String = cleanBaseUrl(rawUrl)

    /**
     * Erstellt eine Liste von Kandidaten-Endpunkten für Chat-Anfragen.
     */
    private fun getCandidateUrls(): List<String> {
        val trimmed = rawUrl.trim()
        val cleanBase = getCleanBaseUrl()

        val candidates = mutableListOf<String>()

        if (trimmed.endsWith("/api/chat", ignoreCase = true) ||
            trimmed.endsWith("/v1/chat/completions", ignoreCase = true) ||
            trimmed.endsWith("/api/generate", ignoreCase = true)) {
            candidates.add(trimmed)
        }

        candidates.add("$cleanBase/api/chat")
        candidates.add("$cleanBase/v1/chat/completions")
        candidates.add("$cleanBase/api/generate")

        return candidates.distinct()
    }

    /**
     * Prüft, ob es sich um einen reinen Netzwerk-/Socket-Verbindungsfehler handelt.
     * Bei solchen Fehlern schlagen alle weiteren Kandidaten auf demselben Host fehl —
     * die Kandidaten-Schleife bricht dann sofort ab (kein blockierender Timeout-Kaskaden-Effekt).
     */
    private fun isSocketOrNetworkFailure(e: Exception): Boolean {
        return e is SocketTimeoutException ||
                e is ConnectException ||
                e is UnknownHostException ||
                e is NoRouteToHostException ||
                e is SocketException
    }

    /**
     * Formatiert Socket- und Netzwerkfehler in eine verständliche, handlungsrelevante Fehlermeldung.
     *
     * WICHTIG (Bugfix): Diese Methode darf KEINE Wegwerf-Instanz von [OllamaChatEngine]
     * erzeugen — der Konstruktor setzt [ThinkModeState] global (Capability + State-Reset).
     * Die URL-Bereinigung erfolgt deshalb über die pure Funktion [OllamaChatEngine.cleanBaseUrl].
     */
    private fun formatNetworkException(e: Exception, targetUrl: String = ""): Exception {
        // Pure Funktion: keine Engine-Instanziierung, keine Seiteneffekte auf ThinkModeState!
        val cleanBase = if (targetUrl.isNotBlank()) {
            cleanBaseUrl(targetUrl)
        } else {
            getCleanBaseUrl()
        }
        val hostAndPort = try {
            val uri = URI(cleanBase)
            val host = uri.host ?: cleanBase
            val port = if (uri.port != -1) ":${uri.port}" else ""
            "$host$port"
        } catch (_: Exception) {
            cleanBase
        }

        val port = OllamaChatEngine.extractPort(cleanBase)

        return when (e) {
            is SocketTimeoutException -> {
                Exception(
                    "Zeitüberschreitung bei Verbindung zu $hostAndPort. " +
                    "Stelle sicher, dass Ollama läuft, OLLAMA_HOST=0.0.0.0 gesetzt ist " +
                    "und die Firewall Port $port freigibt. " +
                    "Unter Android 16+ zusätzlich prüfen: App-Berechtigungen → 'Nearby devices' " +
                    "(Lokales Netzwerk) erlauben, sonst blockiert das System alle LAN-Verbindungen.", e
                )
            }
            is ConnectException -> {
                Exception(
                    "Verbindung verweigert zu $hostAndPort. " +
                    "Kein Server aktiv unter dieser Adresse. Prüfe, ob Ollama gestartet ist und auf 0.0.0.0 lauscht.", e
                )
            }
            is UnknownHostException -> {
                Exception(
                    "Host '$hostAndPort' konnte nicht aufgelöst werden. Bitte überprüfe die Server-Adresse.", e
                )
            }
            is NoRouteToHostException -> {
                Exception(
                    "Keine Route zu $hostAndPort. Stelle sicher, dass Smartphone und Server im selben WLAN/Netzwerk sind.", e
                )
            }
            else -> {
                val msg = e.message ?: e.javaClass.simpleName
                Exception("Verbindungsfehler zu $hostAndPort: $msg", e)
            }
        }
    }

    /**
     * Löst den effektiven Modellnamen auf. Falls kein Name angegeben ist oder "default" übergeben wurde,
     * wird per GET /api/tags auf dem Ollama-Server das erste verfügbare Modell abgefragt.
     */
    private suspend fun resolveEffectiveModel(): String = withContext(Dispatchers.IO) {
        val givenModel = modelName?.trim()
        if (!givenModel.isNullOrBlank() && !givenModel.equals("default", ignoreCase = true)) {
            return@withContext givenModel
        }

        val cleanBase = getCleanBaseUrl()
        var socketFailure: Exception? = null

        // 1. Abfrage über Ollama Native API /api/tags
        try {
            val tagsUrl = URL("$cleanBase/api/tags")
            val conn = (tagsUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 15000
                setRequestProperty("User-Agent", "JarvizAndroid/1.0")
                if (!apiKey.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
                }
            }
            if (conn.responseCode in 200..299) {
                val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(responseText)
                val modelsArray = json.optJSONArray("models")
                if (modelsArray != null && modelsArray.length() > 0) {
                    val firstModelObj = modelsArray.optJSONObject(0)
                    val resolvedName = firstModelObj?.optString("name")
                        ?: firstModelObj?.optString("model")
                    if (!resolvedName.isNullOrBlank()) {
                        Log.i(TAG, "Modell automatisch über /api/tags ermittelt: $resolvedName")
                        return@withContext resolvedName
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Automatische Ermittlung des Modells über /api/tags fehlgeschlagen: ${e.message}")
            if (isSocketOrNetworkFailure(e)) {
                socketFailure = e
            }
        }

        // Falls bereits der Socket-Aufbau fehlschlug, ist der Server offline/nicht erreichbar.
        // Vermeide einen zweiten blockierenden Timeout auf /v1/models.
        socketFailure?.let { throw formatNetworkException(it, rawUrl) }

        // 2. Abfrage über OpenAI API /v1/models
        try {
            val modelsUrl = URL("$cleanBase/v1/models")
            val conn = (modelsUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 15000
                setRequestProperty("User-Agent", "JarvizAndroid/1.0")
                if (!apiKey.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
                }
            }
            if (conn.responseCode in 200..299) {
                val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(responseText)
                val dataArray = json.optJSONArray("data")
                if (dataArray != null && dataArray.length() > 0) {
                    val firstModelObj = dataArray.optJSONObject(0)
                    val resolvedName = firstModelObj?.optString("id")
                    if (!resolvedName.isNullOrBlank()) {
                        Log.i(TAG, "Modell automatisch über /v1/models ermittelt: $resolvedName")
                        return@withContext resolvedName
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Automatische Ermittlung des Modells über /v1/models fehlgeschlagen: ${e.message}")
        }

        throw Exception(
            "Kein Modell verfügbar: Der Server $cleanBase lieferte keine Modellliste. " +
                "Bitte wähle ein Modell aus oder lade eines."
        )
    }

    /**
     * Baut die Stop-Sequenzen für die Anfrage: Jede Generierung stoppt exakt nach einem
     * vollständigen Tool-Call (Schließ-Tag), damit der Tool-Loop deterministisch
     * "Tool-Call -> App führt aus -> erzwungene neue Eingabe mit Ergebnis" ablauft.
     * Denken/Reasoning ist zusätzlich über "think": false hart ausgeschaltet.
     */
    private fun buildStopSequences(): JSONArray {
        val stops = JSONArray()
        // HINWEIS: Tool-Schließ-Tags (</$tag>) werden BEWUSST NICHT in die Server-Stop-Sequenzen
        // eingetragen! Grund: Der Server (Ollama / OpenAI API) schneidet Stop-Sequenzen
        // serverseitig aus dem Antwort-Stream ab. Dadurch käme beim Client nur das
        // Eröffnungs-Tag (<tag>) ohne Schließ-Tag an und der Tool-Call würde scheitern.
        // Das Stoppen der Generierung übernimmt stattdessen das clientseitige Hard-Stop in
        // SendMessageUseCase, sobald das Schließ-Tag im Stream empfangen wird.
        return stops
    }

    /**
     * Baut das JSON Payload für Ollama (/api/chat, /v1/chat/completions oder /api/generate).
     */
    internal fun buildJsonPayload(
        messages: List<ChatMessage>,
        stream: Boolean,
        effectiveModel: String,
        isGenerateEndpoint: Boolean = false,
        endpointUrl: String = ""
    ): JSONObject {
        val payload = JSONObject()
        payload.put("model", effectiveModel)
        payload.put("stream", stream)

        // Denken/Reasoning wird über den globalen ThinkModeState gesteuert:
        // Nur wenn das Modell Thinking unterstützt UND der Denk-Modus-State aktiv ist,
        // geht "think": true. Ollama native erhält den obersten "think"-Schlüssel;
        // OpenAI-kompatible Server bekommen "reasoning_effort" weiter unten.
        val thinkEnabled = ThinkModeState.modelSupportsThinking && ThinkModeState.thinkModeActive
        Log.d(TAG, "think-Flag für Request: $thinkEnabled (Modell kann Thinking: ${ThinkModeState.modelSupportsThinking}, State aktiv: ${ThinkModeState.thinkModeActive})")
        payload.put("think", thinkEnabled)

        val options = JSONObject()

        val isOpenAiEndpoint = endpointUrl.contains("/v1/chat/completions", ignoreCase = true)
        val stops = buildStopSequences()
        if (isOpenAiEndpoint) {
            payload.put("stop", stops)
            if (!thinkEnabled) {
                payload.put("reasoning_effort", "none")
            }
        } else {
            options.put("stop", stops)
            payload.put("options", options)
        }

        if (isGenerateEndpoint) {
            val promptText = messages.joinToString("\n") { msg ->
                val role = if (msg.isUser) "User" else "Assistant"
                "$role: ${msg.text}"
            }
            payload.put("prompt", promptText)
        } else {
            val jsonArray = JSONArray()
            for (msg in messages) {
                val msgObj = JSONObject()
                val role = when {
                    msg.isUser -> "user"
                    msg.senderName == "System" || msg.senderName.startsWith("Tool") -> "system"
                    else -> "assistant"
                }
                msgObj.put("role", role)
                if (msg.runtimeImages.isNotEmpty()) {
                    if (isOpenAiEndpoint) {
                        // OpenAI-kompatibel: content wird zu einem Array aus Text- und Bild-Parts.
                        val parts = JSONArray()
                        if (msg.text.isNotBlank()) {
                            parts.put(JSONObject().put("type", "text").put("text", msg.text))
                        }
                        for (b64 in msg.runtimeImages) {
                            parts.put(JSONObject()
                                .put("type", "image_url")
                                .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$b64")))
                        }
                        msgObj.put("content", parts)
                    } else {
                        // Ollama nativ: "images"-Feld mit Base64-Strings (ohne data:-Präfix).
                        msgObj.put("content", msg.text)
                        msgObj.put("images", JSONArray(msg.runtimeImages))
                    }
                } else {
                    msgObj.put("content", msg.text)
                }
                jsonArray.put(msgObj)
            }
            payload.put("messages", jsonArray)
        }
        return payload
    }

    /**
     * Einheitliche Verbindungokonfiguration für alle POST-Anfragen.
     */
    private fun openConnection(urlStr: String): HttpURLConnection {
        return (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 300000 // 5 Minuten Timeout für das Laden großer Modelle in den VRAM
            doInput = true
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "text/event-stream, application/json")
            setRequestProperty("User-Agent", "JarvizAndroid/1.0")
            if (!apiKey.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
            }
        }
    }

    private fun readErrorText(connection: HttpURLConnection): String {
        return try {
            connection.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    /**
     * Gemeinsame Anfrage-Logik für [generateResponse] und [generateResponseStream]:
     * probiert die Kandidaten-Endpunkte der Reihe nach ab und liefert jedes Event an [onEvent].
     */
    private suspend fun performChatRequest(
        messages: List<ChatMessage>,
        effectiveModel: String,
        activeConnection: AtomicReference<HttpURLConnection?>? = null,
        onEvent: suspend (ChatStreamEvent) -> Unit
    ): Unit = withContext(Dispatchers.IO) {
        val candidates = getCandidateUrls()
        var lastException: Exception? = null
        var success = false

        for (candidateUrl in candidates) {
            var connection: HttpURLConnection? = null
            try {
                Log.d(TAG, "Chat-Anfrage an $candidateUrl (Modell: $effectiveModel)")
                val isGenerate = candidateUrl.endsWith("/api/generate", ignoreCase = true)
                val payload = buildJsonPayload(messages, stream = true, effectiveModel, isGenerateEndpoint = isGenerate, endpointUrl = candidateUrl)

                connection = openConnection(candidateUrl)
                activeConnection?.set(connection)
                connection.outputStream.use { os ->
                    os.write(payload.toString().toByteArray(Charsets.UTF_8))
                    os.flush()
                }

                val responseCode = connection.responseCode
                if (responseCode in 200..299) {
                    success = true
                    BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { reader ->
                        var line: String?
                        while (reader.readLine().also { line = it } != null) {
                            val event = parseEventFromLine(line!!) ?: continue
                            // WICHTIG: Auch reine Denken-Events (chunk leer, thinkingChunk gefüllt)
                            // weiterreichen — sonst geht der gesamte Denkprozess verloren.
                            if (event.chunk.isNotEmpty() || event.thinkingChunk.isNotEmpty()) {
                                onEvent(event)
                            }
                        }
                    }
                    break
                } else if (responseCode == 404 && candidates.size > 1) {
                    val errorText = readErrorText(connection)
                    Log.w(TAG, "Kandidatin $candidateUrl lieferte 404 ($errorText), nächster Kandidat")
                    continue
                } else {
                    val errorText = readErrorText(connection)
                    throw Exception("HTTP $responseCode (${connection.responseMessage}): $errorText")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Fehler bei Anfrage an $candidateUrl (Modell: $effectiveModel)", e)
                lastException = e
                // Bei Socket-/Netzwerkfehlern schlagen alle weiteren Kandidaten auf demselben Host fehl.
                if (isSocketOrNetworkFailure(e)) {
                    break
                }
            } finally {
                connection?.disconnect()
                activeConnection?.set(null)
            }
        }

        if (!success) {
            throw lastException?.let { formatNetworkException(it, rawUrl) }
                ?: Exception("Verbindung zu $rawUrl fehlgeschlagen")
        }
    }

    override suspend fun generateResponse(messages: List<ChatMessage>): String = withContext(Dispatchers.IO) {
        val responseBuilder = StringBuilder()
        performChatRequest(messages, resolveEffectiveModel()) { event ->
            if (event.chunk.isNotEmpty()) {
                responseBuilder.append(event.chunk)
            }
        }
        val result = responseBuilder.toString()
        if (result.isBlank()) {
            throw Exception("Modell hat eine leere Antwort geliefert.")
        }
        result
    }

    override fun generateResponseStream(messages: List<ChatMessage>): Flow<ChatStreamEvent> = callbackFlow {
        // Halte die aktuelle HTTP-Verbindung, damit awaitClose {} sie bei Collector-
        // Abbruch schließen kann (ein blockierter readLine würde sonst die IO-Session
        // bis zum Server-Ende blockieren).
        val activeConnection = AtomicReference<HttpURLConnection?>(null)
        try {
            performChatRequest(messages, resolveEffectiveModel(), activeConnection) { event ->
                // Suspending send() statt trySend(): bei langsamem Collector werden
                // keine Events still verworfen (Rückgabe wird nicht mehr ignoriert).
                send(event)
            }
            close()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            close(e)
        }
        awaitClose {
            activeConnection.get()?.disconnect()
        }
    }.flowOn(Dispatchers.IO)

    private fun parseEventFromLine(line: String): ChatStreamEvent? {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return null
        val jsonStr = if (trimmed.startsWith("data: ")) trimmed.removePrefix("data: ").trim() else trimmed
        if (jsonStr == "[DONE]") return null

        return try {
            val json = JSONObject(jsonStr)

            // Falls der Server ein Error-Objekt im Stream meldet
            if (json.has("error")) {
                val errMessage = json.optString("error", "Unbekannter Server-Fehler")
                Log.e(TAG, "Fehler im Ollama Stream-Event empfangen: $errMessage")
                return ChatStreamEvent(chunk = " [Fehler: $errMessage]")
            }

            // 1. Direkt geliefertes Feld "chunk" oder "content"
            var textContent = json.optString("chunk", "").ifEmpty { json.optString("content", "") }
            // Denkprozess: Ollama nativ liefert "thinking", OpenAI-kompatible
            // Server oft "reasoning_content", "reasoning" oder "thought".
            var thinkingContent = json.optString("thinking", "")
                .ifEmpty { json.optString("reasoning_content", "") }
                .ifEmpty { json.optString("reasoning", "") }
                .ifEmpty { json.optString("thought", "") }

            // 2. Ollama /api/chat Format: {"message": {"content": "...", "thinking": "..."}}
            if (json.has("message")) {
                val msgObj = json.optJSONObject("message")
                if (msgObj != null) {
                    if (textContent.isEmpty() && msgObj.has("content")) {
                        textContent = msgObj.optString("content", "")
                    }
                    if (thinkingContent.isEmpty()) {
                        thinkingContent = msgObj.optString("thinking", "")
                            .ifEmpty { msgObj.optString("reasoning_content", "") }
                            .ifEmpty { msgObj.optString("reasoning", "") }
                            .ifEmpty { msgObj.optString("thought", "") }
                    }
                }
            }

            // 3. Ollama /api/generate Format: {"response": "..."}
            if (textContent.isEmpty() && json.has("response")) {
                textContent = json.optString("response", "")
            }

            // 4. OpenAI /v1/chat/completions Format: {"choices": [{"delta": {"content": "...", "reasoning_content": "..."}}]}
            if (json.has("choices")) {
                val choices = json.optJSONArray("choices")
                if (choices != null && choices.length() > 0) {
                    val choice = choices.optJSONObject(0)
                    if (choice != null) {
                        val deltaObj = choice.optJSONObject("delta")
                        if (deltaObj != null) {
                            if (textContent.isEmpty() && deltaObj.has("content")) {
                                textContent = deltaObj.optString("content", "")
                            }
                            if (thinkingContent.isEmpty()) {
                                thinkingContent = deltaObj.optString("reasoning_content", "")
                                    .ifEmpty { deltaObj.optString("thinking", "") }
                                    .ifEmpty { deltaObj.optString("reasoning", "") }
                                    .ifEmpty { deltaObj.optString("thought", "") }
                            }
                        }
                        if (textContent.isEmpty()) {
                            val text = choice.optString("text", "")
                            if (text.isNotEmpty()) textContent = text
                        }
                    }
                }
            }

            if (textContent.isNotEmpty() || thinkingContent.isNotEmpty()) {
                ChatStreamEvent(chunk = textContent, thinkingChunk = thinkingContent)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        val cleanBase = getCleanBaseUrl()

        // Endpunkte für Verbindungstest in präferierter Reihenfolge
        val testEndpoints = listOf(
            "$cleanBase/api/tags",
            "$cleanBase/v1/models",
            "$cleanBase/"
        ).distinct()

        var lastHttpResponseError: String? = null
        var lastException: Exception? = null

        for (endpointUrl in testEndpoints) {
            try {
                val url = URL(endpointUrl)
                val connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 15000
                    setRequestProperty("User-Agent", "JarvizAndroid/1.0")
                    if (!apiKey.isNullOrBlank()) {
                        setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
                    }
                }

                val responseCode = connection.responseCode
                if (responseCode in 200..299) {
                    val responseText = connection.inputStream.bufferedReader().use { it.readText() }

                    if (endpointUrl.endsWith("/api/tags", ignoreCase = true)) {
                        val json = JSONObject(responseText)
                        val modelsArray = json.optJSONArray("models")
                        val modelNames = mutableListOf<String>()
                        if (modelsArray != null) {
                            for (i in 0 until modelsArray.length()) {
                                val m = modelsArray.optJSONObject(i)
                                val name = m?.optString("name") ?: m?.optString("model")
                                if (!name.isNullOrBlank()) modelNames.add(name)
                            }
                        }
                        val modelSummary = if (modelNames.isNotEmpty()) {
                            "Verfügbare Modelle: ${modelNames.joinToString(", ")}"
                        } else {
                            "Server erreichbar"
                        }
                        Log.d(TAG, "testConnection /api/tags erfolgreich: $modelSummary")
                        return@withContext Result.success("Ollama online ($modelSummary)")
                    } else if (endpointUrl.endsWith("/v1/models", ignoreCase = true)) {
                        val json = JSONObject(responseText)
                        val dataArray = json.optJSONArray("data")
                        val modelNames = mutableListOf<String>()
                        if (dataArray != null) {
                            for (i in 0 until dataArray.length()) {
                                val m = dataArray.optJSONObject(i)
                                val name = m?.optString("id") ?: m?.optString("name")
                                if (!name.isNullOrBlank()) modelNames.add(name)
                            }
                        }
                        val modelSummary = if (modelNames.isNotEmpty()) {
                            "Verfügbare Modelle: ${modelNames.joinToString(", ")}"
                        } else {
                            "Server erreichbar"
                        }
                        Log.d(TAG, "testConnection /v1/models erfolgreich: $modelSummary")
                        return@withContext Result.success("OpenAI-Server online ($modelSummary)")
                    } else {
                        Log.d(TAG, "testConnection root erfolgreich: HTTP $responseCode - $responseText")
                        return@withContext Result.success("Server erreichbar: ${responseText.trim()}")
                    }
                } else {
                    val errorText = try { connection.errorStream?.bufferedReader()?.use { it.readText() } ?: "" } catch (e: Exception) { "" }
                    Log.w(TAG, "testConnection Endpunkt $endpointUrl lieferte HTTP $responseCode: $errorText")
                    lastHttpResponseError = "HTTP $responseCode (${connection.responseMessage})"
                }
            } catch (e: Exception) {
                Log.w(TAG, "testConnection Fehler bei $endpointUrl: ${e.message}")
                lastException = e
                // Bei einem Socket-/Netzwerk-Verbindungsfehler schlagen auch andere Pfade auf demselben Host fehl.
                // Breche sofort ab und liefere eine verständliche Diagnose.
                if (isSocketOrNetworkFailure(e)) {
                    val formatted = formatNetworkException(e, cleanBase)
                    Log.e(TAG, "Verbindungstest abgebrochen wegen Netzwerkfehler: ${formatted.message}")
                    return@withContext Result.failure(formatted)
                }
            }
        }

        if (lastHttpResponseError != null) {
            return@withContext Result.failure(Exception("Server erreichbar, aber HTTP-Antwort fehlerhaft: $lastHttpResponseError"))
        }

        val finalException = lastException?.let { formatNetworkException(it, cleanBase) }
            ?: Exception("Verbindung zu $cleanBase fehlgeschlagen.")
        return@withContext Result.failure(finalException)
    }

    /**
     * Entspricht "ollama ps": Fragt ab, welche Modelle aktuell im VRAM/RAM des Ollama-Servers geladen sind.
     */
    suspend fun checkLoadedModels(): List<String> = withContext(Dispatchers.IO) {
        val details = getLoadedModelsDetails()
        details.map { it.name }
    }

    /**
     * Detaillierte Abfrage der geladenen Modelle via Ollama GET /api/ps inklusive expires_at Timestamp.
     */
    suspend fun getLoadedModelsDetails(): List<OllamaLoadedModelDetails> = withContext(Dispatchers.IO) {
        val cleanBase = getCleanBaseUrl()
        try {
            val url = URL("$cleanBase/api/ps")
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", "JarvizAndroid/1.0")
                if (!apiKey.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
                }
            }
            if (connection.responseCode in 200..299) {
                val responseText = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(responseText)
                val modelsArray = json.optJSONArray("models")
                val loadedList = mutableListOf<OllamaLoadedModelDetails>()
                if (modelsArray != null) {
                    for (i in 0 until modelsArray.length()) {
                        val m = modelsArray.optJSONObject(i) ?: continue
                        val name = m.optString("name").ifBlank { m.optString("model") }
                        val model = m.optString("model").ifBlank { name }
                        val expiresAt = if (m.has("expires_at") && !m.isNull("expires_at")) m.optString("expires_at") else null
                        val remSec = parseExpiresAtToRemainingSeconds(expiresAt) ?: -1
                        if (name.isNotBlank()) {
                            loadedList.add(OllamaLoadedModelDetails(name, model, expiresAt, remSec))
                        }
                    }
                }
                return@withContext loadedList
            }
        } catch (e: Exception) {
            Log.w(TAG, "Fehler bei GET /api/ps Abfrage: ${e.message}")
        }
        emptyList()
    }

    /**
     * Lädt ein Ollama-Modell über POST /api/generate mit leerem Prompt und keep_alive vorab in den VRAM/RAM.
     */
    suspend fun preloadModel(targetModel: String? = null, keepAlive: String = "5m"): Boolean = withContext(Dispatchers.IO) {
        val modelToPreload = targetModel ?: this@OllamaChatEngine.modelName
        if (modelToPreload.isNullOrBlank()) return@withContext false
        val cleanBase = getCleanBaseUrl()
        try {
            val url = URL("$cleanBase/api/generate")
            val payload = JSONObject().apply {
                put("model", modelToPreload)
                put("prompt", "")
                put("keep_alive", keepAlive)
                put("stream", false)
            }
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10000
                readTimeout = 30000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("User-Agent", "JarvizAndroid/1.0")
                if (!apiKey.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
                }
            }
            connection.outputStream.use { os ->
                os.write(payload.toString().toByteArray(Charsets.UTF_8))
            }
            val code = connection.responseCode
            Log.d(TAG, "Ollama preload model '$modelToPreload' response: $code")
            return@withContext code in 200..299
        } catch (e: Exception) {
            Log.e(TAG, "Fehler beim Vorladen des Ollama-Modells '$modelToPreload'", e)
            return@withContext false
        }
    }

    fun isModelMatch(target: String, loadedName: String): Boolean {
        val t = target.trim().lowercase()
        val l = loadedName.trim().lowercase()
        if (t == l) return true
        if ("$t:latest" == l) return true
        if (t == "$l:latest") return true
        // Tag-Vergleich nur, wenn eine Seite OHNE Tag ist: haben beide Seiten einen Tag,
        // gilt exakter Vergleich (llama3:8b darf nicht auf llama3:70b matchen).
        if (t.substringBefore(":") == l.substringBefore(":") &&
            (!t.contains(":") || !l.contains(":"))) return true
        return false
    }

    private fun parseExpiresAtToRemainingSeconds(expiresAtStr: String?): Int? {
        if (expiresAtStr.isNullOrBlank()) return null
        try {
            val instant = try {
                java.time.Instant.parse(expiresAtStr)
            } catch (_: Exception) {
                java.time.OffsetDateTime.parse(expiresAtStr).toInstant()
            }
            val diffMs = instant.toEpochMilli() - System.currentTimeMillis()
            return maxOf(0L, diffMs / 1000L).toInt()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse expires_at '$expiresAtStr'", e)
            return null
        }
    }

    companion object {
        /**
         * PRURE FUNKTION (keine Instanziierung!): Prüft, ob die App in einem echten
         * Android-Emulator ausgeführt wird. Schließt echte Hardware (Qualcomm, Exynos,
         * MediaTek, Kirin) zuverlässig aus.
         */
        fun isEmulator(): Boolean {
            return try {
                val hardware = android.os.Build.HARDWARE ?: ""
                val model = android.os.Build.MODEL ?: ""
                val product = android.os.Build.PRODUCT ?: ""
                val fingerprint = android.os.Build.FINGERPRINT ?: ""

                hardware.contains("goldfish") ||
                        hardware.contains("ranchu") ||
                        model.contains("google_sdk") ||
                        model.contains("Emulator") ||
                        model.contains("Android SDK built for x86") ||
                        product.contains("sdk_gphone") ||
                        product.contains("google_sdk") ||
                        (fingerprint.startsWith("generic") &&
                                !hardware.contains("qcom") &&
                                !hardware.contains("exynos") &&
                                !hardware.contains("mtk") &&
                                !hardware.contains("kirin"))
            } catch (_: Throwable) {
                false
            }
        }

        /**
         * PRURE FUNKTION (keine Instanziierung!): Bereinigt eine rohe Server-URL zur
         * Basis-URL ohne Pfadsuffixen (/api/chat, /v1, /api/generate, /api/tags, /v1/models).
         * Fügt im Emulator die 10.0.2.2-Übersetzung hinzu und liefert bei leerer URL
         * ein sinnvolles Fallback (http://10.0.2.2:11434 bzw. http://localhost:11434).
         */
        fun cleanBaseUrl(rawUrl: String): String {
            var url = rawUrl.trim()
            if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
                url = "http://$url"
            }

            // Im Emulator zeigt 10.0.2.2 auf den Host-PC (localhost/127.0.0.1 im Emulator = Gerät selbst).
            if (isEmulator()) {
                if (url.contains("localhost", ignoreCase = true)) {
                    url = url.replace("localhost", "10.0.2.2", ignoreCase = true)
                } else if (url.contains("127.0.0.1")) {
                    url = url.replace("127.0.0.1", "10.0.2.2")
                }
            }

            while (url.endsWith("/")) {
                url = url.dropLast(1).trim()
            }
            val suffixesToRemove = listOf(
                "/api/chat",
                "/v1/chat/completions",
                "/api/generate",
                "/api/tags",
                "/v1/models",
                "/api",
                "/v1"
            )
            for (suffix in suffixesToRemove) {
                if (url.endsWith(suffix, ignoreCase = true)) {
                    url = url.substring(0, url.length - suffix.length).trim()
                    while (url.endsWith("/")) {
                        url = url.dropLast(1).trim()
                    }
                }
            }
            val fallbackDefault = if (isEmulator()) "http://10.0.2.2:11434" else "http://localhost:11434"
            return url.ifBlank { fallbackDefault }
        }

        /** PRURE FUNKTION: Extrahiert den Port aus einer URL (Fallback: 11434 für Ollama). */
        fun extractPort(urlStr: String): String {
            return try {
                val uri = URI(urlStr)
                if (uri.port != -1) uri.port.toString() else "11434"
            } catch (_: Exception) {
                "11434"
            }
        }
    }
}
