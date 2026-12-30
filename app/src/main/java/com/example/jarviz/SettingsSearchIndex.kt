package com.example.jarviz

import android.content.Context
import androidx.compose.ui.graphics.Color
import com.example.jarviz.ui.theme.JarvizTheme

/**
 * Ein einzelner durchsuchbarer Einstellungs-Eintrag über alle Settings-Activities hinweg.
 *
 * [targetClass] gibt die Activity an, die beim Klick gestartet wird.
 * [searchableText] enthält alle Stichwörter, über die gefunden werden soll (Titel, Untertitel,
 * Kategorie und weitere Begriffe wie "Barge-In", "Stufe 1", etc.).
 *
 * Das Icon wird vom Aufrufer (SettingsActivity) gesetzt, da Compose-Material-Icons
 * (Icons.Default.*) in dieser Compose-Version nicht ausserhalb von @Composable
 * Funktionen zuverlässig auflösbar sind.
 */
data class SettingsSearchEntry(
    val title: String,
    val subtitle: String,
    val searchableText: String,
    val targetClass: Class<out androidx.activity.ComponentActivity>,
    val tint: Color,
    val category: String,
    val iconResId: Int = 0
)

/**
 * Zentraler Index aller Einstellungs-Einträge über alle Settings-Activities hinweg.
 * Ermöglicht die globale Suche in der Haupt-Einstellungsansicht.
 *
 * Die [tint]-Farben werden vom Aufrufer (SettingsActivity) im Composable-Kontext geliefert,
 * da MaterialTheme.colorScheme nur innerhalb von @Composable Funktionen verfügbar ist.
 */
object SettingsSearchIndex {

