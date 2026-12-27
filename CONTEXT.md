# Projekt-Kontext: Jarviz

## Tech-Stack & Core Architecture
- **Sprache:** Kotlin (idiomatisch, Coroutines, `StateFlow`, `SharedFlow`)
- **UI:** Jetpack Compose (Material 3, edge-to-edge, adaptive components)
- **Architektur:** MVVM + Use Case Domain Layer (`domain/usecase/`)
- **Dependency Injection:** Hilt (`di/`)
- **Besonderheiten:** 
    - Lokale GGUF-Inferenz via C++ NDK / JNI (LlamaCpp)
    - Multi-Engine-Unterstützung (`engine/`: Ollama, Jarviz PC, Simulated, Chain-Fallback)
    - **Agentic Tool-Calling-System** (`tools/`: ReAct-Loop, automatisches Tool-Discovery, `<tag>JSON</tag>`-Parsing)

## Wichtige Pfade & Ordnerstruktur
- `app/src/main/java/com/example/jarviz/ui/` -> Jetpack Compose Screens, Activities & UI-Komponenten
- `app/src/main/java/com/example/jarviz/ui/theme/` -> Material 3 Theme & Styling
- `app/src/main/java/com/example/jarviz/domain/usecase/` -> Business Logic & Orchestrierung (z. B. `SendMessageUseCase`)
- `app/src/main/java/com/example/jarviz/engine/` -> Chat-Engines für lokale & remote Modelle sowie Ketten
- `app/src/main/java/com/example/jarviz/tools/` -> Tool-Infrastruktur (`Tool`-Interface, `ToolRegistry`, `ToolCallParser`, `ToolPromptBuilder`)
- `app/src/main/java/com/example/jarviz/di/` -> Hilt Modules (`AppModule.kt`)
- `app/src/main/java/com/example/jarviz/` -> ViewModels (`ChatViewModel`, `SessionViewModel`), Manager (`ModelManager`, `SessionManager`) & Datenmodelle (`ChatMessage`, `ChatSession`, `ModelInfo`)

## Goldene Regeln & Arbeitsanweisungen für die KI (Regelsatz)

1. **Tool-First Prinzip für Aktionen & Features:**
   - Sämtliche Fähigkeiten, Modifikationen oder Interaktionen (wie z. B. Titelsetzung, Websuche, Datenabfragen) sollen primär **über das Tool-Calling-System** (`com.example.jarviz.tools`) abgewickelt werden.
   - Neue Tools müssen lediglich das `Tool`-Interface implementieren und im Package `com.example.jarviz.tools` liegen (werden automatisch über `ToolRegistry` entdeckt).

2. **Strikte Architektur-Trennung:**
   - **UI:** Keine direkte Business- oder Netzwerklogik in Compose-Composables oder Activities. UI sammelt State aus ViewModels.
   - **Domain / Use Cases:** Komplexe Workflows (wie Nachrichtenversand, Tool-ReAct-Schleifen) gehören in Use Cases (z. B. `SendMessageUseCase`).
   - **State Management:** Live-State über `StateFlow` in ViewModels.

3. **Modell- & Engine-Design (`ModelInfo` & `ChatEngine`):**
   - Neue Modelltypen müssen als Unterklassen der sealed class `ModelInfo` modelliert und in `ModelManager` / `ModelLibraryActivity` unterstützt werden.
   - Änderungen an Modelleigenschaften müssen abwärtskompatibel in SharedPreferences persistiert werden (`saveToPrefs` / `fromPrefs`).

4. **Entwicklungs- & Code-Praktiken:**
   - **Keine Shell-Befehle für Datei-Edits:** Verwende ausschließlich die IDE-Tools (`replace_file_content`, `write_file`).
   - **Sauberes Error Handling:** Coroutines absichern (`try-catch`, `CancellationException` weiterwerfen).
   - **Compose Best Practices:** Vermeide unnötige Recompositions, nutze stabile Modifier und Material 3 Komponenten.
