package com.example.jarvis.tools;

/**
 * Schnittstelle für ein ausführenbares Tool.
 * Jedes Tool kapselt seinen eigenen Tag, seine Beschreibung, Parameter-Schema und Ausführungslogik.
 */
@kotlin.Metadata(mv = {2, 2, 0}, k = 1, xi = 48, d1 = {"\u0000(\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\u000e\n\u0002\b\u0005\n\u0002\u0010$\n\u0002\b\u0004\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\bf\u0018\u00002\u00020\u0001J\u001e\u0010\f\u001a\u00020\u00032\u0006\u0010\r\u001a\u00020\u000e2\u0006\u0010\u000f\u001a\u00020\u0010H\u00a6@\u00a2\u0006\u0002\u0010\u0011R\u0012\u0010\u0002\u001a\u00020\u0003X\u00a6\u0004\u00a2\u0006\u0006\u001a\u0004\b\u0004\u0010\u0005R\u0012\u0010\u0006\u001a\u00020\u0003X\u00a6\u0004\u00a2\u0006\u0006\u001a\u0004\b\u0007\u0010\u0005R\u001e\u0010\b\u001a\u000e\u0012\u0004\u0012\u00020\u0003\u0012\u0004\u0012\u00020\u00010\tX\u00a6\u0004\u00a2\u0006\u0006\u001a\u0004\b\n\u0010\u000b\u00a8\u0006\u0012\u00c0\u0006\u0003"}, d2 = {"Lcom/example/jarvis/tools/Tool;", "", "tag", "", "getTag", "()Ljava/lang/String;", "description", "getDescription", "parameters", "", "getParameters", "()Ljava/util/Map;", "execute", "args", "Lorg/json/JSONObject;", "context", "Lcom/example/jarvis/tools/ToolContext;", "(Lorg/json/JSONObject;Lcom/example/jarvis/tools/ToolContext;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "app_debug"})
public abstract interface Tool {
    
    @org.jetbrains.annotations.NotNull()
    public abstract java.lang.String getTag();
    
    @org.jetbrains.annotations.NotNull()
    public abstract java.lang.String getDescription();
    
    @org.jetbrains.annotations.NotNull()
    public abstract java.util.Map<java.lang.String, java.lang.Object> getParameters();
    
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object execute(@org.jetbrains.annotations.NotNull()
    org.json.JSONObject args, @org.jetbrains.annotations.NotNull()
    com.example.jarvis.tools.ToolContext context, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.lang.String> $completion);
}