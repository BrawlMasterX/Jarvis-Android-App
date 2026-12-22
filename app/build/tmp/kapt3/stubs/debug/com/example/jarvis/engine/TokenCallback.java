package com.example.jarvis.engine;

@kotlin.Metadata(mv = {2, 2, 0}, k = 1, xi = 48, d1 = {"\u0000\u0018\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\u0002\n\u0002\b\u0004\n\u0002\u0010\u000e\n\u0000\bf\u0018\u00002\u00020\u0001J\u0010\u0010\u0002\u001a\u00020\u00032\u0006\u0010\u0004\u001a\u00020\u0001H&J\b\u0010\u0005\u001a\u00020\u0003H&J\u0010\u0010\u0006\u001a\u00020\u00032\u0006\u0010\u0007\u001a\u00020\bH&\u00a8\u0006\t\u00c0\u0006\u0003"}, d2 = {"Lcom/example/jarvis/engine/TokenCallback;", "", "onToken", "", "token", "onComplete", "onError", "error", "", "app_debug"})
public abstract interface TokenCallback {
    
    public abstract void onToken(@org.jetbrains.annotations.NotNull()
    java.lang.Object token);
    
    public abstract void onComplete();
    
    public abstract void onError(@org.jetbrains.annotations.NotNull()
    java.lang.String error);
}