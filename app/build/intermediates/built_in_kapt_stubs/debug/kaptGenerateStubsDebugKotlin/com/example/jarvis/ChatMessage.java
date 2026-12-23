package com.example.jarvis;

@kotlin.Metadata(mv = {2, 4, 0}, k = 1, xi = 48, d1 = {"\u0000.\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\u000e\n\u0002\b\u0002\n\u0002\u0010\u000b\n\u0002\b\u0002\n\u0002\u0010 \n\u0002\u0018\u0002\n\u0002\b\u001b\n\u0002\u0010\b\n\u0002\b\u0002\b\u0086\b\u0018\u00002\u00020\u0001Bc\u0012\b\b\u0002\u0010\u0002\u001a\u00020\u0003\u0012\u0006\u0010\u0004\u001a\u00020\u0003\u0012\u0006\u0010\u0005\u001a\u00020\u0006\u0012\b\b\u0002\u0010\u0007\u001a\u00020\u0003\u0012\u000e\b\u0002\u0010\b\u001a\b\u0012\u0004\u0012\u00020\n0\t\u0012\n\b\u0002\u0010\u000b\u001a\u0004\u0018\u00010\u0003\u0012\n\b\u0002\u0010\f\u001a\u0004\u0018\u00010\u0003\u0012\u000e\b\u0002\u0010\r\u001a\b\u0012\u0004\u0012\u00020\u00030\t\u00a2\u0006\u0004\b\u000e\u0010\u000fJ\t\u0010\u001a\u001a\u00020\u0003H\u00c6\u0003J\t\u0010\u001b\u001a\u00020\u0003H\u00c6\u0003J\t\u0010\u001c\u001a\u00020\u0006H\u00c6\u0003J\t\u0010\u001d\u001a\u00020\u0003H\u00c6\u0003J\u000f\u0010\u001e\u001a\b\u0012\u0004\u0012\u00020\n0\tH\u00c6\u0003J\u000b\u0010\u001f\u001a\u0004\u0018\u00010\u0003H\u00c6\u0003J\u000b\u0010 \u001a\u0004\u0018\u00010\u0003H\u00c6\u0003J\u000f\u0010!\u001a\b\u0012\u0004\u0012\u00020\u00030\tH\u00c6\u0003Ji\u0010\"\u001a\u00020\u00002\b\b\u0002\u0010\u0002\u001a\u00020\u00032\b\b\u0002\u0010\u0004\u001a\u00020\u00032\b\b\u0002\u0010\u0005\u001a\u00020\u00062\b\b\u0002\u0010\u0007\u001a\u00020\u00032\u000e\b\u0002\u0010\b\u001a\b\u0012\u0004\u0012\u00020\n0\t2\n\b\u0002\u0010\u000b\u001a\u0004\u0018\u00010\u00032\n\b\u0002\u0010\f\u001a\u0004\u0018\u00010\u00032\u000e\b\u0002\u0010\r\u001a\b\u0012\u0004\u0012\u00020\u00030\tH\u00c6\u0001J\u0014\u0010#\u001a\u00020\u00062\b\u0010$\u001a\u0004\u0018\u00010\u0001H\u00d6\u0083\u0004J\n\u0010%\u001a\u00020&H\u00d6\u0081\u0004J\n\u0010'\u001a\u00020\u0003H\u00d6\u0081\u0004R\u0011\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0010\u0010\u0011R\u0011\u0010\u0004\u001a\u00020\u0003\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0012\u0010\u0011R\u0011\u0010\u0005\u001a\u00020\u0006\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0005\u0010\u0013R\u0011\u0010\u0007\u001a\u00020\u0003\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0014\u0010\u0011R\u0017\u0010\b\u001a\b\u0012\u0004\u0012\u00020\n0\t\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0015\u0010\u0016R\u0013\u0010\u000b\u001a\u0004\u0018\u00010\u0003\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0017\u0010\u0011R\u0013\u0010\f\u001a\u0004\u0018\u00010\u0003\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0018\u0010\u0011R\u0017\u0010\r\u001a\b\u0012\u0004\u0012\u00020\u00030\t\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0019\u0010\u0016\u00a8\u0006("}, d2 = {"Lcom/example/jarvis/ChatMessage;", "", "id", "", "text", "isUser", "", "senderName", "toolCalls", "", "Lcom/example/jarvis/domain/toolcall/ToolCallRecord;", "postToolText", "thinkingText", "stateChanges", "<init>", "(Ljava/lang/String;Ljava/lang/String;ZLjava/lang/String;Ljava/util/List;Ljava/lang/String;Ljava/lang/String;Ljava/util/List;)V", "getId", "()Ljava/lang/String;", "getText", "()Z", "getSenderName", "getToolCalls", "()Ljava/util/List;", "getPostToolText", "getThinkingText", "getStateChanges", "component1", "component2", "component3", "component4", "component5", "component6", "component7", "component8", "copy", "equals", "other", "hashCode", "", "toString", "app"})
public final class ChatMessage {
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String id = null;
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String text = null;
    private final boolean isUser = false;
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String senderName = null;
    
