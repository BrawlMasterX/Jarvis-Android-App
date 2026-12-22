package com.example.jarvis.domain.usecase;

/**
 * UseCase für das Senden einer Nachricht an die KI.
 * Steuert Orchestrierung zwischen ChatSession, Tool Calling Pipeline, ModelManager und SessionManager.
 */
@kotlin.Metadata(mv = {2, 2, 0}, k = 1, xi = 48, d1 = {"\u0000V\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0010\u000e\n\u0000\n\u0002\u0010\b\n\u0000\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0003\u0018\u00002\u00020\u0001B+\b\u0007\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\u0006\u0010\u0004\u001a\u00020\u0005\u0012\u0006\u0010\u0006\u001a\u00020\u0007\u0012\b\b\u0001\u0010\b\u001a\u00020\t\u00a2\u0006\u0004\b\n\u0010\u000bJP\u0010\u0010\u001a\u00020\u00112\u0006\u0010\u0012\u001a\u00020\u00132\u0006\u0010\u0014\u001a\u00020\u00152\u0006\u0010\u0016\u001a\u00020\r2\f\u0010\u0017\u001a\b\u0012\u0004\u0012\u00020\u00110\u00182\u0012\u0010\u0019\u001a\u000e\u0012\u0004\u0012\u00020\u001b\u0012\u0004\u0012\u00020\u00110\u001a2\u0006\u0010\u001c\u001a\u00020\u001bH\u0087@\u00a2\u0006\u0002\u0010\u001dR\u000e\u0010\u0002\u001a\u00020\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0004\u001a\u00020\u0005X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0006\u001a\u00020\u0007X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\b\u001a\u00020\tX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\f\u001a\u00020\rX\u0082D\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000e\u001a\u00020\u000fX\u0082D\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u001e"}, d2 = {"Lcom/example/jarvis/domain/usecase/SendMessageUseCase;", "", "modelManager", "Lcom/example/jarvis/ModelManager;", "sessionManager", "Lcom/example/jarvis/SessionManager;", "titleGenerator", "Lcom/example/jarvis/domain/usecase/ChatTitleGenerator;", "context", "Landroid/content/Context;", "<init>", "(Lcom/example/jarvis/ModelManager;Lcom/example/jarvis/SessionManager;Lcom/example/jarvis/domain/usecase/ChatTitleGenerator;Landroid/content/Context;)V", "TAG", "", "MAX_TOOL_ITERATIONS", "", "execute", "", "scope", "Lkotlinx/coroutines/CoroutineScope;", "currentSession", "Lcom/example/jarvis/ChatSession;", "text", "onSessionUpdated", "Lkotlin/Function0;", "onUiStateUpdate", "Lkotlin/Function1;", "Lcom/example/jarvis/ChatUiState;", "initialUiState", "(Lkotlinx/coroutines/CoroutineScope;Lcom/example/jarvis/ChatSession;Ljava/lang/String;Lkotlin/jvm/functions/Function0;Lkotlin/jvm/functions/Function1;Lcom/example/jarvis/ChatUiState;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "app_debug"})
public final class SendMessageUseCase {
    @org.jetbrains.annotations.NotNull()
    private final com.example.jarvis.ModelManager modelManager = null;
    @org.jetbrains.annotations.NotNull()
    private final com.example.jarvis.SessionManager sessionManager = null;
    @org.jetbrains.annotations.NotNull()
    private final com.example.jarvis.domain.usecase.ChatTitleGenerator titleGenerator = null;
    @org.jetbrains.annotations.NotNull()
    private final android.content.Context context = null;
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String TAG = "SendMessageUseCase";
    private final int MAX_TOOL_ITERATIONS = 5;
    
    @javax.inject.Inject()
    public SendMessageUseCase(@org.jetbrains.annotations.NotNull()
    com.example.jarvis.ModelManager modelManager, @org.jetbrains.annotations.NotNull()
    com.example.jarvis.SessionManager sessionManager, @org.jetbrains.annotations.NotNull()
    com.example.jarvis.domain.usecase.ChatTitleGenerator titleGenerator, @dagger.hilt.android.qualifiers.ApplicationContext()
    @org.jetbrains.annotations.NotNull()
    android.content.Context context) {
        super();
    }
    
    @androidx.annotation.RequiresApi(value = android.os.Build.VERSION_CODES.N)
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
}