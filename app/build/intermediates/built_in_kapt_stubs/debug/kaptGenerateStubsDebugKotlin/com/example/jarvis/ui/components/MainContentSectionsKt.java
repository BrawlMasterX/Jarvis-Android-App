package com.example.jarvis.ui.components;

@kotlin.Metadata(mv = {2, 4, 0}, k = 2, xi = 48, d1 = {"\u0000t\n\u0000\n\u0002\u0010\u0002\n\u0000\n\u0002\u0010 \n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000e\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0005\n\u0002\u0010\"\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0007\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000b\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u001b\u001a\u00e0\u0001\u0010\u0000\u001a\u00020\u00012\f\u0010\u0002\u001a\b\u0012\u0004\u0012\u00020\u00040\u00032\b\u0010\u0005\u001a\u0004\u0018\u00010\u00062\u0006\u0010\u0007\u001a\u00020\b2\u0006\u0010\t\u001a\u00020\n2\b\u0010\u000b\u001a\u0004\u0018\u00010\f2\u0006\u0010\r\u001a\u00020\u000e2\f\u0010\u000f\u001a\b\u0012\u0004\u0012\u00020\u00010\u00102\u0012\u0010\u0011\u001a\u000e\u0012\u0004\u0012\u00020\u0004\u0012\u0004\u0012\u00020\u00010\u00122\u0012\u0010\u0013\u001a\u000e\u0012\u0004\u0012\u00020\u0004\u0012\u0004\u0012\u00020\u00010\u00122\u0012\u0010\u0014\u001a\u000e\u0012\u0004\u0012\u00020\u0006\u0012\u0004\u0012\u00020\u00010\u00122\u0012\u0010\u0015\u001a\u000e\u0012\u0004\u0012\u00020\u0004\u0012\u0004\u0012\u00020\u00010\u00122\u0012\u0010\u0016\u001a\u000e\u0012\u0004\u0012\u00020\u0006\u0012\u0004\u0012\u00020\u00010\u00122\f\u0010\u0017\u001a\b\u0012\u0004\u0012\u00020\u00060\u00182\u0018\u0010\u0019\u001a\u0014\u0012\n\u0012\b\u0012\u0004\u0012\u00020\u00060\u0018\u0012\u0004\u0012\u00020\u00010\u0012H\u0007b\u0002\b\u001a\u001a\u008a\u0001\u0010\u001b\u001a\u00020\u00012\u0006\u0010\u001c\u001a\u00020\u001d2\u0006\u0010\u001e\u001a\u00020\u001f2\u0006\u0010 \u001a\u00020\u00062\b\u0010\u000b\u001a\u0004\u0018\u00010\f2\u0006\u0010\t\u001a\u00020\n2\u0006\u0010\u0007\u001a\u00020\b2\f\u0010!\u001a\b\u0012\u0004\u0012\u00020\u00010\u00102\f\u0010\u000f\u001a\b\u0012\u0004\u0012\u00020\u00010\u00102\u000e\b\u0002\u0010\"\u001a\b\u0012\u0004\u0012\u00020\u00010\u00102\u000e\b\u0002\u0010#\u001a\b\u0012\u0004\u0012\u00020\u00010\u00102\u000e\b\u0002\u0010$\u001a\b\u0012\u0004\u0012\u00020\u00010\u0010H\u0007b\u0002\b\u001a\u001a\u0098\u0001\u0010%\u001a\u00020\u00012\u0006\u0010&\u001a\u00020'2\f\u0010(\u001a\b\u0012\u0004\u0012\u00020)0\u00032\u0006\u0010*\u001a\u00020+2\u0006\u0010,\u001a\u00020-2\u0006\u0010.\u001a\u00020+2\u0012\u0010/\u001a\u000e\u0012\u0004\u0012\u00020+\u0012\u0004\u0012\u00020\u00010\u00122\f\u00100\u001a\b\u0012\u0004\u0012\u00020\u00010\u00102\u0012\u00101\u001a\u000e\u0012\u0004\u0012\u00020)\u0012\u0004\u0012\u00020\u00010\u00122\u0012\u00102\u001a\u000e\u0012\u0004\u0012\u00020)\u0012\u0004\u0012\u00020\u00010\u00122\u0012\u00103\u001a\u000e\u0012\u0004\u0012\u00020)\u0012\u0004\u0012\u00020\u00010\u0012H\u0007b\u0002\b\u001a\u001aR\u00104\u001a\u00020\u00012\u0006\u00105\u001a\u00020\u00062\u0012\u00106\u001a\u000e\u0012\u0004\u0012\u00020\u0006\u0012\u0004\u0012\u00020\u00010\u00122\u0006\u0010*\u001a\u00020+2\f\u00107\u001a\b\u0012\u0004\u0012\u00020\u00010\u00102\u0012\u00108\u001a\u000e\u0012\u0004\u0012\u00020\u0006\u0012\u0004\u0012\u00020\u00010\u0012H\u0007b\u0002\b\u001a\u001aV\u00109\u001a\u00020\u00012\f\u0010:\u001a\b\u0012\u0004\u0012\u00020\u001d0\u00032\u0006\u0010\u001c\u001a\u00020\u001d2\b\u0010;\u001a\u0004\u0018\u00010\u00062\u0012\u0010<\u001a\u000e\u0012\u0004\u0012\u00020\u0006\u0012\u0004\u0012\u00020\u00010\u00122\f\u0010=\u001a\b\u0012\u0004\u0012\u00020\u00010\u00102\u0006\u0010\r\u001a\u00020\u000eH\u0007b\u0002\b\u001a\u001aJ\u0010>\u001a\u00020\u00012\u0006\u0010?\u001a\u00020\u00062\u0012\u0010@\u001a\u000e\u0012\u0004\u0012\u00020\u0006\u0012\u0004\u0012\u00020\u00010\u00122\u0012\u0010A\u001a\u000e\u0012\u0004\u0012\u00020\u0006\u0012\u0004\u0012\u00020\u00010\u00122\f\u0010B\u001a\b\u0012\u0004\u0012\u00020\u00010\u0010H\u0007b\u0002\b\u001a\u001a^\u0010C\u001a\u00020\u00012\u0006\u0010D\u001a\u00020\u00062\u0012\u0010E\u001a\u000e\u0012\u0004\u0012\u00020\u0006\u0012\u0004\u0012\u00020\u00010\u00122\u0012\u0010F\u001a\u000e\u0012\n\u0012\b\u0012\u0004\u0012\u00020\u00060\u00030\u00102\u0012\u0010G\u001a\u000e\u0012\u0004\u0012\u00020\u0006\u0012\u0004\u0012\u00020\u00010\u00122\f\u0010B\u001a\b\u0012\u0004\u0012\u00020\u00010\u0010H\u0007b\u0002\b\u001a\u00a8\u0006H"}, d2 = {"ChatDrawerContent", "", "sessions", "", "Lcom/example/jarvis/ChatSession;", "activeSessionId", "", "drawerState", "Landroidx/compose/material3/DrawerState;", "scope", "Lkotlinx/coroutines/CoroutineScope;", "keyboardController", "Landroidx/compose/ui/platform/SoftwareKeyboardController;", "context", "Landroid/content/Context;", "onNewChat", "Lkotlin/Function0;", "onLoadSession", "Lkotlin/Function1;", "onRenameRequest", "onTogglePin", "onMoveFolderRequest", "onDeleteSession", "expandedFolders", "", "onExpandedFoldersChange", "Landroidx/compose/runtime/Composable;", "ChatTopBar", "currentModel", "Lcom/example/jarvis/ModelInfo;", "modelStatus", "Lcom/example/jarvis/ModelStatusInfo;", "sessionTitle", "onShowModelSelection", "onExtendTimer", "onUnloadModel", "onRefreshStatus", "ChatMessageList", "modifier", "Landroidx/compose/ui/Modifier;", "chatHistory", "Lcom/example/jarvis/ChatMessage;", "isLoading", "", "listState", "Landroidx/compose/foundation/lazy/LazyListState;", "isAtBottom", "onAutoScrollEnabledChange", "onScrollToBottom", "onEditMessage", "onDeleteMessage", "onRegenerateMessage", "MessageInputBar", "textInput", "onTextInputChange", "onStopGeneration", "onSendMessage", "ModelSelectionSheet", "availableModels", "modelUnreachableError", "onSwitchModel", "onDismissModelSelection", "SessionRenameDialog", "newTitle", "onNewTitleChange", "onSave", "onDismiss", "SessionMoveFolderDialog", "newFolder", "onNewFolderChange", "getFolders", "onMove", "app"})
public final class MainContentSectionsKt {
    