    /**
     * Strukturierte Tool-Calls, die diese AI-Message ausgelöst hat.
     * Leer bei User-Messages und bei AI-Antworten ohne Tool-Nutzung.
     */
    @org.jetbrains.annotations.NotNull()
    private final java.util.List<com.example.jarvis.domain.toolcall.ToolCallRecord> toolCalls = null;
    
    /**
     * Text nach ausgeführten Tool-Calls (z.B. die finale Antwort nach Websuche).
     */
    @org.jetbrains.annotations.Nullable()
    private final java.lang.String postToolText = null;
    
    /**
     * Ausgeklapperter Denkprozess (Reasoning) der KI, extrahiert aus den
     * Denk-Blöcken der Antwort. Null/leer, wenn das Modell nicht gedankt hat
     * oder Denken für das Modell deaktiviert ist.
     */
    @org.jetbrains.annotations.Nullable()
    private final java.lang.String thinkingText = null;
    
    /**
     * State-Tags, die das Modell in GENAU dieser Nachricht gewechselt hat
     * (z.B. "think:active"). Dient nur der Anzeige als kleines Feld im Verlauf —
     * der State gilt pro Nachricht und wird bei jeder neuen Nutzernachricht
     * auf "normal:mode" zurückgesetzt.
     */
    @org.jetbrains.annotations.NotNull()
    private final java.util.List<java.lang.String> stateChanges = null;
    
    public ChatMessage(@org.jetbrains.annotations.NotNull()
    java.lang.String id, @org.jetbrains.annotations.NotNull()
    java.lang.String text, boolean isUser, @org.jetbrains.annotations.NotNull()
    java.lang.String senderName, @org.jetbrains.annotations.NotNull()
    java.util.List<com.example.jarvis.domain.toolcall.ToolCallRecord> toolCalls, @org.jetbrains.annotations.Nullable()
    java.lang.String postToolText, @org.jetbrains.annotations.Nullable()
    java.lang.String thinkingText, @org.jetbrains.annotations.NotNull()
    java.util.List<java.lang.String> stateChanges) {
        super();
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String getId() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String getText() {
        return null;
    }
    
    public final boolean isUser() {
        return false;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String getSenderName() {
        return null;
    }
    
    /**
     * Strukturierte Tool-Calls, die diese AI-Message ausgelöst hat.
     * Leer bei User-Messages und bei AI-Antworten ohne Tool-Nutzung.
     */
    @org.jetbrains.annotations.NotNull()
    public final java.util.List<com.example.jarvis.domain.toolcall.ToolCallRecord> getToolCalls() {
        return null;
    }
    
    /**
     * Text nach ausgeführten Tool-Calls (z.B. die finale Antwort nach Websuche).
     */
    @org.jetbrains.annotations.Nullable()
    public final java.lang.String getPostToolText() {
        return null;
    }
    
    /**
     * Ausgeklapperter Denkprozess (Reasoning) der KI, extrahiert aus den
     * Denk-Blöcken der Antwort. Null/leer, wenn das Modell nicht gedankt hat
     * oder Denken für das Modell deaktiviert ist.
     */
    @org.jetbrains.annotations.Nullable()
    public final java.lang.String getThinkingText() {
        return null;
    }
    
    /**
     * State-Tags, die das Modell in GENAU dieser Nachricht gewechselt hat
     * (z.B. "think:active"). Dient nur der Anzeige als kleines Feld im Verlauf —
     * der State gilt pro Nachricht und wird bei jeder neuen Nutzernachricht
     * auf "normal:mode" zurückgesetzt.
     */
    @org.jetbrains.annotations.NotNull()
    public final java.util.List<java.lang.String> getStateChanges() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String component1() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String component2() {
        return null;
    }
    
    public final boolean component3() {
        return false;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String component4() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.util.List<com.example.jarvis.domain.toolcall.ToolCallRecord> component5() {
        return null;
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
    public final java.util.List<java.lang.String> component8() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.example.jarvis.ChatMessage copy(@org.jetbrains.annotations.NotNull()
    java.lang.String id, @org.jetbrains.annotations.NotNull()
    java.lang.String text, boolean isUser, @org.jetbrains.annotations.NotNull()
    java.lang.String senderName, @org.jetbrains.annotations.NotNull()
    java.util.List<com.example.jarvis.domain.toolcall.ToolCallRecord> toolCalls, @org.jetbrains.annotations.Nullable()
    java.lang.String postToolText, @org.jetbrains.annotations.Nullable()
    java.lang.String thinkingText, @org.jetbrains.annotations.NotNull()
    java.util.List<java.lang.String> stateChanges) {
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