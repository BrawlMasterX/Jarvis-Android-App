package com.example.jarvis.util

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
        val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return ""
        return extractText(bitmap)
    }
}