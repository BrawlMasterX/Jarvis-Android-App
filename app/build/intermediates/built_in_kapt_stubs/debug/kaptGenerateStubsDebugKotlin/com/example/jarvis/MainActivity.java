package com.example.jarvis;

/**
 * EinstiegActivity der App: Chat-UI (Compose) mit Session-Drawer, Nachrichtenliste,
 * Eingabeleiste und Modell-Auswahl. Verdrahtet [ChatViewModel] (Hilt) mit den
 * Wiederverwendungs-Composables aus com.example.jarvis.ui.components.
 *
 * Zuständig außerdem für:
 * - Laufzeit-Permissions (Benachrichtigungen ab Android 13, Lokales Netzwerk ab Android 16)
 * - Intent-Weiterleitung einer Session-ID ([EXTRA_SESSION_ID], z. B. aus der Benachrichtigung)
 */
@dagger.hilt.android.AndroidEntryPoint()
@kotlin.Metadata(mv = {2, 4, 0}, k = 1, xi = 48, d1 = {"\u00008\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u0005\n\u0002\u0018\u0002\n\u0002\u0010\u000e\n\u0000\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0005\n\u0002\u0018\u0002\b\u0007\u0018\u0000 \u00172\u00020\u0001:\u0001\u0017B\u0007\u00a2\u0006\u0004\b\u0002\u0010\u0003J\u0012\u0010\r\u001a\u00020\u000e2\b\u0010\u000f\u001a\u0004\u0018\u00010\u0010H\u0014J\u0010\u0010\u0011\u001a\u00020\u000e2\u0006\u0010\u0012\u001a\u00020\u0013H\u0014J\b\u0010\u0014\u001a\u00020\u000eH\u0002J\b\u0010\u0015\u001a\u00020\u000eH\u0002J\u0010\u0010\u0016\u001a\u00020\u000e2\u0006\u0010\u0012\u001a\u00020\u0013H\u0002R\u001b\u0010\u0004\u001a\u00020\u00058BX\u0082\u0084\u0002\u00a2\u0006\f\n\u0004\b\b\u0010\t\u001a\u0004\b\u0006\u0010\u0007R\u0014\u0010\n\u001a\b\u0012\u0004\u0012\u00020\f0\u000bX\u0082\u0004\u00a2\u0006\u0002\n\u0000\u00ca\u0001\u0002\b\u0019\u00a8\u0006\u0018"}, d2 = {"Lcom/example/jarvis/MainActivity;", "Landroidx/activity/ComponentActivity;", "<init>", "()V", "chatViewModel", "Lcom/example/jarvis/ChatViewModel;", "getChatViewModel", "()Lcom/example/jarvis/ChatViewModel;", "chatViewModel$delegate", "Lkotlin/Lazy;", "requestPermissionLauncher", "Landroidx/activity/result/ActivityResultLauncher;", "", "onCreate", "", "savedInstanceState", "Landroid/os/Bundle;", "onNewIntent", "intent", "Landroid/content/Intent;", "checkNotificationPermission", "checkLocalNetworkPermission", "handleIntent", "Companion", "app", "Ldagger/hilt/android/AndroidEntryPoint;"})
public final class MainActivity extends androidx.activity.ComponentActivity {
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String EXTRA_SESSION_ID = "extra_session_id";
    @org.jetbrains.annotations.NotNull()
    private final kotlin.Lazy chatViewModel$delegate = null;
    @org.jetbrains.annotations.NotNull()
    private final androidx.activity.result.ActivityResultLauncher<java.lang.String> requestPermissionLauncher = null;
    @org.jetbrains.annotations.NotNull()
    public static final com.example.jarvis.MainActivity.Companion Companion = null;
    
    public MainActivity() {
        super();
    }
    
    private final com.example.jarvis.ChatViewModel getChatViewModel() {
        return null;
    }
    
    @java.lang.Override()
    protected void onCreate(@org.jetbrains.annotations.Nullable()
    android.os.Bundle savedInstanceState) {
    }
    
    @java.lang.Override()
    protected void onNewIntent(@org.jetbrains.annotations.NotNull()
    android.content.Intent intent) {
    }
    
    private final void checkNotificationPermission() {
    }
    
    /**
     * Android 16/17 "Local Network Protection": Apps mit targetSdk >= 37 dürfen ohne
     * ACCESS_LOCAL_NETWORK-Permission keine TCP-Verbindungen zu lokalen IP-Adressen
     * (z.B. http://192.168.178.100:11434) aufbauen – die Verbindungen laufen in ein
     * Timeout. Die Permission gehört zur Gruppe "Nearby devices" und muss zur
     * Laufzeit angefragt werden.
     */
    private final void checkLocalNetworkPermission() {
    }
    
    private final void handleIntent(android.content.Intent intent) {
    }
    
    @kotlin.Metadata(mv = {2, 4, 0}, k = 1, xi = 48, d1 = {"\u0000\u0012\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0003\n\u0002\u0010\u000e\n\u0000\b\u0086\u0003\u0018\u00002\u00020\u0001B\t\b\u0002\u00a2\u0006\u0004\b\u0002\u0010\u0003R\u000e\u0010\u0004\u001a\u00020\u0005X\u0086T\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u0006"}, d2 = {"Lcom/example/jarvis/MainActivity$Companion;", "", "<init>", "()V", "EXTRA_SESSION_ID", "", "app"})
    public static final class Companion {
        
        private Companion() {
            super();
        }
    }
}