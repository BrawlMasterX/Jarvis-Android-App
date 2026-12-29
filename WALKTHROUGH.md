# Walkthrough: Behebung des Tool-Tag-Abschneidens & Schließ-Tag-Parsing

**Stand:** 2026-12-29 03:36:10 CET

## Problem & Ursache

Bei der Anfrage (z. B. „Licht an") gab die KI den Text `<tasker:torchon>` aus, aber die Aktion wurde nicht ausgeführt und der Tag blieb als Text stehen:
1. **Ursache 1 (Hauptursache auf Server-/Engine-Ebene):** `OllamaChatEngine` schickte bisher `</$tag>` (z. B. `</tasker:torchon>`) im `"stop"`-Array an den Ollama-Server. Der Ollama-Server stoppt beim Erkennen einer Stop-Sequenz und **schneidet diese Stop-Sequenz aus dem Antwort-Stream ab**. Dadurch kam beim Client nur `<tasker:torchon>` ohne Schließ-Tag an.
2. **Ursache 2 (Handling beim Stream-Ende):** Wenn der Stream beendet war, scheiterte die Tool-Erkennung bisher am fehlenden Schließ-Tag.
3. **Ursache 3 (Client-Hard-Stop):** Clientseitiges Abfangen unterstützte nur exakte Matches.

## Behebung

1. **Stop-Sequenzen in `OllamaChatEngine` bereinigt:** Tool-Schließ-Tags werden nicht mehr in Ollamas `"stop"`-Parameter geschickt, damit der Server das Schließ-Tag nicht abschneidet. Das Stoppen übernimmt zuverlässig das clientseitige `ToolCallStopSignal` in `SendMessageUseCase`.
2. **Erweiterte Schließ-Tag-Erkennung in `SendMessageUseCase`:** `toolClosingTags` erkennt nun flexibel alle Varianten von Schließ-Tags (`</tasker:torchon>`, `</tasker>`, `</tool_call>`, `</tag>`, `</>`).
3. **Robusteres Fallback in `ToolCallParser`:** Für parameterlose Tools gilt: Solange gestreamt wird (`isStreaming = true`), wird unvollständiges `<tag>` im UI gepuffert. Wenn der Stream endet (`isStreaming = false`), wird ein parameterloses Tag wie `<tasker:torchon>` auch dann sicher ausgeführt und aus der Anzeige entfernt, falls das Modell den Schließ-Tag vergessen hat.

## Geänderte Dateien

| Datei | Änderung |
|---|---|
| [OllamaChatEngine.kt](app/src/main/java/com/example/jarviz/engine/OllamaChatEngine.kt) | Keine Tool-Schließ-Tags mehr im `"stop"`-Payload-Parameter senden, um serverseitiges Beschneiden des Streams durch Ollama zu verhindern. |
| [SendMessageUseCase.kt](app/src/main/java/com/example/jarviz/domain/usecase/SendMessageUseCase.kt) | `toolClosingTags` um flexible Schließ-Tag-Varianten ergänzt; `parseAllToolCalls(..., allowUnclosedParamless = true)` am Stream-Ende. |
| [ToolCallParser.kt](app/src/main/java/com/example/jarviz/tools/ToolCallParser.kt) | `allowUnclosedParamless`-Option in `parseAllToolCalls` ergänzt (wirkt erst nach Abschluss des Streamings als Fallback). |

## Ergebnis der Gradle-Checks

- `./gradlew testDebugUnitTest assembleDebug` (2026-12-29 03:36 CET):
  **53 Tests bestanden, 0 fehlgeschlagen — BUILD ERFOLGREICH**.
