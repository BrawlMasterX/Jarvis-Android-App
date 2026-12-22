package com.example.jarvis;

@kotlin.Metadata(mv = {2, 2, 0}, k = 1, xi = 48, d1 = {"\u0000\u009e\u0001\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0010\u000e\n\u0002\b\u0007\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\u0010\u000b\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0010 \n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0004\n\u0002\u0010\u0002\n\u0002\b\u0017\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\u0010\u0007\n\u0002\b\u0002\n\u0002\u0010\"\n\u0002\b\u0004\n\u0002\u0010\b\n\u0002\b\u0006\n\u0002\u0018\u0002\n\u0002\b\u0004\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\r\u0018\u00002\u00020\u0001B\u000f\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\u0004\b\u0004\u0010\u0005J\u0010\u0010\"\u001a\u00020\u00172\u0006\u0010#\u001a\u00020$H\u0002J\u0010\u0010%\u001a\u0004\u0018\u00010\u00172\u0006\u0010&\u001a\u00020\u0007J\f\u0010'\u001a\b\u0012\u0004\u0012\u00020\u00170\u001bJ\u0006\u0010(\u001a\u00020)J\u0010\u0010*\u001a\u00020\u000f2\u0006\u0010+\u001a\u00020\u0017H\u0002J|\u0010,\u001a\u00020)2\u0006\u0010&\u001a\u00020\u00072\b\u0010-\u001a\u0004\u0018\u00010\u00072\b\u0010.\u001a\u0004\u0018\u00010\u00072\u0006\u0010/\u001a\u00020\u00122\u0006\u00100\u001a\u00020\u00122\u0006\u00101\u001a\u00020\u00122\n\b\u0002\u00102\u001a\u0004\u0018\u00010\u00072\n\b\u0002\u00103\u001a\u0004\u0018\u00010\u00072\n\b\u0002\u00104\u001a\u0004\u0018\u00010\u00072\n\b\u0002\u00105\u001a\u0004\u0018\u00010\u00072\u0010\b\u0002\u00106\u001a\n\u0012\u0004\u0012\u00020\u0007\u0018\u00010\u001bJn\u00107\u001a\u00020\u00122\u0006\u00108\u001a\u00020\u00072\n\b\u0002\u00103\u001a\u0004\u0018\u00010\u00072\n\b\u0002\u0010-\u001a\u0004\u0018\u00010\u00072\n\b\u0002\u00109\u001a\u0004\u0018\u00010\u00072\n\b\u0002\u0010.\u001a\u0004\u0018\u00010\u00072\b\b\u0002\u0010/\u001a\u00020\u00122\b\b\u0002\u00100\u001a\u00020\u00122\b\b\u0002\u00101\u001a\u00020\u00122\b\b\u0002\u0010:\u001a\u00020\u0007H\u0086@\u00a2\u0006\u0002\u0010;J4\u0010<\u001a\u00020\u00122\f\u0010=\u001a\b\u0012\u0004\u0012\u00020\u00070\u001b2\n\b\u0002\u0010-\u001a\u0004\u0018\u00010\u00072\n\b\u0002\u0010.\u001a\u0004\u0018\u00010\u0007H\u0086@\u00a2\u0006\u0002\u0010>Jd\u0010?\u001a\u00020\u00122\u0006\u0010@\u001a\u00020A2\n\b\u0002\u0010-\u001a\u0004\u0018\u00010\u00072\n\b\u0002\u0010.\u001a\u0004\u0018\u00010\u00072\b\b\u0002\u0010/\u001a\u00020\u00122\b\b\u0002\u00100\u001a\u00020\u00122\b\b\u0002\u00101\u001a\u00020\u00122\u0016\b\u0002\u0010B\u001a\u0010\u0012\u0004\u0012\u00020D\u0012\u0004\u0012\u00020)\u0018\u00010CH\u0086@\u00a2\u0006\u0002\u0010EJ\f\u0010F\u001a\b\u0012\u0004\u0012\u00020\u00070GJ\u000e\u0010H\u001a\u00020)2\u0006\u0010&\u001a\u00020\u0007J\u0016\u0010I\u001a\u00020)2\u0006\u0010&\u001a\u00020\u0007H\u0086@\u00a2\u0006\u0002\u0010JJ\u000e\u0010K\u001a\u00020LH\u0086@\u00a2\u0006\u0002\u0010MJ\b\u0010N\u001a\u00020)H\u0002J\b\u0010O\u001a\u00020)H\u0002J\b\u0010P\u001a\u0004\u0018\u00010\u0007J\u0006\u0010Q\u001a\u00020\u0007J\u0016\u0010R\u001a\b\u0012\u0004\u0012\u00020\u00070SH\u0086@\u00a2\u0006\u0004\bT\u0010MJ\b\u0010U\u001a\u00020)H\u0002J\u001c\u0010V\u001a\u00020\u00072\f\u0010W\u001a\b\u0012\u0004\u0012\u00020X0\u001bH\u0086@\u00a2\u0006\u0002\u0010YJ\u001a\u0010Z\u001a\b\u0012\u0004\u0012\u00020\\0[2\f\u0010W\u001a\b\u0012\u0004\u0012\u00020X0\u001bJ\b\u0010]\u001a\u0004\u0018\u00010\u0007J\u0010\u0010^\u001a\u00020)2\b\u0010&\u001a\u0004\u0018\u00010\u0007J\u0006\u0010_\u001a\u00020\u0007J\u000e\u0010`\u001a\u00020)2\u0006\u0010a\u001a\u00020\u0007J&\u0010b\u001a\u00020\u00072\b\u0010c\u001a\u0004\u0018\u00010\u00072\f\u0010W\u001a\b\u0012\u0004\u0012\u00020X0\u001bH\u0086@\u00a2\u0006\u0002\u0010dJ\u0006\u0010e\u001a\u00020\u000fJ\u000e\u0010f\u001a\u00020\u00122\u0006\u0010@\u001a\u00020AJ\u000e\u0010g\u001a\u00020\u00072\u0006\u0010@\u001a\u00020AJ\u0006\u0010h\u001a\u00020)R\u000e\u0010\u0002\u001a\u00020\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0006\u001a\u00020\u0007X\u0082D\u00a2\u0006\u0002\n\u0000R\u000e\u0010\b\u001a\u00020\u0007X\u0082D\u00a2\u0006\u0002\n\u0000R\u000e\u0010\t\u001a\u00020\u0007X\u0082D\u00a2\u0006\u0002\n\u0000R\u000e\u0010\n\u001a\u00020\u0007X\u0082D\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000b\u001a\u00020\u0007X\u0082D\u00a2\u0006\u0002\n\u0000R\u000e\u0010\f\u001a\u00020\u0007X\u0082D\u00a2\u0006\u0002\n\u0000R\u0010\u0010\r\u001a\u0004\u0018\u00010\u0007X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000e\u001a\u00020\u000fX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0014\u0010\u0010\u001a\b\u0012\u0004\u0012\u00020\u00120\u0011X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0017\u0010\u0013\u001a\b\u0012\u0004\u0012\u00020\u00120\u0014\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0013\u0010\u0015R\u0014\u0010\u0016\u001a\b\u0012\u0004\u0012\u00020\u00170\u0011X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0017\u0010\u0018\u001a\b\u0012\u0004\u0012\u00020\u00170\u0014\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0019\u0010\u0015R\u001a\u0010\u001a\u001a\u000e\u0012\n\u0012\b\u0012\u0004\u0012\u00020\u00170\u001b0\u0011X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u001d\u0010\u001c\u001a\u000e\u0012\n\u0012\b\u0012\u0004\u0012\u00020\u00170\u001b0\u0014\u00a2\u0006\b\n\u0000\u001a\u0004\b\u001d\u0010\u0015R\u000e\u0010\u001e\u001a\u00020\u001fX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0010\u0010 \u001a\u0004\u0018\u00010!X\u0082\u000e\u00a2\u0006\u0002\n\u0000\u00a8\u0006i"}, d2 = {"Lcom/example/jarvis/ModelManager;", "", "context", "Landroid/content/Context;", "<init>", "(Landroid/content/Context;)V", "TAG", "", "PREFS_NAME", "KEY_LAST_MODEL_PATH", "KEY_ALL_MODELS", "KEY_TITLE_MODEL_PATH", "KEY_TITLE_GENERATION_TIMING", "localModelPath", "chatEngine", "Lcom/example/jarvis/engine/ChatEngine;", "_isLoading", "Lkotlinx/coroutines/flow/MutableStateFlow;", "", "isLoading", "Lkotlinx/coroutines/flow/StateFlow;", "()Lkotlinx/coroutines/flow/StateFlow;", "_currentModel", "Lcom/example/jarvis/ModelInfo;", "currentModel", "getCurrentModel", "_availableModels", "", "availableModels", "getAvailableModels", "managerScope", "Lkotlinx/coroutines/CoroutineScope;", "inactivityJob", "Lkotlinx/coroutines/Job;", "getModelInfoForFile", "file", "Ljava/io/File;", "getModelInfoForPath", "path", "getSavedModels", "refreshAvailableModels", "", "createEngineForModel", "modelInfo", "updateModelMetadata", "customName", "description", "supportsThinking", "supportsFileUploads", "supportsVision", "remoteUrl", "remoteModelName", "titleTiming", "titleModelPath", "chainPaths", "saveRemoteModel", "url", "apiKey", "modelType", "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;ZZZLjava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "saveChainModel", "modelPaths", "(Ljava/util/List;Ljava/lang/String;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "saveModelUri", "uri", "Landroid/net/Uri;", "onProgress", "Lkotlin/Function1;", "", "(Landroid/net/Uri;Ljava/lang/String;Ljava/lang/String;ZZZLkotlin/jvm/functions/Function1;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "getSavedModelPaths", "", "removeModel", "switchModel", "(Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "switchToSimulation", "", "(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "resetInactivityTimer", "unloadModel", "getLocalModelName", "getModelDisplayName", "testCurrentEngine", "Lkotlin/Result;", "testCurrentEngine-IoAF18A", "loadPersistedModel", "chat", "messages", "Lcom/example/jarvis/ChatMessage;", "(Ljava/util/List;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "chatStream", "Lkotlinx/coroutines/flow/Flow;", "Lcom/example/jarvis/engine/ChatStreamEvent;", "getTitleModelPath", "setTitleModelPath", "getTitleGenerationTiming", "setTitleGenerationTiming", "timing", "generateWithModel", "modelPath", "(Ljava/lang/String;Ljava/util/List;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "getCurrentEngine", "validateModelFile", "getFileName", "shutdown", "app_debug"})
public final class ModelManager {
    @org.jetbrains.annotations.NotNull()
    private final android.content.Context context = null;
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String TAG = "ModelManager";
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String PREFS_NAME = "ai_model_prefs";
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String KEY_LAST_MODEL_PATH = "last_used_model_path";
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String KEY_ALL_MODELS = "all_model_paths";
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String KEY_TITLE_MODEL_PATH = "title_model_path";
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String KEY_TITLE_GENERATION_TIMING = "title_generation_timing";
    @org.jetbrains.annotations.Nullable()
    private java.lang.String localModelPath;
    @org.jetbrains.annotations.NotNull()
    private com.example.jarvis.engine.ChatEngine chatEngine;
    @org.jetbrains.annotations.NotNull()
    private final kotlinx.coroutines.flow.MutableStateFlow<java.lang.Boolean> _isLoading = null;
    @org.jetbrains.annotations.NotNull()
    private final kotlinx.coroutines.flow.StateFlow<java.lang.Boolean> isLoading = null;
    @org.jetbrains.annotations.NotNull()
    private final kotlinx.coroutines.flow.MutableStateFlow<com.example.jarvis.ModelInfo> _currentModel = null;
    @org.jetbrains.annotations.NotNull()
    private final kotlinx.coroutines.flow.StateFlow<com.example.jarvis.ModelInfo> currentModel = null;
    @org.jetbrains.annotations.NotNull()
    private final kotlinx.coroutines.flow.MutableStateFlow<java.util.List<com.example.jarvis.ModelInfo>> _availableModels = null;
    @org.jetbrains.annotations.NotNull()
    private final kotlinx.coroutines.flow.StateFlow<java.util.List<com.example.jarvis.ModelInfo>> availableModels = null;
    @org.jetbrains.annotations.NotNull()
    private final kotlinx.coroutines.CoroutineScope managerScope = null;
    @org.jetbrains.annotations.Nullable()
    private kotlinx.coroutines.Job inactivityJob;
    
    public ModelManager(@org.jetbrains.annotations.NotNull()
    android.content.Context context) {
        super();
    }
    
    @org.jetbrains.annotations.NotNull()
    public final kotlinx.coroutines.flow.StateFlow<java.lang.Boolean> isLoading() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final kotlinx.coroutines.flow.StateFlow<com.example.jarvis.ModelInfo> getCurrentModel() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final kotlinx.coroutines.flow.StateFlow<java.util.List<com.example.jarvis.ModelInfo>> getAvailableModels() {
        return null;
    }
    
    private final com.example.jarvis.ModelInfo getModelInfoForFile(java.io.File file) {
        return null;
    }
    
    @org.jetbrains.annotations.Nullable()
    public final com.example.jarvis.ModelInfo getModelInfoForPath(@org.jetbrains.annotations.NotNull()
    java.lang.String path) {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.util.List<com.example.jarvis.ModelInfo> getSavedModels() {
        return null;
    }
    
    public final void refreshAvailableModels() {
    }
    
    private final com.example.jarvis.engine.ChatEngine createEngineForModel(com.example.jarvis.ModelInfo modelInfo) {
        return null;
    }
    
    public final void updateModelMetadata(@org.jetbrains.annotations.NotNull()
    java.lang.String path, @org.jetbrains.annotations.Nullable()
    java.lang.String customName, @org.jetbrains.annotations.Nullable()
    java.lang.String description, boolean supportsThinking, boolean supportsFileUploads, boolean supportsVision, @org.jetbrains.annotations.Nullable()
    java.lang.String remoteUrl, @org.jetbrains.annotations.Nullable()
    java.lang.String remoteModelName, @org.jetbrains.annotations.Nullable()
    java.lang.String titleTiming, @org.jetbrains.annotations.Nullable()
    java.lang.String titleModelPath, @org.jetbrains.annotations.Nullable()
    java.util.List<java.lang.String> chainPaths) {
    }
    
    /**
     * Speichert ein Remote / Link KI-Modell (z. B. Ollama / Jarvis PC).
     */
    @org.jetbrains.annotations.Nullable()
    public final java.lang.Object saveRemoteModel(@org.jetbrains.annotations.NotNull()
    java.lang.String url, @org.jetbrains.annotations.Nullable()
    java.lang.String remoteModelName, @org.jetbrains.annotations.Nullable()
    java.lang.String customName, @org.jetbrains.annotations.Nullable()
    java.lang.String apiKey, @org.jetbrains.annotations.Nullable()
    java.lang.String description, boolean supportsThinking, boolean supportsFileUploads, boolean supportsVision, @org.jetbrains.annotations.NotNull()
    java.lang.String modelType, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.lang.Boolean> $completion) {
        return null;
    }
    
    /**
     * Speichert ein Modell-Ketten-Modell (Fallback-Kette).
     */
    @org.jetbrains.annotations.Nullable()
    public final java.lang.Object saveChainModel(@org.jetbrains.annotations.NotNull()
    java.util.List<java.lang.String> modelPaths, @org.jetbrains.annotations.Nullable()
    java.lang.String customName, @org.jetbrains.annotations.Nullable()
    java.lang.String description, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.lang.Boolean> $completion) {
        return null;
    }
    
    /**
     * Speichert ein neues lokales GGUF-Modell.
     */
    @org.jetbrains.annotations.Nullable()
    public final java.lang.Object saveModelUri(@org.jetbrains.annotations.NotNull()
    android.net.Uri uri, @org.jetbrains.annotations.Nullable()
    java.lang.String customName, @org.jetbrains.annotations.Nullable()
    java.lang.String description, boolean supportsThinking, boolean supportsFileUploads, boolean supportsVision, @org.jetbrains.annotations.Nullable()
    kotlin.jvm.functions.Function1<? super java.lang.Float, kotlin.Unit> onProgress, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.lang.Boolean> $completion) {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.util.Set<java.lang.String> getSavedModelPaths() {
        return null;
    }
    
    public final void removeModel(@org.jetbrains.annotations.NotNull()
    java.lang.String path) {
    }
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.Object switchModel(@org.jetbrains.annotations.NotNull()
    java.lang.String path, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super kotlin.Unit> $completion) {
        return null;
    }
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.Object switchToSimulation(@org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.lang.Integer> $completion) {
        return null;
    }
    
    private final void resetInactivityTimer() {
    }
    
    private final void unloadModel() {
    }
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.String getLocalModelName() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String getModelDisplayName() {
        return null;
    }
    
    private final void loadPersistedModel() {
    }
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.Object chat(@org.jetbrains.annotations.NotNull()
    java.util.List<com.example.jarvis.ChatMessage> messages, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.lang.String> $completion) {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final kotlinx.coroutines.flow.Flow<com.example.jarvis.engine.ChatStreamEvent> chatStream(@org.jetbrains.annotations.NotNull()
    java.util.List<com.example.jarvis.ChatMessage> messages) {
        return null;
    }
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.String getTitleModelPath() {
        return null;
    }
    
    public final void setTitleModelPath(@org.jetbrains.annotations.Nullable()
    java.lang.String path) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String getTitleGenerationTiming() {
        return null;
    }
    
    public final void setTitleGenerationTiming(@org.jetbrains.annotations.NotNull()
    java.lang.String timing) {
    }
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.Object generateWithModel(@org.jetbrains.annotations.Nullable()
    java.lang.String modelPath, @org.jetbrains.annotations.NotNull()
    java.util.List<com.example.jarvis.ChatMessage> messages, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.lang.String> $completion) {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.example.jarvis.engine.ChatEngine getCurrentEngine() {
        return null;
    }
    
    public final boolean validateModelFile(@org.jetbrains.annotations.NotNull()
    android.net.Uri uri) {
        return false;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String getFileName(@org.jetbrains.annotations.NotNull()
    android.net.Uri uri) {
        return null;
    }
    
    public final void shutdown() {
    }
}