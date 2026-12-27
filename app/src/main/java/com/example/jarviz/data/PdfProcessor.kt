package com.example.jarviz.data

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Log
import com.example.jarviz.util.OcrHelper
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File

/**
 * Verarbeitet PDF-Anhänge für den KI-Kontext.
 *
 * Zwei Pfade je nach PDF-Typ:
 *  - TEXT-PDF: [extractEmbeddedText] extrahiert die echte Textebene via PdfBox —
 *    das GANZE Dokument, ohne Seitenlimit (das Prompt-Cap nimmt bei Bedarf nur
 *    den Anfang, wenn es für das Kontextfenster zu lang ist).
 *  - SCAN-PDF (keine/kaum Textebene): erste [DEFAULT_MAX_PAGES] Seiten werden
 *    gerendert — als Bilder (Vision-Modelle) oder per OCR (Text-Modelle).
 */
object PdfProcessor {

    private const val TAG = "PdfProcessor"

    /** Default-Seitenlimit für Scan-PDFs: schützt das kleine Kontextfenster. */
    const val DEFAULT_MAX_PAGES = 10

    /** Ab dieser Zeichenzahl gilt ein PDF als "echter" Text-PDF (statt Scan → OCR). */
    private const val EMBEDDED_TEXT_MIN_CHARS = 100

    /** Maximale Render-Kante einer Seite (px) — hält OCR und ImageParts bezahlbar. */
    private const val MAX_PAGE_DIMENSION = 1600

    /**
     * Rendert die ersten [maxPages] Seiten eines PDFs als Bitmaps.
     * Fehler → leere Liste (PDF-Anhang soll den Chat niemals "breaken").
     */
    fun renderPagesAsImages(file: File, maxPages: Int = DEFAULT_MAX_PAGES): List<Bitmap> {
        return try {
            // pfd IMMER schließen — auch wenn der PdfRenderer-Konstruktor wirft
            // (sonst FD-Leak; PdfRenderer.close() schließt das pfd nur im Erfolgspfad).
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = minOf(renderer.pageCount, maxPages)
                    (0 until count).mapNotNull { index ->
                        runCatching {
                            renderer.openPage(index).use { page ->
                                val scale = minOf(
                                    1f,
                                    MAX_PAGE_DIMENSION.toFloat() / maxOf(page.width, page.height)
                                )
                                val w = maxOf(1, (page.width * scale).toInt())
                                val h = maxOf(1, (page.height * scale).toInt())
                                val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                bitmap.eraseColor(android.graphics.Color.WHITE)
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                bitmap
                            }
                        }.onFailure { Log.w(TAG, "Seite $index konnte nicht gerendert werden", it) }.getOrNull()
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "PDF Rendering von ${file.name} fehlgeschlagen", e)
            emptyList()
        }
    }

    /**
     * Extrahiert die echte Textebene eines Text-PDFs via PdfBox — das GANZE
     * Dokument, bewusst OHNE Seitenlimit (das Prompt-Cap im UseCase nimmt bei
     * Bedarf nur den Anfang).
     *
     * @return leerer String, wenn keine nutzbare Textebene existiert (Scan-PDF)
     *         oder das Laden fehlschlägt — Aufrufer entscheidet dann über den
     *         Render/OCR-Fallback.
     */
    fun extractEmbeddedText(file: File): String {
        return try {
            PDDocument.load(file).use { doc ->
                PDFTextStripper().getText(doc).trim()
            }
        } catch (e: Exception) {
            Log.w(TAG, "PDF-Textextraktion von ${file.name} fehlgeschlagen", e)
            ""
        }
    }

    /** true, wenn [text] als nutzbare Textebene eines Text-PDFs gilt. */
    fun hasUsableEmbeddedText(text: String): Boolean = text.trim().length >= EMBEDDED_TEXT_MIN_CHARS

    /**
     * OCR-Fallback für SCAN-PDFs: jede Seite wird gerendert und per ML Kit
     * Text Recognition gelesen. Text-PDFe liefern [extractEmbeddedText].
     *
     * @return zusammengeführter Seiten-Text (pro Seite mit Trenner), ggf. leer.
     */
    suspend fun extractTextFromPdf(file: File, maxPages: Int = DEFAULT_MAX_PAGES): String {
        val pages = renderPagesAsImages(file, maxPages)
        if (pages.isEmpty()) return ""
        val sb = StringBuilder()
        pages.forEachIndexed { index, bitmap ->
            val pageText = OcrHelper.extractText(bitmap).trim()
            if (pageText.isNotBlank()) {
                if (sb.isNotEmpty()) sb.append("\n\n")
                sb.append("--- Seite ${index + 1} ---\n").append(pageText)
            }
        }
        return sb.toString()
    }
}