package com.example.jarvis.tools;

/**
 * Android-Pendant zum STATE_REGISTRY im PC-Gateway (chat.py):
 * Inline-State-Tags, die das Modell wie Tools DIREKT in seinen Antworttext schreibt,
 * um seinen Denk-Modus live umzuschalten (z. B. <think:active></think:active>).
 *
 * - [modelSupportsThinking]: Capability des aktuell gewählten Modells (aus den
 *  Modell-Einstellungen). Ist sie false, wird IMMER /no_think bzw. think=false
 *  gesendet und kein State-Tag wirkt.
 * - [thinkModeActive]: Der aktuell aktive State. Gilt NUR pro Nachricht: bei
 *  jeder neuen Nutzernachricht setzt [resetForNewUserMessage] den State auf
 *  "normal:mode" zurück — das Modell muss den Denkmodus dann pro Nachricht
 *  neu einschalten.
 */
@kotlin.Metadata(mv = {2, 4, 0}, k = 1, xi = 48, d1 = {"\u0000R\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0003\n\u0002\u0010\u000e\n\u0000\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000b\n\u0002\b\u0004\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\b\n\u0002\u0010\u0002\n\u0002\b\u0002\n\u0002\u0010\"\n\u0002\b\n\n\u0002\u0010\u001e\n\u0002\b\u0004\b\u00c6\u0002\u0018\u00002\u00020\u0001:\u0002,-B\t\b\u0002\u00a2\u0006\u0004\b\u0002\u0010\u0003J\u000e\u0010\u001b\u001a\u00020\u001c2\u0006\u0010\u001d\u001a\u00020\u000bJ\f\u0010\u001e\u001a\b\u0012\u0004\u0012\u00020\u00050\u001fJ\u0010\u0010 \u001a\u0004\u0018\u00010\b2\u0006\u0010!\u001a\u00020\u0005J\u000e\u0010\"\u001a\u00020\u00052\u0006\u0010!\u001a\u00020\u0005J\u000e\u0010#\u001a\u00020\u000b2\u0006\u0010$\u001a\u00020\u0005J\u0006\u0010%\u001a\u00020\u001cJ\u0018\u0010&\u001a\u00020\u001c2\u0006\u0010!\u001a\u00020\u00052\u0006\u0010'\u001a\u00020\u000bH\u0002J\u0014\u0010(\u001a\u00020\u000b2\f\u0010)\u001a\b\u0012\u0004\u0012\u00020\u00050*J\u0006\u0010+\u001a\u00020\u0005R\u000e\u0010\u0004\u001a\u00020\u0005X\u0082T\u00a2\u0006\u0002\n\u0000R*\u0010\u0006\u001a\u001e\u0012\u0004\u0012\u00020\u0005\u0012\u0004\u0012\u00020\b0\u0007j\u000e\u0012\u0004\u0012\u00020\u0005\u0012\u0004\u0012\u00020\b`\tX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u001e\u0010\f\u001a\u00020\u000b2\u0006\u0010\n\u001a\u00020\u000b@BX\u0086\u000e\u00a2\u0006\b\n\u0000\u001a\u0004\b\r\u0010\u000eR\u0014\u0010\u000f\u001a\b\u0012\u0004\u0012\u00020\u00110\u0010X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0017\u0010\u0012\u001a\b\u0012\u0004\u0012\u00020\u00110\u0013\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0014\u0010\u0015R\u001e\u0010\u0016\u001a\u00020\u00052\u0006\u0010\n\u001a\u00020\u0005@BX\u0086\u000e\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0017\u0010\u0018R\u001e\u0010\u0019\u001a\u00020\u000b2\u0006\u0010\n\u001a\u00020\u000b@BX\u0086\u000e\u00a2\u0006\b\n\u0000\u001a\u0004\b\u001a\u0010\u000e\u00a8\u0006."}, d2 = {"Lcom/example/jarvis/tools/ThinkModeState;", "", "<init>", "()V", "TAG", "", "stateRegistry", "Ljava/util/LinkedHashMap;", "Lcom/example/jarvis/tools/ThinkModeState$StateSpec;", "Lkotlin/collections/LinkedHashMap;", "value", "", "modelSupportsThinking", "getModelSupportsThinking", "()Z", "_state", "Lkotlinx/coroutines/flow/MutableStateFlow;", "Lcom/example/jarvis/tools/ThinkModeState$ThinkModeStateValue;", "state", "Lkotlinx/coroutines/flow/StateFlow;", "getState", "()Lkotlinx/coroutines/flow/StateFlow;", "activeTag", "getActiveTag", "()Ljava/lang/String;", "thinkModeActive", "getThinkModeActive", "setModelSupportsThinking", "", "supports", "stateTags", "", "specFor", "tag", "normalizeTag", "handleStateTag", "rawTag", "resetForNewUserMessage", "setActiveTag", "force", "applyDetectedTags", "tags", "", "buildStateInstructions", "StateSpec", "ThinkModeStateValue", "app"})
public final class ThinkModeState {
    @org.jetbrains.annotations.NotNull()
    private static final java.lang.String TAG = "ThinkModeState";
    
