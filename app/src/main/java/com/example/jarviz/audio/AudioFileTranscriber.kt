package com.example.jarviz.audio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import com.example.jarviz.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.vosk.Recognizer
import java.io.File
import java.io.IOException

/**
 * Transkribiert hochgeladene Audio-Dateien (m4a, mp3, wav, ogg, flac, …)
 * vollständig OFFLINE mit Vosk — ohne AICore/Gemini Nano/Google-Dienste.
 *
 * Pipeline: Datei → MediaCodec-PCM-Dekodierung (16 kHz Mono s16, siehe
 * [PcmAudioDecoder]) → Vosk-Erkennung mit dem in den Einstellungen gewählten
 * Sprachmodell ([VoskLanguage]; Modelle werden dort vom Nutzer verwaltet).
 *
 * Ist das Sprachmodell nicht installiert, wird ein Toast angezeigt und der
 * Grund sichtbar in den Prompt-Kontext geschrieben (kein stilles Scheitern).
 */
object AudioFileTranscriber {
    private const val TAG = "AudioFileTranscriber"

    /** Sichert, dass Model/Recognizer nie parallel angefasst werden (native Ressourcen). */
    private val voskMutex = Mutex()

    /** Toast-Drossel: bei fehlendem Modell nicht jede Datei einzeln melden. */
    @Volatile
    private var lastMissingModelToastMs = 0L

    data class AudioInfo(
        val fileName: String,
        val durationSeconds: Long,
        val durationFormatted: String,
        val title: String?,
        val artist: String?,
        val transcript: String?,
        val summary: String,
    )

    /**
     * Blockierende Synchro-Brücke für nicht-suspendende Aufrufer (z. B.
     * AttachmentStore.readTextFromFile). ACHTUNG: runBlocking blockiert den
     * Aufrufer-Thread — wer diese Methode vom Main-Thread aufruft, riskiert eine
     * ANR-Gefahr (Datei-IO + Vosk-Transkription). Suspendende Aufrufer sollten
     * unbedingt [getAudioInfo] oder [transcribeAndGetSummary] verwenden.
     */
    fun getAudioInfoSync(context: Context, file: File): AudioInfo = runBlocking {
        getAudioInfo(context, file)
    }

    suspend fun transcribeAndGetSummary(context: Context, file: File): String = withContext(Dispatchers.IO) {
        getAudioInfo(context, file).summary
    }

    suspend fun getAudioInfo(context: Context, file: File): AudioInfo = withContext(Dispatchers.IO) {
        var durationMs = 0L
        var title: String? = null
        var artist: String? = null

        var retriever: MediaMetadataRetriever? = null
        try {
            retriever = MediaMetadataRetriever().apply {
                setDataSource(file.absolutePath)
                durationMs = extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                title = extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                artist = extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to extract metadata for ${file.name}", e)
        } finally {
            // Release garantiert auch bei Exception (kein nativer Retriever-Leak).
            try {
                retriever?.release()
            } catch (_: Exception) {}
        }

        val sec = durationMs / 1000
        val durationFormatted = when {
            sec < 60 -> "$sec Sekunden"
            (sec % 60 == 0L) -> "${sec / 60} Minuten"
            else -> "${sec / 60} Min ${sec % 60} Sek"
        }

        val display = file.name.substringAfterLast('_', file.name)
        val titleStr = if (!title.isNullOrBlank()) " ($title)" else ""
        val artistStr = if (!artist.isNullOrBlank()) " von $artist" else ""

        val result = transcribe(context, file)
        val transcript = result.transcript
        val failureReason = result.error

        val transcriptStr = when {
            !transcript.isNullOrBlank() -> "\nTranskribierter Sprachinhalt:\n\"$transcript\""
            failureReason != null -> "\n(Transkription nicht möglich: $failureReason)"
            else -> "\n(Keine gesprochene Sprache in der Datei erkannt)"
        }

        val summary = "[🎤 Audio-Anhang$titleStr$artistStr: \"$display\", Dauer: $durationFormatted]$transcriptStr"

        AudioInfo(
            fileName = file.name,
            durationSeconds = sec,
            durationFormatted = durationFormatted,
            title = title,
            artist = artist,
            transcript = transcript,
            summary = summary,
        )
    }

    private data class TranscribeResult(val transcript: String?, val error: String?)

    /**
     * Kern der Transkription mit der in den Einstellungen gewählten Sprache.
     * Fehler werden als deutscher Grund an den Aufrufer gereicht (statt still zu scheitern).
     */
    private suspend fun transcribe(context: Context, file: File): TranscribeResult = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val language = AppSettings.getVoskLanguage(appContext)

        // 1) Datei zu 16 kHz Mono-PCM dekodieren
        val pcm = try {
            PcmAudioDecoder.decodeToPcm16kMono(file)
        } catch (e: IOException) {
            Log.w(TAG, "PCM-Dekodierung von ${file.name} fehlgeschlagen", e)
            return@withContext TranscribeResult(null, e.message ?: "Audioformat nicht dekodierbar")
        }

        if (pcm.isEmpty()) {
            return@withContext TranscribeResult(null, "Die Audiospur ist leer (0 Sekunden Ton)")
        }

        // 2) Vosk-Modell laden (muss vom Nutzer in den Einstellungen installiert sein)
        val model = try {
            VoskModelProvider.getModel(appContext, language)
        } catch (e: Exception) {
            Log.w(TAG, "Vosk-Modell \"$language\" nicht verfügbar", e)
            notifyMissingModel(appContext)
            return@withContext TranscribeResult(null, e.message ?: "Sprachmodell \"$language\" nicht installiert")
        }

        // 3) Erkennung — serialisiert, da Vosk-native Objekte nicht threadsicher sind
        val text = voskMutex.withLock {
            val recognizer = Recognizer(model, 16000.0f)
            try {
                // Chunking, damit einzelne native Aufrufe nicht zu groß werden
                val chunkBytes = 16000 * 2 // ~0,5 s bei 16 kHz Mono s16
                val chunk = ByteArray(chunkBytes)
                var offset = 0
                while (offset < pcm.size) {
                    val len = minOf(chunkBytes, pcm.size - offset)
                    System.arraycopy(pcm, offset, chunk, 0, len)
                    recognizer.acceptWaveForm(chunk, len)
                    offset += len
                }
                recognizer.getFinalResult()
            } finally {
                recognizer.close()
            }
        }

        val transcript = extractTextFromVoskJson(text).ifBlank { null }
        Log.d(TAG, "Transkription von ${file.name}: ${transcript?.take(120) ?: "(leer)"}")
        TranscribeResult(transcript, null)
    }

    /** Zeigt (gedrosselt) einen Toast, wenn kein Sprachmodell installiert ist. */
    private fun notifyMissingModel(context: Context) {
        val now = System.currentTimeMillis()
        if (now - lastMissingModelToastMs < 30_000) return
        lastMissingModelToastMs = now
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(
                context,
                "Kein Vosk-Sprachmodell installiert — Audio kann nicht transkribiert werden. " +
                    "Bitte in den Einstellungen unter \"Audio-Transkription\" herunterladen.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    /** Liest das "text"-Feld aus dem Vosk-Ergebnis-JSON {"text": "…"}. */
    private fun extractTextFromVoskJson(json: String?): String {
        if (json.isNullOrBlank()) return ""
        return try {
            org.json.JSONObject(json).optString("text", "").trim()
        } catch (_: Exception) {
            json.trim()
        }
    }
}