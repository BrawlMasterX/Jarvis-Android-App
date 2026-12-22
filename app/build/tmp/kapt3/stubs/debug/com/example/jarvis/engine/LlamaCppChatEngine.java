package com.example.jarvis.engine;

/**
 * Implementation of [ChatEngine] that uses llama.cpp via JNI.
 */
@kotlin.Metadata(mv = {2, 2, 0}, k = 1, xi = 48, d1 = {"\u0000>\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000e\n\u0002\b\u0005\n\u0002\u0010 \n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0006\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\u0018\u0000 \u001a2\u00020\u0001:\u0001\u001aB\u000f\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\u0004\b\u0004\u0010\u0005J\u001c\u0010\u0007\u001a\u00020\u00032\f\u0010\b\u001a\b\u0012\u0004\u0012\u00020\n0\tH\u0096@\u00a2\u0006\u0002\u0010\u000bJ\u001c\u0010\f\u001a\b\u0012\u0004\u0012\u00020\u000e0\r2\f\u0010\b\u001a\b\u0012\u0004\u0012\u00020\n0\tH\u0016J\u0016\u0010\u000f\u001a\b\u0012\u0004\u0012\u00020\u00030\u0010H\u0096@\u00a2\u0006\u0004\b\u0011\u0010\u0012J\u0016\u0010\u0013\u001a\u00020\u00032\f\u0010\b\u001a\b\u0012\u0004\u0012\u00020\n0\tH\u0002J\u0019\u0010\u0014\u001a\u00020\u00032\u0006\u0010\u0002\u001a\u00020\u00032\u0006\u0010\u0015\u001a\u00020\u0003H\u0082 J!\u0010\u0016\u001a\u00020\u00172\u0006\u0010\u0002\u001a\u00020\u00032\u0006\u0010\u0015\u001a\u00020\u00032\u0006\u0010\u0018\u001a\u00020\u0019H\u0082 R\u000e\u0010\u0002\u001a\u00020\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0006\u001a\u00020\u0003X\u0082D\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u001b"}, d2 = {"Lcom/example/jarvis/engine/LlamaCppChatEngine;", "Lcom/example/jarvis/engine/ChatEngine;", "modelPath", "", "<init>", "(Ljava/lang/String;)V", "TAG", "generateResponse", "messages", "", "Lcom/example/jarvis/ChatMessage;", "(Ljava/util/List;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "generateResponseStream", "Lkotlinx/coroutines/flow/Flow;", "Lcom/example/jarvis/engine/ChatStreamEvent;", "testConnection", "Lkotlin/Result;", "testConnection-IoAF18A", "(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "constructPrompt", "nativeChat", "prompt", "nativeChatStream", "", "callback", "Lcom/example/jarvis/engine/TokenCallback;", "Companion", "app_debug"})
public final class LlamaCppChatEngine implements com.example.jarvis.engine.ChatEngine {
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String modelPath = null;
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String TAG = "LlamaCppChatEngine";
    @org.jetbrains.annotations.NotNull()
    public static final com.example.jarvis.engine.LlamaCppChatEngine.Companion Companion = null;
    
    public LlamaCppChatEngine(@org.jetbrains.annotations.NotNull()
    java.lang.String modelPath) {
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
    
    private final java.lang.String constructPrompt(java.util.List<com.example.jarvis.ChatMessage> messages) {
        return null;
    }
    
    private final native java.lang.String nativeChat(java.lang.String modelPath, java.lang.String prompt) {
        return null;
    }
    
    private final native void nativeChatStream(java.lang.String modelPath, java.lang.String prompt, com.example.jarvis.engine.TokenCallback callback) {
    }
    
    @kotlin.Metadata(mv = {2, 2, 0}, k = 1, xi = 48, d1 = {"\u0000\f\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0003\b\u0086\u0003\u0018\u00002\u00020\u0001B\t\b\u0002\u00a2\u0006\u0004\b\u0002\u0010\u0003\u00a8\u0006\u0004"}, d2 = {"Lcom/example/jarvis/engine/LlamaCppChatEngine$Companion;", "", "<init>", "()V", "app_debug"})
    public static final class Companion {
        
        private Companion() {
            super();
        }
    }
}