    /**
     * Registry der State-Tags — analog STATE_REGISTRY in chat.py.
     */
    @org.jetbrains.annotations.NotNull()
    private static final java.util.LinkedHashMap<java.lang.String, com.example.jarvis.tools.ThinkModeState.StateSpec> stateRegistry = null;
    
    /**
     * Ob das aktuell gewählte Modell Thinking unterstützt (Modell-Einstellung).
     */
    @kotlin.jvm.Volatile()
    private static volatile boolean modelSupportsThinking = false;
    
    /**
     * Observierbarer Live-State für die UI. So kann ein State-Wechsel animiert
     * werden, sobald das Modell den Tag tatsächlich geschrieben hat.
     */
    @org.jetbrains.annotations.NotNull()
    private static final kotlinx.coroutines.flow.MutableStateFlow<com.example.jarvis.tools.ThinkModeState.ThinkModeStateValue> _state = null;
    @org.jetbrains.annotations.NotNull()
    private static final kotlinx.coroutines.flow.StateFlow<com.example.jarvis.tools.ThinkModeState.ThinkModeStateValue> state = null;
    
    /**
     * Der aktuell aktive Denk-State als Key (für Parser und UI).
     */
    @kotlin.jvm.Volatile()
    @org.jetbrains.annotations.NotNull()
    private static volatile java.lang.String activeTag = "normal:mode";
    
    /**
     * Ob der Denk-Modus laut aktuellem State gerade aktiv ist.
     */
    @kotlin.jvm.Volatile()
    private static volatile boolean thinkModeActive = false;
    @org.jetbrains.annotations.NotNull()
    public static final com.example.jarvis.tools.ThinkModeState INSTANCE = null;
    
    private ThinkModeState() {
        super();
    }
    
