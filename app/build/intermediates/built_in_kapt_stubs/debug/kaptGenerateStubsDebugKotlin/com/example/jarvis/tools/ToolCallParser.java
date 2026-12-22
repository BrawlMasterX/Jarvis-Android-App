package com.example.jarvis.tools;

/**
 * Parser für das Erfassen von Inline-Tool-Tags im Format <tag>{"param":"value"}</tag>.
 *
 * Tolerant gegenüber typischen Abweichungen kleiner lokaler Modelle:
 * - Tag-Namen-Varianten: <set:title>, <set_title>, <set-title> werden normalisiert.
 * - Parameter-Namen-Varianten: "title", "param", "params", "value", "name", "text" ...
 *   werden beim set:title-Tool auf den kanonischen Schlüssel "title" gemappt.
 * - Schadhaftes JSON (fehlende Anführungszeichen, verwaiste Schließ-Tags) wird per
 *   Regex-Fallback extrahiert, statt den Call zu verwerfen.
 * - Verschachtelte JSON-Objekte werden über balancierte Klammern präzise extrahiert.
 * - Denkblöcke (<think>...</think>) und unvollständige <think>-Aufrufe werden zu 100% gefiltert und blendet Gedanken vollständig aus.
 */
@kotlin.Metadata(mv = {2, 4, 0}, k = 1, xi = 48, d1 = {"\u0000Z\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0003\n\u0002\u0010\u000e\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0006\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\"\n\u0002\b\u0004\n\u0002\u0010\u0002\n\u0002\b\u0002\n\u0002\u0010\u0003\n\u0002\b\u0004\n\u0002\u0018\u0002\n\u0002\b\u0006\n\u0002\u0018\u0002\n\u0002\u0010\b\n\u0002\b\u0002\n\u0002\u0010 \n\u0002\u0018\u0002\n\u0002\b\r\b\u00c6\u0002\u0018\u00002\u00020\u0001:\u00016B\t\b\u0002\u00a2\u0006\u0004\b\u0002\u0010\u0003J\u000e\u0010\r\u001a\u00020\u000e2\u0006\u0010\u000f\u001a\u00020\u0005J\u001a\u0010\u0015\u001a\u00020\u00162\u0006\u0010\u0017\u001a\u00020\u00052\b\u0010\u0018\u001a\u0004\u0018\u00010\u0019H\u0002J\u000e\u0010\u001a\u001a\u00020\u00052\u0006\u0010\u001b\u001a\u00020\u0005J\u0012\u0010\u001c\u001a\u0004\u0018\u00010\u00052\b\u0010\u001d\u001a\u0004\u0018\u00010\u001eJ\u0014\u0010\u001f\u001a\u0004\u0018\u00010\u001e2\b\u0010\u001d\u001a\u0004\u0018\u00010\u001eH\u0002J\"\u0010 \u001a\u0004\u0018\u00010\u001e2\u0006\u0010!\u001a\u00020\u00052\u0006\u0010\"\u001a\u00020\u00072\u0006\u0010#\u001a\u00020\u0005H\u0002J&\u0010$\u001a\u0010\u0012\u0004\u0012\u00020\u0005\u0012\u0004\u0012\u00020&\u0018\u00010%2\u0006\u0010\u000f\u001a\u00020\u00052\u0006\u0010'\u001a\u00020&H\u0002J\u0014\u0010(\u001a\b\u0012\u0004\u0012\u00020*0)2\u0006\u0010\u000f\u001a\u00020\u0005J\u0014\u0010+\u001a\b\u0012\u0004\u0012\u00020\u00050\u00112\u0006\u0010\u000f\u001a\u00020\u0005J\u0014\u0010,\u001a\b\u0012\u0004\u0012\u00020\u00050\u00112\u0006\u0010\u000f\u001a\u00020\u0005J\u000e\u0010-\u001a\u00020\u00052\u0006\u0010\u000f\u001a\u00020\u0005R\u000e\u0010\u0004\u001a\u00020\u0005X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0006\u001a\u00020\u0007X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\b\u001a\u00020\u0007X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\t\u001a\u00020\u0007X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\n\u001a\u00020\u0007X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000b\u001a\u00020\u0007X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\f\u001a\u00020\u0007X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0014\u0010\u0010\u001a\b\u0012\u0004\u0012\u00020\u00050\u0011X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0014\u0010\u0012\u001a\b\u0012\u0004\u0012\u00020\u00050\u0011X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0013\u001a\u00020\u0007X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0014\u001a\u00020\u0007X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u001b\u0010.\u001a\u00020\u00078BX\u0082\u0084\u0002\u00a2\u0006\f\n\u0004\b1\u00102\u001a\u0004\b/\u00100R\u001b\u00103\u001a\u00020\u00078BX\u0082\u0084\u0002\u00a2\u0006\f\n\u0004\b5\u00102\u001a\u0004\b4\u00100\u00a8\u00067"}, d2 = {"Lcom/example/jarvis/tools/ToolCallParser;", "", "<init>", "()V", "TAG", "", "OPEN_TAG_REGEX", "Lkotlin/text/Regex;", "TOOL_TAG_FALLBACK_REGEX", "THINK_BLOCK_REGEX", "THINK_CONTENT_REGEX", "OPEN_THINK_TAG_REGEX", "THINK_TAG_ONLY_REGEX", "splitThinking", "Lcom/example/jarvis/tools/ToolCallParser$SplitThinking;", "text", "TITLE_KEY_ALIASES", "", "FALLBACK_KNOWN_TAGS", "TITLE_KEY_VALUE_REGEX", "QUERY_KEY_VALUE_REGEX", "safeLogW", "", "msg", "e", "", "normalizeTag", "tag", "extractTitleFromArgs", "args", "Lorg/json/JSONObject;", "canonicalizeTitleArgs", "argsFromKeyValues", "json", "pattern", "canonicalKey", "extractBalancedJson", "Lkotlin/Pair;", "", "startFrom", "parseAllToolCalls", "", "Lcom/example/jarvis/tools/ParsedToolCall;", "extractStateTags", "extractStreamingStateTags", "removeToolCalls", "STATE_TAG_REGEX", "getSTATE_TAG_REGEX", "()Lkotlin/text/Regex;", "STATE_TAG_REGEX$delegate", "Lkotlin/Lazy;", "ORPHAN_TOOL_TAG_REGEX", "getORPHAN_TOOL_TAG_REGEX", "ORPHAN_TOOL_TAG_REGEX$delegate", "SplitThinking", "app"})
public final class ToolCallParser {
    @org.jetbrains.annotations.NotNull()
    private static final java.lang.String TAG = "ToolCallParser";
    @org.jetbrains.annotations.NotNull()
    private static final kotlin.text.Regex OPEN_TAG_REGEX = null;
    @org.jetbrains.annotations.NotNull()
    private static final kotlin.text.Regex TOOL_TAG_FALLBACK_REGEX = null;
    @org.jetbrains.annotations.NotNull()
    private static final kotlin.text.Regex THINK_BLOCK_REGEX = null;
    @org.jetbrains.annotations.NotNull()
    private static final kotlin.text.Regex THINK_CONTENT_REGEX = null;
    @org.jetbrains.annotations.NotNull()
    private static final kotlin.text.Regex OPEN_THINK_TAG_REGEX = null;
    @org.jetbrains.annotations.NotNull()
    private static final kotlin.text.Regex THINK_TAG_ONLY_REGEX = null;
    
