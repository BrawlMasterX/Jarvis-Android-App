package com.example.jarvis.engine;

/**
 * ChatEngine-Implementierung für Ollama und alle OpenAI-kompatiblen Server/Gateways.
 *
 * Unterstützte Ziel-Typen (wird automatisch über Kandidaten-Endpunkte erkannt):
 * - Ollama nativ:            http://host:11434           (Endpunkte /api/chat, /api/generate)
 * - OpenAI-kompatibel:       http://host:port/v1         (Endpunkt /v1/chat/completions)
 * - Gateways/Tailscale:      beliebige Basis-URL mit oder ohne Pfad-Suffix
 *
 * Think-Steuerung (wichtig für das Verständnis des "think"-Flags im Payload):
 * 1. [ThinkModeState] ist ein globaler State-Handler. Ob überhaupt gedacht werden darf,
 *    entscheidet [enableThinking] (Capability des Modells aus den Modell-Einstellungen).
 * 2. Pro Nutzernachricht beginnt der Denkmodus INAKTIV ([ThinkModeState.resetForNewUserMessage]).
 *    Die erste Anfrage einer Nachricht enthält deshalb "think": false.
 * 3. Schreibt das Modell selbst den State-Tag <think:active> in seine Antwort, erkannt
 *    [com.example.jarvis.domain.usecase.SendMessageUseCase] das live und löst eine
 *    weitere Loop-Iteration aus — DIESE Anfrage enthält dann "think": true.
 *    Der State wirkt nie über Nachrichtengrenzen hinweg (bewusstes Design).
 */