    /**
     * Der komplette drawerContent-Block des ModalNavigationDrawers:
     * Spalten-Layout mit "JARVIS Chats"-Titel, Neuer-Chat-Button, LazyColumn mit
     * pinned/folders/unassigned Sections und Einstellungen-ListItem.
     */
    @kotlin.OptIn(markerClass = {androidx.compose.material3.ExperimentalMaterial3Api.class})
    @androidx.compose.runtime.Composable()
    public static final void ChatDrawerContent(@org.jetbrains.annotations.NotNull()
    java.util.List<com.example.jarvis.ChatSession> sessions, @org.jetbrains.annotations.Nullable()
    java.lang.String activeSessionId, @org.jetbrains.annotations.NotNull()
    androidx.compose.material3.DrawerState drawerState, @org.jetbrains.annotations.NotNull()
    kotlinx.coroutines.CoroutineScope scope, @org.jetbrains.annotations.Nullable()
    androidx.compose.ui.platform.SoftwareKeyboardController keyboardController, @org.jetbrains.annotations.NotNull()
    android.content.Context context, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onNewChat, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super com.example.jarvis.ChatSession, kotlin.Unit> onLoadSession, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super com.example.jarvis.ChatSession, kotlin.Unit> onRenameRequest, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super java.lang.String, kotlin.Unit> onTogglePin, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super com.example.jarvis.ChatSession, kotlin.Unit> onMoveFolderRequest, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super java.lang.String, kotlin.Unit> onDeleteSession, @org.jetbrains.annotations.NotNull()
    java.util.Set<java.lang.String> expandedFolders, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super java.util.Set<java.lang.String>, kotlin.Unit> onExpandedFoldersChange) {
    }
    
