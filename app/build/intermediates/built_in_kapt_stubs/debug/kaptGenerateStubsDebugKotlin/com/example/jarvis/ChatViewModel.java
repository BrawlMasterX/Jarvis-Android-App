package com.example.jarvis;

@kotlin.Metadata(mv = {2, 4, 0}, k = 1, xi = 48, d1 = {"\u0000x\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\u000e\n\u0002\b\u0002\n\u0002\u0010 \n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0002\n\u0002\b\u0007\n\u0002\u0018\u0002\n\u0002\b\u0006\n\u0002\u0018\u0002\n\u0002\b\u0010\n\u0002\u0018\u0002\b\u0007\u0018\u00002\u00020\u0001B%\b\u0007\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\u0006\u0010\u0004\u001a\u00020\u0005\u0012\u0006\u0010\u0006\u001a\u00020\u0007\u001a\u0002\b\n\u00a2\u0006\u0004\b\b\u0010\tJ\u0006\u0010 \u001a\u00020!J\u0006\u0010\"\u001a\u00020!J\u0006\u0010#\u001a\u00020!J\u0006\u0010$\u001a\u00020!J\u0006\u0010%\u001a\u00020!J\b\u0010&\u001a\u00020!H\u0002J\u0006\u0010'\u001a\u00020!J\u0006\u0010(\u001a\u00020)J\u000e\u0010*\u001a\u00020!2\u0006\u0010+\u001a\u00020)J\u000e\u0010,\u001a\u00020!2\u0006\u0010-\u001a\u00020\u0016J\u001e\u0010.\u001a\u00020!2\u0006\u0010-\u001a\u00020\u00162\u000e\b\u0002\u0010/\u001a\b\u0012\u0004\u0012\u00020!00J\u001e\u00101\u001a\u00020!2\u0006\u00102\u001a\u00020\u00162\u000e\b\u0002\u0010/\u001a\b\u0012\u0004\u0012\u00020!00J\u001e\u00103\u001a\u00020!2\u0006\u00104\u001a\u00020\u00162\u000e\b\u0002\u0010/\u001a\b\u0012\u0004\u0012\u00020!00J&\u00105\u001a\u00020!2\u0006\u00104\u001a\u00020\u00162\u0006\u00106\u001a\u00020\u00162\u000e\b\u0002\u0010/\u001a\b\u0012\u0004\u0012\u00020!00J\u001e\u00107\u001a\u00020!2\u0006\u00108\u001a\u00020\u00162\u000e\b\u0002\u0010/\u001a\b\u0012\u0004\u0012\u00020!00J\u0006\u00109\u001a\u00020!J\u0006\u0010:\u001a\u00020!J\u001e\u0010;\u001a\u00020!2\u0006\u0010<\u001a\u00020\u00162\u000e\b\u0002\u0010/\u001a\b\u0012\u0004\u0012\u00020!00J\u0016\u0010=\u001a\u00020!2\u000e\b\u0002\u0010/\u001a\b\u0012\u0004\u0012\u00020!00J\u0018\u0010>\u001a\u00020!2\u000e\b\u0002\u0010/\u001a\b\u0012\u0004\u0012\u00020!00H\u0002J\b\u0010?\u001a\u00020!H\u0014R\u000e\u0010\u0002\u001a\u00020\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0004\u001a\u00020\u0005X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0006\u001a\u00020\u0007X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0014\u0010\u000b\u001a\b\u0012\u0004\u0012\u00020\r0\fX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0017\u0010\u000e\u001a\b\u0012\u0004\u0012\u00020\r0\u000f\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0010\u0010\u0011R\u0017\u0010\u0012\u001a\b\u0012\u0004\u0012\u00020\u00130\u000f\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0014\u0010\u0011R\u0019\u0010\u0015\u001a\n\u0012\u0006\u0012\u0004\u0018\u00010\u00160\u000f\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0017\u0010\u0011R\u001d\u0010\u0018\u001a\u000e\u0012\n\u0012\b\u0012\u0004\u0012\u00020\u00130\u00190\u000f\u00a2\u0006\b\n\u0000\u001a\u0004\b\u001a\u0010\u0011R\u0017\u0010\u001b\u001a\b\u0012\u0004\u0012\u00020\u001c0\u000f\u00a2\u0006\b\n\u0000\u001a\u0004\b\u001d\u0010\u0011R\u0010\u0010\u001e\u001a\u0004\u0018\u00010\u001fX\u0082\u000e\u00a2\u0006\u0002\n\u0000\u00ca\u0001\u0002\bA\u00a8\u0006@"}, d2 = {"Lcom/example/jarvis/ChatViewModel;", "Landroidx/lifecycle/ViewModel;", "modelManager", "Lcom/example/jarvis/ModelManager;", "sendMessageUseCase", "Lcom/example/jarvis/domain/usecase/SendMessageUseCase;", "sessionManager", "Lcom/example/jarvis/SessionManager;", "<init>", "(Lcom/example/jarvis/ModelManager;Lcom/example/jarvis/domain/usecase/SendMessageUseCase;Lcom/example/jarvis/SessionManager;)V", "Ljavax/inject/Inject;", "_uiState", "Lkotlinx/coroutines/flow/MutableStateFlow;", "Lcom/example/jarvis/ChatUiState;", "uiState", "Lkotlinx/coroutines/flow/StateFlow;", "getUiState", "()Lkotlinx/coroutines/flow/StateFlow;", "currentModel", "Lcom/example/jarvis/ModelInfo;", "getCurrentModel", "modelName", "", "getModelName", "availableModels", "", "getAvailableModels", "modelStatus", "Lcom/example/jarvis/ModelStatusInfo;", "getModelStatus", "activeGenerationJob", "Lkotlinx/coroutines/Job;", "extendModelTimer", "", "unloadModelNow", "refreshModelStatus", "checkAndAutoLoadOnResume", "refreshModels", "observeLoading", "stopGeneration", "createNewChat", "Lcom/example/jarvis/ChatSession;", "loadSession", "session", "loadSessionById", "sessionId", "deleteSession", "onSessionUpdated", "Lkotlin/Function0;", "sendMessage", "text", "deleteMessage", "messageId", "editUserMessage", "newText", "regenerateAiResponse", "aiMessageId", "showModelSelectionSheet", "dismissModelSelectionSheet", "switchModel", "path", "switchToSimulation", "checkAndPerformAutoResend", "onCleared", "app", "Ldagger/hilt/android/lifecycle/HiltViewModel;"})
@dagger.hilt.android.lifecycle.HiltViewModel()
public final class ChatViewModel extends androidx.lifecycle.ViewModel {
    @org.jetbrains.annotations.NotNull()
    private final com.example.jarvis.ModelManager modelManager = null;
    @org.jetbrains.annotations.NotNull()
    private final com.example.jarvis.domain.usecase.SendMessageUseCase sendMessageUseCase = null;
    @org.jetbrains.annotations.NotNull()
    private final com.example.jarvis.SessionManager sessionManager = null;
    @org.jetbrains.annotations.NotNull()
    private final kotlinx.coroutines.flow.MutableStateFlow<com.example.jarvis.ChatUiState> _uiState = null;
    @org.jetbrains.annotations.NotNull()
    private final kotlinx.coroutines.flow.StateFlow<com.example.jarvis.ChatUiState> uiState = null;
    @org.jetbrains.annotations.NotNull()
    private final kotlinx.coroutines.flow.StateFlow<com.example.jarvis.ModelInfo> currentModel = null;
    @org.jetbrains.annotations.NotNull()
    private final kotlinx.coroutines.flow.StateFlow<java.lang.String> modelName = null;
    @org.jetbrains.annotations.NotNull()
    private final kotlinx.coroutines.flow.StateFlow<java.util.List<com.example.jarvis.ModelInfo>> availableModels = null;
    @org.jetbrains.annotations.NotNull()
    private final kotlinx.coroutines.flow.StateFlow<com.example.jarvis.ModelStatusInfo> modelStatus = null;
    @org.jetbrains.annotations.Nullable()
    private kotlinx.coroutines.Job activeGenerationJob;
    
