package com.example.jarvis;

/**
 * UI State für den Chat.
 */
@kotlin.Metadata(mv = {2, 4, 0}, k = 1, xi = 48, d1 = {"\u00000\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010 \n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000b\n\u0000\n\u0002\u0010\u000e\n\u0002\b\u001a\n\u0002\u0010\b\n\u0002\b\u0002\b\u0086\b\u0018\u00002\u00020\u0001B[\u0012\n\b\u0002\u0010\u0002\u001a\u0004\u0018\u00010\u0003\u0012\u000e\b\u0002\u0010\u0004\u001a\b\u0012\u0004\u0012\u00020\u00060\u0005\u0012\b\b\u0002\u0010\u0007\u001a\u00020\b\u0012\n\b\u0002\u0010\t\u001a\u0004\u0018\u00010\n\u0012\b\b\u0002\u0010\u000b\u001a\u00020\b\u0012\n\b\u0002\u0010\f\u001a\u0004\u0018\u00010\n\u0012\n\b\u0002\u0010\r\u001a\u0004\u0018\u00010\n\u00a2\u0006\u0004\b\u000e\u0010\u000fJ\u000b\u0010\u001a\u001a\u0004\u0018\u00010\u0003H\u00c6\u0003J\u000f\u0010\u001b\u001a\b\u0012\u0004\u0012\u00020\u00060\u0005H\u00c6\u0003J\t\u0010\u001c\u001a\u00020\bH\u00c6\u0003J\u000b\u0010\u001d\u001a\u0004\u0018\u00010\nH\u00c6\u0003J\t\u0010\u001e\u001a\u00020\bH\u00c6\u0003J\u000b\u0010\u001f\u001a\u0004\u0018\u00010\nH\u00c6\u0003J\u000b\u0010 \u001a\u0004\u0018\u00010\nH\u00c6\u0003J]\u0010!\u001a\u00020\u00002\n\b\u0002\u0010\u0002\u001a\u0004\u0018\u00010\u00032\u000e\b\u0002\u0010\u0004\u001a\b\u0012\u0004\u0012\u00020\u00060\u00052\b\b\u0002\u0010\u0007\u001a\u00020\b2\n\b\u0002\u0010\t\u001a\u0004\u0018\u00010\n2\b\b\u0002\u0010\u000b\u001a\u00020\b2\n\b\u0002\u0010\f\u001a\u0004\u0018\u00010\n2\n\b\u0002\u0010\r\u001a\u0004\u0018\u00010\nH\u00c6\u0001J\u0014\u0010\"\u001a\u00020\b2\b\u0010#\u001a\u0004\u0018\u00010\u0001H\u00d6\u0083\u0004J\n\u0010$\u001a\u00020%H\u00d6\u0081\u0004J\n\u0010&\u001a\u00020\nH\u00d6\u0081\u0004R\u0013\u0010\u0002\u001a\u0004\u0018\u00010\u0003\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0010\u0010\u0011R\u0017\u0010\u0004\u001a\b\u0012\u0004\u0012\u00020\u00060\u0005\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0012\u0010\u0013R\u0011\u0010\u0007\u001a\u00020\b\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0007\u0010\u0014R\u0013\u0010\t\u001a\u0004\u0018\u00010\n\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0015\u0010\u0016R\u0011\u0010\u000b\u001a\u00020\b\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0017\u0010\u0014R\u0013\u0010\f\u001a\u0004\u0018\u00010\n\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0018\u0010\u0016R\u0013\u0010\r\u001a\u0004\u0018\u00010\n\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0019\u0010\u0016\u00a8\u0006'"}, d2 = {"Lcom/example/jarvis/ChatUiState;", "", "activeSession", "Lcom/example/jarvis/ChatSession;", "chatHistory", "", "Lcom/example/jarvis/ChatMessage;", "isLoading", "", "modelName", "", "showModelSelectionSheet", "modelUnreachableError", "pendingAutoResendPrompt", "<init>", "(Lcom/example/jarvis/ChatSession;Ljava/util/List;ZLjava/lang/String;ZLjava/lang/String;Ljava/lang/String;)V", "getActiveSession", "()Lcom/example/jarvis/ChatSession;", "getChatHistory", "()Ljava/util/List;", "()Z", "getModelName", "()Ljava/lang/String;", "getShowModelSelectionSheet", "getModelUnreachableError", "getPendingAutoResendPrompt", "component1", "component2", "component3", "component4", "component5", "component6", "component7", "copy", "equals", "other", "hashCode", "", "toString", "app"})
public final class ChatUiState {
    @org.jetbrains.annotations.Nullable()
    private final com.example.jarvis.ChatSession activeSession = null;
    @org.jetbrains.annotations.NotNull()
    private final java.util.List<com.example.jarvis.ChatMessage> chatHistory = null;
    private final boolean isLoading = false;
    @org.jetbrains.annotations.Nullable()
    private final java.lang.String modelName = null;
    private final boolean showModelSelectionSheet = false;
    @org.jetbrains.annotations.Nullable()
    private final java.lang.String modelUnreachableError = null;
    @org.jetbrains.annotations.Nullable()
    private final java.lang.String pendingAutoResendPrompt = null;
    