    /**
     * Keys, die kleine Modelle anstelle von "title" für [SetTitleTool] verwenden.
     */
    @org.jetbrains.annotations.NotNull()
    private static final java.util.Set<java.lang.String> TITLE_KEY_ALIASES = null;
    @org.jetbrains.annotations.NotNull()
    private static final java.util.Set<java.lang.String> FALLBACK_KNOWN_TAGS = null;
    @org.jetbrains.annotations.NotNull()
    private static final kotlin.text.Regex TITLE_KEY_VALUE_REGEX = null;
    @org.jetbrains.annotations.NotNull()
    private static final kotlin.text.Regex QUERY_KEY_VALUE_REGEX = null;
    
    /**
     * State-Tags aller ThinkModeState-Spezifikationen inkl. Namens-Varianten.
     */
    @org.jetbrains.annotations.NotNull()
    private static final kotlin.Lazy STATE_TAG_REGEX$delegate = null;
    
    /**
     * Verwaiste Einzel-Tags aller registrierten Tools inkl. Namens-Varianten und fehlendem closing '>'.
     */
    @org.jetbrains.annotations.NotNull()
    private static final kotlin.Lazy ORPHAN_TOOL_TAG_REGEX$delegate = null;
    @org.jetbrains.annotations.NotNull()
    public static final com.example.jarvis.tools.ToolCallParser INSTANCE = null;
    