@kotlin.Metadata(mv = {2, 4, 0}, k = 1, xi = 48, d1 = {"\u0000l\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000e\n\u0002\b\u0003\n\u0002\u0010\u000b\n\u0002\b\u0005\n\u0002\u0010 \n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0005\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0005\n\u0002\u0018\u0002\n\u0002\b\u0004\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0004\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u0004\u0018\u0000 52\u00020\u0001:\u00015B1\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\n\b\u0002\u0010\u0004\u001a\u0004\u0018\u00010\u0003\u0012\n\b\u0002\u0010\u0005\u001a\u0004\u0018\u00010\u0003\u0012\b\b\u0002\u0010\u0006\u001a\u00020\u0007\u00a2\u0006\u0004\b\b\u0010\tJ\b\u0010\u000b\u001a\u00020\u0003H\u0002J\u000e\u0010\f\u001a\b\u0012\u0004\u0012\u00020\u00030\rH\u0002J\u0014\u0010\u000e\u001a\u00020\u00072\n\u0010\u000f\u001a\u00060\u0010j\u0002`\u0011H\u0002J\"\u0010\u0012\u001a\u00060\u0010j\u0002`\u00112\n\u0010\u000f\u001a\u00060\u0010j\u0002`\u00112\b\b\u0002\u0010\u0013\u001a\u00020\u0003H\u0002J\u000e\u0010\u0014\u001a\u00020\u0003H\u0082@\u00a2\u0006\u0002\u0010\u0015J\b\u0010\u0016\u001a\u00020\u0017H\u0002J:\u0010\u0018\u001a\u00020\u00192\f\u0010\u001a\u001a\b\u0012\u0004\u0012\u00020\u001b0\r2\u0006\u0010\u001c\u001a\u00020\u00072\u0006\u0010\u001d\u001a\u00020\u00032\b\b\u0002\u0010\u001e\u001a\u00020\u00072\b\b\u0002\u0010\u001f\u001a\u00020\u0003H\u0002J\u0010\u0010 \u001a\u00020!2\u0006\u0010\"\u001a\u00020\u0003H\u0002J\u0010\u0010#\u001a\u00020\u00032\u0006\u0010$\u001a\u00020!H\u0002J8\u0010%\u001a\u00020&2\f\u0010\u001a\u001a\b\u0012\u0004\u0012\u00020\u001b0\r2\u0006\u0010\u001d\u001a\u00020\u00032\u0012\u0010'\u001a\u000e\u0012\u0004\u0012\u00020)\u0012\u0004\u0012\u00020&0(H\u0082@\u00a2\u0006\u0002\u0010*J\u001c\u0010+\u001a\u00020\u00032\f\u0010\u001a\u001a\b\u0012\u0004\u0012\u00020\u001b0\rH\u0096@\u00a2\u0006\u0002\u0010,J\u001c\u0010-\u001a\b\u0012\u0004\u0012\u00020)0.2\f\u0010\u001a\u001a\b\u0012\u0004\u0012\u00020\u001b0\rH\u0016J\u0012\u0010/\u001a\u0004\u0018\u00010)2\u0006\u00100\u001a\u00020\u0003H\u0002J\u0016\u00101\u001a\b\u0012\u0004\u0012\u00020\u000302H\u0096@\u00a2\u0006\u0004\b3\u0010\u0015J\u0014\u00104\u001a\b\u0012\u0004\u0012\u00020\u00030\rH\u0086@\u00a2\u0006\u0002\u0010\u0015R\u000e\u0010\u0002\u001a\u00020\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u0004\u001a\u0004\u0018\u00010\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u0005\u001a\u0004\u0018\u00010\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\n\u001a\u00020\u0003X\u0082D\u00a2\u0006\u0002\n\u0000\u00a8\u00066"}, d2 = {"Lcom/example/jarvis/engine/OllamaChatEngine;", "Lcom/example/jarvis/engine/ChatEngine;", "rawUrl", "", "modelName", "apiKey", "enableThinking", "", "<init>", "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Z)V", "TAG", "getCleanBaseUrl", "getCandidateUrls", "", "isSocketOrNetworkFailure", "e", "Ljava/lang/Exception;", "Lkotlin/Exception;", "formatNetworkException", "targetUrl", "resolveEffectiveModel", "(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "buildStopSequences", "Lorg/json/JSONArray;", "buildJsonPayload", "Lorg/json/JSONObject;", "messages", "Lcom/example/jarvis/ChatMessage;", "stream", "effectiveModel", "isGenerateEndpoint", "endpointUrl", "openConnection", "Ljava/net/HttpURLConnection;", "urlStr", "readErrorText", "connection", "performChatRequest", "", "onEvent", "Lkotlin/Function1;", "Lcom/example/jarvis/engine/ChatStreamEvent;", "(Ljava/util/List;Ljava/lang/String;Lkotlin/jvm/functions/Function1;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "generateResponse", "(Ljava/util/List;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "generateResponseStream", "Lkotlinx/coroutines/flow/Flow;", "parseEventFromLine", "line", "testConnection", "Lkotlin/Result;", "testConnection-IoAF18A", "checkLoadedModels", "Companion", "app"})
public final class OllamaChatEngine implements com.example.jarvis.engine.ChatEngine {
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String rawUrl = null;
    @org.jetbrains.annotations.Nullable()
    private final java.lang.String modelName = null;
    @org.jetbrains.annotations.Nullable()
    private final java.lang.String apiKey = null;
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String TAG = "OllamaChatEngine";
    @org.jetbrains.annotations.NotNull()
    public static final com.example.jarvis.engine.OllamaChatEngine.Companion Companion = null;
    
    public OllamaChatEngine(@org.jetbrains.annotations.NotNull()
    java.lang.String rawUrl, @org.jetbrains.annotations.Nullable()
    java.lang.String modelName, @org.jetbrains.annotations.Nullable()
    java.lang.String apiKey, boolean enableThinking) {
        super();
    }
    
    /**
     * Ermittelt die bereinigte Basis-URL des Ollama-Servers ohne Pfadsuffixe wie /api/chat, /v1 etc.
     * Delegiert an die pure Companion-Funktion [OllamaChatEngine.cleanBaseUrl].
     */
    private final java.lang.String getCleanBaseUrl() {
        return null;
    }
    
    /**
     * Erstellt eine Liste von Kandidaten-Endpunkten für Chat-Anfragen.
     */
    private final java.util.List<java.lang.String> getCandidateUrls() {
        return null;
    }
    
    /**
     * Prüft, ob es sich um einen reinen Netzwerk-/Socket-Verbindungsfehler handelt.
     * Bei solchen Fehlern schlagen alle weiteren Kandidaten auf demselben Host fehl —
     * die Kandidaten-Schleife bricht dann sofort ab (kein blockierender Timeout-Kaskaden-Effekt).
     */
    private final boolean isSocketOrNetworkFailure(java.lang.Exception e) {
        return false;
    }
    
    /**
     * Formatiert Socket- und Netzwerkfehler in eine verständliche, handlungsrelevante Fehlermeldung.
     *
     * WICHTIG (Bugfix): Diese Methode darf KEINE Wegwerf-Instanz von [OllamaChatEngine]
     * erzeugen — der Konstruktor setzt [ThinkModeState] global (Capability + State-Reset).
     * Die URL-Bereinigung erfolgt deshalb über die pure Funktion [OllamaChatEngine.cleanBaseUrl].
     */
    private final java.lang.Exception formatNetworkException(java.lang.Exception e, java.lang.String targetUrl) {
        return null;
    }
    
    /**
     * Löst den effektiven Modellnamen auf. Falls kein Name angegeben ist oder "default" übergeben wurde,
     * wird per GET /api/tags auf dem Ollama-Server das erste verfügbare Modell abgefragt.
     */
    private final java.lang.Object resolveEffectiveModel(kotlin.coroutines.Continuation<? super java.lang.String> $completion) {
        return null;
    }
    
    /**
     * Baut die Stop-Sequenzen für die Anfrage: Jede Generierung stoppt exakt nach einem
     * vollständigen Tool-Call (Schließ-Tag), damit der Tool-Loop deterministisch
     * "Tool-Call -> App führt aus -> erzwungene neue Eingabe mit Ergebnis" ablauft.
     * Denken/Reasoning ist zusätzlich über "think": false hart ausgeschaltet.
     */
    private final org.json.JSONArray buildStopSequences() {
        return null;
    }
    
    /**
     * Baut das JSON Payload für Ollama (/api/chat, /v1/chat/completions oder /api/generate).
     */
    private final org.json.JSONObject buildJsonPayload(java.util.List<com.example.jarvis.ChatMessage> messages, boolean stream, java.lang.String effectiveModel, boolean isGenerateEndpoint, java.lang.String endpointUrl) {
        return null;
    }
    
    /**
     * Einheitliche Verbindungokonfiguration für alle POST-Anfragen.
     */
    private final java.net.HttpURLConnection openConnection(java.lang.String urlStr) {
        return null;
    }
    
    private final java.lang.String readErrorText(java.net.HttpURLConnection connection) {
        return null;
    }
    
    /**
     * Gemeinsame Anfrage-Logik für [generateResponse] und [generateResponseStream]:
     * probiert die Kandidaten-Endpunkte der Reihe nach ab und liefert jedes Event an [onEvent].
     */
    private final java.lang.Object performChatRequest(java.util.List<com.example.jarvis.ChatMessage> messages, java.lang.String effectiveModel, kotlin.jvm.functions.Function1<? super com.example.jarvis.engine.ChatStreamEvent, kotlin.Unit> onEvent, kotlin.coroutines.Continuation<? super kotlin.Unit> $completion) {
        return null;
    }
    
    @java.lang.Override()
    @org.jetbrains.annotations.Nullable()
    public java.lang.Object generateResponse(@org.jetbrains.annotations.NotNull()
    java.util.List<com.example.jarvis.ChatMessage> messages, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.lang.String> $completion) {
        return null;
    }
    
    @java.lang.Override()
    @org.jetbrains.annotations.NotNull()
    public kotlinx.coroutines.flow.Flow<com.example.jarvis.engine.ChatStreamEvent> generateResponseStream(@org.jetbrains.annotations.NotNull()
    java.util.List<com.example.jarvis.ChatMessage> messages) {
        return null;
    }
    
    private final com.example.jarvis.engine.ChatStreamEvent parseEventFromLine(java.lang.String line) {
        return null;
    }
    
    /**
     * Entspricht "ollama ps": Fragt ab, welche Modelle aktuell im VRAM/RAM des Ollama-Servers geladen sind.
     */
    @org.jetbrains.annotations.Nullable()
    public final java.lang.Object checkLoadedModels(@org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.util.List<java.lang.String>> $completion) {
        return null;
    }
    
    @kotlin.Metadata(mv = {2, 4, 0}, k = 1, xi = 48, d1 = {"\u0000\u001a\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0003\n\u0002\u0010\u000b\n\u0000\n\u0002\u0010\u000e\n\u0002\b\u0004\b\u0086\u0003\u0018\u00002\u00020\u0001B\t\b\u0002\u00a2\u0006\u0004\b\u0002\u0010\u0003J\u0006\u0010\u0004\u001a\u00020\u0005J\u000e\u0010\u0006\u001a\u00020\u00072\u0006\u0010\b\u001a\u00020\u0007J\u000e\u0010\t\u001a\u00020\u00072\u0006\u0010\n\u001a\u00020\u0007\u00a8\u0006\u000b"}, d2 = {"Lcom/example/jarvis/engine/OllamaChatEngine$Companion;", "", "<init>", "()V", "isEmulator", "", "cleanBaseUrl", "", "rawUrl", "extractPort", "urlStr", "app"})
    public static final class Companion {
        
        private Companion() {
            super();
        }
        
        /**
         * PRURE FUNKTION (keine Instanziierung!): Prüft, ob die App in einem echten
         * Android-Emulator ausgeführt wird. Schließt echte Hardware (Qualcomm, Exynos,
         * MediaTek, Kirin) zuverlässig aus.
         */
        public final boolean isEmulator() {
            return false;
        }
        
        /**
         * PRURE FUNKTION (keine Instanziierung!): Bereinigt eine rohe Server-URL zur
         * Basis-URL ohne Pfadsuffixen (/api/chat, /v1, /api/generate, /api/tags, /v1/models).
         * Fügt im Emulator die 10.0.2.2-Übersetzung hinzu und liefert bei leerer URL
         * ein sinnvolles Fallback (http://10.0.2.2:11434 bzw. http://localhost:11434).
         */
        @org.jetbrains.annotations.NotNull()
        public final java.lang.String cleanBaseUrl(@org.jetbrains.annotations.NotNull()
        java.lang.String rawUrl) {
            return null;
        }
        
        /**
         * PRURE FUNKTION: Extrahiert den Port aus einer URL (Fallback: 11434 für Ollama).
         */
        @org.jetbrains.annotations.NotNull()
        public final java.lang.String extractPort(@org.jetbrains.annotations.NotNull()
        java.lang.String urlStr) {
            return null;
        }
    }
}