    fun allEntries(
        context: Context,
        onSurfaceVariant: Color,
        errorColor: Color
    ): List<SettingsSearchEntry> {
        return listOf(
            // ============ Allgemein ============
            SettingsSearchEntry(
                title = "Modelle",
                subtitle = "Verwalten Sie Ihre geladenen KI-Modelle",
                searchableText = "Modelle KI laden entladen wechseln lokal Ollama LlamaCpp Simulation Modellbibliothek",
                targetClass = com.example.jarviz.ModelLibraryActivity::class.java,
                tint = onSurfaceVariant,
                category = "Allgemein"
            ),
            SettingsSearchEntry(
                title = "Chat-Titel & Automatisierung",
                subtitle = "Modus für KI-Titelgenerierung verwalten",
                searchableText = "Chat-Titel Automatisierung KI Titelgenerierung Nie Einmalinitial Nach jeder Nachricht Titelmodus",
                targetClass = com.example.jarviz.TitleSettingsActivity::class.java,
                tint = onSurfaceVariant,
                category = "Allgemein"
            ),
            SettingsSearchEntry(
                title = "Audio-Transkription (Vosk)",
                subtitle = "Sprachmodelle für die Offline-Spracherkennung verwalten",
                searchableText = "Vosk Audio Transkription Offline Spracherkennung Sprachmodell Download Modell",
                targetClass = com.example.jarviz.VoskSettingsActivity::class.java,
                tint = onSurfaceVariant,
                category = "Allgemein"
            ),
            SettingsSearchEntry(
                title = "Text-to-Speech (Sprachausgabe)",
                subtitle = "System-TTS, Sprachen und Offline-Backup verwalten",
                searchableText = "Text-to-Speech TTS Sprachausgabe Stimme Geschwindigkeit Offline Backup Sprachdaten",
                targetClass = com.example.jarviz.TtsSettingsActivity::class.java,
                tint = onSurfaceVariant,
                category = "Allgemein"
            ),
            SettingsSearchEntry(
                title = "Live (Redemodus)",
                subtitle = "Spracherkennung für den Live-Sprachdialog: Sprache, Offline-Modus & Test",
                searchableText = "Live Redemodus Spracherkennung Sprache Offline Barge-In Unterbrechen Test Mikrofon",
                targetClass = com.example.jarviz.LiveSettingsActivity::class.java,
                tint = onSurfaceVariant,
                category = "Allgemein"
            ),
            SettingsSearchEntry(
                title = "Tools",
                subtitle = "Sicherheit & Tasker-Tools verwalten",
                searchableText = "Tools Sicherheit Tasker Genehmigung Stufe Tool-Zugriff",
                targetClass = com.example.jarviz.ToolSettingsActivity::class.java,
                tint = onSurfaceVariant,
                category = "Allgemein"
            ),
            SettingsSearchEntry(
                title = "Chat-Speicher & Bereinigung",
                subtitle = "Alte Chats bereinigen, Speicher verwalten",
                searchableText = "Chat-Speicher Bereinigung Alte Chats löschen Speicher Anhang Favoriten Ordner",
                targetClass = com.example.jarviz.ChatCleanupActivity::class.java,
                tint = errorColor,
                category = "Allgemein"
            ),

            // ============ Titel & Automatisierung ============
            SettingsSearchEntry(
                title = "KI-Titel-Generierung",
                subtitle = "Wann soll der Chat-Titel automatisch generiert werden?",
                searchableText = "KI-Titel Generierung Automatisierung Titelmodus Nie Einmalinitial Nach jeder Nachricht",
                targetClass = com.example.jarviz.TitleSettingsActivity::class.java,
                tint = onSurfaceVariant,
                category = "Titel & Automatisierung"
            ),

            // ============ Live (Redemodus) ============
            SettingsSearchEntry(
                title = "Sprache der Live-Erkennung",
                subtitle = "Welche Sprache wird beim Live-Sprachdialog erkannt?",
                searchableText = "Live-Erkennung Sprache Spracherkennung de-DE en-US Offline herunterladen Systemsprache",
                targetClass = com.example.jarviz.LiveSettingsActivity::class.java,
                tint = onSurfaceVariant,
                category = "Live (Redemodus)"
            ),
            SettingsSearchEntry(
                title = "On-Device-Erkennung bevorzugen",
                subtitle = "Lokale Spracherkennung nutzen, wenn verfügbar",
                searchableText = "On-Device Offline Erkennung bevorzugen Lokale Spracherkennung privat schneller",
                targetClass = com.example.jarviz.LiveSettingsActivity::class.java,
                tint = onSurfaceVariant,
                category = "Live (Redemodus)"
            ),
            SettingsSearchEntry(
                title = "Durch Sprechen unterbrechen",
                subtitle = "Barge-In: Jedes gesprochene Wort stoppt die KI-Antwort sofort",
                searchableText = "Barge-In Unterbrechen Sprechen stoppt KI-Antwort Mikrofon pausiert während Jarviz spricht",
                targetClass = com.example.jarviz.LiveSettingsActivity::class.java,
                tint = onSurfaceVariant,
                category = "Live (Redemodus)"
            ),
            SettingsSearchEntry(
                title = "Spracherkennung testen",
                subtitle = "Live-Test der Google Spracherkennung",
                searchableText = "Spracherkennung testen Live-Test Mikrofon Satz verstehen",
                targetClass = com.example.jarviz.LiveSettingsActivity::class.java,
                tint = onSurfaceVariant,
                category = "Live (Redemodus)"
            ),
            SettingsSearchEntry(
                title = "Mehr Sprachen herunterladen",
                subtitle = "Zusätzliche Spracherkennungs-Sprachen über System-Einstellungen installieren",
                searchableText = "Mehr Sprachen herunterladen Spracherkennung Sprachpaket installieren System-Einstellungen",
                targetClass = com.example.jarviz.LiveSettingsActivity::class.java,
                tint = onSurfaceVariant,
                category = "Live (Redemodus)"
            ),

            // ============ Text-to-Speech ============
            SettingsSearchEntry(
                title = "Aktive Stimme",
                subtitle = "Ausgewählte TTS-Stimme für die Sprachausgabe",
                searchableText = "Aktive Stimme TTS Stimme Sprachausgabe System-Standard",
                targetClass = com.example.jarviz.TtsSettingsActivity::class.java,
                tint = onSurfaceVariant,
                category = "Text-to-Speech"
            ),
            SettingsSearchEntry(
                title = "Sprechgeschwindigkeit",
                subtitle = "Geschwindigkeit der TTS-Sprachausgabe (0.5x - 2.5x)",
                searchableText = "Sprechgeschwindigkeit TTS Speed 0.5x 2.5x Langsam Normal Schnell",
                targetClass = com.example.jarviz.TtsSettingsActivity::class.java,
                tint = onSurfaceVariant,
                category = "Text-to-Speech"
            ),
            SettingsSearchEntry(
                title = "TTS-Sprachdaten herunterladen",
                subtitle = "Offline-Sprachdaten für Text-to-Speech installieren",
                searchableText = "TTS Sprachdaten herunterladen Offline Backup Installation TextToSpeech",
                targetClass = com.example.jarviz.TtsSettingsActivity::class.java,
                tint = onSurfaceVariant,
                category = "Text-to-Speech"
            ),

            // ============ Sicherheit ============
            SettingsSearchEntry(
                title = "Sicherheit - Ungefährlich (Stufe 0)",
                subtitle = "Tools ohne Rückfrage erlaubt (Zeit, Mathe, Umrechnungen)",
                searchableText = "Sicherheit Ungefährlich Stufe 0 Harmless Tools ohne Rückfrage erlauben",
                targetClass = com.example.jarviz.SecuritySettingsActivity::class.java,
                tint = onSurfaceVariant,
                category = "Sicherheit"
            ),
            SettingsSearchEntry(
                title = "Sicherheit - Gefährlich (Stufe 1)",
                subtitle = "Genehmigungsmodus für gefährliche Tools",
                searchableText = "Sicherheit Gefährlich Stufe 1 Dangerous Genehmigung Immer erlauben Beim Nachfragen",
                targetClass = com.example.jarviz.SecuritySettingsActivity::class.java,
                tint = onSurfaceVariant,
                category = "Sicherheit"
            ),
            SettingsSearchEntry(
                title = "Sicherheit - Kritisch (Stufe 2)",
                subtitle = "Genehmigungsmodus für kritische Tools",
                searchableText = "Sicherheit Kritisch Stufe 2 Critical Genehmigung Immer erlauben Beim Nachfragen",
                targetClass = com.example.jarviz.SecuritySettingsActivity::class.java,
                tint = onSurfaceVariant,
                category = "Sicherheit"
            ),

            // ============ Tasker ============
            SettingsSearchEntry(
                title = "Tasker",
                subtitle = "Eigene Intent-Tools anlegen, bearbeiten und verwalten",
                searchableText = "Tasker Intent Tool Trigger benutzerdefiniert Broadcast Action",
                targetClass = com.example.jarviz.TaskerSettingsActivity::class.java,
                tint = onSurfaceVariant,
                category = "Tasker"
            ),

            // ============ Chat-Speicher & Bereinigung ============
            SettingsSearchEntry(
                title = "Alte Chats löschen (> 30 Tage)",
                subtitle = "Entfernt Chats älter als 30 Tage (schützt Favoriten & Ordner)",
                searchableText = "Alte Chats löschen 30 Tage Bereinigung Speicher Favoriten Ordner geschützt",
                targetClass = com.example.jarviz.ChatCleanupActivity::class.java,
                tint = errorColor,
                category = "Chat-Speicher & Bereinigung"
            ),
            SettingsSearchEntry(
                title = "Alte Chats löschen (> 90 Tage)",
                subtitle = "Entfernt Chats älter als 90 Tage (schützt Favoriten & Ordner)",
                searchableText = "Alte Chats löschen 90 Tage Bereinigung Speicher Favoriten Ordner geschützt",
                targetClass = com.example.jarviz.ChatCleanupActivity::class.java,
                tint = errorColor,
                category = "Chat-Speicher & Bereinigung"
            ),
            SettingsSearchEntry(
                title = "Alle ungesicherten Chats löschen",
                subtitle = "Löscht alle normalen Chats ohne Favoriten/Ordner",
                searchableText = "Alle Chats löschen ungesichert Bereinigung Speicher Favoriten Ordner behalten",
                targetClass = com.example.jarviz.ChatCleanupActivity::class.java,
                tint = errorColor,
                category = "Chat-Speicher & Bereinigung"
            )
        )
    }
}