    @javax.inject.Inject()
    public ChatViewModel(@org.jetbrains.annotations.NotNull()
    com.example.jarvis.ModelManager modelManager, @org.jetbrains.annotations.NotNull()
    com.example.jarvis.domain.usecase.SendMessageUseCase sendMessageUseCase, @org.jetbrains.annotations.NotNull()
    com.example.jarvis.SessionManager sessionManager) {
        super();
    }
    
    @org.jetbrains.annotations.NotNull()
    public final kotlinx.coroutines.flow.StateFlow<com.example.jarvis.ChatUiState> getUiState() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final kotlinx.coroutines.flow.StateFlow<com.example.jarvis.ModelInfo> getCurrentModel() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final kotlinx.coroutines.flow.StateFlow<java.lang.String> getModelName() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final kotlinx.coroutines.flow.StateFlow<java.util.List<com.example.jarvis.ModelInfo>> getAvailableModels() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final kotlinx.coroutines.flow.StateFlow<com.example.jarvis.ModelStatusInfo> getModelStatus() {
        return null;
    }
    
    public final void extendModelTimer() {
    }
    
    public final void unloadModelNow() {
    }
    
    public final void refreshModelStatus() {
    }
    
    public final void checkAndAutoLoadOnResume() {
    }
    
    public final void refreshModels() {
    }
    
    private final void observeLoading() {
    }
    
    public final void stopGeneration() {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.example.jarvis.ChatSession createNewChat() {
        return null;
    }
    
    public final void loadSession(@org.jetbrains.annotations.NotNull()
    com.example.jarvis.ChatSession session) {
    }
    
    public final void loadSessionById(@org.jetbrains.annotations.NotNull()
    java.lang.String sessionId) {
    }
    
    public final void deleteSession(@org.jetbrains.annotations.NotNull()
    java.lang.String sessionId, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onSessionUpdated) {
    }
    
    public final void sendMessage(@org.jetbrains.annotations.NotNull()
    java.lang.String text, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onSessionUpdated) {
    }
    
    public final void deleteMessage(@org.jetbrains.annotations.NotNull()
    java.lang.String messageId, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onSessionUpdated) {
    }
    
    public final void editUserMessage(@org.jetbrains.annotations.NotNull()
    java.lang.String messageId, @org.jetbrains.annotations.NotNull()
    java.lang.String newText, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onSessionUpdated) {
    }
    
    public final void regenerateAiResponse(@org.jetbrains.annotations.NotNull()
    java.lang.String aiMessageId, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onSessionUpdated) {
    }
    
    public final void showModelSelectionSheet() {
    }
    
    public final void dismissModelSelectionSheet() {
    }
    
    public final void switchModel(@org.jetbrains.annotations.NotNull()
    java.lang.String path, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onSessionUpdated) {
    }
    
    public final void switchToSimulation(@org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onSessionUpdated) {
    }
    
    private final void checkAndPerformAutoResend(kotlin.jvm.functions.Function0<kotlin.Unit> onSessionUpdated) {
    }
    
    @java.lang.Override()
    protected void onCleared() {
    }
}