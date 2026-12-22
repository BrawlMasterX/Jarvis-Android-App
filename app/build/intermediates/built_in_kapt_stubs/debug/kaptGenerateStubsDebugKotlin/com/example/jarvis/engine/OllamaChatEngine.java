package com.example.jarvis.engine;

/**
 * ChatEngine Implementation für Ollama und OpenAI-kompatible Server/Gateways.
 * Unterstützt z. B. http://192.168.178.100:11434, http://localhost:8000, Tailscale URLs etc.
 */
@kotlin.Metadata(mv = {2, 4, 0}, k = 1, xi = 48, d1 = {"\u0000l\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000e\n\u0002\b\u0003\n\u0002\u0010\u000b\n\u0002\b\u0006\n\u0002\u0010 \n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0007\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0005\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0004\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u0003\u0018\u00002\u00020\u0001B1\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\n\b\u0002\u0010\u0004\u001a\u0004\u0018\u00010\u0003\u0012\n\b\u0002\u0010\u0005\u001a\u0004\u0018\u00010\u0003\u0012\b\b\u0002\u0010\u0006\u001a\u00020\u0007\u00a2\u0006\u0004\b\b\u0010\tJ\b\u0010\u000b\u001a\u00020\u0007H\u0002J\b\u0010\f\u001a\u00020\u0003H\u0002J\u000e\u0010\r\u001a\b\u0012\u0004\u0012\u00020\u00030\u000eH\u0002J\u0014\u0010\u000f\u001a\u00020\u00072\n\u0010\u0010\u001a\u00060\u0011j\u0002`\u0012H\u0002J\"\u0010\u0013\u001a\u00060\u0011j\u0002`\u00122\n\u0010\u0010\u001a\u00060\u0011j\u0002`\u00122\b\b\u0002\u0010\u0014\u001a\u00020\u0003H\u0002J\u0010\u0010\u0015\u001a\u00020\u00032\u0006\u0010\u0016\u001a\u00020\u0003H\u0002J\u000e\u0010\u0017\u001a\u00020\u0003H\u0082@\u00a2\u0006\u0002\u0010\u0018J\b\u0010\u0019\u001a\u00020\u001aH\u0002J:\u0010\u001b\u001a\u00020\u001c2\f\u0010\u001d\u001a\b\u0012\u0004\u0012\u00020\u001e0\u000e2\u0006\u0010\u001f\u001a\u00020\u00072\u0006\u0010 \u001a\u00020\u00032\b\b\u0002\u0010!\u001a\u00020\u00072\b\b\u0002\u0010\"\u001a\u00020\u0003H\u0002J\u0010\u0010#\u001a\u00020$2\u0006\u0010\u0016\u001a\u00020\u0003H\u0002J\u0010\u0010%\u001a\u00020\u00032\u0006\u0010&\u001a\u00020$H\u0002J8\u0010'\u001a\u00020(2\f\u0010\u001d\u001a\b\u0012\u0004\u0012\u00020\u001e0\u000e2\u0006\u0010 \u001a\u00020\u00032\u0012\u0010)\u001a\u000e\u0012\u0004\u0012\u00020+\u0012\u0004\u0012\u00020(0*H\u0082@\u00a2\u0006\u0002\u0010,J\u001c\u0010-\u001a\u00020\u00032\f\u0010\u001d\u001a\b\u0012\u0004\u0012\u00020\u001e0\u000eH\u0096@\u00a2\u0006\u0002\u0010.J\u001c\u0010/\u001a\b\u0012\u0004\u0012\u00020+002\f\u0010\u001d\u001a\b\u0012\u0004\u0012\u00020\u001e0\u000eH\u0016J\u0012\u00101\u001a\u0004\u0018\u00010+2\u0006\u00102\u001a\u00020\u0003H\u0002J\u0016\u00103\u001a\b\u0012\u0004\u0012\u00020\u000304H\u0096@\u00a2\u0006\u0004\b5\u0010\u0018J\u0014\u00106\u001a\b\u0012\u0004\u0012\u00020\u00030\u000eH\u0086@\u00a2\u0006\u0002\u0010\u0018R\u000e\u0010\u0002\u001a\u00020\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u0004\u001a\u0004\u0018\u00010\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u0005\u001a\u0004\u0018\u00010\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\n\u001a\u00020\u0003X\u0082D\u00a2\u0006\u0002\n\u0000\u00a8\u00067"}, d2 = {"Lcom/example/jarvis/engine/OllamaChatEngine;", "Lcom/example/jarvis/engine/ChatEngine;", "rawUrl", "", "modelName", "apiKey", "enableThinking", "", "<init>", "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Z)V", "TAG", "isEmulator", "getCleanBaseUrl", "getCandidateUrls", "", "isSocketOrNetworkFailure", "e", "Ljava/lang/Exception;", "Lkotlin/Exception;", "formatNetworkException", "targetUrl", "extractPort", "urlStr", "resolveEffectiveModel", "(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "buildStopSequences", "Lorg/json/JSONArray;", "buildJsonPayload", "Lorg/json/JSONObject;", "messages", "Lcom/example/jarvis/ChatMessage;", "stream", "effectiveModel", "isGenerateEndpoint", "endpointUrl", "openConnection", "Ljava/net/HttpURLConnection;", "readErrorText", "connection", "performChatRequest", "", "onEvent", "Lkotlin/Function1;", "Lcom/example/jarvis/engine/ChatStreamEvent;", "(Ljava/util/List;Ljava/lang/String;Lkotlin/jvm/functions/Function1;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "generateResponse", "(Ljava/util/List;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "generateResponseStream", "Lkotlinx/coroutines/flow/Flow;", "parseEventFromLine", "line", "testConnection", "Lkotlin/Result;", "testConnection-IoAF18A", "checkLoadedModels", "app"})
public final class OllamaChatEngine implements com.example.jarvis.engine.ChatEngine {
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String rawUrl = null;
    @org.jetbrains.annotations.Nullable()
    private final java.lang.String modelName = null;
    @org.jetbrains.annotations.Nullable()
    private final java.lang.String apiKey = null;
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String TAG = "OllamaChatEngine";
    
    public OllamaChatEngine(@org.jetbrains.annotations.NotNull()
    java.lang.String rawUrl, @org.jetbrains.annotations.Nullable()
    java.lang.String modelName, @org.jetbrains.annotations.Nullable()
    java.lang.String apiKey, boolean enableThinking) {
        super();
    }
    
    /**
     * Überprüft präzise, ob die App in einem echten Android-Emulator ausgeführt wird.
     * Schließt echte Hardware (z. B. Qualcomm, Exynos, MediaTek, Kirin) zuverlässig aus.
     */
    private final boolean isEmulator() {
        return false;
    }
    
    /**
     * Ermittelt die bereinigte Basis-URL des Ollama-Servers ohne Pfadsuffixe wie /api/chat, /v1 etc.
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
     */
    private final boolean isSocketOrNetworkFailure(java.lang.Exception e) {
        return false;
    }
    
    /**
     * Formatiert Socket- und Netzwerkfehler in eine verständliche und handlungsrelevante Fehlermeldung.
     */
    private final java.lang.Exception formatNetworkException(java.lang.Exception e, java.lang.String targetUrl) {
        return null;
    }
    
    private final java.lang.String extractPort(java.lang.String urlStr) {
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
}