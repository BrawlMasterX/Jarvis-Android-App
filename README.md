# Jarvis

Ein lokaler KI-Assistent für Android. Jarvis führt Chat-Gespräche mit Sprachmodellen, die auf deinem Gerät oder in deinem eigenen Netzwerk laufen — ohne Cloud-Zwang, ohne API-Key, ohne Datenverkehr an Dritte, außer du aktivierst ihn bewusst.

Du bringst dein eigenes Modell mit: eine `.gguf`-Datei aufs Gerät legen, einen Ollama-Server im LAN verwenden oder das systeminterne Gemini Nano über AICore nutzen. Dazu kommt ein Tool-Calling-System, mit dem das Modell wirklich handeln kann — rechnen, Einheiten konvertieren, im Internet suchen, Seiten lesen, deine Anhänge durchsuchen.

![min SDK](https://img.shields.io/badge/minSDK-26%20(Android%208.0)-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4)
![Inferenz](https://img.shields.io/badge/Inferenz-lokal%20%26%20offline-success)
![Version](https://img.shields.io/badge/Version-1.1.0-blue)

---

## Features

### Chat & Sessions
- Mehrere Chat-Sessions mit sauberem Verlauf, persistiert als JSON
- Ordner zum Sortieren von Sessions, inkl. gemerktem Aufgeklappt-Zustand pro Ordner
- Automatische Titelgenerierung per KI — konfigurierbar auf *nie*, *einmal initial* oder *nach jeder Nachricht*
- Chat-Bereinigung: alte Sessions und verwaiste Anhangsdateien aufräumen
- Streaming-Ausgabe, sobald die Engine sie liefert
- Inline-Markdown in Antworten: **fett**, *kursiv*, `code`, ~~durchgestrichen~~ und klickbare Links

### Modelle
Vier Quellen, jederzeit wechselbar, pro Modell eigene Einstellungen:

| Engine | Wo läuft das Modell | Netzwerk | Bemerkung |
|---|---|---|---|
| **Lokal (GGUF)** | Auf dem Gerät, via llama.cpp im native Code | nein | Volle Kontrolle, funktioniert auf jedem Gerät ab Android 8 |
| **AICore / Gemini Nano** | Im Systemdienst AICore | nein | Siehe eigenen Abschnitt unten |
| **Ollama / OpenAI-kompatibel** | Im eigenen LAN oder Netz | ja, nur an deine Adresse | Nativ-Ollama **und** `/v1`-Endpunkte werden automatisch erkannt |
| **Simulation** | gar nicht | nein | Deterministische Antworten zum Testen von UI und Tool-Logik ohne Modell |

Pro Modell stellbar: eigener Anzeigename, Beschreibung, ob es Datei-Anhänge, Bildverarbeitung oder Thinking/Reasoning unterstützt.

### Anhänge
- Fotos aus Galerie oder Kamera, sowie beliebige Dateien an Nachrichten anhängen
- **Bilder:** werden an Engine-Unterstützung weitergegeben — bei AICore als echte `ImagePart`, nicht nur als Erwähnung im Prompt
- **PDF:** echte Textextraktion über das gesamte Dokument (PdfBox), keine Seitenbegrenzung
- **Office:** `.doc/.docx`, `.xls/.xlsx`, `.ppt/.pptx` — sowohl moderne OOXML- als auch alte Binärformate (Apache POI)
- **Scans und Bilder mit Text:** OCR über ML Kit Text Recognition, komplett on-device
- **Audio:** vollständige Transkription, siehe Abschnitt *Sprache*
- **Text, Code, Konfiguration:** Rohtext wird direkt übernommen
- Anhänge liegen im internen App-Storage (`filesDir/attachments/<sessionId>/`), Weichlimit 20 MB pro Datei; die Session-JSON hält nur Metadaten und einen gekürzten Textextrakt

### Tool-Calling
Das Modell kann Werkzeuge aufrufen, und Jarvis führt sie aus und gibt das Ergebnis zurück in den Gesprächskontext. Eingebaut sind sechs Tools:

| Tool | Tag | Was es kann |
|---|---|---|
| Websuche | `web:search` | Sucht im Internet und lädt den Haupttext der Top-3-Treffer **parallel** |
| Seite lesen | `open:url` | Ruft eine URL ab und extrahiert den Textinhalt |
| Anhang lesen | `fetch:attachment` | Holt den vollen Inhalt eines früheren Anhangs der Session |
| Zeit & Datum | `get:time` | Lokale Systemzeit und Datum |
| Mathe | `math:solve` | Ausdrücke, Gleichungen, Statistik, Kurvenanalyse, Ableitungen, Integrale (`BigDecimal`, nicht `double`) |
| Einheiten | `unit:convert` | Länge, Masse, Volumen, Temperatur, Geschwindigkeit, Speicher |

Neue Tools sind eine einzige Datei — siehe [Eigene Tools hinzufügen](#eigene-tools-hinzufügen).

### Sprache
- **Spracherkennung komplett offline** mit Vosk:Audio-Dateien (m4a, mp3, wav, ogg, flac) werden über MediaCodec auf 16 kHz Mono dekodiert und transkribiert
- Deutsch- und Englisch-Modelle, Download und Deinstallation direkt in den Einstellungen
- Läuft auf jedem Gerät, ohne Google-Dienste

### Thinking / Reasoning
- models, die Reasoning unterstützen, können den Denkmodus live umschalten — das Modell schreibt dafür einen State-Tag direkt in seine Antwort (`<think:active>`)
- Modelle ohne Thinking-Unterstützung erhalten automatisch `/no_think`, statt dass der Denkversuch still schiefgeht
- Der Zustand gilt pro Nachricht und wird bei jeder neuen Nutzernachricht zurückgesetzt

---

## AICore & Gemini Nano

Das interessanteste Stück der App, weil es die einzige Engine ohne eigenes Modell ist.

**Was AICore ist:** Ein Systemdienst, den certain Geräte mitbringen (u. a. aktuelle Samsung-Flaggschiffe und Pixel-Geräte mit Gemini Nano). Das Sprachmodell liegt dort vorinstalliert im System, die App ruft es über die ML Kit GenAI Prompt API (`com.google.mlkit:genai-prompt`) auf.

**Warum das anders ist als bei den anderen Engines:**

| | Lokal (GGUF) | AICore |
|---|---|---|
| Modelldownload | du besorgst eine Datei | schon auf dem Gerät |
| RAM-Verbrauch | du wählst die Quantisierung | vom System verwaltet |
| Bildverständnis | gar nicht, da man eine extra Datei braucht | vorhanden |
| Thinking | je nach Modell | nicht verfügbar |
- Verfügbarkeit | hängt nur von deinem Gerät | hängt vom Systemdienst ab

**Wie Jarvis es anschließt:** Die Engine baut keine Prompt-Strings, sondern echte `GenerateContentRequest`-Objekte:

- System-Nachrichten → `systemInstruction`
- frühere KI-Antworten → `Content(role = MODEL)`
- Nutzernachricht → `Content(role = USER)` mit `TextPart` plus einem `ImagePart` **je** angehängtem Bild

Durch diese strukturierten Multimodal-Parts sieht Gemini Nano angehängte Fotos und PDF-Seiten tatsächlich als Bild, statt nur den Wortlaut zu sehen — das ist der Unterschied zu einem reinen Text-Prompt.

**Streaming:** `generateContentStream` wird direkt in einen Kotlin-`Flow` gemappt, die UI rendert tokenweise.

**Ehrliche Grenzen:** AICore ist nicht auf jedem Gerät verfügbar, das Context-Fenster ist begrenzt, und Thinking wird vom System unterdrückt (`ThinkModeState.setModelSupportsThinking(false)`). Die App blendet den Statuspunkt für diese Engine deshalb bewusst aus, statt einen Zustand anzuzeigen, der nicht beobachtbar ist.

---

## Architektur

```mermaid
flowchart TD
    UI["Compose UI<br/>MainActivity, ModelLibraryActivity, Settings"] --> VM["ViewModels<br/>ChatViewModel, SessionViewModel"]
    VM --> UC["Use Cases<br/>SendMessageUseCase"]
    UC --> MM["ModelManager"]
    MM --> L["LlamaCppChatEngine<br/>(GGUF via JNI)"]
    MM --> A["AiCoreChatEngine<br/>(Gemini Nano)"]
    MM --> O["OllamaChatEngine<br/>(HTTP, LAN)"]
    MM --> S["SimulatedChatEngine"]
    UC --> TR["ToolRegistry"]
    TR --> T1["WebSearchTool"]
    TR --> T2["MathEngine"]
    TR --> T3["UnitConvertTool"]
    TR --> TN["...weitere Tools"]
    VM --> SM["SessionManager<br/>(JSON-Persistenz)"]
    SM --> AS["AttachmentStore<br/>(interner Storage)"]
    AS --> OCR["ML Kit OCR"]
    AS --> PDF["PdfBox / Apache POI"]
    AS --> VOSK["Vosk STT"]
```

Die Schichtentrennung ist strikt:

- **UI** enthält keine Netzwerk- oder Geschäftslogik, sie sammelt nur State aus ViewModels
- **Use Cases** (`domain/usecase/`) tragen die komplexen Abläufe — Nachricht-versenden, Tool-ReAct-Schleifen, Titelgenerierung
- **Engines** kapseln jeweils nur den Transport zum Modell; der Rest der App merkt nicht, ob lokal, remote oder Systemdienst
- **State** läuft über `StateFlow` in den ViewModels
- **DI** über Hilt

---

## Tech-Stack

| Bereich | Bibliothek | Version |
|---|---|---|
| Sprache | Kotlin | 2.4.21 |
| Build | Android Gradle Plugin | 9.5.3 |
| UI | Jetpack Compose BOM | 2026.09.00 |
| UI | Material 3 | 1.4.0 |
| DI | Hilt | via Version-Catalog |
| On-device LLM (System) | ML Kit GenAI Prompt API | 1.0.0 |
| Offline STT | Vosk Android | 0.3.75 |
| OCR | ML Kit Text Recognition | 16.0.1 |
| PDF | PdfBox-Android | 2.0.27.0 |
| Office | Apache POI | 5.2.3 |
| HTML-Parsing | jsoup | via Version-Catalog |
| Native | llama.cpp (vendored), C++17, CMake 3.22.1 | — |

Der native Teil ist für `arm64-v8a` mit `-O3 -march=armv8.2-a+dotprod+fp16` übersetzt, für `x86_64` (Emulator) mit `-O3`. `GGML_NATIVE` ist absichtlich aus, damit das APK auf anderen ARM-Geräten nicht durch Instruktionen stirbt, die ihr Chip nicht hat.

---

## Build & Installation

**Voraussetzungen**
- Android Studio mit AGP 9.x
- JDK 11+ (das Projekt baut mit JDK 25)
- Android SDK, `compileSdk`/`targetSdk` 37
- CMake 3.22.1 und NDK für den native llama.cpp-Teil
- Ein Gerät ab Android 8.0 (API 26); der Emulator braucht `x86_64`

**Bauen**
```bash
git clone https://github.com/BrawlMasterX/Jarvis-Android-App.git
cd Jarvis-Android-App
./gradlew assembleDebug
```

`local.properties` wird nicht versioniert — Android Studio legt es beim Öffnen automatisch an. Falls nicht:
```bash
echo "sdk.dir=$ANDROID_HOME" > local.properties
```

**Erster Start in der App**
1. Einstellungen → Modell wählen: eine `.gguf`-Datei aus dem Gerätespeicher, eine Ollama-Adresse oder AICore
2. Bei Ollama die Basis-URL eintragen; der Emulator erreicht den Host über `http://10.0.2.2:11434`
3. Für Sprachnachrichten in den Vosk-Einstellungen ein Sprachmodell laden

---

## Projektstruktur

```
app/src/main/
├── cpp/
│   ├── llama_src/            vendored llama.cpp + ggml (Native-Inferenz)
│   ├── native-lib.cpp        JNI-Brücke
│   └── CMakeLists.txt
├── java/com/example/jarvis/
│   ├── engine/               ChatEngine-Implementierungen pro Modellquelle
│   ├── domain/usecase/       Geschäftslogik und Orchestrierung
│   ├── tools/                Tool-Interface, Registry, Parser, konkrete Tools
│   ├── data/                 Anhang-Speicher, PDF-, Office-Extraktion
│   ├── audio/                Vosk-STT, PCM-Dekodierung
│   ├── ui/                   Compose-Screens und Komponenten
│   ├── di/                   Hilt-Module
│   └── *Activity / *ViewModel / Manager
└── res/
```

---

## Eigene Tools hinzufügen

Ein Tool ist eine einzige Kotlin-Datei im Package `com.example.jarvis.tools`:

```kotlin
package com.example.jarvis.tools

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

class MyNewTool : Tool {
    override val tag: String = "my:newtool"
    override val description: String = "Beschreibung für die KI — sie entscheidet nur aufgrund dieses Textes"
    override val parameters: Map<String, Any> = mapOf(
        ToolArgs.CANONICAL_KEY to mapOf(
            "type" to "string",
            "description" to "Beschreibung des Eingabewerts"
        )
    )

    override suspend fun execute(args: JSONObject, context: ToolContext): String =
        withContext(Dispatchers.IO) {
            val input = (ToolArgs.extractValue(args) ?: "").trim()
            if (input.isBlank()) throw IllegalArgumentException(ToolArgs.invalidArgsFeedback(tag))
            "Ergebnis für: $input"
        }
}
```

Danach die Klasse in `ToolRegistry.discoverAndRegisterTools()` eintragen. Das ist keine Willkür: Auf dem Gerät liegt die App als einzelne DEX-Datei im APK, ein Verzeichnis-Scan findet dort grundsätzlich keine `.class`-Dateien. Die Reflection-Discovery ist nur Best-Effort für Exploded-Classpaths (Unit-Tests, IDE). Ohne den Eintrag im `ToolRegistry` existiert dein Tool zur Laufzeit nicht.

---

## Datenschutz

- Chat-Verläufe, Modelleinstellungen und Anhänge bleiben im app-internen Storage
- Die Inferenz läuft lokal, sofern du nicht selbst eine Ollama-Adresse einträgst
- Netzwerkzugriffe happen nur, wenn du sie auslöst: Websuche-Tool, `open:url`, Ollama-Engine, Vosk-Modell-Download
- Keine Analyse, kein Tracking, keine Werbe-Bibliothek

---

## Contributing

Issues und Pull Requests sind willkommen. Bitte halte dich an die bestehende Schichtentrennung (UI → ViewModel → Use Case → Engine) und ergänze Tests für Parser- oder Tool-Logik — `app/src/test/` enthält bereits Unit-Tests für Markdown-Parsing, Tool-Call-Parsing, Mathe-Engine und Ollama-Payloads.

```bash
./gradlew test                 # Unit-Tests (JVM)
./gradlew connectedDebugAndroidTest   # Instrumentirte Tests, Gerät erforderlich
```

## Lizenz

Siehe [LICENSE.md](LICENSE.md).
