package com.example.jarvis;

/**
 * Verwaltungsbildschirm für alle KI-Modelle der App.
 *
 * Funktionen:
 * - Lokale GGUF/BIN-Modelle importieren (mit Fortschrittsdialog, [ModelManager.saveModelUri])
 * - Remote-Modelle anlegen (Ollama / Jarvis PC) bzw. Modell-Ketten (Fallback)
 * - Modelle auswählen, umbenennen, Metadaten (Vision/Dateien/Thinking) bearbeiten, löschen
 *
 * Der Import-Dialog-State lebt als reine Klasse-Felder (pendingImport*) — sie werden
 * gesetzt, bevor der SAF-Dateipicker geöffnet wird, und beim Leseergebnis ausgewertet.
 */
@dagger.hilt.android.AndroidEntryPoint()
@kotlin.Metadata(mv = {2, 4, 0}, k = 1, xi = 48, d1 = {"\u0000T\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u0004\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000e\n\u0002\b\u0002\n\u0002\u0010\u000b\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\b\u0007\u0018\u00002\u00020\u0001B\u0007\u00a2\u0006\u0004\b\u0002\u0010\u0003J\u0012\u0010\u001a\u001a\u00020\u001b2\b\u0010\u001c\u001a\u0004\u0018\u00010\u001dH\u0014J\b\u0010\u001e\u001a\u00020\u001bH\u0002R#\u0010\u0004\u001a\u00020\u00058\u0006@\u0006X\u0087.\u0092\u0002\u0002\b\n\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0006\u0010\u0007\"\u0004\b\b\u0010\tR\u0010\u0010\u000b\u001a\u0004\u0018\u00010\fX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0010\u0010\r\u001a\u0004\u0018\u00010\fX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000e\u001a\u00020\u000fX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0010\u001a\u00020\u000fX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0011\u001a\u00020\u000fX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0012\u001a\u00020\u0013X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0014\u0010\u0014\u001a\b\u0012\u0004\u0012\u00020\u000f0\u0015X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0014\u0010\u0016\u001a\b\u0012\u0004\u0012\u00020\f0\u0015X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0014\u0010\u0017\u001a\b\u0012\u0004\u0012\u00020\u00190\u0018X\u0082\u0004\u00a2\u0006\u0002\n\u0000\u00ca\u0001\u0002\b \u00a8\u0006\u001f"}, d2 = {"Lcom/example/jarvis/ModelLibraryActivity;", "Landroidx/activity/ComponentActivity;", "<init>", "()V", "modelManager", "Lcom/example/jarvis/ModelManager;", "getModelManager", "()Lcom/example/jarvis/ModelManager;", "setModelManager", "(Lcom/example/jarvis/ModelManager;)V", "Ljavax/inject/Inject;", "pendingImportName", "", "pendingImportDesc", "pendingImportFiles", "", "pendingImportVision", "pendingImportThinking", "importProgressState", "Landroidx/compose/runtime/MutableFloatState;", "isImportingState", "Landroidx/compose/runtime/MutableState;", "importFileNameState", "fileSelector", "Landroidx/activity/result/ActivityResultLauncher;", "Landroid/content/Intent;", "onCreate", "", "savedInstanceState", "Landroid/os/Bundle;", "navigateToMainActivity", "app", "Ldagger/hilt/android/AndroidEntryPoint;"})
public final class ModelLibraryActivity extends androidx.activity.ComponentActivity {
    @javax.inject.Inject()
    public com.example.jarvis.ModelManager modelManager;
    @org.jetbrains.annotations.Nullable()
    private java.lang.String pendingImportName;
    @org.jetbrains.annotations.Nullable()
    private java.lang.String pendingImportDesc;
    private boolean pendingImportFiles = false;
    private boolean pendingImportVision = false;
    private boolean pendingImportThinking = false;
    @org.jetbrains.annotations.NotNull()
    private final androidx.compose.runtime.MutableFloatState importProgressState = null;
    @org.jetbrains.annotations.NotNull()
    private final androidx.compose.runtime.MutableState<java.lang.Boolean> isImportingState = null;
    @org.jetbrains.annotations.NotNull()
    private final androidx.compose.runtime.MutableState<java.lang.String> importFileNameState = null;
    @org.jetbrains.annotations.NotNull()
    private final androidx.activity.result.ActivityResultLauncher<android.content.Intent> fileSelector = null;
    
    public ModelLibraryActivity() {
        super();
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