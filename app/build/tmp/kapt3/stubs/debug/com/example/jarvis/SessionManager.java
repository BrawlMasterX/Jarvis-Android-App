package com.example.jarvis;

@kotlin.Metadata(mv = {2, 2, 0}, k = 1, xi = 48, d1 = {"\u00004\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0010\u000e\n\u0002\b\u0002\n\u0002\u0010 \n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0002\n\u0002\b\u000e\n\u0002\u0018\u0002\n\u0002\b\u0003\u0018\u00002\u00020\u0001B\u000f\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\u0004\b\u0004\u0010\u0005J\f\u0010\t\u001a\b\u0012\u0004\u0012\u00020\u000b0\nJ\u0014\u0010\f\u001a\u00020\r2\f\u0010\u000e\u001a\b\u0012\u0004\u0012\u00020\u000b0\nJ\u000e\u0010\u000f\u001a\u00020\r2\u0006\u0010\u0010\u001a\u00020\u000bJ\u000e\u0010\u0011\u001a\u00020\r2\u0006\u0010\u0012\u001a\u00020\u0007J\u000e\u0010\u0013\u001a\u00020\r2\u0006\u0010\u0014\u001a\u00020\u000bJ\u0016\u0010\u0015\u001a\u00020\r2\u0006\u0010\u0012\u001a\u00020\u00072\u0006\u0010\u0016\u001a\u00020\u0007J\u000e\u0010\u0017\u001a\u00020\r2\u0006\u0010\u0012\u001a\u00020\u0007J\u0018\u0010\u0018\u001a\u00020\r2\u0006\u0010\u0012\u001a\u00020\u00072\b\u0010\u0019\u001a\u0004\u0018\u00010\u0007J\u0010\u0010\u001a\u001a\u0004\u0018\u00010\u000b2\u0006\u0010\u0012\u001a\u00020\u0007J\u0010\u0010\u001b\u001a\u00020\u001c2\u0006\u0010\u0010\u001a\u00020\u000bH\u0002J\u0010\u0010\u001d\u001a\u00020\u000b2\u0006\u0010\u001e\u001a\u00020\u001cH\u0002R\u000e\u0010\u0002\u001a\u00020\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0006\u001a\u00020\u0007X\u0082D\u00a2\u0006\u0002\n\u0000R\u000e\u0010\b\u001a\u00020\u0007X\u0082D\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u001f"}, d2 = {"Lcom/example/jarvis/SessionManager;", "", "context", "Landroid/content/Context;", "<init>", "(Landroid/content/Context;)V", "TAG", "", "SESSIONS_FILE_NAME", "getSessions", "", "Lcom/example/jarvis/ChatSession;", "saveSessions", "", "sessions", "addSession", "session", "deleteSession", "sessionId", "updateSession", "updatedSession", "updateSessionTitle", "newTitle", "togglePinSession", "moveSessionToFolder", "folderName", "getSession", "serializeSession", "Lorg/json/JSONObject;", "parseSession", "json", "app_debug"})
public final class SessionManager {
    @org.jetbrains.annotations.NotNull()
    private final android.content.Context context = null;
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String TAG = "SessionManager";
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String SESSIONS_FILE_NAME = "chat_sessions.json";
    
    public SessionManager(@org.jetbrains.annotations.NotNull()
    android.content.Context context) {
        super();
    }
    
    /**
     * Loads all chat sessions from the internal storage.
     */
    @org.jetbrains.annotations.NotNull()
    public final java.util.List<com.example.jarvis.ChatSession> getSessions() {
        return null;
    }
    
    /**
     * Saves the entire list of sessions to internal storage.
     */
    @kotlin.jvm.Synchronized()
    public final synchronized void saveSessions(@org.jetbrains.annotations.NotNull()
    java.util.List<com.example.jarvis.ChatSession> sessions) {
    }
    
    public final void addSession(@org.jetbrains.annotations.NotNull()
    com.example.jarvis.ChatSession session) {
    }
    
    public final void deleteSession(@org.jetbrains.annotations.NotNull()
    java.lang.String sessionId) {
    }
    
    public final void updateSession(@org.jetbrains.annotations.NotNull()
    com.example.jarvis.ChatSession updatedSession) {
    }
    
    public final void updateSessionTitle(@org.jetbrains.annotations.NotNull()
    java.lang.String sessionId, @org.jetbrains.annotations.NotNull()
    java.lang.String newTitle) {
    }
    
    public final void togglePinSession(@org.jetbrains.annotations.NotNull()
    java.lang.String sessionId) {
    }
    
    public final void moveSessionToFolder(@org.jetbrains.annotations.NotNull()
    java.lang.String sessionId, @org.jetbrains.annotations.Nullable()
    java.lang.String folderName) {
    }
    
    @org.jetbrains.annotations.Nullable()
    public final com.example.jarvis.ChatSession getSession(@org.jetbrains.annotations.NotNull()
    java.lang.String sessionId) {
        return null;
    }
    
    private final org.json.JSONObject serializeSession(com.example.jarvis.ChatSession session) {
        return null;
    }
    
    private final com.example.jarvis.ChatSession parseSession(org.json.JSONObject json) {
        return null;
    }
}