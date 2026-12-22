package com.example.jarvis;

@dagger.hilt.android.AndroidEntryPoint()
@kotlin.Metadata(mv = {2, 2, 0}, k = 1, xi = 48, d1 = {"\u0000J\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u0005\n\u0002\u0010\u000e\n\u0002\b\u0002\n\u0002\u0010\u000b\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\b\u0007\u0018\u00002\u00020\u0001B\u0007\u00a2\u0006\u0004\b\u0002\u0010\u0003J\u0012\u0010\u0019\u001a\u00020\u001a2\b\u0010\u001b\u001a\u0004\u0018\u00010\u001cH\u0014J\b\u0010\u001d\u001a\u00020\u001aH\u0002R\u001e\u0010\u0004\u001a\u00020\u00058\u0006@\u0006X\u0087.\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0006\u0010\u0007\"\u0004\b\b\u0010\tR\u0010\u0010\n\u001a\u0004\u0018\u00010\u000bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0010\u0010\f\u001a\u0004\u0018\u00010\u000bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\r\u001a\u00020\u000eX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000f\u001a\u00020\u000eX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0010\u001a\u00020\u000eX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0011\u001a\u00020\u0012X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0014\u0010\u0013\u001a\b\u0012\u0004\u0012\u00020\u000e0\u0014X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0014\u0010\u0015\u001a\b\u0012\u0004\u0012\u00020\u000b0\u0014X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0014\u0010\u0016\u001a\b\u0012\u0004\u0012\u00020\u00180\u0017X\u0082\u0004\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u001e"}, d2 = {"Lcom/example/jarvis/ModelLibraryActivity;", "Landroidx/activity/ComponentActivity;", "<init>", "()V", "modelManager", "Lcom/example/jarvis/ModelManager;", "getModelManager", "()Lcom/example/jarvis/ModelManager;", "setModelManager", "(Lcom/example/jarvis/ModelManager;)V", "pendingImportName", "", "pendingImportDesc", "pendingImportThinking", "", "pendingImportFiles", "pendingImportVision", "importProgressState", "Landroidx/compose/runtime/MutableFloatState;", "isImportingState", "Landroidx/compose/runtime/MutableState;", "importFileNameState", "fileSelector", "Landroidx/activity/result/ActivityResultLauncher;", "Landroid/content/Intent;", "onCreate", "", "savedInstanceState", "Landroid/os/Bundle;", "navigateToMainActivity", "app_debug"})
public final class ModelLibraryActivity extends androidx.activity.ComponentActivity {
    @javax.inject.Inject()
    public com.example.jarvis.ModelManager modelManager;
    @org.jetbrains.annotations.Nullable()
    private java.lang.String pendingImportName;
    @org.jetbrains.annotations.Nullable()
    private java.lang.String pendingImportDesc;
    private boolean pendingImportThinking = false;
    private boolean pendingImportFiles = false;
    private boolean pendingImportVision = false;
    @org.jetbrains.annotations.NotNull()
    private final androidx.compose.runtime.MutableFloatState importProgressState = null;
    @org.jetbrains.annotations.NotNull()
    private final androidx.compose.runtime.MutableState<java.lang.Boolean> isImportingState = null;
    @org.jetbrains.annotations.NotNull()
    private final androidx.compose.runtime.MutableState<java.lang.String> importFileNameState = null;
    @org.jetbrains.annotations.NotNull()
    private final androidx.activity.result.ActivityResultLauncher<android.content.Intent> fileSelector = null;
    
    public ModelLibraryActivity() {
        super(0);
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.example.jarvis.ModelManager getModelManager() {
        return null;
    }
    
    public final void setModelManager(@org.jetbrains.annotations.NotNull()
    com.example.jarvis.ModelManager p0) {
    }
    
    @java.lang.Override()
    protected void onCreate(@org.jetbrains.annotations.Nullable()
    android.os.Bundle savedInstanceState) {
    }
    
    private final void navigateToMainActivity() {
    }
}