    /**
     * Ob das aktuell gewählte Modell Thinking unterstützt (Modell-Einstellung).
     */
    public final boolean getModelSupportsThinking() {
        return false;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final kotlinx.coroutines.flow.StateFlow<com.example.jarvis.tools.ThinkModeState.ThinkModeStateValue> getState() {
        return null;
    }
    
    /**
     * Der aktuell aktive Denk-State als Key (für Parser und UI).
     */
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String getActiveTag() {
        return null;
    }
    
    /**
     * Ob der Denk-Modus laut aktuellem State gerade aktiv ist.
     */
    public final boolean getThinkModeActive() {
        return false;
    }
    
    /**
     * Setzt die Thinking-Capability des gerade gewählten Modells.
     * Wird das Modell gewechselt, gilt für das neue Modell von vornherein
     * "Denken aus" — es sei denn, es unterstützt Thinking und der Model
     * schreibt selbst <think:active>.
     */
    public final void setModelSupportsThinking(boolean supports) {
    }
    
    /**
     * Alle registrierten State-Tag-Namen (für Prompt-Anleitung und Tag-Bereinigung).
     */
    @org.jetbrains.annotations.NotNull()
    public final java.util.Set<java.lang.String> stateTags() {
        return null;
    }
    
    /**
     * Spezifikation eines registrierten State-Tags (für UI-Labels), null falls unbekannt.
     */
    @org.jetbrains.annotations.Nullable()
    public final com.example.jarvis.tools.ThinkModeState.StateSpec specFor(@org.jetbrains.annotations.NotNull()
    java.lang.String tag) {
        return null;
    }
    
    /**
     * Normalisiert Namens-Varianten (think_active, think-active) auf den registrierten Tag.
     */
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String normalizeTag(@org.jetbrains.annotations.NotNull()
    java.lang.String tag) {
        return null;
    }
    
    /**
     * Wendet einen im Antworttext erkannten State-Tag an.
     * Wirkt nur, wenn das gewählte Modell Thinking unterstützt.
     * @return true, wenn sich der State dadurch geändert hat.
     */
    public final boolean handleStateTag(@org.jetbrains.annotations.NotNull()
    java.lang.String rawTag) {
        return false;
    }
    
    /**
     * Setzt den State auf Normalmodus zurück. Wird bei JEDER neuen Nutzernachricht
     * aufgerufen (siehe SendMessageUseCase): State-Wechsel gelten damit nur pro
     * Nachricht. Sobald der Nutzer wieder selbst schreibt, ist der Zustand wieder
     * "normal" (kein Denken) — das Modell schaltet den Denkmodus pro Nachricht neu.
     */
    public final void resetForNewUserMessage() {
    }
    
    private final void setActiveTag(java.lang.String tag, boolean force) {
    }
    
    /**
     * Wendet mehrere erkannte State-Tags an; liefert true bei mindestens einer State-Änderung.
     */
    public final boolean applyDetectedTags(@org.jetbrains.annotations.NotNull()
    java.util.Collection<java.lang.String> tags) {
        return false;
    }
    
    /**
     * Baut den State-Tag-Abschnitt für den System-Prompt
     * (Pendant zu build_instructions() im Python-Gateway).
     * Leer, wenn das aktuelle Modell kein Thinking unterstützt.
     */
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String buildStateInstructions() {
        return null;
    }
    
    /**
     * Spezifikation eines State-Tags (wie StateSpec im Python-Gateway).
     */
    @kotlin.Metadata(mv = {2, 4, 0}, k = 1, xi = 48, d1 = {"\u0000\"\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\u000e\n\u0002\b\u0002\n\u0002\u0010\u000b\n\u0002\b\u000e\n\u0002\u0010\b\n\u0002\b\u0002\b\u0086\b\u0018\u00002\u00020\u0001B\u001f\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\u0006\u0010\u0004\u001a\u00020\u0003\u0012\u0006\u0010\u0005\u001a\u00020\u0006\u00a2\u0006\u0004\b\u0007\u0010\bJ\t\u0010\u000e\u001a\u00020\u0003H\u00c6\u0003J\t\u0010\u000f\u001a\u00020\u0003H\u00c6\u0003J\t\u0010\u0010\u001a\u00020\u0006H\u00c6\u0003J'\u0010\u0011\u001a\u00020\u00002\b\b\u0002\u0010\u0002\u001a\u00020\u00032\b\b\u0002\u0010\u0004\u001a\u00020\u00032\b\b\u0002\u0010\u0005\u001a\u00020\u0006H\u00c6\u0001J\u0014\u0010\u0012\u001a\u00020\u00062\b\u0010\u0013\u001a\u0004\u0018\u00010\u0001H\u00d6\u0083\u0004J\n\u0010\u0014\u001a\u00020\u0015H\u00d6\u0081\u0004J\n\u0010\u0016\u001a\u00020\u0003H\u00d6\u0081\u0004R\u0011\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\b\n\u0000\u001a\u0004\b\t\u0010\nR\u0011\u0010\u0004\u001a\u00020\u0003\u00a2\u0006\b\n\u0000\u001a\u0004\b\u000b\u0010\nR\u0011\u0010\u0005\u001a\u00020\u0006\u00a2\u0006\b\n\u0000\u001a\u0004\b\f\u0010\r\u00a8\u0006\u0017"}, d2 = {"Lcom/example/jarvis/tools/ThinkModeState$StateSpec;", "", "tag", "", "description", "activatesThinking", "", "<init>", "(Ljava/lang/String;Ljava/lang/String;Z)V", "getTag", "()Ljava/lang/String;", "getDescription", "getActivatesThinking", "()Z", "component1", "component2", "component3", "copy", "equals", "other", "hashCode", "", "toString", "app"})
    public static final class StateSpec {
        @org.jetbrains.annotations.NotNull()
        private final java.lang.String tag = null;
        @org.jetbrains.annotations.NotNull()
        private final java.lang.String description = null;
        private final boolean activatesThinking = false;
        
        public StateSpec(@org.jetbrains.annotations.NotNull()
        java.lang.String tag, @org.jetbrains.annotations.NotNull()
        java.lang.String description, boolean activatesThinking) {
            super();
        }
        
        @org.jetbrains.annotations.NotNull()
        public final java.lang.String getTag() {
            return null;
        }
        
        @org.jetbrains.annotations.NotNull()
        public final java.lang.String getDescription() {
            return null;
        }
        
        public final boolean getActivatesThinking() {
            return false;
        }
        
        @org.jetbrains.annotations.NotNull()
        public final java.lang.String component1() {
            return null;
        }
        
        @org.jetbrains.annotations.NotNull()
        public final java.lang.String component2() {
            return null;
        }
        
        public final boolean component3() {
            return false;
        }
        
        @org.jetbrains.annotations.NotNull()
        public final com.example.jarvis.tools.ThinkModeState.StateSpec copy(@org.jetbrains.annotations.NotNull()
        java.lang.String tag, @org.jetbrains.annotations.NotNull()
        java.lang.String description, boolean activatesThinking) {
            return null;
        }
        
        @java.lang.Override()
        public boolean equals(@org.jetbrains.annotations.Nullable()
        java.lang.Object other) {
            return false;
        }
        
        @java.lang.Override()
        public int hashCode() {
            return 0;
        }
        
        @java.lang.Override()
        @org.jetbrains.annotations.NotNull()
        public java.lang.String toString() {
            return null;
        }
    }
    
    @kotlin.Metadata(mv = {2, 4, 0}, k = 1, xi = 48, d1 = {"\u0000 \n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\u000e\n\u0000\n\u0002\u0010\u000b\n\u0002\b\u000b\n\u0002\u0010\b\n\u0002\b\u0002\b\u0086\b\u0018\u00002\u00020\u0001B\u0017\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\u0006\u0010\u0004\u001a\u00020\u0005\u00a2\u0006\u0004\b\u0006\u0010\u0007J\t\u0010\u000b\u001a\u00020\u0003H\u00c6\u0003J\t\u0010\f\u001a\u00020\u0005H\u00c6\u0003J\u001d\u0010\r\u001a\u00020\u00002\b\b\u0002\u0010\u0002\u001a\u00020\u00032\b\b\u0002\u0010\u0004\u001a\u00020\u0005H\u00c6\u0001J\u0014\u0010\u000e\u001a\u00020\u00052\b\u0010\u000f\u001a\u0004\u0018\u00010\u0001H\u00d6\u0083\u0004J\n\u0010\u0010\u001a\u00020\u0011H\u00d6\u0081\u0004J\n\u0010\u0012\u001a\u00020\u0003H\u00d6\u0081\u0004R\u0011\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\b\n\u0000\u001a\u0004\b\b\u0010\tR\u0011\u0010\u0004\u001a\u00020\u0005\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0004\u0010\n\u00a8\u0006\u0013"}, d2 = {"Lcom/example/jarvis/tools/ThinkModeState$ThinkModeStateValue;", "", "activeTag", "", "isActive", "", "<init>", "(Ljava/lang/String;Z)V", "getActiveTag", "()Ljava/lang/String;", "()Z", "component1", "component2", "copy", "equals", "other", "hashCode", "", "toString", "app"})
    public static final class ThinkModeStateValue {
        @org.jetbrains.annotations.NotNull()
        private final java.lang.String activeTag = null;
        private final boolean isActive = false;
        
        public ThinkModeStateValue(@org.jetbrains.annotations.NotNull()
        java.lang.String activeTag, boolean isActive) {
            super();
        }
        
        @org.jetbrains.annotations.NotNull()
        public final java.lang.String getActiveTag() {
            return null;
        }
        
        public final boolean isActive() {
            return false;
        }
        
        @org.jetbrains.annotations.NotNull()
        public final java.lang.String component1() {
            return null;
        }
        
        public final boolean component2() {
            return false;
        }
        
        @org.jetbrains.annotations.NotNull()
        public final com.example.jarvis.tools.ThinkModeState.ThinkModeStateValue copy(@org.jetbrains.annotations.NotNull()
        java.lang.String activeTag, boolean isActive) {
            return null;
        }
        
        @java.lang.Override()
        public boolean equals(@org.jetbrains.annotations.Nullable()
        java.lang.Object other) {
            return false;
        }
        
        @java.lang.Override()
        public int hashCode() {
            return 0;
        }
        
        @java.lang.Override()
        @org.jetbrains.annotations.NotNull()
        public java.lang.String toString() {
            return null;
        }
    }
}