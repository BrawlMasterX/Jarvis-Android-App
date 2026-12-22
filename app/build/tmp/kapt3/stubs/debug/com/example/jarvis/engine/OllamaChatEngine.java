package com.example.jarvis.engine;

/**
 * ChatEngine Implementation für Ollama und OpenAI-kompatible Server/Gateways.
 * Unterstützt z. B. http://localhost:8000, Tailscale URLs (http://100.x.y.z:11434) etc.
 */
@kotlin.Metadata(mv = {2, 2, 0}, k = 1, xi = 48, d1 = {"\u0000@\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000e\n\u0002\b\u0006\n\u0002\u0010 \n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000b\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u0003\u0018\u00002\u00020\u0001B'\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\n\b\u0002\u0010\u0004\u001a\u0004\u0018\u00010\u0003\u0012\n\b\u0002\u0010\u0005\u001a\u0004\u0018\u00010\u0003\u00a2\u0006\u0004\b\u0006\u0010\u0007J\u000e\u0010\t\u001a\b\u0012\u0004\u0012\u00020\u00030\nH\u0002J\u001e\u0010\u000b\u001a\u00020\f2\f\u0010\r\u001a\b\u0012\u0004\u0012\u00020\u000e0\n2\u0006\u0010\u000f\u001a\u00020\u0010H\u0002J\u001c\u0010\u0011\u001a\u00020\u00032\f\u0010\r\u001a\b\u0012\u0004\u0012\u00020\u000e0\nH\u0096@\u00a2\u0006\u0002\u0010\u0012J\u001c\u0010\u0013\u001a\b\u0012\u0004\u0012\u00020\u00150\u00142\f\u0010\r\u001a\b\u0012\u0004\u0012\u00020\u000e0\nH\u0016J\u0012\u0010\u0016\u001a\u0004\u0018\u00010\u00152\u0006\u0010\u0017\u001a\u00020\u0003H\u0002J\u0016\u0010\u0018\u001a\b\u0012\u0004\u0012\u00020\u00030\u0019H\u0096@\u00a2\u0006\u0004\b\u001a\u0010\u001bR\u000e\u0010\u0002\u001a\u00020\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u0004\u001a\u0004\u0018\u00010\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u0005\u001a\u0004\u0018\u00010\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\b\u001a\u00020\u0003X\u0082D\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u001c"}, d2 = {"Lcom/example/jarvis/engine/OllamaChatEngine;", "Lcom/example/jarvis/engine/ChatEngine;", "rawUrl", "", "modelName", "apiKey", "<init>", "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V", "TAG", "getCandidateUrls", "", "buildJsonPayload", "Lorg/json/JSONObject;", "messages", "Lcom/example/jarvis/ChatMessage;", "stream", "", "generateResponse", "(Ljava/util/List;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "generateResponseStream", "Lkotlinx/coroutines/flow/Flow;", "Lcom/example/jarvis/engine/ChatStreamEvent;", "parseEventFromLine", "line", "testConnection", "Lkotlin/Result;", "testConnection-IoAF18A", "(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "app_debug"})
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
    java.lang.String apiKey) {
        super();
    }
    
    private final java.util.List<java.lang.String> getCandidateUrls() {
        return null;
    }
    
    private final org.json.JSONObject buildJsonPayload(java.util.List<com.example.jarvis.ChatMessage> messages, boolean stream) {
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
}