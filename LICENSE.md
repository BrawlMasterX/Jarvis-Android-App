# Lizenz / License

<div align="center">

**Jarviz** — Ein lokaler KI-Assistent für Android

[![License: MIT](https://img.shields.io/badge/License-MIT-3DDC84?style=for-the-badge)](LICENSE.md)
[![Third-Party](https://img.shields.io/badge/Third--Party%20Notices-10 listed-blue?style=for-the-badge)](#drittkomponenten--third-party-components)
[![Apache 2.0](https://img.shields.io/badge/Apache--2.0-multiple--libraries-orange?style=for-the-badge)](#apache-license-20--vollständiger-text)

</div>

---

## MIT-Lizenz (Projekt-Code)

> **Copyright (c) 2026 BrawlMasterX**

[MIT License](https://opensource.org/license/mit) — der Lizenztext des Projekts selbst:

```
MIT License

Copyright (c) 2026 BrawlMasterX

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

> [!IMPORTANT]
> Die MIT-Lizenz oben gilt für den **Eigen-code dieses Projekts**. Die
> verwendeten Fremd-Bibliotheken behalten ihre **jeweiligen, eigenen Lizenzen** —
> Übersicht und Volltexte siehe unten.

---

## Drittkomponenten — Third-Party Components

Jarviz nutzt die folgenden Fremd-Bibliotheken und -Komponenten. Die Lizenzen
der Upstream-Projekte bleiben davon unberührt:

| # | Komponente | Version | Lizenz | Quelle |
|---|------------|---------|--------|--------|
| 1 | [llama.cpp / ggml](https://github.com/ggml-org/llama.cpp) *(vendored)* | — | MIT | `app/src/main/cpp/llama_src/` |
| 2 | [Vosk Android](https://github.com/alphacep/vosk-android) | 0.3.75 | Apache-2.0 | `com.alphacephei:vosk-android` |
| 3 | [PdfBox-Android](https://github.com/TomRoush/PdfBox-Android) | 2.0.27.0 | Apache-2.0 | `com.tom-roush:pdfbox-android` |
| 4 | [Apache POI](https://poi.apache.org/) | 5.2.3 | Apache-2.0 | `org.apache.poi:*` |
| 5 | [jsoup](https://github.com/jsoup/jsoup) | 1.23.2 | MIT | `org.jsoup:jsoup` |
| 6 | [ML Kit GenAI Prompt API](https://developers.google.com/ml-kit) | 1.0.0 | Google-ToS¹ | `com.google.mlkit:genai-prompt` |
| 7 | [ML Kit Text Recognition](https://developers.google.com/ml-kit) | 16.0.1 | Google-ToS¹ | `com.google.mlkit:text-recognition` |
| 8 | [AndroidX / Jetpack](https://developer.android.com/jetpack/androidx) | diverse | Apache-2.0 | u. a. Compose, Lifecycle, Hilt-Navigation |
| 9 | [Dagger / Hilt](https://dagger.dev/hilt/) | 2.60.1 | Apache-2.0 | `com.google.dagger:hilt-android` |
| 10 | [Kotlin-Stdlib](https://github.com/JetBrains/kotlin) | 2.4.21 | Apache-2.0 | `org.jetbrains.kotlin` |

> ¹ ML Kit ist eine kostenlos nutzbare Google-Dienst-Bibliothek mit eigenen
> Nutzungsbedingungen: <https://developers.google.com/ml-kit/terms> — kein
> Apache-/MIT-Code.

> [!NOTE]
> **AICore / Gemini Nano** ist keine Bibliothek, sondern ein systemintegrierter
> Dienst bestimmter Geräte (u. a. Samsung-Flaggschiffe, Pixel). Die Nutzung
> erfolgt über die offiziellen ML-Kit-APIs; es gelten die Nutzungsbedingungen
> des Geräteherstellers bzw. Googles.

---

## Lizenz-Details

### llama.cpp & ggml — MIT

```
Copyright (c) The ggml authors

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

### jsoup — MIT

> jsoup ist MIT-lizenziert (basierend auf `The jsoup project is licensed under the MIT license`).
> Volltext identisch zur MIT-Lizenz oben.

### Vosk, PdfBox-Android, Apache POI, AndroidX/Jetpack, Hilt, Kotlin — Apache-2.0

Alle mit **Apache-2.0** lizenzierten Komponenten (Nummern 2–4 und 8–10 der
Tabelle oben) unterliegen der [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0.txt).

---

## Apache License 2.0 — vollständiger Text

```
                                 Apache License
                           Version 2.0, January 2004
                        http://www.apache.org/licenses/

   Licensed under the Apache License, Version 2.0 (the "License");
   you may not use this file except in compliance with the License.
   You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.
```

### Terms and Conditions for Use, Reproduction, and Distribution

Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with the License. You may obtain a copy of the License at [apache.org/licenses/LICENSE-2.0](https://www.apache.org/licenses/LICENSE-2.0.txt).

**Der vollständige, rechtlich bindende Text** (inkl. Definitionen, Copyright- und Patent-Cliperaren, Disclaimer und Liability) ist abzurufen unter:

> <https://www.apache.org/licenses/LICENSE-2.0.txt>

---

<div align="center">

*Dieses Verzeichnis erfüllt die Anforderungen an NOTICE-Dateien für MIT- und Apache-2.0-lizenzierte Drittcode-Komponenten.*

</div>