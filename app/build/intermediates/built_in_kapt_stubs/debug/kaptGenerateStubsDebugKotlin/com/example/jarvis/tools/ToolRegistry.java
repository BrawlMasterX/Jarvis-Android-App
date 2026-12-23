package com.example.jarvis.tools;

/**
 * Registrierungsstelle für Tools.
 * Entdeckt automatisch alle Tool-Klassen im Package com.example.jarvis.tools,
 * sodass neue Tool-Dateien ohne manuelle Registrierung oder Imports genutzt werden können.
 */
@kotlin.Metadata(mv = {2, 4, 0}, k = 1, xi = 48, d1 = {"\u0000H\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0003\n\u0002\u0010\u000e\n\u0000\n\u0002\u0010%\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010#\n\u0000\n\u0002\u0010\u0002\n\u0002\b\u0005\n\u0002\u0018\u0002\n\u0002\b\u0004\n\u0002\u0018\u0002\n\u0002\b\u0006\n\u0002\u0010 \n\u0000\n\u0002\u0010\"\n\u0002\b\u0003\b\u00c6\u0002\u0018\u00002\u00020\u0001B\t\b\u0002\u00a2\u0006\u0004\b\u0002\u0010\u0003J\u0018\u0010\u000b\u001a\u00020\f2\u0006\u0010\r\u001a\u00020\u00052\u0006\u0010\u000e\u001a\u00020\u0005H\u0002J\u0006\u0010\u000f\u001a\u00020\fJ&\u0010\u0010\u001a\u00020\f2\u0006\u0010\u0011\u001a\u00020\u00122\u0006\u0010\u0013\u001a\u00020\u00052\f\u0010\u0014\u001a\b\u0012\u0004\u0012\u00020\u00050\nH\u0002J\u0016\u0010\u0015\u001a\u00020\f2\f\u0010\u0016\u001a\b\u0012\u0004\u0012\u00020\b0\u0017H\u0002J\u000e\u0010\u0018\u001a\u00020\f2\u0006\u0010\u0019\u001a\u00020\bJ\u000e\u0010\u001a\u001a\u00020\f2\u0006\u0010\r\u001a\u00020\u0005J\u000e\u0010\u001b\u001a\u00020\f2\u0006\u0010\r\u001a\u00020\u0005J\u0010\u0010\u001c\u001a\u0004\u0018\u00010\b2\u0006\u0010\r\u001a\u00020\u0005J\f\u0010\u001d\u001a\b\u0012\u0004\u0012\u00020\b0\u001eJ\f\u0010\u001f\u001a\b\u0012\u0004\u0012\u00020\u00050 J\f\u0010!\u001a\b\u0012\u0004\u0012\u00020\u00050 J\f\u0010\"\u001a\b\u0012\u0004\u0012\u00020\u00050 R\u000e\u0010\u0004\u001a\u00020\u0005X\u0082T\u00a2\u0006\u0002\n\u0000R\u001a\u0010\u0006\u001a\u000e\u0012\u0004\u0012\u00020\u0005\u0012\u0004\u0012\u00020\b0\u0007X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0014\u0010\t\u001a\b\u0012\u0004\u0012\u00020\u00050\nX\u0082\u0004\u00a2\u0006\u0002\n\u0000\u00a8\u0006#"}, d2 = {"Lcom/example/jarvis/tools/ToolRegistry;", "", "<init>", "()V", "TAG", "", "tools", "", "Lcom/example/jarvis/tools/Tool;", "stateTags", "", "safeLogD", "", "tag", "msg", "discoverAndRegisterTools", "findClassesInDir", "dir", "Ljava/io/File;", "packageName", "classNames", "registerToolSafely", "factory", "Lkotlin/Function0;", "registerTool", "tool", "registerStateTag", "unregisterStateTag", "getTool", "getRegisteredTools", "", "getAllTags", "", "getToolTags", "getStateTags", "app"})
public final class ToolRegistry {
    @org.jetbrains.annotations.NotNull()
    private static final java.lang.String TAG = "ToolRegistry";
    @org.jetbrains.annotations.NotNull()
    private static final java.util.Map<java.lang.String, com.example.jarvis.tools.Tool> tools = null;
    @org.jetbrains.annotations.NotNull()
    private static final java.util.Set<java.lang.String> stateTags = null;
    @org.jetbrains.annotations.NotNull()
    public static final com.example.jarvis.tools.ToolRegistry INSTANCE = null;
    
    private ToolRegistry() {
        super();
    }
    
    private final void safeLogD(java.lang.String tag, java.lang.String msg) {
    }
    
    /**
     * Entdeckt automatisch alle Tool-Klassen im Package com.example.jarvis.tools
     * und registriert sie in der Registry.
     */
    public final void discoverAndRegisterTools() {
    }
    
    private final void findClassesInDir(java.io.File dir, java.lang.String packageName, java.util.Set<java.lang.String> classNames) {
    }
    
    private final void registerToolSafely(kotlin.jvm.functions.Function0<? extends com.example.jarvis.tools.Tool> factory) {
    }
    
    /**
     * Registriert ein neues Tool dynamisch (z.B. für dynamische Custom Tools in Tests).
     */
    public final void registerTool(@org.jetbrains.annotations.NotNull()
    com.example.jarvis.tools.Tool tool) {
    }
    
    /**
     * Registriert einen State-Tag, der bei der Tool-Erkennung berücksichtigt werden soll.
     */
    public final void registerStateTag(@org.jetbrains.annotations.NotNull()
    java.lang.String tag) {
    }
    
    /**
     * Entfernt einen State-Tag.
     */
    public final void unregisterStateTag(@org.jetbrains.annotations.NotNull()
    java.lang.String tag) {
    }
    
    @org.jetbrains.annotations.Nullable()
    public final com.example.jarvis.tools.Tool getTool(@org.jetbrains.annotations.NotNull()
    java.lang.String tag) {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.util.List<com.example.jarvis.tools.Tool> getRegisteredTools() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.util.Set<java.lang.String> getAllTags() {
        return null;
    }
    
    /**
     * NUR echte Tool-Tags (ohne State-Tags). Diese Schließ-Tags dürfen als
     * Stop-Sequenzen an den Server gehen und einen Client-Hard-Stop auslösen —
     * State-Tags (z.B. <think:active>) NIEMALS, sonst wird die Antwort der KI
     * genau dort abgeschnitten, wo sie den State wechselt.
     */
    @org.jetbrains.annotations.NotNull()
    public final java.util.Set<java.lang.String> getToolTags() {
        return null;
    }
    
    /**
     * Nur State-Tags (ohne echte Tools).
     */
    @org.jetbrains.annotations.NotNull()
    public final java.util.Set<java.lang.String> getStateTags() {
        return null;
    }
}