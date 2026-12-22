package com.example.jarvis;

@kotlin.Metadata(mv = {2, 2, 0}, k = 2, xi = 48, d1 = {"\u0000`\n\u0000\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010 \n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\u0010\u000e\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u0004\n\u0002\u0018\u0002\n\u0002\b\b\n\u0002\u0018\u0002\n\u0002\b\u0006\n\u0002\u0010\u000b\n\u0002\b\u0004\u001a\u001c\u0010\u0000\u001a\u00020\u00012\b\b\u0002\u0010\u0002\u001a\u00020\u00032\b\b\u0002\u0010\u0004\u001a\u00020\u0005H\u0007\u001a\u00fc\u0002\u0010\u0006\u001a\u00020\u00012\u0006\u0010\u0007\u001a\u00020\b2\f\u0010\t\u001a\b\u0012\u0004\u0012\u00020\u000b0\n2\u0006\u0010\f\u001a\u00020\r2\f\u0010\u000e\u001a\b\u0012\u0004\u0012\u00020\r0\n2\u0012\u0010\u000f\u001a\u000e\u0012\u0004\u0012\u00020\u0011\u0012\u0004\u0012\u00020\u00010\u00102\u000e\b\u0002\u0010\u0012\u001a\b\u0012\u0004\u0012\u00020\u00010\u00132\f\u0010\u0014\u001a\b\u0012\u0004\u0012\u00020\u00010\u00132\u0012\u0010\u0015\u001a\u000e\u0012\u0004\u0012\u00020\u000b\u0012\u0004\u0012\u00020\u00010\u00102\u0018\u0010\u0016\u001a\u0014\u0012\u0004\u0012\u00020\u0011\u0012\u0004\u0012\u00020\u0011\u0012\u0004\u0012\u00020\u00010\u00172\u0012\u0010\u0018\u001a\u000e\u0012\u0004\u0012\u00020\u0011\u0012\u0004\u0012\u00020\u00010\u00102\u0018\u0010\u0019\u001a\u0014\u0012\u0004\u0012\u00020\u0011\u0012\u0004\u0012\u00020\u0011\u0012\u0004\u0012\u00020\u00010\u00172\u0012\u0010\u001a\u001a\u000e\u0012\u0004\u0012\u00020\u0011\u0012\u0004\u0012\u00020\u00010\u00102\u0014\b\u0002\u0010\u001b\u001a\u000e\u0012\u0004\u0012\u00020\u001c\u0012\u0004\u0012\u00020\u00010\u00102\u001a\b\u0002\u0010\u001d\u001a\u0014\u0012\u0004\u0012\u00020\u001c\u0012\u0004\u0012\u00020\u0011\u0012\u0004\u0012\u00020\u00010\u00172\u0014\b\u0002\u0010\u001e\u001a\u000e\u0012\u0004\u0012\u00020\u001c\u0012\u0004\u0012\u00020\u00010\u00102\f\u0010\u001f\u001a\b\u0012\u0004\u0012\u00020\u00010\u00132\u0012\u0010 \u001a\u000e\u0012\u0004\u0012\u00020\u0011\u0012\u0004\u0012\u00020\u00010\u00102\f\u0010!\u001a\b\u0012\u0004\u0012\u00020\u00010\u00132\u000e\b\u0002\u0010\"\u001a\b\u0012\u0004\u0012\u00020\u00010\u00132\u0012\u0010#\u001a\u000e\u0012\n\u0012\b\u0012\u0004\u0012\u00020\u00110\n0\u00132\b\b\u0002\u0010$\u001a\u00020%H\u0007\u001a\u0010\u0010&\u001a\u00020\u00012\u0006\u0010'\u001a\u00020\u0011H\u0007\u001a\b\u0010(\u001a\u00020\u0001H\u0007\u001a^\u0010)\u001a\u00020\u00012\u0006\u0010*\u001a\u00020\u000b2\u0006\u0010+\u001a\u00020,2\f\u0010-\u001a\b\u0012\u0004\u0012\u00020\u00010\u00132\f\u0010.\u001a\b\u0012\u0004\u0012\u00020\u00010\u00132\f\u0010\u0018\u001a\b\u0012\u0004\u0012\u00020\u00010\u00132\f\u0010\u0019\u001a\b\u0012\u0004\u0012\u00020\u00010\u00132\f\u0010/\u001a\b\u0012\u0004\u0012\u00020\u00010\u0013H\u0007\u00a8\u00060"}, d2 = {"MainScreen", "", "chatViewModel", "Lcom/example/jarvis/ChatViewModel;", "sessionViewModel", "Lcom/example/jarvis/SessionViewModel;", "MainContent", "uiState", "Lcom/example/jarvis/ChatUiState;", "sessions", "", "Lcom/example/jarvis/ChatSession;", "currentModel", "Lcom/example/jarvis/ModelInfo;", "availableModels", "onSendMessage", "Lkotlin/Function1;", "", "onStopGeneration", "Lkotlin/Function0;", "onCreateNewChat", "onLoadSession", "onRenameSession", "Lkotlin/Function2;", "onTogglePin", "onMoveFolder", "onDeleteSession", "onDeleteMessage", "Lcom/example/jarvis/ChatMessage;", "onEditMessage", "onRegenerateMessage", "onSwitchToSimulation", "onSwitchModel", "onShowModelSelection", "onDismissModelSelection", "getFolders", "drawerState", "Landroidx/compose/material3/DrawerState;", "CapabilityChip", "text", "MainScreenPreview", "DrawerSessionItem", "session", "isSelected", "", "onClick", "onRename", "onDelete", "app_debug"})
public final class MainActivityKt {
    
