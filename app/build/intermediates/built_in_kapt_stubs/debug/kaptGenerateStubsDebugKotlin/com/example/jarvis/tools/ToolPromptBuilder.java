package com.example.jarvis.tools;

/**
 * Generiert eine kurze, präzise Tool-Anleitung für den System-Prompt.
 * Optimal für kleine lokale Modelle (Qwen 3.5 4B, Llama 3) auf Mobilgeräten.
 */
@kotlin.Metadata(mv = {2, 4, 0}, k = 1, xi = 48, d1 = {"\u0000\u001a\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0003\n\u0002\u0010\u000e\n\u0000\n\u0002\u0010\u000b\n\u0002\b\u0002\b\u00c6\u0002\u0018\u00002\u00020\u0001B\t\b\u0002\u00a2\u0006\u0004\b\u0002\u0010\u0003J\u001a\u0010\u0004\u001a\u00020\u00052\b\b\u0002\u0010\u0006\u001a\u00020\u00072\b\b\u0002\u0010\b\u001a\u00020\u0007\u00a8\u0006\t"}, d2 = {"Lcom/example/jarvis/tools/ToolPromptBuilder;", "", "<init>", "()V", "buildInstructions", "", "includeTitleInstruction", "", "enableThinking", "app"})
public final class ToolPromptBuilder {
    @org.jetbrains.annotations.NotNull()
    public static final com.example.jarvis.tools.ToolPromptBuilder INSTANCE = null;
    
    private ToolPromptBuilder() {
        super();
    }
    
    /**
     * @param enableThinking Ob das aktuell gewählte Modell Thinking unterstützt.
     *       Nur dann wird der STATE-TAG-Abschnitt (z. B. <think:active>) in den
     *       System-Prompt aufgenommen — analog build_instructions() im PC-Gateway.
     */
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String buildInstructions(boolean includeTitleInstruction, boolean enableThinking) {
        return null;
    }
}