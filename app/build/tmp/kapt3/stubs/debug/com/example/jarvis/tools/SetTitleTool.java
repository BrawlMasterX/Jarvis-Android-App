package com.example.jarvis.tools;

/**
 * Tool / StateTag zum direkten Setzen des Titels der aktuellen Chat-Sitzung.
 */
@kotlin.Metadata(mv = {2, 2, 0}, k = 1, xi = 48, d1 = {"\u0000.\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0010\u000e\n\u0002\b\u0005\n\u0002\u0010$\n\u0002\u0010\u0000\n\u0002\b\u0004\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\u0018\u00002\u00020\u0001B\u0007\u00a2\u0006\u0004\b\u0002\u0010\u0003J\u001e\u0010\u000f\u001a\u00020\u00052\u0006\u0010\u0010\u001a\u00020\u00112\u0006\u0010\u0012\u001a\u00020\u0013H\u0096@\u00a2\u0006\u0002\u0010\u0014R\u0014\u0010\u0004\u001a\u00020\u0005X\u0096D\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0006\u0010\u0007R\u0014\u0010\b\u001a\u00020\u0005X\u0096D\u00a2\u0006\b\n\u0000\u001a\u0004\b\t\u0010\u0007R \u0010\n\u001a\u000e\u0012\u0004\u0012\u00020\u0005\u0012\u0004\u0012\u00020\f0\u000bX\u0096\u0004\u00a2\u0006\b\n\u0000\u001a\u0004\b\r\u0010\u000e\u00a8\u0006\u0015"}, d2 = {"Lcom/example/jarvis/tools/SetTitleTool;", "Lcom/example/jarvis/tools/Tool;", "<init>", "()V", "tag", "", "getTag", "()Ljava/lang/String;", "description", "getDescription", "parameters", "", "", "getParameters", "()Ljava/util/Map;", "execute", "args", "Lorg/json/JSONObject;", "context", "Lcom/example/jarvis/tools/ToolContext;", "(Lorg/json/JSONObject;Lcom/example/jarvis/tools/ToolContext;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "app_debug"})
public final class SetTitleTool implements com.example.jarvis.tools.Tool {
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String tag = "set:title";
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String description = "Setzt den Titel der aktuellen Chat-Sitzung. Soll in der ersten Nachricht benutzt werden und wenn sich das gespe\u00e4ch der konservation \u00e4ndert. Benutze es immer am Ende der Nachrricht.";
    @org.jetbrains.annotations.NotNull()
    private final java.util.Map<java.lang.String, java.lang.Object> parameters = null;
    
    public SetTitleTool() {
        super();
    }
    
    @java.lang.Override()
    @org.jetbrains.annotations.NotNull()
    public java.lang.String getTag() {
        return null;
    }
    
    @java.lang.Override()
    @org.jetbrains.annotations.NotNull()
    public java.lang.String getDescription() {
        return null;
    }
    
    @java.lang.Override()
    @org.jetbrains.annotations.NotNull()
    public java.util.Map<java.lang.String, java.lang.Object> getParameters() {
        return null;
    }
    
    @java.lang.Override()
    @org.jetbrains.annotations.Nullable()
    public java.lang.Object execute(@org.jetbrains.annotations.NotNull()
    org.json.JSONObject args, @org.jetbrains.annotations.NotNull()
    com.example.jarvis.tools.ToolContext context, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.lang.String> $completion) {
        return null;
    }
}