    @kotlin.OptIn(markerClass = {androidx.compose.material3.ExperimentalMaterial3Api.class, androidx.compose.foundation.ExperimentalFoundationApi.class})
    @androidx.compose.runtime.Composable()
    public static final void MainScreen(@org.jetbrains.annotations.NotNull()
    com.example.jarvis.ChatViewModel chatViewModel, @org.jetbrains.annotations.NotNull()
    com.example.jarvis.SessionViewModel sessionViewModel) {
    }
    
    @kotlin.OptIn(markerClass = {androidx.compose.material3.ExperimentalMaterial3Api.class, androidx.compose.foundation.ExperimentalFoundationApi.class})
    @androidx.compose.runtime.Composable()
    public static final void MainContent(@org.jetbrains.annotations.NotNull()
    com.example.jarvis.ChatUiState uiState, @org.jetbrains.annotations.NotNull()
    java.util.List<com.example.jarvis.ChatSession> sessions, @org.jetbrains.annotations.NotNull()
    com.example.jarvis.ModelInfo currentModel, @org.jetbrains.annotations.NotNull()
    java.util.List<? extends com.example.jarvis.ModelInfo> availableModels, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super java.lang.String, kotlin.Unit> onSendMessage, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onStopGeneration, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onCreateNewChat, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super com.example.jarvis.ChatSession, kotlin.Unit> onLoadSession, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function2<? super java.lang.String, ? super java.lang.String, kotlin.Unit> onRenameSession, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super java.lang.String, kotlin.Unit> onTogglePin, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function2<? super java.lang.String, ? super java.lang.String, kotlin.Unit> onMoveFolder, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super java.lang.String, kotlin.Unit> onDeleteSession, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super com.example.jarvis.ChatMessage, kotlin.Unit> onDeleteMessage, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function2<? super com.example.jarvis.ChatMessage, ? super java.lang.String, kotlin.Unit> onEditMessage, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super com.example.jarvis.ChatMessage, kotlin.Unit> onRegenerateMessage, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onSwitchToSimulation, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super java.lang.String, kotlin.Unit> onSwitchModel, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onShowModelSelection, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onDismissModelSelection, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<? extends java.util.List<java.lang.String>> getFolders, @org.jetbrains.annotations.NotNull()
    androidx.compose.material3.DrawerState drawerState) {
    }
    
    @androidx.compose.runtime.Composable()
    public static final void CapabilityChip(@org.jetbrains.annotations.NotNull()
    java.lang.String text) {
    }
    
    @androidx.compose.ui.tooling.preview.Preview(showBackground = true, showSystemUi = true)
    @androidx.compose.runtime.Composable()
    public static final void MainScreenPreview() {
    }
    
    @kotlin.OptIn(markerClass = {androidx.compose.foundation.ExperimentalFoundationApi.class})
    @androidx.compose.runtime.Composable()
    public static final void DrawerSessionItem(@org.jetbrains.annotations.NotNull()
    com.example.jarvis.ChatSession session, boolean isSelected, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onClick, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onRename, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onTogglePin, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onMoveFolder, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function0<kotlin.Unit> onDelete) {
    }
}