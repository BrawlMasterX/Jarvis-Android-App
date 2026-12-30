package com.example.jarviz.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.os.Handler
import android.os.Looper
import android.util.Log
import kotlin.math.sqrt

/**
 * Dedizierter Low-Latency Voice-Activity-Detector (VAD) für zuverlässiges Barge-In
 * während laufender TTS-Sprachausgabe (ChatGPT-Voice- / Gemini-Live-Architektur).
 *
 * Sicherheits- & Qualitätsmerkmale:
 * - Eigener 16-kHz-PCM-[AudioRecord]-Stream (`VOICE_COMMUNICATION`, 20-ms-Frames).
 * - Hardware-[AcousticEchoCanceler] (AEC) + [NoiseSuppressor] (NS) EIN.
 * - Hardware-[AutomaticGainControl] (AGC) explizit AUS, damit der Mikrofon-Pegel in
 *   Pausen nicht hochgeregelt wird und beim ersten TTS-Wort übersteuert.
 * - Schlanker Sprachband-Filter (~250–3400 Hz) vor RMS/ZCR: blendet Bass-Rumpeln,
 *   Tischklopfen und hochfrequente Zisch-/Echo-Spitzen zuverlässig aus.
 * - Thread-sichere Session-ID (`runId`) + `interrupt()` beim Stoppen, damit alte
 *   Worker-Threads niemals einen neuen Durchlauf überschreiben oder die UI blockieren.
 */
