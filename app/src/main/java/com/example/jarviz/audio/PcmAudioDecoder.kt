package com.example.jarviz.audio

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Dekodiert beliebige, von MediaCodec unterstützte Audio-Dateien
 * (mp3, m4a/aac, wav, ogg/opus, flac, 3gp …) zu 16 kHz Mono 16-Bit-PCM
 * (little-endian) — dem Format, das Vosk erwartet.
 *
 * Bewusst unabhängig von ML Kit / AICore: läuft auf JEDEM Android-Gerät
 * (auch LineageOS ohne Google-Dienste) rein über die hardware-/software-seitigen
 * MediaCodec-Deserializer des Systems.
 */
object PcmAudioDecoder {
    private const val TAG = "PcmAudioDecoder"
    private const val TARGET_SAMPLE_RATE = 16000

    /**
     * Dekodiert [file] zu 16 kHz Mono s16-LE-PCM.
     * @throws IOException wenn keine Audiospur gefunden werden konnte oder der Decoder leer bleibt.
     */
    fun decodeToPcm16kMono(file: File): ByteArray {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.absolutePath)

            var trackIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME)
                if (mime != null && mime.startsWith("audio/")) {
                    trackIndex = i
                    trackFormat = f
                    break
                }
            }
            if (trackIndex < 0 || trackFormat == null) {
                throw IOException("Keine Audiospur in '${file.name}' gefunden")
            }
            extractor.selectTrack(trackIndex)

            val mime = trackFormat.getString(MediaFormat.KEY_MIME)!!
            val (rawPcm, decodedFormat) = decodeTrack(extractor, mime, trackFormat)
            if (rawPcm.isEmpty()) {
                throw IOException("Audiospur von '${file.name}' ergab leeren PCM-Stream")
            }

            val pcm = convertToTargetFormat(rawPcm, decodedFormat)
            Log.d(TAG, "Dekodiert ${file.name}: ${rawPcm.size} Bytes -> ${pcm.size} Bytes (16kHz mono s16)")
            return pcm
        } finally {
            extractor.release()
        }
    }

    /** Füttert den MediaCodec-Decoder und sammelt den rohen PCM-Output. */
    private fun decodeTrack(
        extractor: MediaExtractor,
        mime: String,
        inputFormat: MediaFormat
    ): Pair<ByteArray, MediaFormat> {
        val codec = MediaCodec.createDecoderByType(mime)
        try {
            codec.configure(inputFormat, null, null, 0)
            codec.start()

            val out = ByteArrayOutputStream(1 shl 20)
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var eos = false
            var currentFormat = inputFormat
            var emptyDrains = 0

            while (!eos) {
                // Eingabe nachreichen
                if (!inputDone) {
                    val idx = codec.dequeueInputBuffer(10_000)
                    if (idx >= 0) {
                        val buf = codec.getInputBuffer(idx)
                        if (buf != null) {
                            buf.clear()
                            val size = extractor.readSampleData(buf, 0)
                            if (size < 0) {
                                codec.queueInputBuffer(
                                    idx, 0, 0, 0,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(idx, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                // Ausgabe einsammeln
                val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                when {
                    outIdx >= 0 -> {
                        emptyDrains = 0
                        if (info.size > 0) {
                            val buf = codec.getOutputBuffer(outIdx)
                            if (buf != null) {
                                buf.position(info.offset)
                                buf.limit(info.offset + info.size)
                                val chunk = ByteArray(info.size)
                                buf.get(chunk)
                                out.write(chunk)
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            eos = true
                        }
                    }
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        currentFormat = codec.getOutputFormat()
                    }
                    else -> {
                        // INFO_TRY_AGAIN_LATER
                        if (inputDone) {
                            emptyDrains++
                            if (emptyDrains > 20) eos = true
                        }
                    }
                }
            }
            return out.toByteArray() to currentFormat
        } catch (e: Exception) {
            throw IOException("Audio-Decodierung fehlgeschlagen (${e.message ?: e.javaClass.simpleName})", e)
        } finally {
            try { codec.stop() } catch (_: Exception) {}
            try { codec.release() } catch (_: Exception) {}
        }
    }

    /**
     * Konvertiert rohen PCM (beliebige Rate/Kanäle, s16 oder float) zu
     * 16 kHz Mono 16-Bit-PCM-LE — exakt dem was Vosk erwartet.
     */
    private fun convertToTargetFormat(raw: ByteArray, format: MediaFormat): ByteArray {
        val srcRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE))
            format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100
        val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT))
            format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1) else 1
        val encoding = if (format.containsKey(MediaFormat.KEY_PCM_ENCODING))
            format.getInteger(MediaFormat.KEY_PCM_ENCODING) else AudioFormat.ENCODING_PCM_16BIT

        // Androids PCM-Output ist durchgängig little-endian
        val byteOrder = ByteOrder.LITTLE_ENDIAN

        // 1) Zu Mono-Float wandeln
        val mono = when (encoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> floatBytesToMonoFloat(raw, channels)
            else -> s16BytesToMonoFloat(raw, channels, byteOrder == ByteOrder.BIG_ENDIAN)
        }
        if (mono.isEmpty()) return ByteArray(0)

        // 2) Auf 16 kHz resampeln (lineare Interpolation — für Sprache völlig ausreichend)
        val resampled = if (srcRate != TARGET_SAMPLE_RATE) {
            resampleLinear(mono, srcRate, TARGET_SAMPLE_RATE)
        } else mono

        // 3) Zurück zu s16-LE (Vosk-Format)
        return floatToPcm16S16Le(resampled)
    }

    private fun s16BytesToMonoFloat(bytes: ByteArray, channels: Int, bigEndian: Boolean): FloatArray {
        val order = if (bigEndian) ByteOrder.BIG_ENDIAN else ByteOrder.LITTLE_ENDIAN
        val bb = ByteBuffer.wrap(bytes).order(order)
        val samples = bytes.size / 2
        val mono = FloatArray(samples / channels)
        for (i in mono.indices) {
            var sum = 0f
            for (c in 0 until channels) {
                sum += bb.short / 32768f
            }
            mono[i] = sum / channels
        }
        return mono
    }

    private fun floatBytesToMonoFloat(bytes: ByteArray, channels: Int): FloatArray {
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val samples = bytes.size / 4
        val mono = FloatArray(samples / channels)
        for (i in mono.indices) {
            var sum = 0f
            for (c in 0 until channels) {
                sum += bb.float
            }
            mono[i] = sum / channels
        }
        return mono
    }

    private fun resampleLinear(input: FloatArray, srcRate: Int, dstRate: Int): FloatArray {
        if (input.isEmpty() || srcRate == dstRate) return input
        val ratio = dstRate.toDouble() / srcRate.toDouble()
        val outLen = (input.size * ratio).toInt().coerceAtLeast(1)
        val out = FloatArray(outLen)
        for (i in 0 until outLen) {
            val pos = i / ratio
            val idx = pos.toInt()
            val frac = (pos - idx).toFloat()
            val a = input[idx.coerceIn(0, input.size - 1)]
            val b = input[(idx + 1).coerceIn(0, input.size - 1)]
            out[i] = a + (b - a) * frac
        }
        return out
    }

    private fun floatToPcm16S16Le(floats: FloatArray): ByteArray {
        val out = ByteArray(floats.size * 2)
        val bb = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
        for (f in floats) {
            val s = (f.coerceIn(-1f, 1f) * 32767f).toInt()
            bb.putShort(s.toShort())
        }
        return out
    }
}