package com.example.jarvis.domain.usecase;

/**
 * UseCase für das Senden einer Nachricht an die KI.
 *
 * Der Tool-Loop ist deterministisch:
 * 1. Stream vollständig einsammeln
 * 2. einmalig parsen
 * 3. alle gefundenen Tool-Calls parallel ausführen
 * 4. Ergebnisse als Kontext-Nachricht anhängen (nur Working Memory, nicht die sichtbare History)
 * 5. wiederholen — Abbruch, sobald eine Iteration keine neuen Tool-Calls mehr produziert.
 */
@kotlin.Metadata(mv = {2, 4, 0}, k = 1, xi = 48, d1 = {"\u0000\u008e\u0001\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000e\n\u0000\n\u0002\u0010\b\n\u0000\n\u0002\u0010\t\n\u0000\n\u0002\u0010\"\n\u0000\n\u0002\u0010 \n\u0002\b\u0005\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0010!\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\r\u0018\u00002\u00020\u0001:\u0001>B+\b\u0007\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\u0006\u0010\u0004\u001a\u00020\u0005\u0012\f\b\u0001\u0010\u0006\u001a\u00020\u0007:\u0002\b\b\u001a\u0002\b\u000b\u00a2\u0006\u0004\b\t\u0010\nJP\u0010\u001a\u001a\u00020\u001b2\u0006\u0010\u001c\u001a\u00020\u001d2\u0006\u0010\u001e\u001a\u00020\u001f2\u0006\u0010 \u001a\u00020\r2\f\u0010!\u001a\b\u0012\u0004\u0012\u00020\u001b0\"2\u0012\u0010#\u001a\u000e\u0012\u0004\u0012\u00020%\u0012\u0004\u0012\u00020\u001b0$2\u0006\u0010&\u001a\u00020%H\u0086@\u00a2\u0006\u0002\u0010'J\u001e\u0010(\u001a\b\u0012\u0004\u0012\u00020*0)2\u0006\u0010+\u001a\u00020\u001f2\u0006\u0010,\u001a\u00020\rH\u0002J\u001e\u0010-\u001a\u00020.2\u0006\u0010/\u001a\u0002002\u0006\u00101\u001a\u000202H\u0082@\u00a2\u0006\u0002\u00103J\u0016\u00104\u001a\u00020\r2\f\u00105\u001a\b\u0012\u0004\u0012\u00020.0\u0015H\u0002J\u0018\u00106\u001a\u00020\u001b2\u0006\u0010+\u001a\u00020\u001f2\u0006\u00107\u001a\u00020*H\u0002J\u0016\u00108\u001a\u00020\u001b2\f\u00109\u001a\b\u0012\u0004\u0012\u00020\r0)H\u0002J\u0010\u0010:\u001a\u00020\r2\u0006\u0010;\u001a\u00020\rH\u0002J\u0010\u0010<\u001a\u00020\r2\u0006\u0010=\u001a\u00020\rH\u0002R\u000e\u0010\u0002\u001a\u00020\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0004\u001a\u00020\u0005X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0015\u0010\u0006\u001a\u00020\u00078\u0002X\u0083\u0004\u0092\u0002\u0002\b\b\u00a2\u0006\u0002\n\u0000R\u000e\u0010\f\u001a\u00020\rX\u0082D\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000e\u001a\u00020\u000fX\u0082D\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0010\u001a\u00020\u0011X\u0082D\u00a2\u0006\u0002\n\u0000R\u0014\u0010\u0012\u001a\b\u0012\u0004\u0012\u00020\r0\u0013X\u0082\u0004\u00a2\u0006\u0002\n\u0000R!\u0010\u0014\u001a\b\u0012\u0004\u0012\u00020\r0\u00158BX\u0082\u0084\u0002\u00a2\u0006\f\n\u0004\b\u0018\u0010\u0019\u001a\u0004\b\u0016\u0010\u0017\u00a8\u0006?"}, d2 = {"Lcom/example/jarvis/domain/usecase/SendMessageUseCase;", "", "modelManager", "Lcom/example/jarvis/ModelManager;", "sessionManager", "Lcom/example/jarvis/SessionManager;", "context", "Landroid/content/Context;", "Ldagger/hilt/android/qualifiers/ApplicationContext;", "<init>", "(Lcom/example/jarvis/ModelManager;Lcom/example/jarvis/SessionManager;Landroid/content/Context;)V", "Ljavax/inject/Inject;", "TAG", "", "MAX_TOOL_ITERATIONS", "", "PERSIST_THROTTLE_MS", "", "DEFAULT_TITLES", "", "toolClosingTags", "", "getToolClosingTags", "()Ljava/util/List;", "toolClosingTags$delegate", "Lkotlin/Lazy;", "execute", "", "scope", "Lkotlinx/coroutines/CoroutineScope;", "currentSession", "Lcom/example/jarvis/ChatSession;", "text", "onSessionUpdated", "Lkotlin/Function0;", "onUiStateUpdate", "Lkotlin/Function1;", "Lcom/example/jarvis/ChatUiState;", "initialUiState", "(Lkotlinx/coroutines/CoroutineScope;Lcom/example/jarvis/ChatSession;Ljava/lang/String;Lkotlin/jvm/functions/Function0;Lkotlin/jvm/functions/Function1;Lcom/example/jarvis/ChatUiState;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "buildWorkingContext", "", "Lcom/example/jarvis/ChatMessage;", "session", "toolInstructions", "executeToolCall", "Lcom/example/jarvis/domain/toolcall/ToolCallRecord;", "call", "Lcom/example/jarvis/tools/ParsedToolCall;", "toolContext", "Lcom/example/jarvis/tools/ToolContext;", "(Lcom/example/jarvis/tools/ParsedToolCall;Lcom/example/jarvis/tools/ToolContext;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "buildToolResultContext", "records", "upsertAiMessage", "msg", "recordStateChange", "appliedStateTags", "sanitizeTitle", "raw", "generateFallbackTitle", "prompt", "ToolCallStopSignal", "app"})
public final class SendMessageUseCase {
    @org.jetbrains.annotations.NotNull()
    private final com.example.jarvis.ModelManager modelManager = null;
    @org.jetbrains.annotations.NotNull()
    private final com.example.jarvis.SessionManager sessionManager = null;
    @dagger.hilt.android.qualifiers.ApplicationContext()
    @org.jetbrains.annotations.NotNull()
    private final android.content.Context context = null;
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String TAG = "SendMessageUseCase";
    private final int MAX_TOOL_ITERATIONS = 5;
    
    /**
     * Drossel für Disk-Writes während des Streamings (Write-Through, aber nicht pro Token).
     */
    private final long PERSIST_THROTTLE_MS = 300L;
    @org.jetbrains.annotations.NotNull()
    private final java.util.Set<java.lang.String> DEFAULT_TITLES = null;
    
    /**
     * Schließt die Schließ-Tags nur echter TOOLS ab (nicht der State-Tags!).
     * State-Tags wie <think:active> dürfen die Generierung niemals beenden —
     * sonst wäre die Antwort ab der State-Wechsel-Stelle leer.
     */
    @org.jetbrains.annotations.NotNull()
    private final kotlin.Lazy toolClosingTags$delegate = null;
    
    @javax.inject.Inject()
    public SendMessageUseCase(@org.jetbrains.annotations.NotNull()
    com.example.jarvis.ModelManager modelManager, @org.jetbrains.annotations.NotNull()
    com.example.jarvis.SessionManager sessionManager, @dagger.hilt.android.qualifiers.ApplicationContext()
    @org.jetbrains.annotations.NotNull()
    android.content.Context context) {
        super();
    }
    
    /**
     * Schließt die Schließ-Tags nur echter TOOLS ab (nicht der State-Tags!).
     * State-Tags wie <think:active> dürfen die Generierung niemals beenden —
     * sonst wäre die Antwort ab der State-Wechsel-Stelle leer.
     */
    private final java.util.List<java.lang.String> getToolClosingTags() {
        return null;
    }
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.Object execute(@org.jetbrains.annotations.NotNull()
    kotlinx.coroutines.CoroutineScope scope, @org.jetbrains.annotations.NotNull()
    com.example.jarvis.ChatSession currentSession, @org.jetbrains.annotations.NotNull()
    java.lang.String text, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onSessionUpdated, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super com.example.jarvis.ChatUiState, kotlin.Unit> onUiStateUpdate, @org.jetbrains.annotations.NotNull()
    com.example.jarvis.ChatUiState initialUiState, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super kotlin.Unit> $completion) {
        return null;
    }
    
    /**
     * Baut den Working Context für das LLM: bereinigte Vergangenheits-Messages
     * (inkl. postToolText der KI!), die aktuelle Nutzernachricht und den
     * System-Prompt mit Tool-Dokumentation als einzige, konsistente System-Anleitung.
     */
    private final java.util.List<com.example.jarvis.ChatMessage> buildWorkingContext(com.example.jarvis.ChatSession session, java.lang.String toolInstructions) {
        return null;
    }
    
    /**
     * Führt einen einzelnen Tool-Call aus und wrapped das Ergebnis strukturiert in einen Record.
     */
    private final java.lang.Object executeToolCall(com.example.jarvis.tools.ParsedToolCall call, com.example.jarvis.tools.ToolContext toolContext, kotlin.coroutines.Continuation<? super com.example.jarvis.domain.toolcall.ToolCallRecord> $completion) {
        return null;
    }
    
    /**
     * Fasst alle Daten-Tool-Ergebnisse einer Iteration zu einer sauberen Kontext-Nachricht zusammen.
     */
    private final java.lang.String buildToolResultContext(java.util.List<com.example.jarvis.domain.toolcall.ToolCallRecord> records) {
        return null;
    }
    
    private final void upsertAiMessage(com.example.jarvis.ChatSession session, com.example.jarvis.ChatMessage msg) {
    }
    
    /**
     * Merkt sich den aktuell aktiven State-Tag für die Anzeige im Verlauf
     * (kleines Feld an der AI-Message, analog zu Tool-Cards). Doppelt wird nie
     * geloggt — pro Nachricht wird jeder gewechselte State nur einmal angezeigt.
     */
    private final void recordStateChange(java.util.List<java.lang.String> appliedStateTags) {
    }
    
    private final java.lang.String sanitizeTitle(java.lang.String raw) {
        return null;
    }
    
    private final java.lang.String generateFallbackTitle(java.lang.String prompt) {
        return null;
    }
    
    /**
     * Clientseitiger Hard-Stop: wirft, sobald ein vollständiger Tool-Call im Stream landet.
     */
    @kotlin.Metadata(mv = {2, 4, 0}, k = 1, xi = 48, d1 = {"\u0000\u0010\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0003\b\u0002\u0018\u00002\u00060\u0001j\u0002`\u0002B\u0007\u00a2\u0006\u0004\b\u0003\u0010\u0004\u00a8\u0006\u0005"}, d2 = {"Lcom/example/jarvis/domain/usecase/SendMessageUseCase$ToolCallStopSignal;", "Ljava/lang/Exception;", "Lkotlin/Exception;", "<init>", "()V", "app"})
    static final class ToolCallStopSignal extends java.lang.Exception {
        
        public ToolCallStopSignal() {
            super();
        }
    }
}