    /**
     * Der topBar-Block des Scaffolds: Session-Titel, Modell-Chip mit Status-Punkt,
     * Live-Countdown und Detail-Dialog bei Klick.
     */
    @kotlin.OptIn(markerClass = {androidx.compose.material3.ExperimentalMaterial3Api.class})
    @androidx.compose.runtime.Composable()
    public static final void ChatTopBar(@org.jetbrains.annotations.NotNull()
    com.example.jarvis.ModelInfo currentModel, @org.jetbrains.annotations.NotNull()
    com.example.jarvis.ModelStatusInfo modelStatus, @org.jetbrains.annotations.NotNull()
    java.lang.String sessionTitle, @org.jetbrains.annotations.Nullable()
    androidx.compose.ui.platform.SoftwareKeyboardController keyboardController, @org.jetbrains.annotations.NotNull()
    kotlinx.coroutines.CoroutineScope scope, @org.jetbrains.annotations.NotNull()
    androidx.compose.material3.DrawerState drawerState, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onShowModelSelection, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onNewChat, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onExtendTimer, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onUnloadModel, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onRefreshStatus) {
    }
    
    /**
     * Der Box-Block mit ChatEmptyState/LazyColumn/MessageBubble plus dem
     * Floating Scroll-to-Bottom FAB.
     */
    @androidx.compose.runtime.Composable()
    public static final void ChatMessageList(@org.jetbrains.annotations.NotNull()
    androidx.compose.ui.Modifier modifier, @org.jetbrains.annotations.NotNull()
    java.util.List<com.example.jarvis.ChatMessage> chatHistory, boolean isLoading, @org.jetbrains.annotations.NotNull()
    androidx.compose.foundation.lazy.LazyListState listState, boolean isAtBottom, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super java.lang.Boolean, kotlin.Unit> onAutoScrollEnabledChange, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onScrollToBottom, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super com.example.jarvis.ChatMessage, kotlin.Unit> onEditMessage, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super com.example.jarvis.ChatMessage, kotlin.Unit> onDeleteMessage, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super com.example.jarvis.ChatMessage, kotlin.Unit> onRegenerateMessage) {
    }
    
    /**
     * Der Input-Bottom-Block: TextInput-Zeile mit Sende-/Stop-Button.
     */
    @androidx.compose.runtime.Composable()
    public static final void MessageInputBar(@org.jetbrains.annotations.NotNull()
    java.lang.String textInput, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super java.lang.String, kotlin.Unit> onTextInputChange, boolean isLoading, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onStopGeneration, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super java.lang.String, kotlin.Unit> onSendMessage) {
    }
    
    /**
     * Der ModalBottomSheet-Block zur Modellauswahl.
     */
    @kotlin.OptIn(markerClass = {androidx.compose.material3.ExperimentalMaterial3Api.class})
    @androidx.compose.runtime.Composable()
    public static final void ModelSelectionSheet(@org.jetbrains.annotations.NotNull()
    java.util.List<? extends com.example.jarvis.ModelInfo> availableModels, @org.jetbrains.annotations.NotNull()
    com.example.jarvis.ModelInfo currentModel, @org.jetbrains.annotations.Nullable()
    java.lang.String modelUnreachableError, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super java.lang.String, kotlin.Unit> onSwitchModel, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onDismissModelSelection, @org.jetbrains.annotations.NotNull()
    android.content.Context context) {
    }
    
    /**
     * AlertDialog zum Umbenennen eines Chats.
     */
    @androidx.compose.runtime.Composable()
    public static final void SessionRenameDialog(@org.jetbrains.annotations.NotNull()
    java.lang.String newTitle, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super java.lang.String, kotlin.Unit> onNewTitleChange, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super java.lang.String, kotlin.Unit> onSave, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onDismiss) {
    }
    
    /**
     * AlertDialog zum Verschieben eines Chats in einen Ordner.
     */
    @androidx.compose.runtime.Composable()
    public static final void SessionMoveFolderDialog(@org.jetbrains.annotations.NotNull()
    java.lang.String newFolder, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super java.lang.String, kotlin.Unit> onNewFolderChange, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<? extends java.util.List<java.lang.String>> getFolders, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super java.lang.String, kotlin.Unit> onMove, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onDismiss) {
    }
}