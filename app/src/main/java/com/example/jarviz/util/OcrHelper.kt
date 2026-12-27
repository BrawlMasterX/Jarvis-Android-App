package com.example.jarviz.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume

/**
 * OCR für Modelle OHNE Vision-Capability (lokale GGUF-Modelle, Text-only Ollama).
 *
 * ML Kit Text Recognition läuft vollständig on-device (gebündeltes, stark
 * quantisiertes Latin-Modell) — kein Netzwerk, keine API-Keys. Fotos, die ein
 * Text-Modell nicht "sehen" kann, werden so in Text überführt und können
 * als Prompt-Kontext inline gestellt werden.
 */
object OcrHelper {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    /**
     * Erkennt Text auf einem Bitmap completely on-device.
     * Gibt bei Fehlern einen leeren String zurück (OCR ist ein Best-Effort-Fallback).
     */
    suspend fun extractText(bitmap: Bitmap): String = suspendCancellableCoroutine { cont ->
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(image)
            .addOnSuccessListener { text ->
                cont.resume(text.text.orEmpty())
            }
            .addOnFailureListener {
                cont.resume("")
            }
    }

    /** Convenience: Datei dekodieren → OCR. Leerer String, wenn die Datei kein lesbares Bild ist. */
    suspend fun extractTextFromFile(file: File): String {
        val bitmap = decodeFileDownsampled(file) ?: return ""
        return extractText(bitmap)
    }

    /** Maximale Bildkante für die OCR-Dekodierung (px) — schützt vor OOM bei riesigen Fotos. */
    private const val OCR_MAX_DIMENSION = 2048

    /**
     * Dekodiert eine Datei mit Downsampling (inJustDecodeBounds + inSampleSize),
     * analog zum Muster in data/AttachmentStore.decodeBitmapSafely, damit ein
     * Megapixel-Foto nicht den Heap sprengt (OOM-Risiko bei decodeFile raw).
     * Liefert null, wenn die Datei kein lesbares Bild ist.
     */
    private fun decodeFileDownsampled(file: File): Bitmap? {
        return try {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, options)
            val w = options.outWidth
            val h = options.outHeight
            if (w <= 0 || h <= 0) return null

            var sampleSize = 1
            var currentW = w
            var currentH = h
            while (currentW > OCR_MAX_DIMENSION || currentH > OCR_MAX_DIMENSION) {
                currentW /= 2
                currentH /= 2
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
        } catch (_: Exception) {
            null
        }
    }
}