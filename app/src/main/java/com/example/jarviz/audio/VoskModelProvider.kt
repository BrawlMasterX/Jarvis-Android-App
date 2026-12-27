package com.example.jarviz.audio

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.vosk.Model
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

/**
 * Verfügbare Vosk-Sprachmodelle. Der Nutzer lädt sie in den Einstellungen
 * (Download/Deinstallation) herunter — nichts wird automatisch installiert.
 */
enum class VoskLanguage(
    val label: String,
    val zipName: String,
    val url: String,
    val dirName: String,
) {
    GERMAN(
        "Deutsch",
        "vosk-model-small-de-0.15.zip",
        "https://alphacephei.com/vosk/models/vosk-model-small-de-0.15.zip",
        "model-de",
    ),
    ENGLISH(
        "Englisch",
        "vosk-model-small-en-us-0.15.zip",
        "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip",
        "model-en",
    );
}

/**
 * Verwaltet die Vosk-Sprachmodelle (Download, Deinstallation, Laden).
 *
 * Vosk ist eine rein offline laufende Spracherkennungs-Engine — im Gegensatz zur
 * ML Kit GenAI Speech-Recognition-API braucht sie KEIN AICore/Gemini Nano und läuft
 * daher auf JEDEM Android-Gerät (auch LineageOS ohne Google-Dienste).
 *
 * Modelle liegen unter [Context.filesDir]/vosk/<dirName> und werden ausschließlich
 * vom Nutzer über die Einstellungen verwaltet.
 */
object VoskModelProvider {
    private const val TAG = "VoskModelProvider"

    /** Ladedialog-Live-Zustand pro Sprache; fehlender Eintrag / 101 = nicht am Laden. */
    private val _downloadProgress = MutableStateFlow<Map<VoskLanguage, Int>>(emptyMap())
    val downloadProgress: StateFlow<Map<VoskLanguage, Int>> = _downloadProgress.asStateFlow()

    /** Installations-Zustand pro Sprache (live für die Einstellungen-UI). */
    private val _installed = MutableStateFlow<Map<VoskLanguage, Boolean>>(emptyMap())
    val installed: StateFlow<Map<VoskLanguage, Boolean>> = _installed.asStateFlow()

    @Volatile
    private var cachedModel: Model? = null

    @Volatile
    private var cachedModelLanguage: VoskLanguage? = null

    // ---------- Zustand / Abfragen ----------

    fun isModelInstalled(context: Context, language: VoskLanguage): Boolean =
        isModelReady(modelDir(context, language))

    /** Größe des installierten Modells in Bytes (0 falls nicht installiert). */
    fun installedSizeBytes(context: Context, language: VoskLanguage): Long {
        val dir = modelDir(context, language)
        if (!isModelReady(dir)) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    /** Current-Installationen neu einlesen (z. B. nach Download/Deinstallation). */
    fun refreshInstalled(context: Context) {
        _installed.value = VoskLanguage.entries.associateWith { isModelInstalled(context, it) }
    }

    // ---------- Verwaltung ----------

    /**
     * Lädt das Modell der Sprache herunter und entpackt es.
     * Fortschritt läuft über [downloadProgress]. Wirft [IOException] mit deutschem Grund.
     */
    suspend fun downloadModel(context: Context, language: VoskLanguage) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        _downloadProgress.value = _downloadProgress.value + (language to 0)
        try {
            downloadAndExtract(appContext, language)
        } finally {
            _downloadProgress.value = _downloadProgress.value - language
            refreshInstalled(appContext)
        }
    }

    /** Entfernt das Modell der Sprache vollständig und verwirft den Cache. */
    suspend fun deleteModel(context: Context, language: VoskLanguage) = withContext(Dispatchers.IO) {
        // Gleicher Monitor wie in getModel(): Close + Cache-Invalidierung müssen
        // atomar gegen paralleles Laden erfolgen (sonst Use-after-Free auf dem
        // nativen Model, wenn parallel zur Deinstallation transkribiert wird).
        synchronized(this@VoskModelProvider) {
            if (cachedModelLanguage == language) {
                runCatching { cachedModel?.close() }
                cachedModel = null
                cachedModelLanguage = null
            }
        }
        modelDir(context, language).deleteRecursively()
        File(context.filesDir, "vosk/${language.zipName}").delete()
        refreshInstalled(context.applicationContext)
        Log.d(TAG, "Modell ${language.label} deinstalliert")
    }

    // ---------- Laden ----------

