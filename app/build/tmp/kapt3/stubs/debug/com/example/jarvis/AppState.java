package com.example.jarvis;

@kotlin.Metadata(mv = {2, 2, 0}, k = 1, xi = 48, d1 = {"\u0000\u001c\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0003\n\u0002\u0010\u000b\n\u0002\b\u0004\n\u0002\u0010\u000e\n\u0002\b\u0005\b\u00c6\u0002\u0018\u00002\u00020\u0001B\t\b\u0002\u00a2\u0006\u0004\b\u0002\u0010\u0003R\u001a\u0010\u0004\u001a\u00020\u0005X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0004\u0010\u0006\"\u0004\b\u0007\u0010\bR\u001c\u0010\t\u001a\u0004\u0018\u00010\nX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u000b\u0010\f\"\u0004\b\r\u0010\u000e\u00a8\u0006\u000f"}, d2 = {"Lcom/example/jarvis/AppState;", "", "<init>", "()V", "isAppInForeground", "", "()Z", "setAppInForeground", "(Z)V", "currentActiveSessionId", "", "getCurrentActiveSessionId", "()Ljava/lang/String;", "setCurrentActiveSessionId", "(Ljava/lang/String;)V", "app_debug"})
public final class AppState {
    private static boolean isAppInForeground = false;
    @org.jetbrains.annotations.Nullable()
    private static java.lang.String currentActiveSessionId;
    @org.jetbrains.annotations.NotNull()
    public static final com.example.jarvis.AppState INSTANCE = null;
    
    private AppState() {
        super();
    }
    
    public final boolean isAppInForeground() {
        return false;
    }
    
    public final void setAppInForeground(boolean p0) {
    }
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.String getCurrentActiveSessionId() {
        return null;
    }
    
    public final void setCurrentActiveSessionId(@org.jetbrains.annotations.Nullable()
    java.lang.String p0) {
    }
}