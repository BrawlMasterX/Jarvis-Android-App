package com.example.jarvis.engine;

/**
 * Fallback-Engine ohne echtes Modell: beantwortet jede Nachricht deterministisch
 * mit einem Echo. Dient als sicherer Zustand, wenn kein Modell geladen ist oder
 * das zuletzt aktive Modell entfernt/geladen wurde. Kann nicht denken — deshalb wird
 * hier die globale Thinking-Capability ausdrücklich auf false gesetzt.
 */
@kotlin.Metadata(mv = {2, 4, 0}, k = 1, xi = 48, d1 = {"\u00000\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0010\u000e\n\u0000\n\u0002\u0010 \n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0003\u0018\u00002\u00020\u0001B\u0007\u00a2\u0006\u0004\b\u0002\u0010\u0003J\u001c\u0010\u0004\u001a\u00020\u00052\f\u0010\u0006\u001a\b\u0012\u0004\u0012\u00020\b0\u0007H\u0096@\u00a2\u0006\u0002\u0010\tJ\u001c\u0010\n\u001a\b\u0012\u0004\u0012\u00020\f0\u000b2\f\u0010\u0006\u001a\b\u0012\u0004\u0012\u00020\b0\u0007H\u0016J\u0016\u0010\r\u001a\b\u0012\u0004\u0012\u00020\u00050\u000eH\u0096@\u00a2\u0006\u0004\b\u000f\u0010\u0010\u00a8\u0006\u0011"}, d2 = {"Lcom/example/jarvis/engine/SimulatedChatEngine;", "Lcom/example/jarvis/engine/ChatEngine;", "<init>", "()V", "generateResponse", "", "messages", "", "Lcom/example/jarvis/ChatMessage;", "(Ljava/util/List;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "generateResponseStream", "Lkotlinx/coroutines/flow/Flow;", "Lcom/example/jarvis/engine/ChatStreamEvent;", "testConnection", "Lkotlin/Result;", "testConnection-IoAF18A", "(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "app"})
public final class SimulatedChatEngine implements com.example.jarvis.engine.ChatEngine {
    
    public SimulatedChatEngine() {
        super();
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