    public ChatUiState(@org.jetbrains.annotations.Nullable()
    com.example.jarvis.ChatSession activeSession, @org.jetbrains.annotations.NotNull()
    java.util.List<com.example.jarvis.ChatMessage> chatHistory, boolean isLoading, @org.jetbrains.annotations.Nullable()
    java.lang.String modelName, boolean showModelSelectionSheet, @org.jetbrains.annotations.Nullable()
    java.lang.String modelUnreachableError, @org.jetbrains.annotations.Nullable()
    java.lang.String pendingAutoResendPrompt) {
        super();
    }
    
    @org.jetbrains.annotations.Nullable()
    public final com.example.jarvis.ChatSession getActiveSession() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.util.List<com.example.jarvis.ChatMessage> getChatHistory() {
        return null;
    }
    
    public final boolean isLoading() {
        return false;
    }
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.String getModelName() {
        return null;
    }
    
    public final boolean getShowModelSelectionSheet() {
        return false;
    }
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.String getModelUnreachableError() {
        return null;
    }
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.String getPendingAutoResendPrompt() {
        return null;
    }
    
    public ChatUiState() {
        super();
    }
    
    @org.jetbrains.annotations.Nullable()
    public final com.example.jarvis.ChatSession component1() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.util.List<com.example.jarvis.ChatMessage> component2() {
        return null;
    }
    
    public final boolean component3() {
        return false;
    }
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.String component4() {
        return null;
    }
    
    public final boolean component5() {
        return false;
    }
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.String component6() {
        return null;
    }
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.String component7() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.example.jarvis.ChatUiState copy(@org.jetbrains.annotations.Nullable()
    com.example.jarvis.ChatSession activeSession, @org.jetbrains.annotations.NotNull()
    java.util.List<com.example.jarvis.ChatMessage> chatHistory, boolean isLoading, @org.jetbrains.annotations.Nullable()
    java.lang.String modelName, boolean showModelSelectionSheet, @org.jetbrains.annotations.Nullable()
    java.lang.String modelUnreachableError, @org.jetbrains.annotations.Nullable()
    java.lang.String pendingAutoResendPrompt) {
        return null;
    }
    
    @java.lang.Override()
    public boolean equals(@org.jetbrains.annotations.Nullable()
    java.lang.Object other) {
        return false;
    }
    
    @java.lang.Override()
    public int hashCode() {
        return 0;
    }
    
    @java.lang.Override()
    @org.jetbrains.annotations.NotNull()
    public java.lang.String toString() {
        return null;
    }
}