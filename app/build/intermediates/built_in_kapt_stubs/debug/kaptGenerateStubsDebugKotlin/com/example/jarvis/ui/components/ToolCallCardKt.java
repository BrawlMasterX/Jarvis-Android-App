package com.example.jarvis.ui.components;

@kotlin.Metadata(mv = {2, 4, 0}, k = 2, xi = 48, d1 = {"\u0000D\n\u0000\n\u0002\u0010\u0002\n\u0000\n\u0002\u0010 \n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0004\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000e\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0007\n\u0002\u0010\t\n\u0000\u001a$\u0010\u0000\u001a\u00020\u00012\f\u0010\u0002\u001a\b\u0012\u0004\u0012\u00020\u00040\u00032\b\b\u0002\u0010\u0005\u001a\u00020\u0006H\u0007b\u0002\b\u0007\u001a\u0014\u0010\b\u001a\u00020\u00012\u0006\u0010\t\u001a\u00020\u0004H\u0003b\u0002\b\u0007\u001a\u0014\u0010\n\u001a\u00020\u00012\u0006\u0010\u000b\u001a\u00020\fH\u0003b\u0002\b\u0007\u001a\u001f\u0010\u000f\u001a\u00020\u00102\u0006\u0010\u0011\u001a\u00020\u00122\u0006\u0010\u0013\u001a\u00020\u0014H\u0002\u00a2\u0006\u0004\b\u0015\u0010\u0016\u001a\u001c\u0010\u0017\u001a\u00020\u00012\u0006\u0010\u0018\u001a\u00020\u00122\u0006\u0010\u0011\u001a\u00020\u0012H\u0003b\u0002\b\u0007\u001a\u0014\u0010\u0019\u001a\u00020\u00012\u0006\u0010\u0011\u001a\u00020\u0012H\u0003b\u0002\b\u0007\u001a\u0010\u0010\u001a\u001a\u00020\u00122\u0006\u0010\u001b\u001a\u00020\u001cH\u0002\"\u000e\u0010\r\u001a\u00020\u000eX\u0082\u0004\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u001d"}, d2 = {"ToolCallCard", "", "toolCalls", "", "Lcom/example/jarvis/domain/toolcall/ToolCallRecord;", "modifier", "Landroidx/compose/ui/Modifier;", "Landroidx/compose/runtime/Composable;", "ToolCallRow", "record", "StatusIndicator", "status", "Lcom/example/jarvis/domain/toolcall/ToolCallStatus;", "URL_REGEX", "Lkotlin/text/Regex;", "linkifyUrls", "Landroidx/compose/ui/text/AnnotatedString;", "content", "", "linkColor", "Landroidx/compose/ui/graphics/Color;", "linkifyUrls-4WTKRHQ", "(Ljava/lang/String;J)Landroidx/compose/ui/text/AnnotatedString;", "DetailBlock", "label", "LinkifiedText", "formatDuration", "millis", "", "app"})
public final class ToolCallCardKt {
    
    /**
     * Erkennt HTTP(S)-URLs im Text und macht sie klickbar (öffnet den Browser).
     */
    @org.jetbrains.annotations.NotNull()
    private static final kotlin.text.Regex URL_REGEX = null;
    
    /**
     * Liste einklappbarer Karten für alle Tool-Calls einer AI-Message.
     * Wird über der AI-Bubble gerendert, damit Tool-Nutzung in der History sichtbar ist.
     */
    @androidx.compose.runtime.Composable()
    public static final void ToolCallCard(@org.jetbrains.annotations.NotNull()
    java.util.List<com.example.jarvis.domain.toolcall.ToolCallRecord> toolCalls, @org.jetbrains.annotations.NotNull()
    androidx.compose.ui.Modifier modifier) {
    }
    
    @androidx.compose.runtime.Composable()
    private static final void ToolCallRow(com.example.jarvis.domain.toolcall.ToolCallRecord record) {
    }
    
    @androidx.compose.runtime.Composable()
    private static final void StatusIndicator(com.example.jarvis.domain.toolcall.ToolCallStatus status) {
    }
    
    @androidx.compose.runtime.Composable()
    private static final void DetailBlock(java.lang.String label, java.lang.String content) {
    }
    
    @androidx.compose.runtime.Composable()
    private static final void LinkifiedText(java.lang.String content) {
    }
    
    private static final java.lang.String formatDuration(long millis) {
        return null;
    }
}