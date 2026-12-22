package com.example.jarvis.tools;

/**
 * Parser für das Erfassen von Inline-Tool-Tags im Format <tag>{"param":"value"}</tag>.
 */
@kotlin.Metadata(mv = {2, 2, 0}, k = 1, xi = 48, d1 = {"\u00002\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0003\n\u0002\u0010\u000e\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0002\n\u0002\b\u0002\n\u0002\u0010\u0003\n\u0000\n\u0002\u0010 \n\u0002\u0018\u0002\n\u0002\b\u0003\b\u00c6\u0002\u0018\u00002\u00020\u0001B\t\b\u0002\u00a2\u0006\u0004\b\u0002\u0010\u0003J\u001a\u0010\b\u001a\u00020\t2\u0006\u0010\n\u001a\u00020\u00052\b\u0010\u000b\u001a\u0004\u0018\u00010\fH\u0002J\u0014\u0010\r\u001a\b\u0012\u0004\u0012\u00020\u000f0\u000e2\u0006\u0010\u0010\u001a\u00020\u0005J\u000e\u0010\u0011\u001a\u00020\u00052\u0006\u0010\u0010\u001a\u00020\u0005R\u000e\u0010\u0004\u001a\u00020\u0005X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0006\u001a\u00020\u0007X\u0082\u0004\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u0012"}, d2 = {"Lcom/example/jarvis/tools/ToolCallParser;", "", "<init>", "()V", "TAG", "", "TOOL_TAG_REGEX", "Lkotlin/text/Regex;", "safeLogW", "", "msg", "e", "", "parseAllToolCalls", "", "Lcom/example/jarvis/tools/ParsedToolCall;", "text", "removeToolCalls", "app_debug"})
public final class ToolCallParser {
    @org.jetbrains.annotations.NotNull()
    private static final java.lang.String TAG = "ToolCallParser";
    @org.jetbrains.annotations.NotNull()
    private static final kotlin.text.Regex TOOL_TAG_REGEX = null;
    @org.jetbrains.annotations.NotNull()
    public static final com.example.jarvis.tools.ToolCallParser INSTANCE = null;
    
    private ToolCallParser() {
        super();
    }
    
    private final void safeLogW(java.lang.String msg, java.lang.Throwable e) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.util.List<com.example.jarvis.tools.ParsedToolCall> parseAllToolCalls(@org.jetbrains.annotations.NotNull()
    java.lang.String text) {
        return null;
    }
    
    /**
     * Entfernt Tool-Tags aus dem Text zur sauberen Anzeige.
     */
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String removeToolCalls(@org.jetbrains.annotations.NotNull()
    java.lang.String text) {
        return null;
    }
}