    private ToolCallParser() {
        super();
    }
    
    /**
     * Trennt den Denkprozess vom Antworttext.
     *
     * - Abgeschlossene Denk-Blöcke (<think>...</think>, <thought>...</thought>, etc.)
     *  werden gesammelt und mit "\n\n" gejoint.
     * - Ein offener (noch nicht geschlossener) Block am Textende — typisch
     *  während des Streamings — gilt als "laufendes Denken" und wird ebenfalls
     *  in den Denkblock extrahiert.
     */
    @org.jetbrains.annotations.NotNull()
    public final com.example.jarvis.tools.ToolCallParser.SplitThinking splitThinking(@org.jetbrains.annotations.NotNull()
    java.lang.String text) {
        return null;
    }
    
    private final void safeLogW(java.lang.String msg, java.lang.Throwable e) {
    }
    
    /**
     * Normalisiert Tag-Namens-Varianten (z. B. <set_title>, <set-title>) auf den
     * registrierten Tool-Tag-Namen (z. B. set:title). Unbekannte Tags bleiben unverändert.
     */
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String normalizeTag(@org.jetbrains.annotations.NotNull()
    java.lang.String tag) {
        return null;
    }
    
    /**
     * Extrahiert einen Titel aus beliebigen Tool-Args, egal unter welchem Key das
     * Modell ihn liefert ("title", "param", "params", "value", ...).
     */
    @org.jetbrains.annotations.Nullable()
    public final java.lang.String extractTitleFromArgs(@org.jetbrains.annotations.Nullable()
    org.json.JSONObject args) {
        return null;
    }
    
    /**
     * Mapt die Args des set:title auf den kanonischen Schlüssel "title", falls ein Titel erkennbar ist.
     */
    private final org.json.JSONObject canonicalizeTitleArgs(org.json.JSONObject args) {
        return null;
    }
    
    /**
     * Key-Value-Fallback für kaputtes JSON: liefert kanonische Args oder null.
     */
    private final org.json.JSONObject argsFromKeyValues(java.lang.String json, kotlin.text.Regex pattern, java.lang.String canonicalKey) {
        return null;
    }
    
