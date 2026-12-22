package com.example.jarvis.engine;

/**
 * ChatEngine Implementation für eine Modell-Fallback-Kette (Chain).
 * Prüft Modell 1; schlägt es fehl, wird automatisch auf Modell 2 usw. zurückgegriffen.
 * Speichert zudem das erfolgreich ausgeführte Modell (lastSuccessfulModelInfo) zur Vererbung der Titelseinstellungen.
 */
@kotlin.Metadata(mv = {2, 2, 0}, k = 1, xi = 48, d1 = {"\u0000@\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010 \n\u0002\u0010\u000e\n\u0000\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\t\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0004\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0003\u0018\u00002\u00020\u0001B+\u0012\f\u0010\u0002\u001a\b\u0012\u0004\u0012\u00020\u00040\u0003\u0012\u0014\u0010\u0005\u001a\u0010\u0012\u0004\u0012\u00020\u0004\u0012\u0006\u0012\u0004\u0018\u00010\u00070\u0006\u00a2\u0006\u0004\b\b\u0010\tJ \u0010\u0010\u001a\u001a\u0012\u0016\u0012\u0014\u0012\u0004\u0012\u00020\u0004\u0012\u0004\u0012\u00020\u0007\u0012\u0004\u0012\u00020\u00010\u00110\u0003H\u0002J\u001c\u0010\u0012\u001a\b\u0012\u0004\u0012\u00020\u00130\u00032\f\u0010\u0014\u001a\b\u0012\u0004\u0012\u00020\u00130\u0003H\u0002J\u001c\u0010\u0015\u001a\u00020\u00042\f\u0010\u0014\u001a\b\u0012\u0004\u0012\u00020\u00130\u0003H\u0096@\u00a2\u0006\u0002\u0010\u0016J\u001c\u0010\u0017\u001a\b\u0012\u0004\u0012\u00020\u00190\u00182\f\u0010\u0014\u001a\b\u0012\u0004\u0012\u00020\u00130\u0003H\u0016J\u0016\u0010\u001a\u001a\b\u0012\u0004\u0012\u00020\u00040\u001bH\u0096@\u00a2\u0006\u0004\b\u001c\u0010\u001dR\u0014\u0010\u0002\u001a\b\u0012\u0004\u0012\u00020\u00040\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u001c\u0010\u0005\u001a\u0010\u0012\u0004\u0012\u00020\u0004\u0012\u0006\u0012\u0004\u0018\u00010\u00070\u0006X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\n\u001a\u00020\u0004X\u0082D\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000b\u001a\u00020\u0004X\u0082D\u00a2\u0006\u0002\n\u0000R\"\u0010\r\u001a\u0004\u0018\u00010\u00072\b\u0010\f\u001a\u0004\u0018\u00010\u0007@BX\u0086\u000e\u00a2\u0006\b\n\u0000\u001a\u0004\b\u000e\u0010\u000f\u00a8\u0006\u001e"}, d2 = {"Lcom/example/jarvis/engine/ChainChatEngine;", "Lcom/example/jarvis/engine/ChatEngine;", "modelPaths", "", "", "modelInfoProvider", "Lkotlin/Function1;", "Lcom/example/jarvis/ModelInfo;", "<init>", "(Ljava/util/List;Lkotlin/jvm/functions/Function1;)V", "TAG", "FALLBACK_NOTICE", "value", "lastSuccessfulModelInfo", "getLastSuccessfulModelInfo", "()Lcom/example/jarvis/ModelInfo;", "getEngines", "Lkotlin/Triple;", "prepareFallbackMessages", "Lcom/example/jarvis/ChatMessage;", "messages", "generateResponse", "(Ljava/util/List;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "generateResponseStream", "Lkotlinx/coroutines/flow/Flow;", "Lcom/example/jarvis/engine/ChatStreamEvent;", "testConnection", "Lkotlin/Result;", "testConnection-IoAF18A", "(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "app_debug"})
public final class ChainChatEngine implements com.example.jarvis.engine.ChatEngine {
    @org.jetbrains.annotations.NotNull()
    private final java.util.List<java.lang.String> modelPaths = null;
    @org.jetbrains.annotations.NotNull()
    private final kotlin.jvm.functions.Function1<java.lang.String, com.example.jarvis.ModelInfo> modelInfoProvider = null;
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String TAG = "ChainChatEngine";
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String FALLBACK_NOTICE = "Hinweis: Du l\u00e4ufst aktuell als lokales Fallback-Modell, da der Primary-Server nicht erreichbar war. Halte deine Antworten pr\u00e4zise und ressourcenschonend.";
    @org.jetbrains.annotations.Nullable()
    private com.example.jarvis.ModelInfo lastSuccessfulModelInfo;
    
    public ChainChatEngine(@org.jetbrains.annotations.NotNull()
    java.util.List<java.lang.String> modelPaths, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super java.lang.String, ? extends com.example.jarvis.ModelInfo> modelInfoProvider) {
        super();
    }
    
    @org.jetbrains.annotations.Nullable()
    public final com.example.jarvis.ModelInfo getLastSuccessfulModelInfo() {
        return null;
    }
    
    private final java.util.List<kotlin.Triple<java.lang.String, com.example.jarvis.ModelInfo, com.example.jarvis.engine.ChatEngine>> getEngines() {
        return null;
    }
    
    private final java.util.List<com.example.jarvis.ChatMessage> prepareFallbackMessages(java.util.List<com.example.jarvis.ChatMessage> messages) {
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
}