    /**
     * Liefert das Vosk-Modell für [language]; wirft [IOException] mit deutschem Grund,
     * wenn das Modell nicht installiert ist (Nutzer muss es in den Einstellungen laden).
     */
    fun getModel(context: Context, language: VoskLanguage): Model {
        // Kein Fast-Path außerhalb der Synchronisation: cachedModel und
        // cachedModelLanguage sind zwei getrennte @Volatile-Felder; parallel könnte
        // deleteModel() das native Model closen → Use-after-Free. Check + Return
        // laufen deshalb vollständig unter demselben Monitor wie deleteModel().
        synchronized(this) {
            if (cachedModel != null && cachedModelLanguage == language) return cachedModel!!
            val dir = modelDir(context, language)
            if (!isModelReady(dir)) {
                throw IOException("Kein Vosk-Sprachmodell \"$language\" installiert. Bitte in den Einstellungen unter \"Audio-Transkription\" herunterladen.")
            }
            return try {
                Model(dir.absolutePath).also {
                    cachedModel = it
                    cachedModelLanguage = language
                }
            } catch (e: UnsatisfiedLinkError) {
                // Native-Library/Modell beschädigt → einmal neu entpacken ist ohne Netz nicht möglich;
                // Nutzer Hinweis: Modell in Einstellungen neu laden.
                Log.w(TAG, "Vosk-Native-Fehler für $language", e)
                throw IOException("Das Vosk-Sprachmodell \"$language\" ist beschädigt. Bitte in den Einstellungen deinstallieren und neu herunterladen.")
            }
        }
    }

    // ---------- intern ----------

    private fun modelDir(context: Context, language: VoskLanguage): File =
        File(context.filesDir, "vosk/${language.dirName}")

    private fun isModelReady(dir: File): Boolean =
        File(dir, "am/final.mdl").exists() || File(dir, "conf/model.xml").exists()

    private suspend fun downloadAndExtract(context: Context, language: VoskLanguage) {
        val targetDir = modelDir(context, language)
        targetDir.deleteRecursively()
        targetDir.mkdirs()

        val zipFile = File(context.filesDir, "vosk/${language.zipName}")
        zipFile.parentFile?.mkdirs()

        try {
            downloadWithProgress(language, zipFile)
        } catch (e: Exception) {
            targetDir.deleteRecursively()
            throw IOException("Sprachmodell \"${language.label}\" konnte nicht heruntergeladen werden (${e.message ?: e.javaClass.simpleName}). Bitte Internetverbindung prüfen.", e)
        }

        try {
            extractZip(zipFile, targetDir)
        } catch (e: Exception) {
            targetDir.deleteRecursively()
            throw IOException("Sprachmodell \"${language.label}\" konnte nicht entpackt werden (${e.message ?: e.javaClass.simpleName}).", e)
        } finally {
            zipFile.delete()
        }

        if (!isModelReady(targetDir)) {
            targetDir.deleteRecursively()
            throw IOException("Sprachmodell \"${language.label}\" ist nach dem Entpacken unvollständig.")
        }
        Log.d(TAG, "Vosk-Modell ${language.label} bereit in ${targetDir.absolutePath}")
    }

    private fun downloadWithProgress(language: VoskLanguage, outFile: File) {
        val conn = (URL(language.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000
            readTimeout = 120_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "JarvizApp")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code beim Modell-Download")
            val total = conn.contentLengthLong.coerceAtLeast(0L)
            conn.inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    val buffer = ByteArray(1 shl 16)
                    var downloaded = 0L
                    var lastPercent = -1
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0) {
                            val percent = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                            if (percent != lastPercent && percent % 2 == 0) {
                                lastPercent = percent
                                _downloadProgress.value = _downloadProgress.value + (language to percent)
                            }
                        }
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Entpackt das Vosk-ZIP nach [targetDir]. Das ZIP enthält ein einzelnes
     * Wurzelverzeichnis, dessen Präfix abgeschnitten wird, damit der Inhalt
     * direkt in targetDir liegt (Vosk erwartet: am/, conf/, …).
     */
    private fun extractZip(zipFile: File, targetDir: File) {
        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            val buffer = ByteArray(1 shl 16)
            while (entry != null) {
                val name = entry.name
                val relative = name.substringAfter('/', "")
                if (relative.isNotBlank()) {
                    val out = File(targetDir, relative)
                    // Zip-Slip-Schutz: sicherstellen, dass das Ziel des Entries
                    // tatsächlich innerhalb von targetDir liegt, sonst Entry werfen.
                    if (!out.canonicalPath.startsWith(targetDir.canonicalPath + File.separator)) {
                        Log.w(TAG, "Zip-Slip Entry verworfen: $name")
                        zis.closeEntry()
                        entry = zis.nextEntry
                        continue
                    }
                    if (entry.isDirectory) {
                        out.mkdirs()
                    } else {
                        out.parentFile?.mkdirs()
                        FileOutputStream(out).use { fos ->
                            var read: Int
                            while (zis.read(buffer).also { read = it } > 0) {
                                fos.write(buffer, 0, read)
                            }
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }
}