    /**
     * Extrahiert ein balanciertes JSON-Objekt {...} inklusive aller verschachtelten geschweiften Klammern.
     * Liefert Paar aus (JSON-String, Ende-Index) oder null, falls keine balancierten Klammern gefunden wurden.
     */
    private final kotlin.Pair<java.lang.String, java.lang.Integer> extractBalancedJson(java.lang.String text, int startFrom) {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.util.List<com.example.jarvis.tools.ParsedToolCall> parseAllToolCalls(@org.jetbrains.annotations.NotNull()
    java.lang.String text) {
        return null;
    }
    
    /**
     * Erkennt bekannte State-Tags (z. B. <think:active>) im Antworttext —
     * State-Tags werden, genau wie Tools, direkt im Textverlauf gelesen.
     * Wirkt nur, wenn das gewählte Modell Thinking unterstützt.
     */
    @org.jetbrains.annotations.NotNull()
    public final java.util.Set<java.lang.String> extractStateTags(@org.jetbrains.annotations.NotNull()
    java.lang.String text) {
        return null;
    }
    
    /**
     * Erkennt state transitions live during the stream. A state is considered
     * committed as soon as its opening tag is complete; this avoids waiting for
     * a closing tag or the end of the model generation.
     */
    @org.jetbrains.annotations.NotNull()
    public final java.util.Set<java.lang.String> extractStreamingStateTags(@org.jetbrains.annotations.NotNull()
    java.lang.String text) {
        return null;
    }
    
    /**
     * Entfernt Tool-Tags aus dem Text zur sauberen Anzeige:
     * vollständige <tag>{...}</tag>-Aufrufe, verwaiste Einzel-Tags (</set:title>, <set_title>),
     * abgeschnittene Schließ-Tags (</web:search), unvollständige Aufrufe am Textende
     * und State-Tags (z. B. <think:active></think:active>).
     */
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String removeToolCalls(@org.jetbrains.annotations.NotNull()
    java.lang.String text) {
        return null;
    }
    
    /**
     * State-Tags aller ThinkModeState-Spezifikationen inkl. Namens-Varianten.
     */
    private final kotlin.text.Regex getSTATE_TAG_REGEX() {
        return null;
    }
    
    /**
     * Verwaiste Einzel-Tags aller registrierten Tools inkl. Namens-Varianten und fehlendem closing '>'.
     */
    private final kotlin.text.Regex getORPHAN_TOOL_TAG_REGEX() {
        return null;
    }
    
    /**
     * Ergebnis von [splitThinking]: getrennter Denkprozess und finale Antwort.
     */
    @kotlin.Metadata(mv = {2, 4, 0}, k = 1, xi = 48, d1 = {"\u0000\"\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\u000e\n\u0002\b\n\n\u0002\u0010\u000b\n\u0002\b\u0002\n\u0002\u0010\b\n\u0002\b\u0002\b\u0086\b\u0018\u00002\u00020\u0001B\u0017\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\u0006\u0010\u0004\u001a\u00020\u0003\u00a2\u0006\u0004\b\u0005\u0010\u0006J\t\u0010\n\u001a\u00020\u0003H\u00c6\u0003J\t\u0010\u000b\u001a\u00020\u0003H\u00c6\u0003J\u001d\u0010\f\u001a\u00020\u00002\b\b\u0002\u0010\u0002\u001a\u00020\u00032\b\b\u0002\u0010\u0004\u001a\u00020\u0003H\u00c6\u0001J\u0014\u0010\r\u001a\u00020\u000e2\b\u0010\u000f\u001a\u0004\u0018\u00010\u0001H\u00d6\u0083\u0004J\n\u0010\u0010\u001a\u00020\u0011H\u00d6\u0081\u0004J\n\u0010\u0012\u001a\u00020\u0003H\u00d6\u0081\u0004R\u0011\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0007\u0010\bR\u0011\u0010\u0004\u001a\u00020\u0003\u00a2\u0006\b\n\u0000\u001a\u0004\b\t\u0010\b\u00a8\u0006\u0013"}, d2 = {"Lcom/example/jarvis/tools/ToolCallParser$SplitThinking;", "", "thinking", "", "answer", "<init>", "(Ljava/lang/String;Ljava/lang/String;)V", "getThinking", "()Ljava/lang/String;", "getAnswer", "component1", "component2", "copy", "equals", "", "other", "hashCode", "", "toString", "app"})
    public static final class SplitThinking {
        @org.jetbrains.annotations.NotNull()
        private final java.lang.String thinking = null;
        @org.jetbrains.annotations.NotNull()
        private final java.lang.String answer = null;
        
        public SplitThinking(@org.jetbrains.annotations.NotNull()
        java.lang.String thinking, @org.jetbrains.annotations.NotNull()
        java.lang.String answer) {
            super();
        }
        
        @org.jetbrains.annotations.NotNull()
        public final java.lang.String getThinking() {
            return null;
        }
        
        @org.jetbrains.annotations.NotNull()
        public final java.lang.String getAnswer() {
            return null;
        }
        
        @org.jetbrains.annotations.NotNull()
        public final java.lang.String component1() {
            return null;
        }
        
        @org.jetbrains.annotations.NotNull()
        public final java.lang.String component2() {
            return null;
        }
        
        @org.jetbrains.annotations.NotNull()
        public final com.example.jarvis.tools.ToolCallParser.SplitThinking copy(@org.jetbrains.annotations.NotNull()
        java.lang.String thinking, @org.jetbrains.annotations.NotNull()
        java.lang.String answer) {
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