package com.example.jarvis;

/**
 * Zentrale Verwaltung aller KI-Modelle (lokal, Ollama, Jarvis PC, Chain, Simulation).
 *
 * Aufgaben:
 * - Persistenz: Modell-Metadaten in SharedPreferences, Chat-Modelle als Dateipfade.
 * - Engine-Lebenzyklus: [createEngineForModel] baut die passende [ChatEngine] und meldet
 *   die Thinking-Capability des Modells an [com.example.jarvis.tools.ThinkModeState].
 * - RAM-Verwaltung lokaler Modelle: 5-Minuten-Inaktivitätstimer, manuelles Entladen,
 *   Vorab-Laden beim App-Start ([preloadModel]).
 * - Status-Beobachtung für die UI über StateFlows ([currentModel], [isLoading], [modelStatus]).
 */
@kotlin.Metadata(mv = {2, 4, 0}, k = 1, xi = 48, d1 = {"\u0000\u00ae\u0001\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0010\u000e\n\u0002\b\u0005\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\u0010\u000b\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0010 \n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0007\n\u0002\u0018\u0002\n\u0002\b\u0004\n\u0002\u0010\u0002\n\u0002\b\u0015\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\u0010\u0007\n\u0002\b\u0002\n\u0002\u0010\"\n\u0002\b\u0004\n\u0002\u0010\b\n\u0002\b\u0004\n\u0002\u0010\t\n\u0002\b\f\n\u0002\u0018\u0002\n\u0002\b\u0004\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0005\u0018\u00002\u00020\u0001B\u000f\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\u0004\b\u0004\u0010\u0005J\u0010\u0010)\u001a\u00020\u00152\u0006\u0010*\u001a\u00020+H\u0002J\u0010\u0010,\u001a\u0004\u0018\u00010\u00152\u0006\u0010-\u001a\u00020\u0007J\f\u0010.\u001a\b\u0012\u0004\u0012\u00020\u00150\u0019J\u0006\u0010/\u001a\u000200J\u0010\u00101\u001a\u00020\r2\u0006\u00102\u001a\u00020\u0015H\u0002Jf\u00103\u001a\u0002002\u0006\u0010-\u001a\u00020\u00072\b\u00104\u001a\u0004\u0018\u00010\u00072\b\u00105\u001a\u0004\u0018\u00010\u00072\u0006\u00106\u001a\u00020\u00102\u0006\u00107\u001a\u00020\u00102\b\b\u0002\u00108\u001a\u00020\u00102\n\b\u0002\u00109\u001a\u0004\u0018\u00010\u00072\n\b\u0002\u0010:\u001a\u0004\u0018\u00010\u00072\u0010\b\u0002\u0010;\u001a\n\u0012\u0004\u0012\u00020\u0007\u0018\u00010\u0019Jn\u0010<\u001a\u00020\u00102\u0006\u0010=\u001a\u00020\u00072\n\b\u0002\u0010:\u001a\u0004\u0018\u00010\u00072\n\b\u0002\u00104\u001a\u0004\u0018\u00010\u00072\n\b\u0002\u0010>\u001a\u0004\u0018\u00010\u00072\n\b\u0002\u00105\u001a\u0004\u0018\u00010\u00072\b\b\u0002\u00106\u001a\u00020\u00102\b\b\u0002\u00107\u001a\u00020\u00102\b\b\u0002\u00108\u001a\u00020\u00102\b\b\u0002\u0010?\u001a\u00020\u0007H\u0086@\u00a2\u0006\u0002\u0010@J4\u0010A\u001a\u00020\u00102\f\u0010B\u001a\b\u0012\u0004\u0012\u00020\u00070\u00192\n\b\u0002\u00104\u001a\u0004\u0018\u00010\u00072\n\b\u0002\u00105\u001a\u0004\u0018\u00010\u0007H\u0086@\u00a2\u0006\u0002\u0010CJd\u0010D\u001a\u00020\u00102\u0006\u0010E\u001a\u00020F2\n\b\u0002\u00104\u001a\u0004\u0018\u00010\u00072\n\b\u0002\u00105\u001a\u0004\u0018\u00010\u00072\b\b\u0002\u00106\u001a\u00020\u00102\b\b\u0002\u00107\u001a\u00020\u00102\b\b\u0002\u00108\u001a\u00020\u00102\u0016\b\u0002\u0010G\u001a\u0010\u0012\u0004\u0012\u00020I\u0012\u0004\u0012\u000200\u0018\u00010HH\u0086@\u00a2\u0006\u0002\u0010JJ\f\u0010K\u001a\b\u0012\u0004\u0012\u00020\u00070LJ\u000e\u0010M\u001a\u0002002\u0006\u0010-\u001a\u00020\u0007J\u0016\u0010N\u001a\u0002002\u0006\u0010-\u001a\u00020\u0007H\u0086@\u00a2\u0006\u0002\u0010OJ\u000e\u0010P\u001a\u00020QH\u0086@\u00a2\u0006\u0002\u0010RJ\u000e\u0010S\u001a\u000200H\u0086@\u00a2\u0006\u0002\u0010RJ\u0006\u0010W\u001a\u00020\u0007J\b\u0010X\u001a\u00020\u0007H\u0002J\u0010\u0010Y\u001a\u0002002\b\b\u0002\u0010Z\u001a\u00020QJ\u0006\u0010[\u001a\u000200J\u0006\u0010\\\u001a\u000200J\b\u0010]\u001a\u000200H\u0002J\u0006\u0010^\u001a\u000200J\u000e\u0010_\u001a\u000200H\u0082@\u00a2\u0006\u0002\u0010RJ\b\u0010`\u001a\u0004\u0018\u00010\u0007J\u0006\u0010a\u001a\u00020\u0007J\u0016\u0010b\u001a\b\u0012\u0004\u0012\u00020\u00070cH\u0086@\u00a2\u0006\u0004\bd\u0010RJ\b\u0010e\u001a\u000200H\u0002J\u001c\u0010f\u001a\u00020\u00072\f\u0010g\u001a\b\u0012\u0004\u0012\u00020h0\u0019H\u0086@\u00a2\u0006\u0002\u0010iJ\u001a\u0010j\u001a\b\u0012\u0004\u0012\u00020l0k2\f\u0010g\u001a\b\u0012\u0004\u0012\u00020h0\u0019J\u0006\u0010m\u001a\u00020\rJ\u000e\u0010n\u001a\u00020\u00102\u0006\u0010E\u001a\u00020FJ\u000e\u0010o\u001a\u00020\u00072\u0006\u0010E\u001a\u00020FJ\u0006\u0010p\u001a\u000200R\u000e\u0010\u0002\u001a\u00020\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0006\u001a\u00020\u0007X\u0082D\u00a2\u0006\u0002\n\u0000R\u000e\u0010\b\u001a\u00020\u0007X\u0082D\u00a2\u0006\u0002\n\u0000R\u000e\u0010\t\u001a\u00020\u0007X\u0082D\u00a2\u0006\u0002\n\u0000R\u000e\u0010\n\u001a\u00020\u0007X\u0082D\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u000b\u001a\u0004\u0018\u00010\u0007X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\f\u001a\u00020\rX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0014\u0010\u000e\u001a\b\u0012\u0004\u0012\u00020\u00100\u000fX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0017\u0010\u0011\u001a\b\u0012\u0004\u0012\u00020\u00100\u0012\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0011\u0010\u0013R\u0014\u0010\u0014\u001a\b\u0012\u0004\u0012\u00020\u00150\u000fX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0017\u0010\u0016\u001a\b\u0012\u0004\u0012\u00020\u00150\u0012\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0017\u0010\u0013R\u001a\u0010\u0018\u001a\u000e\u0012\n\u0012\b\u0012\u0004\u0012\u00020\u00150\u00190\u000fX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u001d\u0010\u001a\u001a\u000e\u0012\n\u0012\b\u0012\u0004\u0012\u00020\u00150\u00190\u0012\u00a2\u0006\b\n\u0000\u001a\u0004\b\u001b\u0010\u0013R\u0014\u0010\u001c\u001a\b\u0012\u0004\u0012\u00020\u001d0\u000fX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0017\u0010\u001e\u001a\b\u0012\u0004\u0012\u00020\u001d0\u0012\u00a2\u0006\b\n\u0000\u001a\u0004\b\u001f\u0010\u0013R\u000e\u0010 \u001a\u00020!X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0010\u0010\"\u001a\u0004\u0018\u00010#X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0010\u0010$\u001a\u0004\u0018\u00010#X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u001e\u0010&\u001a\u00020\u00102\u0006\u0010%\u001a\u00020\u0010@BX\u0086\u000e\u00a2\u0006\b\n\u0000\u001a\u0004\b'\u0010(R\u000e\u0010T\u001a\u00020\u0010X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010U\u001a\u00020VX\u0082\u000e\u00a2\u0006\u0002\n\u0000\u00a8\u0006q"}, d2 = {"Lcom/example/jarvis/ModelManager;", "", "context", "Landroid/content/Context;", "<init>", "(Landroid/content/Context;)V", "TAG", "", "PREFS_NAME", "KEY_LAST_MODEL_PATH", "KEY_ALL_MODELS", "localModelPath", "chatEngine", "Lcom/example/jarvis/engine/ChatEngine;", "_isLoading", "Lkotlinx/coroutines/flow/MutableStateFlow;", "", "isLoading", "Lkotlinx/coroutines/flow/StateFlow;", "()Lkotlinx/coroutines/flow/StateFlow;", "_currentModel", "Lcom/example/jarvis/ModelInfo;", "currentModel", "getCurrentModel", "_availableModels", "", "availableModels", "getAvailableModels", "_modelStatus", "Lcom/example/jarvis/ModelStatusInfo;", "modelStatus", "getModelStatus", "managerScope", "Lkotlinx/coroutines/CoroutineScope;", "inactivityJob", "Lkotlinx/coroutines/Job;", "countdownJob", "value", "userManuallyUnloaded", "getUserManuallyUnloaded", "()Z", "getModelInfoForFile", "file", "Ljava/io/File;", "getModelInfoForPath", "path", "getSavedModels", "refreshAvailableModels", "", "createEngineForModel", "modelInfo", "updateModelMetadata", "customName", "description", "supportsFileUploads", "supportsVision", "supportsThinking", "remoteUrl", "remoteModelName", "chainPaths", "saveRemoteModel", "url", "apiKey", "modelType", "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;ZZZLjava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "saveChainModel", "modelPaths", "(Ljava/util/List;Ljava/lang/String;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "saveModelUri", "uri", "Landroid/net/Uri;", "onProgress", "Lkotlin/Function1;", "", "(Landroid/net/Uri;Ljava/lang/String;Ljava/lang/String;ZZZLkotlin/jvm/functions/Function1;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "getSavedModelPaths", "", "removeModel", "switchModel", "(Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "switchToSimulation", "", "(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "refreshLiveModelStatus", "isEngineLoaded", "unloadTargetTimeMs", "", "getSystemMemoryUsageInfo", "getLlamaCppMemoryInfo", "resetInactivityTimer", "durationSeconds", "unloadModelManually", "checkAndAutoLoadOnResume", "unloadModel", "preloadModel", "ensureEngineLoaded", "getLocalModelName", "getModelDisplayName", "testCurrentEngine", "Lkotlin/Result;", "testCurrentEngine-IoAF18A", "loadPersistedModel", "chat", "messages", "Lcom/example/jarvis/ChatMessage;", "(Ljava/util/List;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "chatStream", "Lkotlinx/coroutines/flow/Flow;", "Lcom/example/jarvis/engine/ChatStreamEvent;", "getCurrentEngine", "validateModelFile", "getFileName", "shutdown", "app"})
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
    @kotlin.jvm.Volatile()
    @org.jetbrains.annotations.Nullable()
    private volatile java.lang.String localModelPath;
    @kotlin.jvm.Volatile()
    @org.jetbrains.annotations.NotNull()
    private volatile com.example.jarvis.engine.ChatEngine chatEngine;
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
    private final kotlinx.coroutines.flow.MutableStateFlow<com.example.jarvis.ModelStatusInfo> _modelStatus = null;
    @org.jetbrains.annotations.NotNull()
    private final kotlinx.coroutines.flow.StateFlow<com.example.jarvis.ModelStatusInfo> modelStatus = null;
    @org.jetbrains.annotations.NotNull()
    private final kotlinx.coroutines.CoroutineScope managerScope = null;
    @org.jetbrains.annotations.Nullable()
    private kotlinx.coroutines.Job inactivityJob;
    @org.jetbrains.annotations.Nullable()
    private kotlinx.coroutines.Job countdownJob;
    @kotlin.jvm.Volatile()
    private volatile boolean userManuallyUnloaded = false;
    @kotlin.jvm.Volatile()
    private volatile boolean isEngineLoaded = false;
    @kotlin.jvm.Volatile()
    private volatile long unloadTargetTimeMs = 0L;
    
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
    
    @org.jetbrains.annotations.NotNull()
    public final kotlinx.coroutines.flow.StateFlow<com.example.jarvis.ModelStatusInfo> getModelStatus() {
        return null;
    }
    
    public final boolean getUserManuallyUnloaded() {
        return false;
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
    java.lang.String description, boolean supportsFileUploads, boolean supportsVision, boolean supportsThinking, @org.jetbrains.annotations.Nullable()
    java.lang.String remoteUrl, @org.jetbrains.annotations.Nullable()
    java.lang.String remoteModelName, @org.jetbrains.annotations.Nullable()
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
    java.lang.String description, boolean supportsFileUploads, boolean supportsVision, boolean supportsThinking, @org.jetbrains.annotations.NotNull()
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
    java.lang.String description, boolean supportsFileUploads, boolean supportsVision, boolean supportsThinking, @org.jetbrains.annotations.Nullable()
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
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.Object refreshLiveModelStatus(@org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super kotlin.Unit> $completion) {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String getSystemMemoryUsageInfo() {
        return null;
    }
    
    /**
     * Echte, abgefragte llama.cpp-Werte (Aequivalent zu "ollama ps"):
     * Tensor-Groesse, Parameterzahl und echter Prozess-RAM aus /proc/self/status.
     */
    private final java.lang.String getLlamaCppMemoryInfo() {
        return null;
    }
    
    public final void resetInactivityTimer(int durationSeconds) {
    }
    
    public final void unloadModelManually() {
    }
    
    public final void checkAndAutoLoadOnResume() {
    }
    
    private final void unloadModel() {
    }
    
    public final void preloadModel() {
    }
    
    private final java.lang.Object ensureEngineLoaded(kotlin.coroutines.Continuation<? super kotlin.Unit> $completion) {
        return null;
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