class BargeInDetector(
    private val onSpeechDetected: () -> Unit
) {
    companion object {
        private const val TAG = "BargeInDetector"

        private const val SAMPLE_RATE_HZ = 16_000
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT

        /** 20 ms Frames bei 16 kHz = 320 Samples. */
        private const val FRAME_SIZE_SAMPLES = 320

        /**
         * Kurze Verzögerung beim Start, damit `SpeechRecognizer.cancel()` das Mikrofon
         * vollständig freigibt bevor `AudioRecord` es übernimmt.
         */
        private const val START_DELAY_MS = 180L

        /** Erste ~240 ms (12 Frames) kalibrieren das Raum-Grundrauschen (Denkphase). */
        private const val INITIAL_CALIBRATION_FRAMES = 12

        /**
         * Sobald TTS tatsächlich anfängt zu sprechen:
         * - 6 Frames (120 ms) Anlauf-Transienten des Lautsprechers ignorieren.
         * - Danach 12 aktive Frames (mit echtem Signal >= TTS_ACTIVE_SIGNAL_RMS) messen,
         *   damit wir nie versehentlich auf eine Stille-Pause vor dem ersten Laut kalibrieren.
         */
        private const val TTS_ATTACK_IGNORE_FRAMES = 6
        private const val TTS_CALIBRATION_ACTIVE_FRAMES = 12
        private const val TTS_ACTIVE_SIGNAL_RMS = 0.008

        /**
         * Mindest-RMS-Pegel (0.0..1.0) auf dem 250–3400-Hz-Sprachband:
         * Mit TTS-Audio-Ducking (0.50f = -6 dB) sinkt das Restecho von vorher ~0.08–0.10
         * typischerweise auf ~0.02–0.045, während normale Sprache deutlich darüber liegt.
         */
        private const val MIN_RMS_THINKING_WITH_AEC = 0.038
        private const val MIN_RMS_THINKING_NO_AEC = 0.055
        private const val MIN_RMS_SPEAKING_WITH_AEC = 0.055
        private const val MIN_RMS_SPEAKING_NO_AEC = 0.08

        /**
         * Obergrenze für den gelernten Echo-Boden, damit eine einzelne laute Silbe
         * die Schwelle niemals dauerhaft über normale Sprechlautstärke anhebt.
         */
        private const val MAX_CALIBRATED_FLOOR_RMS = 0.035

        /** Faktor über dem adaptiven Grundrauschen / Restecho. */
        private const val NOISE_FLOOR_MULTIPLIER_THINKING = 2.5
        private const val NOISE_FLOOR_MULTIPLIER_SPEAKING_WITH_AEC = 2.6
        private const val NOISE_FLOOR_MULTIPLIER_SPEAKING_NO_AEC = 3.0

        /**
         * Plausibler Zero-Crossing-Rate-Bereich auf dem gefilterten Sprachband.
         * Normale deutsche Wörter ("stopp", "warte", "hey") liegen stabil darin.
         */
        private const val MIN_SPEECH_ZCR = 0.02
        private const val MAX_SPEECH_ZCR = 0.28

        /**
         * Aufeinanderfolgende Sprach-Frames bis zum Trigger:
         * - Denkphase: 7 Frames (140 ms).
         * - Sprachausgabe: 9 Frames (180 ms) — flink, aber robust gegen Einzel-Silben.
         */
        private const val TRIGGER_FRAMES_THINKING = 7
        private const val TRIGGER_FRAMES_SPEAKING = 9

        /** Abkling-Schritt bei einzelnen schwachen Frames (z. B. kurze Konsonanten-Lücke). */
        private const val FRAME_MISS_PENALTY = 1

        /** EMA-Glättungsfaktor für den adaptiven Rausch-/Restecho-Boden. */
        private const val FLOOR_EMA_ALPHA = 0.08

        /**
         * Koeffizienten für den einfachen 1-Pol-Sprachband-Filter bei 16 kHz:
         * - Hochpass ~250 Hz (alpha = 0.90): entfernt DC-Offset, Bass-Echo, Tischklopfen.
         * - Tiefpass ~3400 Hz (beta = 0.57): entfernt hochfrequentes Zischen & Klicks.
         */
        private const val HP_ALPHA = 0.90
        private const val LP_BETA = 0.57

        /** Debug-Telemetrie höchstens 1× pro Sekunde (50 Frames × 20 ms). */
        private const val TELEMETRY_INTERVAL_FRAMES = 50
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var running = false

    /** Eindeutige Lauf-ID verhindert Race-Conditions zwischen altem und neuem Worker-Thread. */
    @Volatile
    private var runId = 0L

    /** True, sobald in dieser Runde TTS tatsächlich zu sprechen begonnen hat. */
    @Volatile
    private var ttsSpeaking = false

    /** Signalisiert der VAD-Schleife, das echte Restecho der TTS-Ausgabe zu kalibrieren. */
    @Volatile
    private var needsTtsRecalibration = false

    private var workerThread: Thread? = null

    @Volatile
    private var activeRecord: AudioRecord? = null

    /**
     * Gibt an, ob auf dem aktuellen Gerät Hardware-Echo-Cancellation verfügbar ist.
     */
    val isHardwareAecAvailable: Boolean
        get() = runCatching { AcousticEchoCanceler.isAvailable() }.getOrDefault(false)

    val isRunning: Boolean
        get() = running

    /**
     * Startet die Barge-In-Überwachung auf einem dedizierten Hintergrund-Thread.
     * Mehrfachaufrufe im laufenden Betrieb sind sicher (No-Op).
     */
    @Synchronized
    fun start() {
        if (running) return
        val currentRunId = ++runId
        running = true
        ttsSpeaking = false
        needsTtsRecalibration = false

        val thread = Thread({ runDetectionLoop(currentRunId) }, "JarvizBargeInVad-$currentRunId").apply {
            isDaemon = true
            priority = Thread.MAX_PRIORITY - 1
        }
        workerThread = thread
        thread.start()
    }

    /**
     * Sollte aufgerufen werden, sobald TTS für diese Runde wirklich startet.
     * Kalibriert den Echo-Boden auf das tatsächliche Restecho statt auf Raumstille.
     */
    fun notifyTtsStarted() {
        if (!running) return
        ttsSpeaking = true
        needsTtsRecalibration = true
    }

    /**
     * Stoppt die Überwachung sofort und gibt das Mikrofon synchron frei, sodass
     * `SpeechRecognizer` unmittelbar danach wieder übernehmen kann.
     */
    @Synchronized
    fun stop() {
        runId++
        running = false
        val thread = workerThread
        workerThread = null
        val record = activeRecord
        if (record != null) {
            runCatching { record.stop() }
        }
        thread?.interrupt()
        if (thread != null && thread != Thread.currentThread()) {
            runCatching { thread.join(150L) }
        }
    }

    private fun isCurrentRun(myRunId: Long): Boolean = running && runId == myRunId

    @SuppressLint("MissingPermission")
    private fun runDetectionLoop(myRunId: Long) {
        try {
            Thread.sleep(START_DELAY_MS)
        } catch (_: InterruptedException) {
            return
        }
        if (!isCurrentRun(myRunId)) return

        val minBufBytes = AudioRecord.getMinBufferSize(SAMPLE_RATE_HZ, CHANNEL_CONFIG, AUDIO_FORMAT)
        if (minBufBytes <= 0) {
            Log.w(TAG, "Ungültige AudioRecord-Puffergröße: $minBufBytes")
            if (runId == myRunId) running = false
            return
        }
        val bufferSizeBytes = maxOf(minBufBytes, FRAME_SIZE_SAMPLES * 2 * 4)

        val audioRecord = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                SAMPLE_RATE_HZ,
                CHANNEL_CONFIG,
                AUDIO_FORMAT,
                bufferSizeBytes
            )
        } catch (e: Exception) {
            Log.w(TAG, "AudioRecord mit VOICE_COMMUNICATION fehlgeschlagen", e)
            if (runId == myRunId) running = false
            return
        }

        if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
            Log.w(TAG, "AudioRecord konnte nicht initialisiert werden")
            runCatching { audioRecord.release() }
            if (runId == myRunId) running = false
            return
        }

        if (!isCurrentRun(myRunId)) {
            runCatching { audioRecord.release() }
            return
        }

        activeRecord = audioRecord

        var aec: AcousticEchoCanceler? = null
        var ns: NoiseSuppressor? = null
        var agc: AutomaticGainControl? = null
        var aecEnabled = false
        var agcEnabled = false
        try {
            val sessionId = audioRecord.audioSessionId
            if (AcousticEchoCanceler.isAvailable()) {
                aec = AcousticEchoCanceler.create(sessionId)?.apply {
                    enabled = true
                    aecEnabled = enabled
                }
            }
            if (NoiseSuppressor.isAvailable()) {
                ns = NoiseSuppressor.create(sessionId)?.apply {
                    enabled = true
                }
            }
            // AGC explizit deaktivieren, damit leise Pausen nicht hochverstärkt werden
            // und der erste TTS-Laut keine falsche Pegelspitze verursacht.
            if (AutomaticGainControl.isAvailable()) {
                agc = AutomaticGainControl.create(sessionId)?.apply {
                    enabled = false
                    agcEnabled = enabled
                }
            }
            Log.d(
                TAG,
                "VAD gestartet (Hardware-AEC=$aecEnabled, NS=${ns?.enabled == true}, AGC=$agcEnabled)"
            )
        } catch (e: Exception) {
            Log.w(TAG, "AudioFX (AEC/NS/AGC) konnte nicht konfiguriert werden", e)
        }

        val minAbsThinking = if (aecEnabled) MIN_RMS_THINKING_WITH_AEC else MIN_RMS_THINKING_NO_AEC
        val minAbsSpeaking = if (aecEnabled) MIN_RMS_SPEAKING_WITH_AEC else MIN_RMS_SPEAKING_NO_AEC
        val speakingFloorMult = if (aecEnabled) NOISE_FLOOR_MULTIPLIER_SPEAKING_WITH_AEC else NOISE_FLOOR_MULTIPLIER_SPEAKING_NO_AEC

        try {
            audioRecord.startRecording()
        } catch (e: Exception) {
            Log.w(TAG, "audioRecord.startRecording() fehlgeschlagen", e)
            cleanup(myRunId, audioRecord, aec, ns, agc)
            return
        }

        val rawBuffer = ShortArray(FRAME_SIZE_SAMPLES)
        val filteredBuffer = DoubleArray(FRAME_SIZE_SAMPLES)
        var hpPrevX = 0.0
        var hpPrevY = 0.0
        var lpPrevY = 0.0

        var frameIndex = 0
        var ttsIgnoreRemaining = 0
        var ttsCalibrateActiveRemaining = 0
        var noiseFloorRms = minAbsThinking * 0.4
        var speechStreak = 0
        var telemetryCounter = 0
        var triggered = false

        try {
            while (isCurrentRun(myRunId)) {
                val read = audioRecord.read(rawBuffer, 0, FRAME_SIZE_SAMPLES)
                if (read <= 0) {
                    if (read == AudioRecord.ERROR_INVALID_OPERATION || read == AudioRecord.ERROR_BAD_VALUE) {
                        break
                    }
                    continue
                }

                // Sprachband-Filter (~250–3400 Hz) anwenden.
                for (i in 0 until read) {
                    val x = rawBuffer[i] / 32768.0
                    val hp = HP_ALPHA * (hpPrevY + x - hpPrevX)
                    hpPrevX = x
                    hpPrevY = hp
                    val lp = lpPrevY + LP_BETA * (hp - lpPrevY)
                    lpPrevY = lp
                    filteredBuffer[i] = lp
                }

                val rms = computeRms(filteredBuffer, read)
                val zcr = computeZeroCrossingRate(filteredBuffer, read)
                frameIndex++

                if (needsTtsRecalibration) {
                    needsTtsRecalibration = false
                    ttsIgnoreRemaining = TTS_ATTACK_IGNORE_FRAMES
                    ttsCalibrateActiveRemaining = TTS_CALIBRATION_ACTIVE_FRAMES
                    speechStreak = 0
                    Log.d(TAG, "TTS gestartet → warte auf aktives Restecho zur Kalibrierung")
                }

                if (frameIndex <= INITIAL_CALIBRATION_FRAMES) {
                    noiseFloorRms = ((noiseFloorRms * (1.0 - FLOOR_EMA_ALPHA * 2.0)) +
                        (rms * FLOOR_EMA_ALPHA * 2.0)).coerceAtMost(MAX_CALIBRATED_FLOOR_RMS)
                    continue
                }

                if (ttsIgnoreRemaining > 0) {
                    ttsIgnoreRemaining--
                    continue
                }

                if (ttsCalibrateActiveRemaining > 0) {
                    // Nur Frames mit tatsächlichem Restecho-Pegel für die Kalibrierung zählen,
                    // damit eine Pause vor dem ersten TTS-Wort nicht als "Stille" gemessen wird.
                    if (rms >= TTS_ACTIVE_SIGNAL_RMS) {
                        ttsCalibrateActiveRemaining--
                        val updatedFloor = (noiseFloorRms * 0.85) + (rms * 0.15)
                        noiseFloorRms = updatedFloor.coerceAtMost(MAX_CALIBRATED_FLOOR_RMS)
                        if (ttsCalibrateActiveRemaining == 0) {
                            val thrAfterCal = maxOf(minAbsSpeaking, noiseFloorRms * speakingFloorMult)
                            Log.d(
                                TAG,
                                "Restecho kalibriert: floor=${"%.3f".format(noiseFloorRms)} " +
                                    "thr=${"%.3f".format(thrAfterCal)} aec=$aecEnabled"
                            )
                        }
                    }
                    continue
                }

                val speakingNow = ttsSpeaking
                val minAbsRms = if (speakingNow) minAbsSpeaking else minAbsThinking
                val floorMult = if (speakingNow) speakingFloorMult else NOISE_FLOOR_MULTIPLIER_THINKING
                val triggerFrames = if (speakingNow) TRIGGER_FRAMES_SPEAKING else TRIGGER_FRAMES_THINKING

                val threshold = maxOf(minAbsRms, noiseFloorRms * floorMult)
                val isSpeechLike = rms >= threshold && zcr in MIN_SPEECH_ZCR..MAX_SPEECH_ZCR

                telemetryCounter++
                if (speakingNow && telemetryCounter >= TELEMETRY_INTERVAL_FRAMES) {
                    telemetryCounter = 0
                    Log.d(
                        TAG,
                        "Pegel: rms=${"%.3f".format(rms)} floor=${"%.3f".format(noiseFloorRms)} " +
                            "thr=${"%.3f".format(threshold)} zcr=${"%.2f".format(zcr)} streak=$speechStreak"
                    )
                }

                if (isSpeechLike) {
                    speechStreak++
                    if (speechStreak >= triggerFrames) {
                        Log.d(
                            TAG,
                            "Barge-In erkannt! rms=${"%.3f".format(rms)} floor=${"%.3f".format(noiseFloorRms)} " +
                                "thr=${"%.3f".format(threshold)} zcr=${"%.2f".format(zcr)} " +
                                "speaking=$speakingNow aec=$aecEnabled"
                        )
                        triggered = true
                        break
                    }
                } else {
                    speechStreak = maxOf(0, speechStreak - FRAME_MISS_PENALTY)
                    if (rms < threshold) {
                        noiseFloorRms = ((noiseFloorRms * (1.0 - FLOOR_EMA_ALPHA)) +
                            (rms * FLOOR_EMA_ALPHA)).coerceAtMost(MAX_CALIBRATED_FLOOR_RMS)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Fehler in der VAD-Schleife", e)
        } finally {
            cleanup(myRunId, audioRecord, aec, ns, agc)
        }

        if (triggered && runId == myRunId) {
            mainHandler.post { onSpeechDetected() }
        }
    }

    private fun cleanup(
        myRunId: Long,
        audioRecord: AudioRecord,
        aec: AcousticEchoCanceler?,
        ns: NoiseSuppressor?,
        agc: AutomaticGainControl?
    ) {
        if (runId == myRunId) {
            activeRecord = null
            running = false
        }
        runCatching { agc?.release() }
        runCatching { aec?.release() }
        runCatching { ns?.release() }
        runCatching { audioRecord.stop() }
        runCatching { audioRecord.release() }
    }

    private fun computeRms(samples: DoubleArray, count: Int): Double {
        var sumSq = 0.0
        for (i in 0 until count) {
            val s = samples[i]
            sumSq += s * s
        }
        return sqrt(sumSq / count)
    }

    private fun computeZeroCrossingRate(samples: DoubleArray, count: Int): Double {
        if (count <= 1) return 0.0
        var crossings = 0
        var prev = samples[0]
        for (i in 1 until count) {
            val curr = samples[i]
            if ((prev >= 0.0 && curr < 0.0) || (prev < 0.0 && curr >= 0.0)) {
                crossings++
            }
            prev = curr
        }
        return crossings.toDouble() / (count - 1)
    }
}
